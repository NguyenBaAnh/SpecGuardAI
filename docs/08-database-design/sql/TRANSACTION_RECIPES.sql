-- Templates for application repository methods. :name denotes a bound parameter.
-- T1: authorize and lock PR first; compute SHA-256 canonical key from snapshot,
-- sorted spec UUIDs, policy, config, strategy. One transaction for job/spec links/outbox.
BEGIN;
SELECT id,current_snapshot_id FROM pull_requests WHERE id=:pr_id AND project_id=:project_id FOR UPDATE;
INSERT INTO analysis_jobs(project_id,snapshot_id,policy_id,config_id,requested_by,strategy,fingerprint)
VALUES (:project_id,:snapshot_id,:policy_id,:config_id,:actor_id,:strategy,:fingerprint)
ON CONFLICT (fingerprint) WHERE status IN ('PENDING','RUNNING') DO NOTHING RETURNING id;
-- If not inserted, SELECT existing active job and return it (retry if disappeared).
-- If inserted, freeze current spec set then enqueue.
INSERT INTO job_spec_versions(job_id,spec_version_id,project_id)
SELECT :job_id,spec_version_id,project_id FROM pr_spec_links WHERE pr_id=:pr_id;
INSERT INTO outbox_events(job_id,attempt_no) VALUES (:job_id,1);
COMMIT;
-- T2: short claim transaction; zero rows means stale/duplicate delivery.
UPDATE analysis_jobs SET status='RUNNING',attempts=attempts+1,
 lease_token=gen_random_uuid(),lease_until=clock_timestamp()+(:lease_seconds * interval '1 second')
WHERE id=:job_id AND status='PENDING' AND attempts<3 AND attempts+1=:attempt_no
RETURNING lease_token,lease_until,attempts;
-- T3: finish; lock PR before job to serialize with snapshot/link change and test approval.
-- Re-read current snapshot and set of spec IDs under lock, compute freshness; recheck auth.
BEGIN;
SELECT id FROM pull_requests WHERE id=:pr_id FOR UPDATE;
UPDATE analysis_jobs SET status='COMPLETED',lease_token=NULL,lease_until=NULL,finished_at=clock_timestamp()
WHERE id=:job_id AND status='RUNNING' AND lease_token=:token AND lease_until>clock_timestamp() RETURNING id;
-- Zero rows: ROLLBACK, discard stale worker output. Otherwise insert result + risk + findings + AC + test rows + audit, then COMMIT.
-- Use transaction rollback if validation fails. No HTTP call inside transaction.
-- T4: retry or terminal failure after worker error. Same fencing condition for active worker.
BEGIN;
UPDATE analysis_jobs SET status=CASE WHEN attempts<3 AND :retryable THEN 'PENDING' ELSE 'FAILED' END,
 lease_token=NULL,lease_until=NULL,error_message=:redacted_error,
 finished_at=CASE WHEN attempts<3 AND :retryable THEN NULL ELSE clock_timestamp() END
WHERE id=:job_id AND status='RUNNING' AND lease_token=:token AND lease_until>clock_timestamp()
RETURNING status,attempts;
-- If returned PENDING, insert outbox(job_id,attempts+1) in same transaction. Otherwise no event.
COMMIT;
-- T5: recovery scans expired leases using FOR UPDATE SKIP LOCKED, sets PENDING or FAILED
-- conditional on still expired and token; enqueue next attempt atomically if PENDING.
-- T6: revise test, lock PR -> candidate, verify freshness/permission/expected revision.
-- Insert new test_revisions, test_data, test_revision_criteria; update candidate.current_revision +1,
-- set PENDING and increment version. Previous test_decisions retained. Audit and commit.
-- T7: decide test, lock PR -> candidate; validate current revision and status=PENDING,
-- confirm resolved oracle, insert test_decisions and update status with optimistic version check; audit.
-- T8: export in one consistent read transaction (REPEATABLE READ); authorize project and filter
-- current snapshot, CURRENT analysis, ACCEPTED candidate, matching ACCEPTED decision.
SELECT t.id,r.number,r.title,r.code FROM test_candidates t
JOIN analysis_results a ON a.id=t.analysis_id
JOIN pr_snapshots s ON s.id=a.snapshot_id JOIN pull_requests p ON p.id=s.pr_id
JOIN test_revisions r ON r.candidate_id=t.id AND r.number=t.current_revision
JOIN test_decisions d ON d.candidate_id=t.id AND d.revision=r.number AND d.status='ACCEPTED'
WHERE p.project_id=:project_id AND p.id=:pr_id AND p.current_snapshot_id=s.id AND a.freshness='CURRENT' AND t.status='ACCEPTED';
