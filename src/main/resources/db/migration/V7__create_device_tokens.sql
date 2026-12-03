CREATE TABLE device_token (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  expo_push_token VARCHAR(512) NOT NULL UNIQUE,
  platform ENUM('ios', 'android') NOT NULL,
  active BOOLEAN NOT NULL DEFAULT TRUE,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  last_seen_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_device_token_usuario
    FOREIGN KEY (user_id) REFERENCES usuario(id)
);

CREATE INDEX idx_device_token_user_id ON device_token(user_id);
CREATE INDEX idx_device_token_active ON device_token(active);