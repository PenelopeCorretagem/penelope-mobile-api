ALTER TABLE notificacao
  ADD COLUMN tipo ENUM('WELCOME', 'NEW_PROPERTY', 'SUGGESTION') NOT NULL DEFAULT 'WELCOME' AFTER mensagem,
  ADD COLUMN advertisement_id BIGINT NULL AFTER tipo,
  ADD COLUMN deep_link VARCHAR(512) NULL AFTER advertisement_id;

ALTER TABLE usuario_notificacao
  ADD COLUMN push_status ENUM('PENDING', 'SENT', 'FAILED', 'SKIPPED') NOT NULL DEFAULT 'PENDING' AFTER excluida_em,
  ADD COLUMN created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP AFTER push_status;

CREATE INDEX idx_usuario_notificacao_user_created ON usuario_notificacao(usuario_id, created_at);
CREATE INDEX idx_usuario_notificacao_push_status ON usuario_notificacao(push_status);
CREATE INDEX idx_notificacao_advertisement ON notificacao(advertisement_id);

ALTER TABLE notificacao
  ADD CONSTRAINT fk_notificacao_advertisement
    FOREIGN KEY (advertisement_id) REFERENCES anuncio(id);