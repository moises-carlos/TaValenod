-- A unicidade global de e-mail impedia recadastrar um e-mail de usuario desativado (soft delete).
-- Remove qualquer constraint UNIQUE de usuarios (inclusive a gerada pelo Hibernate em bancos
-- legados) e a substitui por um indice unico parcial, valido apenas para usuarios ativos.
DO $$
DECLARE
    r RECORD;
BEGIN
    FOR r IN SELECT conname FROM pg_constraint
             WHERE conrelid = 'usuarios'::regclass AND contype = 'u'
    LOOP
        EXECUTE 'ALTER TABLE usuarios DROP CONSTRAINT ' || quote_ident(r.conname);
    END LOOP;
END $$;

CREATE UNIQUE INDEX idx_usuarios_email_ativo ON usuarios (email) WHERE ativo = true;
