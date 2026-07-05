package dev.manzella.iosis;

import com.eclipsesource.json.Json;
import com.eclipsesource.json.JsonArray;
import com.eclipsesource.json.JsonObject;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * Thin client for the Anthropic Messages API (POST /v1/messages).
 *
 * The HTTP layer sits behind the Transport interface so the agent loop can be
 * unit-tested against canned responses without network access or an API key.
 */
public class AnthropicClient {

    /** Seam for testing: takes a request body, returns a response body. */
    public interface Transport {
        String post(String requestBodyJson) throws Exception;
    }

    /** Real transport: java.net.http against api.anthropic.com. */
    public static class HttpTransport implements Transport {
        private static final String ENDPOINT = "https://api.anthropic.com/v1/messages";
        private static final String API_VERSION = "2023-06-01";

        private final HttpClient http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
        private final String apiKey;

        public HttpTransport(String apiKey) {
            this.apiKey = apiKey;
        }

        @Override
        public String post(String body) throws Exception {
            HttpRequest request = HttpRequest.newBuilder(URI.create(ENDPOINT))
                    .header("x-api-key", apiKey)
                    .header("anthropic-version", API_VERSION)
                    .header("content-type", "application/json")
                    .timeout(Duration.ofSeconds(120))
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new RuntimeException(
                        "API returned HTTP " + response.statusCode() + ": " + response.body());
            }
            return response.body();
        }
    }

    private final Transport transport;
    private final String model;

    public AnthropicClient(Transport transport, String model) {
        this.transport = transport;
        this.model = model;
    }

    /** Send one Messages API request and return the parsed response. */
    public JsonObject sendMessage(String system, JsonArray messages, JsonArray tools) throws Exception {
        JsonObject body = new JsonObject()
                .add("model", model)
                .add("max_tokens", 1024)
                .add("system", system)
                .add("messages", messages)
                .add("tools", tools);
        return Json.parse(transport.post(body.toString())).asObject();
    }
}
