ALTER TABLE ai_daily_usage ADD COLUMN unavailable integer NOT NULL DEFAULT 0
    CHECK(unavailable BETWEEN 0 AND requests);
ALTER TABLE analysis_jobs ADD COLUMN requested_model text;

-- Count only unambiguous single-attempt 503 failures on the same UTC day.
-- Preserve raw request counts and never credit mixed retries or unknown failures.
WITH verified AS (
    SELECT config_id, (finished_at AT TIME ZONE 'UTC')::date AS usage_day, count(*) AS errors
    FROM analysis_jobs
    WHERE status='FAILED' AND attempts=1 AND strategy<>'RULE_BASED'
      AND error_message LIKE 'Gemini HTTP 503%'
      AND (created_at AT TIME ZONE 'UTC')::date=(finished_at AT TIME ZONE 'UTC')::date
    GROUP BY 1,2
)
UPDATE ai_daily_usage u SET unavailable=least(u.requests,v.errors)
FROM verified v WHERE u.config_id=v.config_id AND u.usage_day=v.usage_day;
