CREATE TABLE direct_review_sources (
    review_id uuid PRIMARY KEY REFERENCES direct_reviews(id),
    sources jsonb NOT NULL
);
CREATE TABLE junit_runs (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id uuid NOT NULL REFERENCES projects(id),
    actor_id uuid NOT NULL REFERENCES users(id),
    kind text NOT NULL CHECK(kind IN ('direct','pr')),
    resource_id uuid NOT NULL,
    position integer NOT NULL,
    revision integer NOT NULL,
    source_kind text NOT NULL,
    status text NOT NULL CHECK(status IN ('PASS','FAIL','COMPILE_ERROR','ERROR','TIMEOUT')),
    details text NOT NULL,
    duration_ms bigint NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX junit_runs_by_test ON junit_runs(project_id,kind,resource_id,position,revision,created_at DESC);
