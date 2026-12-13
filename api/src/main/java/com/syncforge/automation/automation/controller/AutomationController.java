package com.syncforge.automation.automation.controller;

import com.syncforge.automation.automation.dto.AutomationRequest;
import com.syncforge.automation.automation.dto.AutomationResponse;
import com.syncforge.automation.automation.dto.DmPreviewRequest;
import com.syncforge.automation.automation.dto.DmPreviewResponse;
import com.syncforge.automation.automation.dto.StatusRequest;
import com.syncforge.automation.automation.usecase.ChangeAutomationStatusUseCase;
import com.syncforge.automation.automation.usecase.CreateAutomationUseCase;
import com.syncforge.automation.automation.usecase.FindAutomationsUseCase;
import com.syncforge.automation.automation.usecase.PreviewDirectMessageUseCase;
import com.syncforge.automation.automation.usecase.UpdateAutomationUseCase;
import com.syncforge.automation.tenancy.TenantResolver;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/automations")
class AutomationController {

    private final TenantResolver tenants;
    private final FindAutomationsUseCase findAutomations;
    private final CreateAutomationUseCase createAutomation;
    private final UpdateAutomationUseCase updateAutomation;
    private final ChangeAutomationStatusUseCase changeStatus;
    private final PreviewDirectMessageUseCase previewMessage;

    AutomationController(
            TenantResolver tenants,
            FindAutomationsUseCase findAutomations,
            CreateAutomationUseCase createAutomation,
            UpdateAutomationUseCase updateAutomation,
            ChangeAutomationStatusUseCase changeStatus,
            PreviewDirectMessageUseCase previewMessage) {
        this.tenants = tenants;
        this.findAutomations = findAutomations;
        this.createAutomation = createAutomation;
        this.updateAutomation = updateAutomation;
        this.changeStatus = changeStatus;
        this.previewMessage = previewMessage;
    }

    @GetMapping
    List<AutomationResponse> list() {
        return findAutomations.all(tenants.current());
    }

    @GetMapping("/{id}")
    AutomationResponse get(@PathVariable UUID id) {
        return findAutomations.byId(tenants.current(), id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    AutomationResponse create(@Valid @RequestBody AutomationRequest request) {
        return createAutomation.execute(tenants.current(), request);
    }

    @PutMapping("/{id}")
    AutomationResponse update(@PathVariable UUID id, @Valid @RequestBody AutomationRequest request) {
        return updateAutomation.execute(tenants.current(), id, request);
    }

    @PatchMapping("/{id}/status")
    AutomationResponse changeStatus(@PathVariable UUID id, @Valid @RequestBody StatusRequest request) {
        return changeStatus.execute(tenants.current(), id, request.active());
    }

    @PostMapping("/dm-preview")
    DmPreviewResponse preview(@RequestBody DmPreviewRequest request) {
        return previewMessage.execute(request);
    }
}
