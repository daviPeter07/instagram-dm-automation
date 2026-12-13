package com.syncforge.automation.automation.usecase;

import com.syncforge.automation.automation.dto.DmPreviewRequest;
import com.syncforge.automation.automation.dto.DmPreviewResponse;
import com.syncforge.automation.automation.entity.DirectMessage;
import com.syncforge.automation.automation.mapper.AutomationMapper;
import com.syncforge.automation.automation.service.DirectMessageComposer;
import org.springframework.stereotype.Service;

@Service
public class PreviewDirectMessageUseCase {

    private static final String SAMPLE_USERNAME = "maria";

    private final DirectMessageComposer composer;
    private final AutomationMapper mapper;

    PreviewDirectMessageUseCase(DirectMessageComposer composer, AutomationMapper mapper) {
        this.composer = composer;
        this.mapper = mapper;
    }

    public DmPreviewResponse execute(DmPreviewRequest request) {
        DirectMessage message = mapper.toDirectMessage(request);
        return new DmPreviewResponse(
                composer.compose(message, SAMPLE_USERNAME), composer.maxBytes(message), DirectMessageComposer.MAX_BYTES);
    }
}
