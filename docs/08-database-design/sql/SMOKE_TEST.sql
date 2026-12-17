-- Run on disposable PostgreSQL database after Flyway V1-V4. psql -v ON_ERROR_STOP=1 -f SMOKE_TEST.sql
BEGIN;
DO $$
DECLARE u uuid; p uuid; r uuid; pr uuid; sn uuid; pol uuid; cfg uuid; j uuid; a uuid; t uuid;
BEGIN
 INSERT INTO users(email,password_hash,full_name) VALUES ('demo@example.invalid','fixture-only','Demo') RETURNING id INTO u;
 INSERT INTO projects(name,created_by) VALUES ('Fixture',u) RETURNING id INTO p;
 INSERT INTO project_members VALUES (p,u,'LEAD');
 INSERT INTO repository_connections(project_id,provider,external_id,owner,name) VALUES(p,'GITHUB','1','demo','repo') RETURNING id INTO r;
 INSERT INTO pull_requests(repository_id,project_id,number,title,author,base_branch,head_branch,state,opened_at,updated_at) VALUES(r,p,1,'Fixture','demo','main','feature','OPEN',now(),now()) RETURNING id INTO pr;
 INSERT INTO pr_snapshots(pr_id,project_id,base_sha,head_sha,complete) VALUES(pr,p,repeat('a',40),repeat('b',40),true) RETURNING id INTO sn;
 UPDATE pull_requests SET current_snapshot_id=sn WHERE id=pr;
 INSERT INTO risk_policies(project_id,version,w_size,w_criticality,w_test_gap,w_complexity,w_spec,w_llm) VALUES(p,1,.15,.20,.20,.10,.20,.15) RETURNING id INTO pol;
 INSERT INTO ai_configurations(version,provider,model,timeout_seconds,quota,enabled,secret_ref,prompt_version) VALUES(1,'GEMINI','fixture',120,0,false,'fixture-ref','v1') RETURNING id INTO cfg;
 INSERT INTO analysis_jobs(project_id,snapshot_id,policy_id,config_id,requested_by,strategy,fingerprint) VALUES(p,sn,pol,cfg,u,'HYBRID',repeat('c',64)) RETURNING id INTO j;
 INSERT INTO outbox_events(job_id,attempt_no) VALUES(j,1);
 BEGIN
  INSERT INTO analysis_jobs(project_id,snapshot_id,policy_id,config_id,requested_by,strategy,fingerprint) VALUES(p,sn,pol,cfg,u,'HYBRID',repeat('c',64));
  RAISE EXCEPTION 'expected duplicate active key';
 EXCEPTION WHEN unique_violation THEN NULL; END;
 UPDATE analysis_jobs SET status='RUNNING',attempts=1,lease_token=gen_random_uuid(),lease_until=now()+interval '1 minute' WHERE id=j;
 UPDATE analysis_jobs SET status='COMPLETED',lease_token=NULL,lease_until=NULL,finished_at=now() WHERE id=j;
 INSERT INTO analysis_results(job_id,snapshot_id,summary,model,prompt_version,freshness,context_complete) VALUES(j,sn,'fixture','fixture','v1','CURRENT',true) RETURNING id INTO a;
 BEGIN
  INSERT INTO risk_assessments VALUES(a,101,'CRITICAL','[]','[]','{}'); RAISE EXCEPTION 'expected score check';
 EXCEPTION WHEN check_violation THEN NULL; END;
 INSERT INTO risk_assessments VALUES(a,60,'HIGH','[]','[]','{}');
 INSERT INTO test_candidates(analysis_id) VALUES(a) RETURNING id INTO t;
 INSERT INTO test_revisions(candidate_id,number,title,code) VALUES(t,1,'Fixture','// text only');
 INSERT INTO test_data(candidate_id,revision,input_json,expected_json,needs_confirmation) VALUES(t,1,'{}','0',false);
 INSERT INTO test_decisions(candidate_id,revision,actor_id,status) VALUES(t,1,u,'ACCEPTED');
 UPDATE test_candidates SET status='ACCEPTED' WHERE id=t;
 INSERT INTO test_revisions(candidate_id,number,title,code,editor_id) VALUES(t,2,'Revised','// text only',u);
 UPDATE test_candidates SET current_revision=2,status='PENDING' WHERE id=t;
 IF NOT EXISTS(SELECT 1 FROM test_decisions WHERE candidate_id=t AND revision=1) THEN RAISE EXCEPTION 'history lost'; END IF;
END $$;
SET CONSTRAINTS ALL IMMEDIATE;
ROLLBACK;
