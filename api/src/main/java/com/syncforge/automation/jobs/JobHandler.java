package com.syncforge.automation.jobs;

/**
 * Processa um tipo de job. Uma exceção vira nova tentativa com backoff.
 *
 * <p>O mesmo job pode rodar mais de uma vez (worker morto, lease vencido), então a implementação
 * precisa ser idempotente e terminar antes do lease ({@code app.worker.lease}). A mensagem da
 * exceção é gravada em {@code jobs.last_error}: não pode conter segredo.
 */
public interface JobHandler {

    String type();

    JobOutcome handle(Job job) throws Exception;
}
