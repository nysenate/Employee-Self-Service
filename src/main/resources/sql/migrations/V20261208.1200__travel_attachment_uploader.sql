ALTER TABLE travel.attachment ADD COLUMN uploaded_by integer;

UPDATE travel.attachment a
SET uploaded_by = d.user_emp_id
FROM travel.draft d
WHERE NOT EXISTS (SELECT 1 FROM travel.app_attachment aa WHERE aa.attachment_id = a.attachment_id)
  AND strpos(d.app_json, a.attachment_id::text) > 0;
