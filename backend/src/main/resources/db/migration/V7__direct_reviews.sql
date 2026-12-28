CREATE TABLE direct_reviews (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id uuid NOT NULL REFERENCES projects(id),
    author_id uuid NOT NULL REFERENCES users(id),
    created_at timestamptz NOT NULL DEFAULT now(),
    paths jsonb NOT NULL,
    specification text NOT NULL,
    model text NOT NULL,
    summary text NOT NULL,
    risk integer NOT NULL CHECK (risk BETWEEN 0 AND 100),
    findings jsonb NOT NULL
);
CREATE INDEX direct_reviews_project_date ON direct_reviews(project_id,created_at DESC,id DESC);

CREATE TABLE direct_test_versions (
    review_id uuid NOT NULL REFERENCES direct_reviews(id),
    position integer NOT NULL CHECK (position >= 0),
    version integer NOT NULL CHECK (version > 0),
    candidate jsonb NOT NULL,
    status text NOT NULL CHECK(status IN ('PENDING','ACCEPTED','REJECTED')),
    reason text NOT NULL DEFAULT '',
    actor_id uuid NOT NULL REFERENCES users(id),
    created_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY(review_id,position,version)
);
