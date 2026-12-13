package com.syncforge.automation.meta.client;

import static org.assertj.core.api.Assertions.assertThat;

import com.syncforge.automation.meta.SendResult;
import com.syncforge.automation.meta.config.GraphApiProperties;
import java.io.IOException;
import java.net.ServerSocket;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class GraphApiClientTests {

    @Test
    void aDmThatNeverReachedMetaCanBeTriedAgain() throws IOException {
        int closedPort;
        try (ServerSocket socket = new ServerSocket(0)) {
            closedPort = socket.getLocalPort();
        }
        GraphApiClient client = new GraphApiClient(new GraphApiProperties("http://127.0.0.1:" + closedPort, "v27.0",
                Duration.ofSeconds(1), Duration.ofSeconds(1), "id", 50, 500), JsonMapper.builder().build());

        SendResult result = client.sendPrivateReply("ig", "EAAG-token-secreto", "c-1", "oi");

        assertThat(result).isInstanceOfSatisfying(SendResult.TryAgain.class,
                tryAgain -> assertThat(tryAgain.reason()).doesNotContain("EAAG-token-secreto"));
    }
}
