CREATE TABLE ai_daily_usage (
 config_id uuid NOT NULL REFERENCES ai_configurations(id),
 usage_day date NOT NULL,
 requests integer NOT NULL CHECK(requests >= 0),
 PRIMARY KEY(config_id,usage_day)
);
