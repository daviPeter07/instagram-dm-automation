package com.syncforge.automation.automation.usecase;

import com.syncforge.automation.automation.dto.AutomationRequest;
import com.syncforge.automation.automation.dto.AutomationResponse;
import com.syncforge.automation.automation.entity.Automation;
import com.syncforge.automation.automation.exception.AccountNotConnectedException;
import com.syncforge.automation.automation.mapper.AutomationMapper;
import com.syncforge.automation.automation.repository.AutomationRepository;
import com.syncforge.automation.automation.service.AutomationRules;
import com.syncforge.automation.meta.MediaCatalog;
import com.syncforge.automation.tenancy.TenantId;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CreateAutomationUseCase {

    private final AutomationRepository automations;
    private final AutomationRules rules;
    private final AutomationMapper mapper;
    private final MediaCatalog catalog;

    @Transactional
    public AutomationResponse execute(TenantId tenantId, AutomationRequest request) {
        var account = catalog.findAccount(tenantId).orElseThrow(AccountNotConnectedException::new);
        Automation automation = new Automation(tenantId, account.id());
        mapper.copy(request, automation);
        rules.check(tenantId, automation);
        return mapper.toResponse(automations.save(automation));
    }
}
