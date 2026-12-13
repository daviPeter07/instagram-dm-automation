package com.syncforge.automation.engagement.query;

import com.syncforge.automation.engagement.dto.DashboardResponse;
import com.syncforge.automation.engagement.dto.DashboardResponse.AutomationActivity;
import com.syncforge.automation.engagement.dto.DashboardResponse.Day;
import com.syncforge.automation.engagement.dto.DashboardResponse.Totals;
import com.syncforge.automation.tenancy.TenantId;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lê os números da Visão geral direto das tabelas de comentários e DMs.
 *
 * <p>DM enviada conta pelo {@code sent_at}; falha ({@code FAILED} ou {@code UNKNOWN}) pelo {@code updated_at};
 * comentário com a palavra pelo {@code received_at}.
 */
@Component
@RequiredArgsConstructor
public class DashboardQuery {

    private static final String SENT_BETWEEN =
            "p.status = 'SENT' and p.sent_at >= :start and p.sent_at < :end";
    private static final String FAILED_BETWEEN =
            "p.status in ('FAILED', 'UNKNOWN') and p.updated_at >= :start and p.updated_at < :end";

    private final JdbcClient jdbc;

    @Transactional(readOnly = true)
    public DashboardResponse load(TenantId tenant, int days, ZoneId zone, Instant now) {
        LocalDate to = LocalDate.ofInstant(now, zone);
        LocalDate from = to.minusDays(days - 1L);
        Instant start = from.atStartOfDay(zone).toInstant();
        // O período atual termina agora; o anterior tem o mesmo tamanho, para a comparação ser justa.
        Instant previousStart = start.minus(Duration.between(start, now));

        return new DashboardResponse(
                from,
                to,
                totals(tenant, start, now),
                totals(tenant, previousStart, start),
                daily(tenant, from, to, zone),
                byAutomation(tenant, start, now));
    }

    private Totals totals(TenantId tenant, Instant start, Instant end) {
        return jdbc.sql("""
                        select
                          (select count(*) from private_replies p
                            where p.tenant_id = :tenant and %1$s) as dms_sent,
                          (select count(distinct c.author_ig_id) from private_replies p
                            join comment_events c on c.id = p.comment_event_id and c.tenant_id = p.tenant_id
                            where p.tenant_id = :tenant and %1$s) as people_reached,
                          (select count(*) from private_replies p
                            where p.tenant_id = :tenant and %2$s) as failures,
                          (select count(*) from comment_events c
                            where c.tenant_id = :tenant and c.automation_id is not null
                              and c.received_at >= :start and c.received_at < :end) as matched_comments
                        """.formatted(SENT_BETWEEN, FAILED_BETWEEN))
                .param("tenant", tenant.value())
                .param("start", Timestamp.from(start))
                .param("end", Timestamp.from(end))
                .query((rs, row) -> new Totals(
                        rs.getLong("dms_sent"),
                        rs.getLong("people_reached"),
                        rs.getLong("failures"),
                        rs.getLong("matched_comments")))
                .single();
    }

    /** Cada dia vai da meia-noite local à seguinte, o que respeita o horário de verão onde houver. */
    private List<Day> daily(TenantId tenant, LocalDate from, LocalDate to, ZoneId zone) {
        return jdbc.sql("""
                        select d::date as day,
                          (select count(*) from private_replies p
                            where p.tenant_id = :tenant and p.status = 'SENT'
                              and p.sent_at >= (d at time zone :zone)
                              and p.sent_at < ((d + interval '1 day') at time zone :zone)) as dms_sent,
                          (select count(*) from private_replies p
                            where p.tenant_id = :tenant and p.status in ('FAILED', 'UNKNOWN')
                              and p.updated_at >= (d at time zone :zone)
                              and p.updated_at < ((d + interval '1 day') at time zone :zone)) as failures
                        from generate_series(cast(:from as timestamp), cast(:to as timestamp), interval '1 day') as d
                        order by d
                        """)
                .param("tenant", tenant.value())
                .param("zone", zone.getId())
                .param("from", from)
                .param("to", to)
                .query((rs, row) -> new Day(
                        rs.getObject("day", LocalDate.class), rs.getLong("dms_sent"), rs.getLong("failures")))
                .list();
    }

    private List<AutomationActivity> byAutomation(TenantId tenant, Instant start, Instant end) {
        return jdbc.sql("""
                        select * from (
                          select c.automation_id,
                            count(*) filter (where c.received_at >= :start and c.received_at < :end) as matched_comments,
                            count(p.id) filter (where %s) as dms_sent,
                            count(p.id) filter (where %s) as failures
                          from comment_events c
                          left join private_replies p on p.comment_event_id = c.id and p.tenant_id = c.tenant_id
                          where c.tenant_id = :tenant and c.automation_id is not null
                          group by c.automation_id
                        ) activity
                        where matched_comments + dms_sent + failures > 0
                        order by dms_sent desc, matched_comments desc, automation_id
                        """.formatted(SENT_BETWEEN, FAILED_BETWEEN))
                .param("tenant", tenant.value())
                .param("start", Timestamp.from(start))
                .param("end", Timestamp.from(end))
                .query((rs, row) -> new AutomationActivity(
                        rs.getObject("automation_id", UUID.class),
                        rs.getLong("matched_comments"),
                        rs.getLong("dms_sent"),
                        rs.getLong("failures")))
                .list();
    }
}
