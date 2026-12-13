-- Posts da conta, buscados da Meta, para escolher no painel onde cada automação vale.
create table instagram_media (
    id                   uuid primary key default gen_random_uuid(),
    tenant_id            uuid        not null references tenants (id),
    instagram_account_id uuid        not null references instagram_accounts (id),
    media_id             text        not null,
    caption              text,
    media_type           text        not null,
    media_url            text,
    thumbnail_url        text,
    permalink            text        not null,
    published_at         timestamptz not null,
    synced_at            timestamptz not null,
    -- preenchido quando o post some do Instagram; a linha fica por causa das automações e leads
    removed_at           timestamptz,
    unique (instagram_account_id, media_id)
);
create index instagram_media_tenant_published_idx on instagram_media (tenant_id, published_at desc);

alter table instagram_accounts add column media_synced_at timestamptz;
