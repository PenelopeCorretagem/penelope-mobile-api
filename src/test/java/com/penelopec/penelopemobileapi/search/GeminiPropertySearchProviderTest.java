package com.penelopec.penelopemobileapi.search;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.response.MockRestResponseCreators;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

@DisplayName("Provedor Gemini para pesquisa de imóveis")
class GeminiPropertySearchProviderTest {
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    @ParameterizedTest
    @ValueSource(ints = {0, 400, 408, 429, 504})
    void shouldClearAllSearchCriteriaOnGeminiFallback(int providerStatus) throws Exception {
        var builder = RestClient.builder().baseUrl("http://gemini.test");
        var server = MockRestServiceServer.bindTo(builder).build();
        server.expect(method(HttpMethod.POST)).andRespond(providerStatus == 0
            ? MockRestResponseCreators.withException(new SocketTimeoutException())
            : MockRestResponseCreators.withStatus(HttpStatus.valueOf(providerStatus)));
        var provider = new GeminiPropertySearchProvider(builder.build(), OBJECT_MAPPER,
            new GeminiProperties("test-key", "test-model"));
        var service = new PropertySearchInterpretationService(provider);
        var request = new PropertySearchInterpretationRequest("Casa em São Paulo até 500 mil",
            List.of("São Paulo"), List.of("Centro"), List.of("DISPONIVEL"));

        MockMvcBuilders.standaloneSetup(new PropertySearchController(service)).build()
            .perform(post("/v1/property-search/interpret").contentType(MediaType.APPLICATION_JSON)
                .content(OBJECT_MAPPER.writeValueAsBytes(request)))
            .andExpect(status().isOk())
            .andExpect(content().json("""
                {"searchTerm":"","city":null,"region":null,"type":"TODOS",
                 "minBedrooms":null,"maxPrice":null,"sortOrder":"distance"}
                """));
        server.verify();
    }

    @Test
    @DisplayName("Deve enviar a solicitação sem armazená-la e ler os filtros estruturados")
    void shouldSendStatelessRequestAndParseFilters() throws IOException {
        AtomicReference<String> requestBody = new AtomicReference<>();
        AtomicReference<String> requestContentType = new AtomicReference<>();
        AtomicReference<String> receivedApiKey = new AtomicReference<>();
        HttpServer mockGemini = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        mockGemini.createContext("/v1beta/interactions", exchange -> {
            requestBody.set(new String(exchange.getRequestBody().readAllBytes()));
            requestContentType.set(exchange.getRequestHeaders().getFirst("Content-Type"));
            receivedApiKey.set(exchange.getRequestHeaders().getFirst("x-goog-api-key"));
            byte[] response = """
                {"interaction":{"output_text":"{\\"searchTerm\\":\\"apartamento\\",\\"minBedrooms\\":2,\\"maxPrice\\":500000}"}}
                """.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        mockGemini.start();

        try {
            GeminiPropertySearchProvider provider = new GeminiPropertySearchProvider(
                RestClient.builder()
                    .baseUrl("http://127.0.0.1:" + mockGemini.getAddress().getPort() + "/v1beta/interactions")
                    .build(),
                OBJECT_MAPPER,
                new GeminiProperties("test-api-key", "gemini-3.6-flash")
            );
            PropertySearchFilters result = provider.interpret(new PropertySearchInterpretationRequest(
                "Apartamento com dois quartos até 500 mil",
                List.of("São Paulo"),
                List.of("Centro"),
                List.of("TODOS", "LANCAMENTO", "DISPONIVEL", "EM_OBRAS")
            ));
            JsonNode sentRequest = OBJECT_MAPPER.readTree(requestBody.get());

            assertThat(result.searchTerm()).isEqualTo("apartamento");
            assertThat(result.minBedrooms()).isEqualTo(2);
            assertThat(result.maxPrice()).isEqualByComparingTo(new BigDecimal("500000"));
            assertThat(receivedApiKey.get()).isEqualTo("test-api-key");
            assertThat(requestContentType.get()).isEqualTo("application/json");
            assertThat(sentRequest.path("store").asBoolean()).isFalse();
            assertThat(sentRequest.path("model").asText()).isEqualTo("gemini-3.6-flash");
            assertThat(sentRequest.path("response_format").path("mime_type").asText())
                .isEqualTo("application/json");
        } finally {
            mockGemini.stop(0);
        }
    }

    @Test
    @DisplayName("Deve ler texto no formato atual de steps da Interactions API")
    void shouldParseCurrentInteractionsResponse() throws IOException {
        HttpServer mockGemini = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        mockGemini.createContext("/v1beta/interactions", exchange -> {
            byte[] response = """
                {
                  "status": "completed",
                  "steps": [
                    {
                      "type": "model_output",
                      "content": [{"type": "text", "text": "{\\"searchTerm\\":\\"casa\\",\\"minBedrooms\\":3}"}]
                    }
                  ]
                }
                """.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        mockGemini.start();

        try {
            GeminiPropertySearchProvider provider = new GeminiPropertySearchProvider(
                RestClient.builder()
                    .baseUrl("http://127.0.0.1:" + mockGemini.getAddress().getPort() + "/v1beta/interactions")
                    .build(),
                OBJECT_MAPPER,
                new GeminiProperties("test-api-key", "gemini-3.6-flash")
            );

            PropertySearchFilters result = provider.interpret(new PropertySearchInterpretationRequest(
                "casa com três quartos",
                List.of(),
                List.of(),
                List.of("TODOS")
            ));

            assertThat(result.searchTerm()).isEqualTo("casa");
            assertThat(result.minBedrooms()).isEqualTo(3);
        } finally {
            mockGemini.stop(0);
        }
    }

    @Test
    @DisplayName("Deve retornar indisponibilidade temporária quando o Gemini está sob alta demanda")
    void shouldMapProviderOverloadToServiceUnavailable() throws IOException {
        HttpServer mockGemini = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        mockGemini.createContext("/v1beta/interactions", exchange -> {
            byte[] response = """
                {"error":{"message":"The model is currently experiencing high demand.","code":"service_unavailable"}}
                """.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(503, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        mockGemini.start();

        try {
            GeminiPropertySearchProvider provider = new GeminiPropertySearchProvider(
                RestClient.builder()
                    .baseUrl("http://127.0.0.1:" + mockGemini.getAddress().getPort() + "/v1beta/interactions")
                    .build(),
                OBJECT_MAPPER,
                new GeminiProperties("test-api-key", "gemini-3.6-flash")
            );

            assertThatThrownBy(() -> provider.interpret(new PropertySearchInterpretationRequest(
                "casa",
                List.of(),
                List.of(),
                List.of("TODOS")
            )))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(exception -> {
                    ResponseStatusException statusException = (ResponseStatusException) exception;
                    assertThat(statusException.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
                    assertThat(statusException.getReason()).isEqualTo(
                        "A pesquisa com IA está temporariamente indisponível devido à alta demanda. " +
                            "Tente novamente em alguns instantes."
                    );
                });
        } finally {
            mockGemini.stop(0);
        }
    }

    @Test
    @DisplayName("Deve retornar indisponibilidade quando a chave não está configurada")
    void shouldRejectMissingApiKey() {
        GeminiPropertySearchProvider provider = new GeminiPropertySearchProvider(
            RestClient.builder().build(),
            OBJECT_MAPPER,
            new GeminiProperties(" ", "gemini-3.6-flash")
        );

        assertThatThrownBy(() -> provider.interpret(new PropertySearchInterpretationRequest(
            "apartamento",
            List.of(),
            List.of(),
            List.of("TODOS")
        )))
            .isInstanceOf(ResponseStatusException.class)
            .extracting(exception -> ((ResponseStatusException) exception).getStatusCode())
            .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
    }
}
