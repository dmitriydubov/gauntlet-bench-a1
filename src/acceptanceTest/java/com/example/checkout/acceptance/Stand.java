package com.example.checkout.acceptance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Состояние одного сценария и его путь к сервису: собираемое тело запроса, текущая корзина сценария, корзины и
 * заказы по именам и последний ответ. Запросы идут обычным JSON по HTTP к приложению на его случайном порту.
 */
public class Stand {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final int CREATED = 201;
    private static final int OK = 200;

    private final HttpClient client = HttpClient.newHttpClient();
    private final int port;
    private ObjectNode background = JSON.createObjectNode();
    private ObjectNode body = JSON.createObjectNode();
    private String cartId = "";
    private final Map<String, String> namedCarts = new HashMap<>();
    private final Map<String, JsonNode> rememberedOrders = new HashMap<>();
    private Reply reply = new Reply(0, "");

    Stand(int port) {
        this.port = port;
    }

    /**
     * Значение в записи JSON: строка в кавычках, число, true, false или null.
     */
    public static JsonNode json(String text) {
        return JSON.readTree(text);
    }

    /**
     * Текст строки JSON вроде {@code " summer10 "}: кавычки отбрасываются, пробелы внутри них остаются.
     */
    public static String text(String jsonString) {
        JsonNode node = json(jsonString);
        assertTrue(node.isString(), jsonString);
        return node.stringValue();
    }

    /**
     * Текст, закодированный для сегмента пути или параметра запроса: пробел становится {@code %20}.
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

    /**
     * id корзины по имени из сценария; имя, которого сценарий не создавал, само служит id.
     */
    public String cartIdOf(String name) {
        return namedCarts.getOrDefault(name, name);
    }

    public void nameCart(String name, String id) {
        namedCarts.put(name, id);
    }

    public Reply reply() {
        return reply;
    }

    public void rememberOrder(String name, JsonNode order) {
        rememberedOrders.put(name, order);
    }

    /**
     * Заказ, запомненный сценарием под этим именем, — тело ответа целиком.
     */
    public JsonNode rememberedOrder(String name) {
        JsonNode order = rememberedOrders.get(name);
        assertNotNull(order, name);
        return order;
    }

    /**
     * Тело запроса на оформление заказа: {@code {"cartId": …}} и, если ключ задан, поле {@code idempotencyKey} с этим
     * значением JSON как есть.
     */
    public static String orderBody(String cartId, Optional<JsonNode> key) {
        ObjectNode order = JSON.createObjectNode().put("cartId", cartId);
        key.ifPresent(value -> order.set("idempotencyKey", value));
        return JSON.writeValueAsString(order);
    }

    /**
     * Строка JSON с этим текстом: кавычки и экранирование добавляет запись JSON.
     */
    public static JsonNode string(String text) {
        return JSON.getNodeFactory().stringNode(text);
    }

    /**
     * Создаёт пустую корзину и возвращает её id.
     */
    public String createCart() {
        Reply created = post("/api/carts", "");
        assertEquals(CREATED, created.status(), created.body());
        return created.json().get("id").stringValue();
    }

    public void addItem(String cart, String sku, int quantity) {
        String item = JSON.writeValueAsString(JSON.createObjectNode().put("sku", sku).put("quantity", quantity));
        Reply added = post("/api/carts/" + encoded(cart) + "/items", item);
        assertEquals(OK, added.status(), added.body());
    }

    public Reply post(String path, String json) {
        return send(jsonPost(path, json));
    }

    public Reply postBody(String path) {
        return post(path, JSON.writeValueAsString(body));
    }

    /**
     * POST без единого байта тела.
     */
    public Reply postWithoutBody(String path) {
        return send(HttpRequest.newBuilder(uri(path)).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.noBody()).build());
    }

    /**
     * Отправляет все POST с этими телами сразу, не дожидаясь ответов, и потом собирает все ответы в порядке тел.
     * Последний ответ сценария не меняется.
     */
    public List<Reply> postAtOnce(String path, List<String> bodies) {
        List<CompletableFuture<HttpResponse<String>>> sent = bodies.stream()
                .map(json -> client.sendAsync(jsonPost(path, json), HttpResponse.BodyHandlers.ofString())).toList();
        return sent.stream().map(CompletableFuture::join)
                .map(response -> new Reply(response.statusCode(), response.body())).toList();
    }

    public Reply get(String path) {
        return send(HttpRequest.newBuilder(uri(path)).GET().build());
    }

    public Reply delete(String path) {
        return send(HttpRequest.newBuilder(uri(path)).DELETE().build());
    }

    private HttpRequest jsonPost(String path, String json) {
        return HttpRequest.newBuilder(uri(path)).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json)).build();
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
     * Ответ сервиса: HTTP-статус и тело.
     */
    public record Reply(int status, String body) {

        public JsonNode json() {
            return Stand.json(body);
        }
    }
}
