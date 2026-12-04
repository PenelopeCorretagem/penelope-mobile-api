ALTER TABLE notificacao ADD COLUMN tipo VARCHAR(32) NOT NULL DEFAULT 'WELCOME';
ALTER TABLE notificacao ADD COLUMN advertisement_id BIGINT NULL;
ALTER TABLE notificacao ADD COLUMN deep_link VARCHAR(512) NULL;

ALTER TABLE usuario_notificacao ADD COLUMN push_status VARCHAR(16) NOT NULL DEFAULT 'PENDING';
ALTER TABLE usuario_notificacao ADD COLUMN created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;

CREATE INDEX idx_usuario_notificacao_user_created ON usuario_notificacao(usuario_id, created_at);
CREATE INDEX idx_usuario_notificacao_push_status ON usuario_notificacao(push_status);
CREATE INDEX idx_notificacao_advertisement ON notificacao(advertisement_id);

ALTER TABLE notificacao
  ADD CONSTRAINT fk_notificacao_advertisement
    FOREIGN KEY (advertisement_id) REFERENCES anuncio(id);
