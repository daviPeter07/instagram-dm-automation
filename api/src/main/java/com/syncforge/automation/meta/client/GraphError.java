package com.syncforge.automation.meta.client;

import com.fasterxml.jackson.annotation.JsonProperty;

record GraphError(Detail error) {

    /** @param isTransient a Meta diz que vale tentar de novo */
    record Detail(String message, Integer code, @JsonProperty("is_transient") Boolean isTransient) {}
}
