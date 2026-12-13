-- Para contar os envios da última hora por conta (limite da Meta) sem passar pelos leads.
alter table private_replies
    add column instagram_account_id uuid references instagram_accounts (id),
    add column started_at timestamptz;

update private_replies p
set instagram_account_id = l.instagram_account_id
from leads l
where l.id = p.lead_id;

alter table private_replies alter column instagram_account_id set not null;

create index private_replies_account_started_idx on private_replies (instagram_account_id, started_at)
    where started_at is not null;

-- Visão geral: DMs enviadas e falhas por período.
create index private_replies_tenant_sent_idx on private_replies (tenant_id, sent_at) where status = 'SENT';
create index private_replies_tenant_updated_idx on private_replies (tenant_id, updated_at)
    where status in ('FAILED', 'UNKNOWN');
