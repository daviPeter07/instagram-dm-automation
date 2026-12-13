package com.syncforge.automation.automation.usecase;

import com.syncforge.automation.automation.dto.DmPreviewRequest;
import com.syncforge.automation.automation.dto.DmPreviewResponse;
import com.syncforge.automation.automation.entity.DirectMessage;
import com.syncforge.automation.automation.mapper.AutomationMapper;
import com.syncforge.automation.automation.service.DirectMessageComposer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class PreviewDirectMessageUseCase {

    private static final String SAMPLE_USERNAME = "maria";

    private final DirectMessageComposer composer;
    private final AutomationMapper mapper;

    public DmPreviewResponse execute(DmPreviewRequest request) {
        DirectMessage message = mapper.toDirectMessage(request);
        return new DmPreviewResponse(
                composer.compose(message, SAMPLE_USERNAME), composer.maxBytes(message), DirectMessageComposer.MAX_BYTES);
    }
}
