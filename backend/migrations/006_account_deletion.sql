-- 006_account_deletion.sql
-- Privacy (D9): account deletion anonymizes the user row and records when.
-- Reports are intentionally kept without an identifiable owner link.

ALTER TABLE users ADD COLUMN deleted_at timestamptz;
