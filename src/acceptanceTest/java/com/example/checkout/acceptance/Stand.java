package com.example.checkout.acceptance;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * The state of one scenario and its way to the service: the request body being built, the cart of the scenario and
 * the last reply. Requests go as plain JSON over HTTP to the application on its random port.
 */
public class Stand {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final HttpClient client = HttpClient.newHttpClient();
    private final int port;
    private ObjectNode background = JSON.createObjectNode();
    private ObjectNode body = JSON.createObjectNode();
    private String cartId = "";
    private Reply reply = new Reply(0, "");

    Stand(int port) {
        this.port = port;
    }

    /**
     * A value written as in JSON: a string in quotes, a number, true, false or null.
     */
    public static JsonNode json(String text) {
        return JSON.readTree(text);
    }

    /**
     * The text of a JSON string such as {@code " summer10 "}: the quotes are dropped, the spaces inside them stay.
     */
    public static String text(String jsonString) {
        JsonNode node = json(jsonString);
        assertTrue(node.isString(), jsonString);
        return node.stringValue();
    }

    /**
     * The text encoded for a path segment or a query parameter: a space becomes {@code %20}.
     */
    public static String encoded(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8).replace("+", "%20");
    }

    public void startBody(String json) {
        background = (ObjectNode) json(json);
        body = background.deepCopy();
    }

    public ObjectNode body() {
        return body;
    }

    public ObjectNode background() {
        return background;
    }

    public String cartId() {
        return cartId;
    }

    public void cartId(String id) {
        cartId = id;
    }

    public Reply reply() {
        return reply;
    }

    public Reply post(String path, String json) {
        return send(HttpRequest.newBuilder(uri(path)).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json)).build());
    }

    public Reply postBody(String path) {
        return post(path, JSON.writeValueAsString(body));
    }

    public Reply get(String path) {
        return send(HttpRequest.newBuilder(uri(path)).GET().build());
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    private Reply send(HttpRequest request) {
        try {
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            reply = new Reply(response.statusCode(), response.body());
            return reply;
        } catch (IOException e) {
            throw new IllegalStateException("the service did not answer " + request.uri(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("interrupted while waiting for " + request.uri(), e);
        }
    }

    /**
     * A reply of the service: its HTTP status and its body.
     */
    public record Reply(int status, String body) {

        public JsonNode json() {
            return Stand.json(body);
        }
    }
}
