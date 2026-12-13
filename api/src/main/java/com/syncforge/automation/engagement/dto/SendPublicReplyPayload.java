package com.syncforge.automation.engagement.dto;

import java.util.UUID;

public record SendPublicReplyPayload(UUID publicReplyId) {

    public static final String JOB_TYPE = "SEND_PUBLIC_REPLY";
}
