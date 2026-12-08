-- Preco de custo e de venda (opcionais) para calcular valor em risco e perdas em R$.
ALTER TABLE produtos ADD COLUMN preco_custo NUMERIC(12, 2), ADD COLUMN preco_venda NUMERIC(12, 2);
