package com.syncforge.automation.tenancy.service;

import com.syncforge.automation.tenancy.TenantId;
import com.syncforge.automation.tenancy.UsageRecorder;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
class UsageRecorderService implements UsageRecorder {

    private final JdbcClient jdbc;

    @Override
    public void countPrivateReply(TenantId tenantId, Instant sentAt) {
        jdbc.sql("""
                        insert into usage_records (tenant_id, period_month, private_replies_sent)
                        values (:tenant, :month, 1)
                        on conflict (tenant_id, period_month) do update
                        set private_replies_sent = usage_records.private_replies_sent + 1, updated_at = now()
                        """)
                .param("tenant", tenantId.value())
                .param("month", LocalDate.ofInstant(sentAt, ZoneOffset.UTC).withDayOfMonth(1))
                .update();
    }
}
