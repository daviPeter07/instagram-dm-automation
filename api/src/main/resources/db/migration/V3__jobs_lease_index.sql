-- o worker procura por aqui jobs abandonados (lease vencido)
create index jobs_running_lease_idx on jobs (locked_until) where status = 'RUNNING';
