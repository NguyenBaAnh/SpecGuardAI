-- Named parameters for prepared statements; authorize project first.
SELECT avg(extract(epoch FROM first_human_review_at-opened_at)/3600.0) AS avg_review_hours,
 count(*) FILTER (WHERE first_human_review_at IS NOT NULL) AS reviewed_prs,
 count(*) FILTER (WHERE first_human_review_at IS NOT NULL AND changes_requested)::numeric /
 NULLIF(count(*) FILTER (WHERE first_human_review_at IS NOT NULL),0) AS rework_rate
FROM v_pr_review_metrics WHERE project_id=:project_id AND opened_at>=:from_utc AND opened_at<:to_utc;
SELECT level,count(*) FROM v_latest_current_risk WHERE project_id=:project_id GROUP BY level;
-- coverage by commit; latest report for that SHA only
SELECT c.line_coverage,c.branch_coverage,c.imported_at FROM v_coverage_ratios c
JOIN repository_connections r ON r.id=c.repository_id
WHERE r.project_id=:project_id AND c.repository_id=:repo_id AND c.commit_sha=:head_sha
ORDER BY imported_at DESC,c.id DESC LIMIT 1;
SELECT count(*) FILTER(WHERE t.status='ACCEPTED')::numeric /
 NULLIF(count(*) FILTER(WHERE t.status IN ('ACCEPTED','REJECTED')),0) AS acceptance_rate
FROM test_candidates t JOIN analysis_results a ON a.id=t.analysis_id JOIN analysis_jobs j ON j.id=a.job_id
WHERE j.project_id=:project_id AND a.freshness='CURRENT';
