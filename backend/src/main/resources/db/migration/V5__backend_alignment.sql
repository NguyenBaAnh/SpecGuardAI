-- Additive migration: V1-V4 remain byte-for-byte unchanged.
CREATE TABLE encrypted_secrets (
 id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
 purpose text NOT NULL CHECK (purpose IN ('GITHUB','GEMINI')),
 ciphertext text NOT NULL,
 created_at timestamptz NOT NULL DEFAULT now()
);
ALTER TABLE risk_policies ADD COLUMN critical_modules jsonb NOT NULL DEFAULT '[]'::jsonb CHECK(jsonb_typeof(critical_modules)='array');
ALTER TABLE audit_entries ADD COLUMN detail text;
ALTER TABLE review_findings ADD COLUMN category text;
ALTER TABLE review_findings ADD COLUMN suggestion text;
ALTER TABLE test_revisions ADD COLUMN technique text;
ALTER TABLE test_revisions ADD COLUMN objective text;
ALTER TABLE test_revisions ADD COLUMN steps jsonb;
ALTER TABLE analysis_results ADD COLUMN test_gaps jsonb;
CREATE TABLE pr_commits (
 pr_id uuid NOT NULL REFERENCES pull_requests(id),
 sha text NOT NULL CHECK (sha ~ '^[0-9a-f]{40}$'),
 author text,
 committed_at timestamptz,
 PRIMARY KEY(pr_id,sha)
);
-- Rule-based jobs still reference a versioned configuration. No LLM is enabled by default.
INSERT INTO ai_configurations(version,provider,model,timeout_seconds,quota,enabled,secret_ref,prompt_version)
SELECT 1,'GEMINI','unconfigured',120,0,false,'env:GEMINI_API_KEY','v1'
WHERE NOT EXISTS (SELECT 1 FROM ai_configurations);
CREATE TABLE spec_return_reasons (
 id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
 spec_version_id uuid NOT NULL REFERENCES spec_versions(id),
 actor_id uuid NOT NULL REFERENCES users(id), reason text NOT NULL,
 created_at timestamptz NOT NULL DEFAULT now()
);
CREATE TRIGGER trg_return_reason_immutable BEFORE UPDATE OR DELETE ON spec_return_reasons FOR EACH ROW EXECUTE FUNCTION reject_change();
