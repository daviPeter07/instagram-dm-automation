-- A resposta pública saiu do painel: a automação pode não ter nenhuma.
alter table automations
    drop constraint automations_public_reply_texts_check,
    add constraint automations_public_reply_texts_check check (cardinality(public_reply_texts) between 0 and 3);
