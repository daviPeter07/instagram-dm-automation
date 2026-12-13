package com.syncforge.automation.meta;

/**
 * Como terminou o envio de uma DM. Quem envia decide o que fazer sem conhecer os códigos de erro da Meta.
 * Nenhum motivo contém o token.
 */
public sealed interface SendResult {

    /** @param messageId pode ser nulo se a Meta aceitou mas respondeu algo ilegível */
    record Sent(String messageId) implements SendResult {}

    /** A DM com certeza não saiu (não conectou, limite da Meta, erro passageiro): pode tentar de novo. */
    record TryAgain(String reason) implements SendResult {}

    /** Não dá para saber se a DM chegou (tempo esgotado, conexão cortada). Nunca reenviar. */
    record Unknown(String reason) implements SendResult {}

    /** A conta está desconectada, ou a Meta recusou o token agora. A DM não saiu; espere um token novo. */
    record AccountDisconnected(String reason) implements SendResult {}

    /** A Meta recusou de vez (comentário apagado, pessoa que não aceita mensagens, prazo vencido). */
    record Rejected(String reason) implements SendResult {}
}
