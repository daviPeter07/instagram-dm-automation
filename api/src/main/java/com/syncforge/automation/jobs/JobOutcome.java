package com.syncforge.automation.jobs;

import java.time.Instant;

public sealed interface JobOutcome {

    record Done() implements JobOutcome {}

    /** Ainda não é a hora (ex.: limite de envios por hora). Não gasta tentativa. */
    record Postpone(Instant runAt) implements JobOutcome {}

    /** Erro permanente: tentar de novo não adianta. */
    record Dead(String reason) implements JobOutcome {}
}
