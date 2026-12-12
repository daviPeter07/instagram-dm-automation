package com.syncforge.automation.meta.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import com.syncforge.automation.meta.service.TokenCipher;
import com.syncforge.automation.meta.usecase.ConnectInstagramAccountUseCase;
import com.syncforge.automation.support.IntegrationTest;
import com.syncforge.automation.tenancy.TenantResolver;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

@IntegrationTest
class InstagramAccountSeederTests {

    static final String TOKEN = "IGAA-token-secreto";
    static final Instant ISSUED = Instant.now().minus(Duration.ofDays(10)).truncatedTo(ChronoUnit.SECONDS);
    static final UUID OTHER_TENANT = UUID.fromString("00000000-0000-0000-0000-000000000002");

    @Autowired
    ConnectInstagramAccountUseCase accounts;

    @Autowired
    TokenCipher cipher;

    @Autowired
    TenantResolver tenants;

    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    @AfterEach
    void clean() {
        jdbc.update("delete from instagram_accounts");
        jdbc.update("delete from tenants where id = ?", OTHER_TENANT);
    }

    @Test
    void blankConfigurationCreatesNothing() {
        seed(new SeedAccountProperties("", " ", "", null));

        assertThat(count()).isZero();
    }

    @Test
    void partialConfigurationNamesMissingVariables() {
        assertThatIllegalStateException()
                .isThrownBy(() -> seed(new SeedAccountProperties("", "", TOKEN, null)))
                .withMessageContainingAll("META_IG_USER_ID", "META_IG_USERNAME", "META_TOKEN_ISSUED_AT")
                .withMessageNotContaining("META_ACCESS_TOKEN")
                .withMessageNotContaining(TOKEN);
    }

    @Test
    void createsActiveAccountWithEncryptedToken() {
        seed(account(TOKEN, ISSUED));

        Map<String, Object> row = row();
        assertThat(row)
                .containsEntry("status", "ACTIVE")
                .containsEntry("username", "syncforge.company")
                .containsEntry("tenant_id", tenants.current().value());
        assertThat(instant("token_issued_at")).isEqualTo(ISSUED);
        assertThat(instant("token_expires_at")).isEqualTo(ISSUED.plus(Duration.ofDays(60)));
        byte[] stored = (byte[]) row.get("access_token_encrypted");
        assertThat(new String(stored, StandardCharsets.ISO_8859_1)).doesNotContain(TOKEN);
        assertThat(cipher.decrypt(stored)).isEqualTo(TOKEN);
    }

    @Test
    void restartWithSameTokenChangesNothing() {
        seed(account(TOKEN, ISSUED));
        Map<String, Object> before = row();

        seed(account(TOKEN, ISSUED));

        assertThat(count()).isEqualTo(1);
        assertThat(row().get("updated_at")).isEqualTo(before.get("updated_at"));
    }

    @Test
    void correctedTokenWithSameIssueDateIsStored() {
        seed(account("token-colado-errado", ISSUED));

        seed(account(TOKEN, ISSUED));

        assertThat(storedToken()).isEqualTo(TOKEN);
    }

    @Test
    void tokenIsStoredAgainWhenEncryptionKeyChanged() {
        seed(account(TOKEN, ISSUED));
        jdbc.update("update instagram_accounts set access_token_encrypted = ?", encryptedWithAnotherKey());

        seed(account(TOKEN, ISSUED));

        assertThat(storedToken()).isEqualTo(TOKEN);
    }

    @Test
    void unreadableNewerTokenStopsStartup() {
        seed(account("token-renovado", ISSUED.plus(Duration.ofDays(5))));
        jdbc.update("update instagram_accounts set access_token_encrypted = ?", encryptedWithAnotherKey());

        assertThatIllegalStateException()
                .isThrownBy(() -> seed(account(TOKEN, ISSUED)))
                .withMessageContaining("TOKEN_ENCRYPTION_KEY");
    }

    @Test
    void olderTokenDoesNotOverwriteRenewedOne() {
        seed(account("token-renovado", ISSUED.plus(Duration.ofDays(5))));

        seed(account(TOKEN, ISSUED));

        assertThat(storedToken()).isEqualTo("token-renovado");
    }

    @Test
    void newerTokenReconnectsAccount() {
        seed(account("token-antigo", ISSUED));
        jdbc.update("update instagram_accounts set status = 'DISCONNECTED', last_error = 'token inválido'");

        seed(account(TOKEN, ISSUED.plus(Duration.ofDays(5))));

        assertThat(storedToken()).isEqualTo(TOKEN);
        assertThat(row()).containsEntry("status", "ACTIVE").containsEntry("last_error", null);
    }

    @Test
    void accountOfAnotherTenantIsNotTouched() {
        jdbc.update("insert into tenants (id, slug, name) values (?, 'outro', 'Outro')", OTHER_TENANT);
        seed(account("token-do-outro", ISSUED));
        jdbc.update("update instagram_accounts set tenant_id = ?", OTHER_TENANT);

        seed(account(TOKEN, ISSUED.plus(Duration.ofDays(5))));

        assertThat(count()).isEqualTo(1);
        assertThat(row()).containsEntry("tenant_id", OTHER_TENANT);
        assertThat(storedToken()).isEqualTo("token-do-outro");
    }

    @Test
    void expiredTokenIsRejected() {
        assertThatIllegalStateException()
                .isThrownBy(() -> seed(account(TOKEN, Instant.now().minus(Duration.ofDays(61)))))
                .withMessageContaining("venceu")
                .withMessageNotContaining(TOKEN);
    }

    @Test
    void futureIssueDateIsRejected() {
        assertThatIllegalStateException()
                .isThrownBy(() -> seed(account(TOKEN, Instant.now().plus(Duration.ofDays(2)))))
                .withMessageContaining("META_TOKEN_ISSUED_AT");
    }

    @Test
    void expiredEnvironmentTokenIsIgnoredWhenDatabaseHasNewerOne() {
        seed(account("token-renovado", Instant.now().minus(Duration.ofDays(1))));

        seed(account(TOKEN, Instant.now().minus(Duration.ofDays(61))));

        assertThat(storedToken()).isEqualTo("token-renovado");
    }

    @Test
    void propertiesToStringHidesToken() {
        assertThat(account(TOKEN, ISSUED).toString()).doesNotContain(TOKEN).contains("syncforge.company");
    }

    private void seed(SeedAccountProperties properties) {
        new InstagramAccountSeeder(properties, tenants, accounts).seed();
    }

    private static SeedAccountProperties account(String token, Instant issuedAt) {
        return new SeedAccountProperties("17841400000000000", "syncforge.company", token, issuedAt);
    }

    private int count() {
        return jdbc.queryForObject("select count(*) from instagram_accounts", Integer.class);
    }

    private Map<String, Object> row() {
        return jdbc.queryForMap("select * from instagram_accounts");
    }

    private Instant instant(String column) {
        return jdbc.queryForObject("select " + column + " from instagram_accounts", OffsetDateTime.class).toInstant();
    }

    /** Mesmo formato do TokenCipher, mas com conteúdo que a chave atual não consegue ler. */
    private byte[] encryptedWithAnotherKey() {
        byte[] stored = cipher.encrypt(TOKEN);
        stored[stored.length - 1] ^= 1;
        return stored;
    }

    private String storedToken() {
        return cipher.decrypt((byte[]) row().get("access_token_encrypted"));
    }
}
