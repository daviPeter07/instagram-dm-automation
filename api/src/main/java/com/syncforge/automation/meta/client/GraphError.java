package com.syncforge.automation.meta.client;

record GraphError(Detail error) {

    record Detail(String message, Integer code) {}
}
