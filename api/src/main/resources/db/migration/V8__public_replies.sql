-- Resposta no comentário, depois da DM enviada. Uma por comentário; o texto sorteado fica gravado.
create table public_replies (
    id                   uuid primary key default gen_random_uuid(),
    tenant_id            uuid        not null references tenants (id),
    comment_event_id     uuid        not null unique references comment_events (id),
    instagram_account_id uuid        not null references instagram_accounts (id),
    text                 text        not null,
    status               text        not null check (status in ('PENDING', 'SENDING', 'SENT', 'UNKNOWN', 'FAILED')),
    attempts             integer     not null default 0 check (attempts >= 0),
    last_error           text,
    -- id do comentário de resposta criado pela Meta
    reply_comment_id     text,
    started_at           timestamptz,
    sent_at              timestamptz,
    created_at           timestamptz not null default now(),
    updated_at           timestamptz not null default now()
);
create index public_replies_tenant_status_idx on public_replies (tenant_id, status);
create index public_replies_sending_idx on public_replies (started_at) where status = 'SENDING';
