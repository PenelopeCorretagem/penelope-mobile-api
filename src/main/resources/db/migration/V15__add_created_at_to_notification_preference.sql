SET @created_at_column_exists = (
  SELECT COUNT(*)
  FROM information_schema.columns
  WHERE table_schema = DATABASE()
    AND table_name = 'notification_preference'
    AND column_name = 'created_at'
);

SET @add_created_at_sql = IF(
  @created_at_column_exists = 0,
  'ALTER TABLE notification_preference ADD COLUMN created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP AFTER user_id',
  'SELECT 1'
);

PREPARE add_created_at_statement FROM @add_created_at_sql;
EXECUTE add_created_at_statement;
DEALLOCATE PREPARE add_created_at_statement;