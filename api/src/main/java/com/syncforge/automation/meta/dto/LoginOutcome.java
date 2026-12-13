package com.syncforge.automation.meta.dto;

/** Como terminou o login do Instagram. A tela Conta do painel explica cada um. */
public enum LoginOutcome {
    CONNECTED("conectado"),
    CANCELLED("cancelado"),
    /** O state não existe, já foi usado ou passou de 10 minutos. */
    LINK_EXPIRED("erro&motivo=link-vencido"),
    META_REFUSED("erro&motivo=meta-recusou"),
    NO_ACCOUNT("erro&motivo=sem-conta"),
    OWNED_BY_ANOTHER_TENANT("erro&motivo=conta-de-outro"),
    NOT_CONFIGURED("erro&motivo=nao-configurado"),
    /** A Meta liberou a conta, mas gravar falhou (por exemplo, a chave de criptografia mudou). */
    SAVE_FAILED("erro&motivo=nao-gravou");

    private final String query;

    LoginOutcome(String query) {
        this.query = query;
    }

    /** Parâmetros da volta ao painel; nunca levam dado vindo da Meta. */
    public String query() {
        return query;
    }
}
