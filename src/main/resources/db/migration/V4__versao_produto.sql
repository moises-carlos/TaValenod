-- Controle de concorrencia otimista (@Version) em produtos.
ALTER TABLE produtos ADD COLUMN versao BIGINT NOT NULL DEFAULT 0;
