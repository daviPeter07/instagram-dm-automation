-- Login do Instagram pelo botão do painel: cada ida à Meta leva um state de uso único.
create table oauth_states (
    id         uuid primary key default gen_random_uuid(),
    tenant_id  uuid        not null references tenants (id),
    -- só o hash SHA-256: quem ler o banco não consegue terminar um login pela metade
    state_hash bytea       not null unique,
    expires_at timestamptz not null,
    created_at timestamptz not null default now()
);

-- O token de usuário do sistema não vence: vazio quer dizer "sem validade".
alter table instagram_accounts alter column token_expires_at drop not null;
