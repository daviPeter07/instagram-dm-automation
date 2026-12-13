package com.syncforge.automation.automation.usecase;

import com.syncforge.automation.automation.dto.AutomationResponse;
import com.syncforge.automation.automation.exception.AutomationNotFoundException;
import com.syncforge.automation.automation.mapper.AutomationMapper;
import com.syncforge.automation.automation.repository.AutomationRepository;
import com.syncforge.automation.tenancy.TenantId;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class FindAutomationsUseCase {

    private final AutomationRepository automations;
    private final AutomationMapper mapper;

    FindAutomationsUseCase(AutomationRepository automations, AutomationMapper mapper) {
        this.automations = automations;
        this.mapper = mapper;
    }

    public List<AutomationResponse> all(TenantId tenantId) {
        return automations.findByTenantIdOrderByCreatedAtDesc(tenantId.value()).stream()
                .map(mapper::toResponse)
                .toList();
    }

    public AutomationResponse byId(TenantId tenantId, UUID id) {
        return automations.findByIdAndTenantId(id, tenantId.value())
                .map(mapper::toResponse)
                .orElseThrow(AutomationNotFoundException::new);
    }
}
