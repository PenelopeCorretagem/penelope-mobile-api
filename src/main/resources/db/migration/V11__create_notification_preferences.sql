CREATE TABLE notification_preference (
  user_id BIGINT NOT NULL PRIMARY KEY,
  push_enabled BOOLEAN NOT NULL DEFAULT TRUE,
  new_properties_enabled BOOLEAN NOT NULL DEFAULT TRUE,
  suggestions_enabled BOOLEAN NOT NULL DEFAULT TRUE,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_notification_preference_usuario
    FOREIGN KEY (user_id) REFERENCES usuario(id)
);