-- Assinatura (mensalidade) por estabelecimento: o ADMIN suspende ou reativa o acesso da loja.
-- Lojas existentes começam com o acesso liberado.
ALTER TABLE estabelecimentos
    ADD COLUMN situacao_assinatura VARCHAR(20) NOT NULL DEFAULT 'ATIVA',
    ADD COLUMN assinatura_vence_em DATE;
