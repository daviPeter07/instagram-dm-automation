package com.syncforge.automation.automation.usecase;

import com.syncforge.automation.automation.dto.AutomationRequest;
import com.syncforge.automation.automation.dto.AutomationResponse;
import com.syncforge.automation.automation.entity.Automation;
import com.syncforge.automation.automation.exception.AutomationNotFoundException;
import com.syncforge.automation.automation.mapper.AutomationMapper;
import com.syncforge.automation.automation.repository.AutomationRepository;
import com.syncforge.automation.automation.service.AutomationRules;
import com.syncforge.automation.tenancy.TenantId;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UpdateAutomationUseCase {

    private final AutomationRepository automations;
    private final AutomationRules rules;
    private final AutomationMapper mapper;

    UpdateAutomationUseCase(AutomationRepository automations, AutomationRules rules, AutomationMapper mapper) {
        this.automations = automations;
        this.rules = rules;
        this.mapper = mapper;
    }

    @Transactional
    public AutomationResponse execute(TenantId tenantId, UUID id, AutomationRequest request) {
        Automation automation = automations.findByIdAndTenantId(id, tenantId.value())
                .orElseThrow(AutomationNotFoundException::new);
        mapper.copy(request, automation);
        rules.check(tenantId, automation);
        return mapper.toResponse(automation);
    }
}
