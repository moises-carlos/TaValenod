-- Dashboard, alertas e busca filtram sempre por estabelecimento + situacao/validade.
CREATE INDEX idx_produtos_estab_situacao ON produtos (estabelecimento_id, situacao_validade, ativo);
CREATE INDEX idx_produtos_estab_validade ON produtos (estabelecimento_id, data_validade);
CREATE INDEX idx_produtos_estab_baixa    ON produtos (estabelecimento_id, ativo, data_baixa);
