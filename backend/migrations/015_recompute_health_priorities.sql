-- Refresh previously stored scores after the exposure-based policy is deployed.
INSERT INTO priority_jobs (type)
SELECT 'nightly_recompute'
WHERE EXISTS (SELECT 1 FROM reports WHERE status IN ('pendiente', 'en_atencion'));
