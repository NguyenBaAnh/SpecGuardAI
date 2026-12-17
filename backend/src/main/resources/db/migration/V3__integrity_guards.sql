-- V3: selected database guardrails; service checks remain required.
CREATE FUNCTION reject_change() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN RAISE EXCEPTION 'immutable record in %', TG_TABLE_NAME USING ERRCODE='23514'; END; $$;
CREATE FUNCTION enforce_spec_transition() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 IF TG_OP = 'DELETE' THEN
   IF OLD.status <> 'DRAFT' THEN RAISE EXCEPTION 'cannot delete submitted spec' USING ERRCODE='23514'; END IF;
   RETURN OLD;
 END IF;
 IF OLD.status <> 'DRAFT' AND (NEW.content,NEW.spec_id,NEW.project_id,NEW.number,NEW.created_by,NEW.created_at) IS DISTINCT FROM (OLD.content,OLD.spec_id,OLD.project_id,OLD.number,OLD.created_by,OLD.created_at) THEN
   RAISE EXCEPTION 'submitted spec content immutable' USING ERRCODE='23514';
 END IF;
 IF OLD.status IN ('APPROVED','ARCHIVED') AND (NEW.approved_by,NEW.approved_at) IS DISTINCT FROM (OLD.approved_by,OLD.approved_at) THEN RAISE EXCEPTION 'approval immutable' USING ERRCODE='23514'; END IF;
 IF NEW.status <> OLD.status AND NOT ((OLD.status='DRAFT' AND NEW.status='IN_REVIEW') OR (OLD.status='IN_REVIEW' AND NEW.status IN ('DRAFT','APPROVED')) OR (OLD.status='APPROVED' AND NEW.status='ARCHIVED')) THEN
   RAISE EXCEPTION 'invalid spec transition' USING ERRCODE='23514';
 END IF;
 RETURN NEW;
END; $$;
CREATE TRIGGER trg_spec_transition BEFORE UPDATE OR DELETE ON spec_versions FOR EACH ROW EXECUTE FUNCTION enforce_spec_transition();
CREATE FUNCTION guard_spec_children() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE v uuid; s text;
BEGIN
 IF TG_OP='UPDATE' AND NEW.spec_version_id IS DISTINCT FROM OLD.spec_version_id THEN RAISE EXCEPTION 'cannot move spec child' USING ERRCODE='23514'; END IF;
 IF TG_OP='DELETE' THEN v:=OLD.spec_version_id; ELSE v:=NEW.spec_version_id; END IF;
 SELECT status INTO s FROM spec_versions WHERE id=v FOR UPDATE;
 IF s IS DISTINCT FROM 'DRAFT' THEN RAISE EXCEPTION 'spec children editable only in draft' USING ERRCODE='23514'; END IF;
 IF TG_OP='DELETE' THEN RETURN OLD; END IF; RETURN NEW;
END; $$;
CREATE TRIGGER trg_ac_guard BEFORE INSERT OR UPDATE OR DELETE ON acceptance_criteria FOR EACH ROW EXECUTE FUNCTION guard_spec_children();
CREATE TRIGGER trg_contract_guard BEFORE INSERT OR UPDATE OR DELETE ON method_contracts FOR EACH ROW EXECUTE FUNCTION guard_spec_children();
CREATE TRIGGER trg_contract_ac_guard BEFORE INSERT OR UPDATE OR DELETE ON contract_criteria FOR EACH ROW EXECUTE FUNCTION guard_spec_children();
CREATE FUNCTION require_approved_link() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE s text;
BEGIN
 SELECT status INTO s FROM spec_versions WHERE id=NEW.spec_version_id FOR SHARE;
 IF s IS DISTINCT FROM 'APPROVED' THEN RAISE EXCEPTION 'link requires approved spec' USING ERRCODE='23514'; END IF;
 RETURN NEW;
END; $$;
CREATE TRIGGER trg_approved_link BEFORE INSERT OR UPDATE ON pr_spec_links FOR EACH ROW EXECUTE FUNCTION require_approved_link();
CREATE FUNCTION mark_pr_stale() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE p uuid;
BEGIN
 IF TG_TABLE_NAME='pull_requests' THEN
   IF NEW.current_snapshot_id IS NOT DISTINCT FROM OLD.current_snapshot_id THEN RETURN NEW; END IF;
   p:=NEW.id;
 ELSE
   IF TG_OP='DELETE' THEN p:=OLD.pr_id; ELSE p:=NEW.pr_id; END IF;
   IF TG_OP='UPDATE' AND NEW.pr_id IS DISTINCT FROM OLD.pr_id THEN RAISE EXCEPTION 'replace link via delete/insert'; END IF;
 END IF;
 UPDATE analysis_results SET freshness='STALE' WHERE freshness='CURRENT' AND snapshot_id IN (SELECT id FROM pr_snapshots WHERE pr_id=p);
 IF TG_OP='DELETE' THEN RETURN OLD; END IF; RETURN NEW;
END; $$;
CREATE TRIGGER trg_pr_stale AFTER UPDATE OF current_snapshot_id ON pull_requests FOR EACH ROW EXECUTE FUNCTION mark_pr_stale();
CREATE TRIGGER trg_link_stale AFTER INSERT OR UPDATE OR DELETE ON pr_spec_links FOR EACH ROW EXECUTE FUNCTION mark_pr_stale();
CREATE FUNCTION guard_result() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 IF TG_OP='DELETE' THEN RAISE EXCEPTION 'analysis result immutable'; END IF;
 IF (to_jsonb(NEW)-'freshness') IS DISTINCT FROM (to_jsonb(OLD)-'freshness') OR (OLD.freshness='STALE' AND NEW.freshness<>'STALE') THEN RAISE EXCEPTION 'analysis result immutable'; END IF;
 RETURN NEW;
END; $$;
CREATE TRIGGER trg_result_guard BEFORE UPDATE OR DELETE ON analysis_results FOR EACH ROW EXECUTE FUNCTION guard_result();
CREATE FUNCTION verify_risk_level() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE m numeric; h numeric; c numeric; expected text;
BEGIN
 SELECT p.medium_at,p.high_at,p.critical_at INTO m,h,c FROM analysis_results a JOIN analysis_jobs j ON j.id=a.job_id JOIN risk_policies p ON p.id=j.policy_id WHERE a.id=NEW.analysis_id;
 expected:=CASE WHEN NEW.score>=c THEN 'CRITICAL' WHEN NEW.score>=h THEN 'HIGH' WHEN NEW.score>=m THEN 'MEDIUM' ELSE 'LOW' END;
 IF NEW.level<>expected THEN RAISE EXCEPTION 'risk level inconsistent with policy' USING ERRCODE='23514'; END IF; RETURN NEW;
END; $$;
CREATE TRIGGER trg_risk_level BEFORE INSERT ON risk_assessments FOR EACH ROW EXECUTE FUNCTION verify_risk_level();
CREATE FUNCTION check_test_current() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE cid uuid; cur integer; st text; maxrev integer; cnt integer; dst text;
BEGIN
 IF TG_TABLE_NAME='test_candidates' THEN cid:=NEW.id; ELSE cid:=NEW.candidate_id; END IF;
 SELECT current_revision,status INTO cur,st FROM test_candidates WHERE id=cid;
 IF NOT FOUND THEN RETURN NULL; END IF;
 SELECT max(number),count(*) INTO maxrev,cnt FROM test_revisions WHERE candidate_id=cid;
 IF maxrev IS DISTINCT FROM cur OR cnt<>cur THEN RAISE EXCEPTION 'revision sequence invalid' USING ERRCODE='23514'; END IF;
 SELECT status INTO dst FROM test_decisions WHERE candidate_id=cid AND revision=cur;
 IF (st='PENDING' AND dst IS NOT NULL) OR (st<>'PENDING' AND dst IS DISTINCT FROM st) THEN RAISE EXCEPTION 'decision mismatch' USING ERRCODE='23514'; END IF;
 IF st='ACCEPTED' AND (NOT EXISTS (SELECT 1 FROM test_data WHERE candidate_id=cid AND revision=cur) OR EXISTS (SELECT 1 FROM test_data WHERE candidate_id=cid AND revision=cur AND needs_confirmation)) THEN RAISE EXCEPTION 'unresolved test data' USING ERRCODE='23514'; END IF;
 RETURN NULL;
END; $$;
CREATE CONSTRAINT TRIGGER trg_test_current AFTER INSERT OR UPDATE ON test_candidates DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION check_test_current();
CREATE CONSTRAINT TRIGGER trg_revision_current AFTER INSERT ON test_revisions DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION check_test_current();
CREATE CONSTRAINT TRIGGER trg_decision_current AFTER INSERT ON test_decisions DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION check_test_current();
CREATE CONSTRAINT TRIGGER trg_data_current AFTER INSERT ON test_data DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION check_test_current();
CREATE TRIGGER trg_risk_policies_immutable BEFORE UPDATE OR DELETE ON risk_policies FOR EACH ROW EXECUTE FUNCTION reject_change();
CREATE TRIGGER trg_ai_configurations_immutable BEFORE UPDATE OR DELETE ON ai_configurations FOR EACH ROW EXECUTE FUNCTION reject_change();
CREATE TRIGGER trg_pr_snapshots_immutable BEFORE UPDATE OR DELETE ON pr_snapshots FOR EACH ROW EXECUTE FUNCTION reject_change();
CREATE TRIGGER trg_changed_files_immutable BEFORE UPDATE OR DELETE ON changed_files FOR EACH ROW EXECUTE FUNCTION reject_change();
CREATE TRIGGER trg_risk_assessments_immutable BEFORE UPDATE OR DELETE ON risk_assessments FOR EACH ROW EXECUTE FUNCTION reject_change();
CREATE TRIGGER trg_review_findings_immutable BEFORE UPDATE OR DELETE ON review_findings FOR EACH ROW EXECUTE FUNCTION reject_change();
CREATE TRIGGER trg_spec_assessments_immutable BEFORE UPDATE OR DELETE ON spec_assessments FOR EACH ROW EXECUTE FUNCTION reject_change();
CREATE TRIGGER trg_test_revisions_immutable BEFORE UPDATE OR DELETE ON test_revisions FOR EACH ROW EXECUTE FUNCTION reject_change();
CREATE TRIGGER trg_test_data_immutable BEFORE UPDATE OR DELETE ON test_data FOR EACH ROW EXECUTE FUNCTION reject_change();
CREATE TRIGGER trg_test_revision_criteria_immutable BEFORE UPDATE OR DELETE ON test_revision_criteria FOR EACH ROW EXECUTE FUNCTION reject_change();
CREATE TRIGGER trg_test_decisions_immutable BEFORE UPDATE OR DELETE ON test_decisions FOR EACH ROW EXECUTE FUNCTION reject_change();
CREATE TRIGGER trg_finding_decisions_immutable BEFORE UPDATE OR DELETE ON finding_decisions FOR EACH ROW EXECUTE FUNCTION reject_change();
CREATE TRIGGER trg_human_assessments_immutable BEFORE UPDATE OR DELETE ON human_assessments FOR EACH ROW EXECUTE FUNCTION reject_change();
CREATE TRIGGER trg_review_decisions_immutable BEFORE UPDATE OR DELETE ON review_decisions FOR EACH ROW EXECUTE FUNCTION reject_change();
CREATE TRIGGER trg_manual_comments_immutable BEFORE UPDATE OR DELETE ON manual_comments FOR EACH ROW EXECUTE FUNCTION reject_change();
CREATE TRIGGER trg_coverage_reports_immutable BEFORE UPDATE OR DELETE ON coverage_reports FOR EACH ROW EXECUTE FUNCTION reject_change();
CREATE TRIGGER trg_audit_entries_immutable BEFORE UPDATE OR DELETE ON audit_entries FOR EACH ROW EXECUTE FUNCTION reject_change();
CREATE FUNCTION check_project_lead() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE p uuid;
BEGIN
 IF TG_TABLE_NAME='projects' THEN p:=NEW.id;
 ELSIF TG_OP='DELETE' THEN p:=OLD.project_id;
 ELSE p:=NEW.project_id; END IF;
 IF EXISTS (SELECT 1 FROM projects WHERE id=p) AND NOT EXISTS (SELECT 1 FROM project_members WHERE project_id=p AND role='LEAD') THEN RAISE EXCEPTION 'project requires a lead' USING ERRCODE='23514'; END IF;
 RETURN NULL;
END; $$;
CREATE CONSTRAINT TRIGGER trg_project_lead AFTER INSERT OR UPDATE ON projects DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION check_project_lead();
CREATE CONSTRAINT TRIGGER trg_member_lead AFTER INSERT OR UPDATE OR DELETE ON project_members DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION check_project_lead();
CREATE FUNCTION lock_membership_project() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE p uuid;
BEGIN
 IF TG_OP='UPDATE' AND (NEW.project_id,NEW.user_id) IS DISTINCT FROM (OLD.project_id,OLD.user_id) THEN RAISE EXCEPTION 'membership key immutable'; END IF;
 IF TG_OP='DELETE' THEN p:=OLD.project_id; ELSE p:=NEW.project_id; END IF;
 PERFORM 1 FROM projects WHERE id=p FOR UPDATE;
 IF TG_OP='DELETE' THEN RETURN OLD; END IF; RETURN NEW;
END; $$;
CREATE TRIGGER trg_member_lock BEFORE INSERT OR UPDATE OR DELETE ON project_members FOR EACH ROW EXECUTE FUNCTION lock_membership_project();
CREATE TRIGGER trg_job_spec_immutable BEFORE UPDATE OR DELETE ON job_spec_versions FOR EACH ROW EXECUTE FUNCTION reject_change();
