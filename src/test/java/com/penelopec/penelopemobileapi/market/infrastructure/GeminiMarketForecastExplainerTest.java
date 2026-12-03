package com.penelopec.penelopemobileapi.market.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.penelopec.penelopemobileapi.market.application.MarketForecastResponse;
import com.penelopec.penelopemobileapi.market.application.MarketTrendResponse.Neighborhood;
import com.penelopec.penelopemobileapi.market.application.MarketTrendResponse.Snapshot;
import com.penelopec.penelopemobileapi.search.GeminiProperties;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.RestClient;

class GeminiMarketForecastExplainerTest {
	private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

	@Test
	void explainsForecastFactsWithoutStoringTheInteraction() throws IOException {
		AtomicReference<String> requestBody = new AtomicReference<>();
		AtomicReference<String> apiKey = new AtomicReference<>();
		AtomicReference<String> contentType = new AtomicReference<>();
		HttpServer gemini = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		gemini.createContext("/v1beta/interactions", exchange -> {
			requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
			apiKey.set(exchange.getRequestHeaders().getFirst("x-goog-api-key"));
			contentType.set(exchange.getRequestHeaders().getFirst("Content-Type"));
			byte[] response = """
				{"output_text":"{\\"explanation\\":\\"O modelo estima variação nominal de 2,5%, com caráter experimental.\\"}"}
				""".getBytes(StandardCharsets.UTF_8);
			exchange.getResponseHeaders().set("Content-Type", "application/json");
			exchange.sendResponseHeaders(200, response.length);
			exchange.getResponseBody().write(response);
			exchange.close();
		});
		gemini.start();

		try {
			var explainer = new GeminiMarketForecastExplainer(
				RestClient.builder()
					.baseUrl("http://127.0.0.1:" + gemini.getAddress().getPort() + "/v1beta/interactions")
					.build(),
				OBJECT_MAPPER,
				new GeminiProperties("test-api-key", "gemini-3.6-flash")
			);
			var result = explainer.explain(forecast());
			JsonNode sentRequest = OBJECT_MAPPER.readTree(requestBody.get());

			assertThat(result).contains("O modelo estima variação nominal de 2,5%, com caráter experimental.");
			assertThat(apiKey.get()).isEqualTo("test-api-key");
			assertThat(contentType.get()).startsWith("application/json");
			assertThat(sentRequest.path("store").asBoolean()).isFalse();
			assertThat(sentRequest.path("response_format").path("schema").path("required").get(0).asText())
				.isEqualTo("explanation");
			assertThat(sentRequest.path("input").asText()).contains("4205.47");
			assertThat(sentRequest.path("input").asText())
				.contains("três frases curtas", "60 palavras", "português brasileiro", "acentuação correta")
				.contains("para quem não conhece estatística", "ano anterior e no ano previsto")
				.contains("palavras do dia a dia", "valor de referência do metro quadrado", "R$ 1.234,56/m²")
				.contains("mediana, variação nominal, ano-base, projeção, MAE, backtest")
				.contains("não garante valorização ou lucro", "não dê aconselhamento financeiro");
		} finally {
			gemini.stop(0);
		}
	}

	@Test
	void parsesExplanationFromModelOutputSteps() throws IOException {
		HttpServer gemini = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		gemini.createContext("/v1beta/interactions", exchange -> {
			byte[] response = """
				{"status":"completed","steps":[
				  {"type":"thought","signature":"example"},
				  {"type":"model_output","content":[{"type":"text","text":"{\\"explanation\\":\\"Estimativa experimental.\\"}"}]}
				]}
				""".getBytes(StandardCharsets.UTF_8);
			exchange.getResponseHeaders().set("Content-Type", "application/json");
			exchange.sendResponseHeaders(200, response.length);
			exchange.getResponseBody().write(response);
			exchange.close();
		});
		gemini.start();
		try {
			var explainer = new GeminiMarketForecastExplainer(
				RestClient.builder()
					.baseUrl("http://127.0.0.1:" + gemini.getAddress().getPort() + "/v1beta/interactions")
					.build(),
				OBJECT_MAPPER,
				new GeminiProperties("test-api-key", "gemini-3.6-flash")
			);
			assertThat(explainer.explain(forecast())).contains("Estimativa experimental.");
		} finally {
			gemini.stop(0);
		}
	}

	@Test
	void acceptsLongerStructuredExplanationsWithinTheLimit() throws IOException {
		String explanation = "Estimativa experimental. ".repeat(36).strip();
		HttpServer gemini = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		gemini.createContext("/v1beta/interactions", exchange -> {
			String output = OBJECT_MAPPER.writeValueAsString(Map.of("explanation", explanation));
			byte[] response = OBJECT_MAPPER.writeValueAsBytes(Map.of("steps", java.util.List.of(
				Map.of("type", "model_output", "content", java.util.List.of(
					Map.of("type", "text", "text", output)
				))
			)));
			exchange.getResponseHeaders().set("Content-Type", "application/json");
			exchange.sendResponseHeaders(200, response.length);
			exchange.getResponseBody().write(response);
			exchange.close();
		});
		gemini.start();
		try {
			var explainer = new GeminiMarketForecastExplainer(
				RestClient.builder()
					.baseUrl("http://127.0.0.1:" + gemini.getAddress().getPort() + "/v1beta/interactions")
					.build(),
				OBJECT_MAPPER,
				new GeminiProperties("test-api-key", "gemini-3.6-flash")
			);
			assertThat(explanation.length()).isGreaterThan(600).isLessThan(2_000);
			assertThat(explainer.explain(forecast())).contains(explanation);
		} finally {
			gemini.stop(0);
		}
	}

	@Test
	void returnsEmptyWhenKeyIsMissingOrGeminiFails() throws IOException {
		var noKey = new GeminiMarketForecastExplainer(
			RestClient.builder().build(),
			OBJECT_MAPPER,
			new GeminiProperties(" ", "gemini-3.6-flash")
		);
		assertThat(noKey.explain(forecast())).isEmpty();

		HttpServer gemini = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		gemini.createContext("/v1beta/interactions", exchange -> {
			exchange.sendResponseHeaders(HttpStatus.TOO_MANY_REQUESTS.value(), -1);
			exchange.close();
		});
		gemini.start();
		try {
			var unavailable = new GeminiMarketForecastExplainer(
				RestClient.builder()
					.baseUrl("http://127.0.0.1:" + gemini.getAddress().getPort() + "/v1beta/interactions")
					.build(),
				OBJECT_MAPPER,
				new GeminiProperties("test-api-key", "gemini-3.6-flash")
			);
			assertThat(unavailable.explain(forecast())).isEmpty();
		} finally {
			gemini.stop(0);
		}
	}

	private static MarketForecastResponse forecast() {
		return new MarketForecastResponse(
			7,
			new Snapshot(3, "itbi-apartments-v1", 2017, 2025, "2026-09"),
			new Neighborhood("TATUAPE", "Tatuapé"),
			"itbi-ridge-panel-v1",
			2025,
			2026,
			413,
			new BigDecimal("4205.47"),
			new BigDecimal("2.5"),
			new BigDecimal("4310.61"),
			"SINAL_FAVORAVEL",
			Map.of("model", Map.of("mean_absolute_error", 1.2))
		);
	}
}
