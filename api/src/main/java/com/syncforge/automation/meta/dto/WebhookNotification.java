package com.syncforge.automation.meta.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/**
 * Aviso da Meta. Os avisos chegam em {@code entry[].changes[]}; o botão "Testar" do painel da Meta
 * manda só {@code field} e {@code value}, sem conta.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record WebhookNotification(List<Entry> entry, String field, Value value) {

    /** @param id conta profissional do Instagram que recebeu o comentário */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Entry(String id, Long time, List<Change> changes) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Change(String field, Value value) {}

    /**
     * @param commentId login unificado
     * @param id login do Instagram, que chama o mesmo campo de outro nome
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Value(
            @JsonProperty("comment_id") String commentId, String id, String text, From from, Media media) {

        public String anyCommentId() {
            return commentId != null ? commentId : id;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record From(String id, String username) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Media(String id) {}
}
