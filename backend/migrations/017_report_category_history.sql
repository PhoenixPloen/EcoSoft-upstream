ALTER TABLE report_status_history
  ADD COLUMN category_change jsonb,
  ADD CONSTRAINT report_history_category_change_pending
    CHECK (category_change IS NULL OR
      (from_status IS NOT DISTINCT FROM 'pendiente' AND to_status = 'pendiente'));
