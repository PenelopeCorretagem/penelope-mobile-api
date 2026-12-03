ALTER TABLE usuario_notificacao
  ADD COLUMN push_ticket_id VARCHAR(128) NULL AFTER push_status;

CREATE INDEX idx_usuario_notificacao_ticket ON usuario_notificacao(push_ticket_id);