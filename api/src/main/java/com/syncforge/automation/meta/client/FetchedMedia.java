package com.syncforge.automation.meta.client;

import java.util.List;

/** @param complete falso quando a conta tem mais posts do que o limite buscado */
public record FetchedMedia(List<GraphMedia> items, boolean complete) {}
