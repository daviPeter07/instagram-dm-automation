-- Esquema inicial. Toda tabela com dado de cliente tem tenant_id (pronta para multi-tenant).

create table tenants (
    id         uuid primary key,
    slug       text        not null unique,
    name       text        not null,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

create table usage_records (
    id                   uuid primary key default gen_random_uuid(),
    tenant_id            uuid        not null references tenants (id),
    period_month         date        not null check (extract(day from period_month) = 1),
    private_replies_sent integer     not null default 0 check (private_replies_sent >= 0),
    public_replies_sent  integer     not null default 0 check (public_replies_sent >= 0),
    created_at           timestamptz not null default now(),
    updated_at           timestamptz not null default now(),
    unique (tenant_id, period_month)
);

create table instagram_accounts (
    id                     uuid primary key default gen_random_uuid(),
    tenant_id              uuid        not null references tenants (id),
    ig_user_id             text        not null unique,
    username               text        not null,
    access_token_encrypted bytea       not null,
    token_issued_at        timestamptz not null,
    token_expires_at       timestamptz not null,
    status                 text        not null check (status in ('ACTIVE', 'EXPIRING', 'DISCONNECTED')),
    last_error             text,
    created_at             timestamptz not null default now(),
    updated_at             timestamptz not null default now()
);
create index instagram_accounts_tenant_idx on instagram_accounts (tenant_id);

create table automations (
    id                   uuid primary key default gen_random_uuid(),
    tenant_id            uuid        not null references tenants (id),
    instagram_account_id uuid        not null references instagram_accounts (id),
    name                 text        not null,
    status               text        not null check (status in ('ACTIVE', 'PAUSED')),
    match_type           text        not null check (match_type in ('EXACT', 'CONTAINS')),
    target               text        not null check (target in ('ALL_MEDIA', 'SPECIFIC_MEDIA')),
    target_media_ids     text[]      not null default '{}',
    public_reply_texts   text[]      not null check (cardinality(public_reply_texts) between 1 and 3),
    dm_text              text        not null check (octet_length(dm_text) <= 1000),
    product_url          text,
    whatsapp_number      text,
    whatsapp_message     text,
    utm_source           text,
    utm_medium           text,
    utm_campaign         text,
    priority             integer     not null default 0,
    created_at           timestamptz not null default now(),
    updated_at           timestamptz not null default now(),
    check (target = 'ALL_MEDIA' or cardinality(target_media_ids) > 0)
);
create index automations_tenant_idx on automations (tenant_id);
create index automations_account_idx on automations (instagram_account_id);

create table automation_keywords (
    id                 uuid primary key default gen_random_uuid(),
    tenant_id          uuid not null references tenants (id),
    automation_id      uuid not null references automations (id) on delete cascade,
    keyword_normalized text not null check (keyword_normalized <> ''),
    unique (automation_id, keyword_normalized)
);
create index automation_keywords_tenant_idx on automation_keywords (tenant_id);

create table comment_events (
    id                   uuid primary key default gen_random_uuid(),
    tenant_id            uuid        not null references tenants (id),
    instagram_account_id uuid        not null references instagram_accounts (id),
    comment_id           text        not null,
    media_id             text        not null,
    author_ig_id         text        not null,
    author_username      text,
    text                 text        not null,
    commented_at         timestamptz,
    received_at          timestamptz not null default now(),
    status               text        not null check (status in ('RECEIVED', 'IGNORED', 'MATCHED', 'REPLIED', 'FAILED')),
    automation_id        uuid references automations (id),
    reason               text,
    updated_at           timestamptz not null default now(),
    -- webhook duplicado não gera segundo evento
    unique (instagram_account_id, comment_id)
);
create index comment_events_tenant_received_idx on comment_events (tenant_id, received_at desc);

create table leads (
    id                      uuid primary key default gen_random_uuid(),
    tenant_id               uuid        not null references tenants (id),
    instagram_account_id    uuid        not null references instagram_accounts (id),
    automation_id           uuid        not null references automations (id),
    author_ig_id            text        not null,
    author_username         text,
    origin_comment_event_id uuid        not null references comment_events (id),
    origin_media_id         text        not null,
    status                  text        not null check (status in ('PENDING', 'CONTACTED', 'FAILED', 'UNKNOWN', 'RESOLVED')),
    created_at              timestamptz not null default now(),
    updated_at              timestamptz not null default now(),
    -- regra da primeira vez: uma pessoa só é atendida uma vez por automação
    unique (automation_id, author_ig_id)
);
create index leads_tenant_created_idx on leads (tenant_id, created_at desc);

create table private_replies (
    id               uuid primary key default gen_random_uuid(),
    tenant_id        uuid        not null references tenants (id),
    lead_id          uuid        not null references leads (id),
    comment_event_id uuid        not null unique references comment_events (id),
    status           text        not null check (status in ('PENDING', 'SENDING', 'SENT', 'UNKNOWN', 'FAILED')),
    attempts         integer     not null default 0 check (attempts >= 0),
    last_error       text,
    sent_at          timestamptz,
    created_at       timestamptz not null default now(),
    updated_at       timestamptz not null default now()
);
create index private_replies_tenant_status_idx on private_replies (tenant_id, status);

create table message_logs (
    id               uuid primary key default gen_random_uuid(),
    tenant_id        uuid        not null references tenants (id),
    comment_event_id uuid        not null references comment_events (id),
    kind             text        not null check (kind in ('PUBLIC_REPLY', 'PRIVATE_REPLY')),
    request_summary  jsonb,
    succeeded        boolean     not null,
    error            text,
    created_at       timestamptz not null default now()
);
create index message_logs_tenant_created_idx on message_logs (tenant_id, created_at desc);

create table jobs (
    id           uuid primary key default gen_random_uuid(),
    tenant_id    uuid        not null references tenants (id),
    type         text        not null,
    payload      jsonb       not null,
    status       text        not null default 'READY' check (status in ('READY', 'RUNNING', 'DONE', 'DEAD')),
    attempts     integer     not null default 0 check (attempts >= 0),
    max_attempts integer     not null default 8 check (max_attempts > 0),
    run_at       timestamptz not null default now(),
    locked_until timestamptz,
    last_error   text,
    created_at   timestamptz not null default now(),
    updated_at   timestamptz not null default now()
);
-- o worker busca por aqui com FOR UPDATE SKIP LOCKED
create index jobs_ready_idx on jobs (run_at) where status = 'READY';

-- payload bruto do webhook; o tenant só é conhecido depois de ler o payload
create table webhook_payloads (
    id              uuid primary key default gen_random_uuid(),
    received_at     timestamptz not null default now(),
    signature_valid boolean     not null,
    payload         jsonb       not null
);
create index webhook_payloads_received_idx on webhook_payloads (received_at);
