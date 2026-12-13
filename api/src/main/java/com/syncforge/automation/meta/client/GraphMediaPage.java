package com.syncforge.automation.meta.client;

import java.util.List;

record GraphMediaPage(List<GraphMedia> data, Paging paging) {

    record Paging(Cursors cursors, String next) {}

    record Cursors(String after) {}

    List<GraphMedia> items() {
        return data == null ? List.of() : data;
    }

    /**
     * Cursor da próxima página, ou nulo na última. A URL pronta em {@code paging.next} não é usada
     * porque traz o token.
     */
    String nextCursor() {
        boolean hasNext = paging != null && paging.next() != null && paging.cursors() != null;
        return hasNext ? paging.cursors().after() : null;
    }
}
