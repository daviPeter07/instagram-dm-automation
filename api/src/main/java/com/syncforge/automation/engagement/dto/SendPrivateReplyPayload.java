package com.syncforge.automation.engagement.dto;

import java.util.UUID;

public record SendPrivateReplyPayload(UUID privateReplyId) {

    public static final String JOB_TYPE = "SEND_PRIVATE_REPLY";
}
