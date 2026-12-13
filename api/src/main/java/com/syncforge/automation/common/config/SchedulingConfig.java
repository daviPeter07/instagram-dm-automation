package com.syncforge.automation.common.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Liga o {@code @Scheduled}. Cada tarefa agendada decide se roda só no worker. */
@Configuration
@EnableScheduling
class SchedulingConfig {}
