package io.github.animo93.jrest.e2e;

import com.google.gson.Gson;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.github.animo93.jrest.api.APIResponse;
import io.github.animo93.jrest.api.HTTP_METHOD;
import io.github.animo93.jrest.api.JRest;
import io.github.animo93.jrest.api.annotation.Body;
import io.github.animo93.jrest.api.annotation.Headers;
import io.github.animo93.jrest.api.annotation.REQUEST;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

@Timeout(15)
public class HttpMethodTest {
    private HttpServer server;
    private MethodApi api;

    public interface MethodApi {
        @REQUEST(endpoint = "/echo", type = HTTP_METHOD.PUT)
        @Headers("Content-Type: application/json")
        APIResponse<Map<String, Object>> put(@Body Map<String, Object> body);

        @REQUEST(endpoint = "/echo", type = HTTP_METHOD.PATCH)
        @Headers("Content-Type: application/json")
        APIResponse<Map<String, Object>> patch(@Body Map<String, Object> body);

        @REQUEST(endpoint = "/echo", type = HTTP_METHOD.PUT)
        APIResponse<Map<String, Object>> putWithoutBody();

        @REQUEST(endpoint = "/echo", type = HTTP_METHOD.PATCH)
        APIResponse<Map<String, Object>> patchWithoutBody();

        @REQUEST(endpoint = "/echo", type = HTTP_METHOD.POST)
        @Headers("Content-Type: application/json")
        APIResponse<Map<String, Object>> post(@Body Map<String, Object> body);

        @REQUEST(endpoint = "/echo", type = HTTP_METHOD.POST)
        APIResponse<Map<String, Object>> postWithoutBody();

        @REQUEST(endpoint = "/echo", type = HTTP_METHOD.GET)
        APIResponse<Map<String, Object>> get();

        @REQUEST(endpoint = "/echo", type = HTTP_METHOD.DELETE)
        APIResponse<Map<String, Object>> delete();
    }

    @BeforeEach
    public void startServer() throws IOException {
        // An ephemeral loopback server exercises the actual HTTP method and payload
        // without relying on an external echo service or a fixed port.
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/echo", HttpMethodTest::echo);
        server.start();
        api = new JRest.APIBuilder("http://127.0.0.1:" + server.getAddress().getPort())
                .build(MethodApi.class);
    }

    @AfterEach
    public void stopServer() {
        if (server != null) {
            server.stop(0);
        }
    }

    private static void echo(HttpExchange exchange) throws IOException {
        try (exchange) {
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            String contentType = exchange.getRequestHeaders().getFirst("Content-Type");
            byte[] response = new Gson().toJson(Map.of(
                    "method", exchange.getRequestMethod(),
                    "body", body,
                    "contentType", contentType == null ? "" : contentType
            )).getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, response.length);
            exchange.getResponseBody().write(response);
        }
    }

    @Test
    public void putSendsJsonBody() {
        Map<String, Object> body = Map.of("message", "replace");
        assertJsonRequest("PUT", body, api.put(body));
    }

    @Test
    public void patchSendsJsonBody() {
        Map<String, Object> body = Map.of("message", "modify");
        assertJsonRequest("PATCH", body, api.patch(body));
    }

    @Test
    public void putWithoutBodyPreservesMethod() {
        assertEmptyRequest("PUT", api.putWithoutBody());
    }

    @Test
    public void patchWithoutBodyPreservesMethod() {
        assertEmptyRequest("PATCH", api.patchWithoutBody());
    }

    @Test
    public void postSendsJsonBody() {
        Map<String, Object> body = Map.of("message", "create");
        assertJsonRequest("POST", body, api.post(body));
    }

    @Test
    public void postWithoutBodyPreservesMethod() {
        assertEmptyRequest("POST", api.postWithoutBody());
    }

    @Test
    public void getRemainsUnchanged() {
        assertEmptyRequest("GET", api.get());
    }

    @Test
    public void deleteRemainsUnchanged() {
        assertEmptyRequest("DELETE", api.delete());
    }

    private static void assertJsonRequest(String method, Map<String, Object> body,
                                          APIResponse<Map<String, Object>> response) {
        assertEquals(200, response.responseCode());
        assertEquals(method, response.response().get("method"));
        assertEquals("application/json", response.response().get("contentType"));
        assertEquals(new Gson().toJsonTree(body),
                JsonParser.parseString((String) response.response().get("body")));
    }

    private static void assertEmptyRequest(String method, APIResponse<Map<String, Object>> response) {
        assertEquals(200, response.responseCode());
        assertEquals(method, response.response().get("method"));
        assertEquals("", response.response().get("body"));
    }
}
