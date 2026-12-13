package com.syncforge.automation.automation.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.util.UUID;

@Embeddable
record AutomationKeyword(
        @Column(name = "tenant_id", nullable = false) UUID tenantId,
        @Column(name = "keyword_normalized", nullable = false) String keyword) {}
