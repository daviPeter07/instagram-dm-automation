package com.syncforge.automation.automation.dto;

import com.syncforge.automation.automation.entity.AutomationTarget;
import com.syncforge.automation.automation.entity.MatchType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

public record AutomationRequest(
        @NotBlank(message = "Dê um nome à automação") @Size(max = 80, message = "Use até 80 caracteres") String name,
        boolean active,
        @NotNull(message = "Escolha como comparar a palavra") MatchType matchType,
        @NotNull(message = "Escolha onde a automação vale") AutomationTarget target,
        List<@NotBlank String> mediaIds,
        @NotNull(message = "Informe ao menos uma palavra")
                @Size(min = 1, max = 10, message = "Informe de 1 a 10 palavras")
                List<
                                @NotBlank(message = "A palavra não pode ficar vazia")
                                @Size(max = 50, message = "Use até 50 caracteres por palavra") String>
                        keywords,
        @NotNull(message = "Informe ao menos uma resposta")
                @Size(min = 1, max = 3, message = "Informe de 1 a 3 respostas")
                List<
                                @NotBlank(message = "A resposta não pode ficar vazia")
                                @Size(max = 300, message = "Use até 300 caracteres por resposta") String>
                        publicReplies,
        @NotBlank(message = "Escreva o texto da DM") String dmText,
        String productUrl,
        String utmSource,
        String utmMedium,
        String utmCampaign,
        @Pattern(regexp = "|\\d{10,15}", message = "Use só números, com o código do país. Ex.: 5592999999999")
                String whatsappNumber,
        String whatsappMessage) {}
