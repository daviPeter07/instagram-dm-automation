/**
 * Fila em tabela do Postgres (FOR UPDATE SKIP LOCKED), worker, retry e dead-letter.
 */
@org.springframework.modulith.ApplicationModule(allowedDependencies = "tenancy")
package com.syncforge.automation.jobs;
