-- Auditoria: quem criou e quem alterou por ultimo cada registro.
ALTER TABLE estabelecimentos ADD COLUMN criado_por VARCHAR(150), ADD COLUMN atualizado_por VARCHAR(150);
ALTER TABLE usuarios         ADD COLUMN criado_por VARCHAR(150), ADD COLUMN atualizado_por VARCHAR(150);
ALTER TABLE produtos         ADD COLUMN criado_por VARCHAR(150), ADD COLUMN atualizado_por VARCHAR(150);
