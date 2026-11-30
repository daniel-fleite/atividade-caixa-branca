-- Esquema sugerido para a versão revisada (MySQL 8).
-- A coluna senha_hash guarda "pbkdf2$<iter>$<salt>$<hash>" gerado por HashSenha.gerar().
CREATE TABLE usuarios (
    id          BIGINT PRIMARY KEY AUTO_INCREMENT,
    usuario     VARCHAR(128) NOT NULL UNIQUE,
    nome        VARCHAR(255) NOT NULL,
    senha_hash  VARCHAR(255) NOT NULL
);

-- Usuário de aplicação com privilégio mínimo (em vez de root):
-- CREATE USER 'app_auth'@'%' IDENTIFIED BY '<defina via segredo>';
-- GRANT SELECT ON loja.usuarios TO 'app_auth'@'%';
