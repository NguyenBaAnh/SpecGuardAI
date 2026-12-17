-- SpecGuard AI / PostgreSQL 16+ / migration V1
-- Apply to empty database via Flyway. No credentials stored.

CREATE TABLE users (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    email text NOT NULL UNIQUE CHECK (email = lower(btrim(email)) AND email <> ''),
    password_hash text NOT NULL,
    full_name text NOT NULL,
    status text NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE','LOCKED')),
    system_role text NOT NULL DEFAULT 'USER' CHECK (system_role IN ('USER','ADMIN')),
    created_at timestamptz NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0
);

CREATE TABLE refresh_sessions (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id uuid NOT NULL REFERENCES users(id),
    token_hash text NOT NULL UNIQUE,
    expires_at timestamptz NOT NULL,
    revoked_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now(),
    CHECK (expires_at > created_at)
);

CREATE TABLE password_reset_tokens (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id uuid NOT NULL REFERENCES users(id),
    token_hash text NOT NULL UNIQUE,
    expires_at timestamptz NOT NULL,
    used_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now(),
    CHECK (expires_at > created_at)
);

CREATE TABLE projects (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    name text NOT NULL CHECK (btrim(name) <> ''),
    description text NOT NULL DEFAULT '',
    archived boolean NOT NULL DEFAULT false,
    created_by uuid NOT NULL REFERENCES users(id),
    created_at timestamptz NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0
);

CREATE TABLE project_members (
    project_id uuid NOT NULL REFERENCES projects(id),
    user_id uuid NOT NULL REFERENCES users(id),
    role text NOT NULL CHECK (role IN ('DEVELOPER','REVIEWER','LEAD')),
    PRIMARY KEY (project_id,user_id)
);

CREATE TABLE repository_connections (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id uuid NOT NULL REFERENCES projects(id),
    provider text NOT NULL CHECK (provider IN ('GITHUB','GITLAB')),
    external_id text NOT NULL,
    owner text NOT NULL,
    name text NOT NULL,
    credential_ref text,
    active boolean NOT NULL DEFAULT true,
    UNIQUE (project_id,provider,external_id),
    UNIQUE (id,project_id)
);

CREATE TABLE risk_policies (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id uuid NOT NULL REFERENCES projects(id),
    version integer NOT NULL CHECK (version > 0),
    w_size numeric(10,9) NOT NULL CHECK (w_size BETWEEN 0 AND 1),
    w_criticality numeric(10,9) NOT NULL CHECK (w_criticality BETWEEN 0 AND 1),
    w_test_gap numeric(10,9) NOT NULL CHECK (w_test_gap BETWEEN 0 AND 1),
    w_complexity numeric(10,9) NOT NULL CHECK (w_complexity BETWEEN 0 AND 1),
    w_spec numeric(10,9) NOT NULL CHECK (w_spec BETWEEN 0 AND 1),
    w_llm numeric(10,9) NOT NULL CHECK (w_llm BETWEEN 0 AND 1),
    medium_at numeric NOT NULL DEFAULT 30,
    high_at numeric NOT NULL DEFAULT 60,
    critical_at numeric NOT NULL DEFAULT 80,
    UNIQUE (project_id,version),
    UNIQUE (id,project_id),
    CHECK (w_size+w_criticality+w_test_gap+w_complexity+w_spec+w_llm = 1),
    CHECK (0 < medium_at AND medium_at < high_at AND high_at < critical_at AND critical_at <= 100)
);

CREATE TABLE specifications (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id uuid NOT NULL REFERENCES projects(id),
    code text NOT NULL,
    title text NOT NULL,
    UNIQUE (project_id,code),
    UNIQUE (id,project_id)
);

CREATE TABLE spec_versions (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    spec_id uuid NOT NULL,
    project_id uuid NOT NULL,
    number integer NOT NULL CHECK (number > 0),
    status text NOT NULL DEFAULT 'DRAFT' CHECK (status IN ('DRAFT','IN_REVIEW','APPROVED','ARCHIVED')),
    content text NOT NULL DEFAULT '',
    created_by uuid NOT NULL REFERENCES users(id),
    approved_by uuid REFERENCES users(id),
    approved_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0,
    FOREIGN KEY (spec_id,project_id) REFERENCES specifications(id,project_id),
    UNIQUE (spec_id,number),
    UNIQUE (id,project_id),
    CHECK ((status IN ('APPROVED','ARCHIVED')) = (approved_by IS NOT NULL AND approved_at IS NOT NULL))
);

CREATE TABLE acceptance_criteria (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    spec_version_id uuid NOT NULL REFERENCES spec_versions(id),
    code text NOT NULL,
    criterion_text text NOT NULL,
    given_when_then text,
    position integer NOT NULL CHECK (position > 0),
    UNIQUE (spec_version_id,code),
    UNIQUE (spec_version_id,position),
    UNIQUE (id,spec_version_id)
);

CREATE TABLE method_contracts (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    spec_version_id uuid NOT NULL REFERENCES spec_versions(id),
    signature text NOT NULL,
    precondition text NOT NULL,
    postcondition text NOT NULL,
    invariant text NOT NULL DEFAULT '',
    exceptions text NOT NULL DEFAULT '',
    frame_condition text NOT NULL DEFAULT '',
    jml text,
    UNIQUE (spec_version_id,signature),
    UNIQUE (id,spec_version_id)
);

CREATE TABLE contract_criteria (
    contract_id uuid NOT NULL,
    criterion_id uuid NOT NULL,
    spec_version_id uuid NOT NULL,
    PRIMARY KEY (contract_id,criterion_id),
    FOREIGN KEY (contract_id,spec_version_id) REFERENCES method_contracts(id,spec_version_id),
    FOREIGN KEY (criterion_id,spec_version_id) REFERENCES acceptance_criteria(id,spec_version_id)
);

CREATE TABLE issue_links (
    spec_id uuid NOT NULL,
    repository_id uuid NOT NULL,
    project_id uuid NOT NULL,
    issue_number bigint NOT NULL CHECK (issue_number > 0),
    PRIMARY KEY (spec_id,repository_id,issue_number),
    FOREIGN KEY (spec_id,project_id) REFERENCES specifications(id,project_id),
    FOREIGN KEY (repository_id,project_id) REFERENCES repository_connections(id,project_id)
);

CREATE TABLE pull_requests (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    repository_id uuid NOT NULL,
    project_id uuid NOT NULL,
    number bigint NOT NULL CHECK (number > 0),
    title text NOT NULL,
    author text NOT NULL,
    base_branch text NOT NULL,
    head_branch text NOT NULL,
    state text NOT NULL CHECK (state IN ('OPEN','CLOSED','MERGED')),
    current_snapshot_id uuid,
    opened_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    merged_at timestamptz,
    version bigint NOT NULL DEFAULT 0,
    FOREIGN KEY (repository_id,project_id) REFERENCES repository_connections(id,project_id),
    UNIQUE (repository_id,number),
    UNIQUE (id,project_id),
    CHECK ((state = 'MERGED') = (merged_at IS NOT NULL))
);

CREATE TABLE pr_snapshots (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    pr_id uuid NOT NULL,
    project_id uuid NOT NULL,
    base_sha text NOT NULL CHECK (base_sha ~ '^[0-9a-f]{40}$'),
    head_sha text NOT NULL CHECK (head_sha ~ '^[0-9a-f]{40}$'),
    complete boolean NOT NULL,
    captured_at timestamptz NOT NULL DEFAULT now(),
    FOREIGN KEY (pr_id,project_id) REFERENCES pull_requests(id,project_id),
    UNIQUE (pr_id,base_sha,head_sha),
    UNIQUE (id,pr_id),
    UNIQUE (id,project_id)
);

CREATE TABLE changed_files (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    snapshot_id uuid NOT NULL REFERENCES pr_snapshots(id),
    path text NOT NULL CHECK (path <> ''),
    previous_path text,
    patch text,
    additions integer NOT NULL CHECK (additions >= 0),
    deletions integer NOT NULL CHECK (deletions >= 0),
    change_status text NOT NULL,
    completeness text NOT NULL CHECK (completeness IN ('COMPLETE','PARTIAL','MISSING','BINARY')),
    UNIQUE (snapshot_id,path),
    CHECK (completeness <> 'COMPLETE' OR patch IS NOT NULL)
);

CREATE TABLE pr_spec_links (
    pr_id uuid NOT NULL,
    spec_version_id uuid NOT NULL,
    project_id uuid NOT NULL,
    PRIMARY KEY (pr_id,spec_version_id),
    FOREIGN KEY (pr_id,project_id) REFERENCES pull_requests(id,project_id),
    FOREIGN KEY (spec_version_id,project_id) REFERENCES spec_versions(id,project_id)
);

CREATE TABLE pr_reviewers (
    pr_id uuid NOT NULL REFERENCES pull_requests(id),
    external_id text NOT NULL,
    reviewer_name text NOT NULL,
    PRIMARY KEY (pr_id,external_id)
);

CREATE TABLE pr_reviews (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    pr_id uuid NOT NULL REFERENCES pull_requests(id),
    external_id text NOT NULL,
    author text NOT NULL,
    state text NOT NULL,
    is_human boolean NOT NULL,
    submitted_at timestamptz NOT NULL,
    UNIQUE (pr_id,external_id)
);

CREATE TABLE pr_events (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    pr_id uuid NOT NULL REFERENCES pull_requests(id),
    external_id text NOT NULL,
    event_type text NOT NULL,
    actor text,
    occurred_at timestamptz NOT NULL,
    UNIQUE (pr_id,external_id)
);

CREATE TABLE ai_configurations (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    version integer NOT NULL UNIQUE CHECK (version > 0),
    provider text NOT NULL,
    model text NOT NULL,
    timeout_seconds integer NOT NULL CHECK (timeout_seconds > 0),
    quota integer NOT NULL CHECK (quota >= 0),
    enabled boolean NOT NULL,
    secret_ref text NOT NULL,
    prompt_version text NOT NULL
);

CREATE TABLE analysis_jobs (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id uuid NOT NULL,
    snapshot_id uuid NOT NULL,
    policy_id uuid NOT NULL,
    config_id uuid NOT NULL REFERENCES ai_configurations(id),
    requested_by uuid NOT NULL REFERENCES users(id),
    strategy text NOT NULL CHECK (strategy IN ('RULE_BASED','LLM_ONLY','HYBRID')),
    fingerprint text NOT NULL CHECK (fingerprint ~ '^[0-9a-f]{64}$'),
    status text NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING','RUNNING','COMPLETED','FAILED')),
    attempts integer NOT NULL DEFAULT 0 CHECK (attempts BETWEEN 0 AND 3),
    lease_token uuid,
    lease_until timestamptz,
    error_message text,
    created_at timestamptz NOT NULL DEFAULT now(),
    finished_at timestamptz,
    FOREIGN KEY (snapshot_id,project_id) REFERENCES pr_snapshots(id,project_id),
    FOREIGN KEY (policy_id,project_id) REFERENCES risk_policies(id,project_id),
    UNIQUE (id,project_id),
    UNIQUE (id,snapshot_id),
    CHECK ((status = 'RUNNING' AND lease_token IS NOT NULL AND lease_until IS NOT NULL) OR (status <> 'RUNNING' AND lease_token IS NULL AND lease_until IS NULL)),
    CHECK ((status IN ('COMPLETED','FAILED')) = (finished_at IS NOT NULL))
);

CREATE TABLE job_spec_versions (
    job_id uuid NOT NULL,
    spec_version_id uuid NOT NULL,
    project_id uuid NOT NULL,
    PRIMARY KEY (job_id,spec_version_id),
    FOREIGN KEY (job_id,project_id) REFERENCES analysis_jobs(id,project_id),
    FOREIGN KEY (spec_version_id,project_id) REFERENCES spec_versions(id,project_id)
);

CREATE TABLE outbox_events (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    job_id uuid NOT NULL REFERENCES analysis_jobs(id),
    attempt_no integer NOT NULL CHECK (attempt_no BETWEEN 1 AND 3),
    created_at timestamptz NOT NULL DEFAULT now(),
    published_at timestamptz,
    UNIQUE (job_id,attempt_no)
);

CREATE TABLE analysis_results (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    job_id uuid NOT NULL UNIQUE,
    snapshot_id uuid NOT NULL,
    summary text NOT NULL,
    model text NOT NULL,
    prompt_version text NOT NULL,
    freshness text NOT NULL CHECK (freshness IN ('CURRENT','STALE')),
    context_complete boolean NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    FOREIGN KEY (job_id,snapshot_id) REFERENCES analysis_jobs(id,snapshot_id),
    UNIQUE (id,job_id)
);

CREATE TABLE risk_assessments (
    analysis_id uuid PRIMARY KEY REFERENCES analysis_results(id),
    score numeric NOT NULL CHECK (score BETWEEN 0 AND 100),
    level text NOT NULL CHECK (level IN ('LOW','MEDIUM','HIGH','CRITICAL')),
    reasons jsonb NOT NULL CHECK (jsonb_typeof(reasons) = 'array'),
    feature_mask jsonb NOT NULL CHECK (jsonb_typeof(feature_mask) = 'array'),
    features jsonb NOT NULL CHECK (jsonb_typeof(features) = 'object')
);

CREATE TABLE review_findings (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    analysis_id uuid NOT NULL REFERENCES analysis_results(id),
    message text NOT NULL,
    severity text NOT NULL CHECK (severity IN ('LOW','MEDIUM','HIGH','CRITICAL')),
    path text,
    line_number integer CHECK (line_number > 0),
    side text CHECK (side IN ('BASE','HEAD')),
    verified boolean NOT NULL DEFAULT false,
    CHECK (NOT verified OR (path IS NOT NULL AND line_number IS NOT NULL AND side IS NOT NULL))
);

CREATE TABLE spec_assessments (
    analysis_id uuid NOT NULL,
    job_id uuid NOT NULL,
    criterion_id uuid NOT NULL,
    spec_version_id uuid NOT NULL,
    ai_status text NOT NULL CHECK (ai_status IN ('SATISFIED','PARTIAL','NOT_SATISFIED','UNKNOWN')),
    evidence jsonb,
    PRIMARY KEY (analysis_id,criterion_id),
    FOREIGN KEY (analysis_id,job_id) REFERENCES analysis_results(id,job_id),
    FOREIGN KEY (job_id,spec_version_id) REFERENCES job_spec_versions(job_id,spec_version_id),
    FOREIGN KEY (criterion_id,spec_version_id) REFERENCES acceptance_criteria(id,spec_version_id),
    CHECK (ai_status = 'UNKNOWN' OR evidence IS NOT NULL)
);

CREATE TABLE test_candidates (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    analysis_id uuid NOT NULL REFERENCES analysis_results(id),
    current_revision integer NOT NULL DEFAULT 1 CHECK (current_revision > 0),
    status text NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING','ACCEPTED','REJECTED')),
    version bigint NOT NULL DEFAULT 0,
    UNIQUE (id,analysis_id)
);

CREATE TABLE test_revisions (
    candidate_id uuid NOT NULL REFERENCES test_candidates(id),
    number integer NOT NULL CHECK (number > 0),
    title text NOT NULL,
    code text NOT NULL,
    editor_id uuid REFERENCES users(id),
    created_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (candidate_id,number)
);

CREATE TABLE test_data (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    candidate_id uuid NOT NULL,
    revision integer NOT NULL,
    input_json jsonb NOT NULL,
    expected_json jsonb,
    exception_type text,
    needs_confirmation boolean NOT NULL,
    FOREIGN KEY (candidate_id,revision) REFERENCES test_revisions(candidate_id,number),
    CHECK (NOT (expected_json IS NOT NULL AND exception_type IS NOT NULL)),
    CHECK (needs_confirmation OR (expected_json IS NOT NULL OR exception_type IS NOT NULL))
);

CREATE TABLE test_revision_criteria (
    candidate_id uuid NOT NULL,
    revision integer NOT NULL,
    analysis_id uuid NOT NULL,
    criterion_id uuid NOT NULL,
    PRIMARY KEY (candidate_id,revision,criterion_id),
    FOREIGN KEY (candidate_id,revision) REFERENCES test_revisions(candidate_id,number),
    FOREIGN KEY (candidate_id,analysis_id) REFERENCES test_candidates(id,analysis_id),
    FOREIGN KEY (analysis_id,criterion_id) REFERENCES spec_assessments(analysis_id,criterion_id)
);

CREATE TABLE test_decisions (
    candidate_id uuid NOT NULL,
    revision integer NOT NULL,
    actor_id uuid NOT NULL REFERENCES users(id),
    status text NOT NULL CHECK (status IN ('ACCEPTED','REJECTED')),
    reason text,
    decided_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (candidate_id,revision),
    FOREIGN KEY (candidate_id,revision) REFERENCES test_revisions(candidate_id,number)
);

CREATE TABLE finding_decisions (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    finding_id uuid NOT NULL REFERENCES review_findings(id),
    actor_id uuid NOT NULL REFERENCES users(id),
    status text NOT NULL CHECK (status IN ('CONFIRMED','DISMISSED')),
    comment text NOT NULL DEFAULT '',
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE human_assessments (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    analysis_id uuid NOT NULL,
    criterion_id uuid NOT NULL,
    actor_id uuid NOT NULL REFERENCES users(id),
    status text NOT NULL CHECK (status IN ('SATISFIED','PARTIAL','NOT_SATISFIED','UNKNOWN')),
    reason text NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    FOREIGN KEY (analysis_id,criterion_id) REFERENCES spec_assessments(analysis_id,criterion_id)
);

CREATE TABLE review_decisions (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    analysis_id uuid NOT NULL REFERENCES analysis_results(id),
    reviewer_id uuid NOT NULL REFERENCES users(id),
    decision text NOT NULL CHECK (decision IN ('APPROVED','CHANGES_REQUESTED','COMMENTED')),
    note text NOT NULL DEFAULT '',
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE manual_comments (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    snapshot_id uuid NOT NULL REFERENCES pr_snapshots(id),
    author_id uuid NOT NULL REFERENCES users(id),
    comment_text text NOT NULL,
    path text,
    line_number integer CHECK (line_number > 0),
    side text CHECK (side IN ('BASE','HEAD')),
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE coverage_reports (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    repository_id uuid NOT NULL REFERENCES repository_connections(id),
    commit_sha text NOT NULL CHECK (commit_sha ~ '^[0-9a-f]{40}$'),
    line_covered bigint NOT NULL CHECK (line_covered >= 0),
    line_missed bigint NOT NULL CHECK (line_missed >= 0),
    branch_covered bigint NOT NULL CHECK (branch_covered >= 0),
    branch_missed bigint NOT NULL CHECK (branch_missed >= 0),
    imported_by uuid NOT NULL REFERENCES users(id),
    imported_at timestamptz NOT NULL DEFAULT now(),
    CHECK (line_covered::numeric+line_missed::numeric <= 9223372036854775807),
    CHECK (branch_covered::numeric+branch_missed::numeric <= 9223372036854775807)
);

CREATE TABLE audit_entries (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    actor_id uuid REFERENCES users(id),
    project_id uuid REFERENCES projects(id),
    action text NOT NULL,
    resource_type text NOT NULL,
    resource_id uuid,
    outcome text NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now()
);

ALTER TABLE pull_requests ADD CONSTRAINT fk_pr_current_snapshot FOREIGN KEY (current_snapshot_id,id) REFERENCES pr_snapshots(id,pr_id) DEFERRABLE INITIALLY DEFERRED;
ALTER TABLE test_candidates ADD CONSTRAINT fk_candidate_current_revision FOREIGN KEY (id,current_revision) REFERENCES test_revisions(candidate_id,number) DEFERRABLE INITIALLY DEFERRED;