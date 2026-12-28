CREATE TABLE junit_batches (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id uuid NOT NULL REFERENCES projects(id),
    actor_id uuid NOT NULL REFERENCES users(id),
    kind text NOT NULL CHECK(kind IN ('direct','pr')),
    analysis_id uuid NOT NULL,
    total integer NOT NULL CHECK(total > 0),
    status text NOT NULL CHECK(status IN ('RUNNING','DONE','INTERRUPTED')),
    created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX junit_batch_lookup ON junit_batches(project_id,kind,analysis_id,created_at DESC);
ALTER TABLE junit_runs ADD COLUMN batch_id uuid REFERENCES junit_batches(id);
ALTER TABLE junit_runs ADD COLUMN test_title text;
CREATE INDEX junit_batch_results ON junit_runs(batch_id,created_at) WHERE batch_id IS NOT NULL;
