package com.syncforge.automation.meta;

/**
 * Recebe os comentários que chegam pelo webhook. Implementada fora deste módulo, por quem decide o
 * que fazer com eles.
 *
 * <p>É chamada dentro da transação que grava o webhook: o que ela gravar só vale se o webhook também
 * for gravado. A Meta pode repetir o mesmo aviso, então a implementação precisa ignorar repetições.
 */
public interface CommentListener {

    void onComment(IncomingComment comment);
}
