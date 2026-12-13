package com.syncforge.automation.common.handler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.syncforge.automation.support.IntegrationTest;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.test.web.servlet.MockMvc;

/** Todo erro da API sai no mesmo formato, em português e sem detalhe interno. */
@IntegrationTest
@AutoConfigureMockMvc
class GlobalExceptionHandlerTests {

    @Autowired
    MockMvc mvc;

    @Autowired
    GlobalExceptionHandler handler;

    @Test
    void brokenJsonIsABadRequestWithAMessage() throws Exception {
        mvc.perform(post("/api/automations").contentType(MediaType.APPLICATION_JSON).content("{\"name\":"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("O corpo da requisição não é um JSON válido"));
    }

    @Test
    void invalidIdInThePathIsABadRequest() throws Exception {
        mvc.perform(get("/api/automations/{id}", "nao-e-uuid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Valor inválido em “id”"));
    }

    @Test
    void unknownAddressIsNotFoundInPortuguese() throws Exception {
        mvc.perform(get("/api/nao-existe"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Endereço não encontrado"));
    }

    @Test
    void businessFailureKeepsItsStatusAndMessage() throws Exception {
        mvc.perform(get("/api/automations/{id}", UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Automação não encontrada"));
    }

    @Test
    void unexpectedErrorHidesTheCause() {
        ProblemDetail problem = handler.unexpected(new IllegalStateException("conexão recusada, senha-do-banco"));

        assertThat(problem.getStatus()).isEqualTo(500);
        assertThat(problem.getDetail()).isEqualTo("Erro inesperado no servidor. Tente de novo em instantes.");
    }
}
