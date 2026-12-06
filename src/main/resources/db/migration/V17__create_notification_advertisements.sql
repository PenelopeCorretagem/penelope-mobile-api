CREATE TABLE notificacao_anuncio (
  notificacao_id BIGINT NOT NULL,
  anuncio_id BIGINT NOT NULL,
  PRIMARY KEY (notificacao_id, anuncio_id),
  CONSTRAINT fk_notificacao_anuncio_notificacao
    FOREIGN KEY (notificacao_id) REFERENCES notificacao(id),
  CONSTRAINT fk_notificacao_anuncio_anuncio
    FOREIGN KEY (anuncio_id) REFERENCES anuncio(id)
);

CREATE INDEX idx_notificacao_anuncio_anuncio
  ON notificacao_anuncio(anuncio_id, notificacao_id);

INSERT INTO notificacao_anuncio (notificacao_id, anuncio_id)
SELECT id, advertisement_id
FROM notificacao
WHERE advertisement_id IS NOT NULL;
