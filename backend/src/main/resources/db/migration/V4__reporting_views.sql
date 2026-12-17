-- V4: read models; API must always filter by authorized project.
CREATE VIEW v_pr_review_metrics AS
SELECT p.id AS pr_id,p.project_id,p.repository_id,p.opened_at,
 min(r.submitted_at) FILTER (WHERE r.is_human AND r.submitted_at>=p.opened_at) AS first_human_review_at,
 coalesce(bool_or(r.state='CHANGES_REQUESTED') FILTER (WHERE r.is_human),false) AS changes_requested
FROM pull_requests p LEFT JOIN pr_reviews r ON r.pr_id=p.id GROUP BY p.id;
CREATE VIEW v_coverage_ratios AS
SELECT c.*, line_covered::numeric / NULLIF(line_covered::numeric+line_missed,0) AS line_coverage,
 branch_covered::numeric / NULLIF(branch_covered::numeric+branch_missed,0) AS branch_coverage FROM coverage_reports c;
CREATE VIEW v_latest_current_risk AS
SELECT DISTINCT ON (s.pr_id) s.pr_id,j.project_id,a.id AS analysis_id,r.score,r.level,a.created_at
FROM analysis_results a JOIN analysis_jobs j ON j.id=a.job_id JOIN pr_snapshots s ON s.id=a.snapshot_id
JOIN pull_requests p ON p.id=s.pr_id JOIN risk_assessments r ON r.analysis_id=a.id
WHERE a.freshness='CURRENT' AND p.current_snapshot_id=s.id
ORDER BY s.pr_id,a.created_at DESC,a.id DESC;
