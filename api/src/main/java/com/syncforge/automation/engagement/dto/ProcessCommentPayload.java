package com.syncforge.automation.engagement.dto;

import java.util.UUID;

public record ProcessCommentPayload(UUID commentEventId) {

    public static final String JOB_TYPE = "PROCESS_COMMENT";
}
