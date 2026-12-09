-- Dados do perfil que o cliente edita (o e-mail não muda por enquanto). Só dígitos: telefone com DDD (10 ou 11) e CPF
-- (11). O CPF vai como pagador na cobrança Pix.
ALTER TABLE users ADD COLUMN phone VARCHAR(11);
ALTER TABLE users ADD COLUMN document VARCHAR(11);
