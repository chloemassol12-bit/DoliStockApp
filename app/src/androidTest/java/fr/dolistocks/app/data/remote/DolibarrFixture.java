package fr.dolistocks.app.data.remote;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.Closeable;
import java.io.IOException;
import java.net.InetAddress;
import java.util.UUID;

import okhttp3.mockwebserver.Dispatcher;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;

/** Instance de recette locale limitée au dépôt Camion et au produit PIN. */
public final class DolibarrFixture extends Dispatcher implements Closeable {
    private final MockWebServer server = new MockWebServer();
    private final String user = UUID.randomUUID().toString();
    private volatile JSONObject movement;
    private final java.util.Map<String, Integer> failures =
            new java.util.concurrent.ConcurrentHashMap<>();

    /** Simule un refus HTTP pour le chemin exact demandé. */
    public void reject(String path, int status) {
        failures.put(path, status);
    }

    /** Identifiant unique de cette session de test. */
    public String login() {
        return user;
    }

    /** Dernier mouvement reçu, ou null avant la première écriture. */
    public JSONObject lastMovement() {
        return movement;
    }

    public void start() throws IOException {
        server.setDispatcher(this);
        server.start(InetAddress.getByName("127.0.0.1"), 19873);
    }

    @Override public void close() throws IOException {
        server.shutdown();
    }

    private MockResponse reply(int status, String json) {
        return new MockResponse().setResponseCode(status)
                .setHeader("Content-Type", "application/json").setBody(json);
    }

    @Override public MockResponse dispatch(RecordedRequest request) {
        String path = request.getRequestUrl().encodedPath();
        Integer failure = failures.get(path);
        if (failure != null) return reply(failure, "{}");
        try {
            if (path.endsWith("/login")) {
                JSONObject form = new JSONObject(request.getBody().readUtf8());
                if (user.equals(form.getString("login"))
                        && "recette".equals(form.getString("password"))) {
                    return reply(200, "{\"success\":{\"token\":\"cle-test\"}}");
                }
                return reply(403, "{}");
            }
            if (!"cle-test".equals(request.getHeader("DOLAPIKEY"))) {
                return reply(401, "{}");
            }
            if (path.endsWith("/users/info")) {
                return reply(200, new JSONObject().put("login", user)
                        .toString());
            }
            if (path.endsWith("/setup/company")) {
                return reply(200, "{\"name\":\"Bois de test\"}");
            }
            if (path.endsWith("/warehouses")) {
                return reply(200, "[{\"id\":3,\"ref\":\"Camion\"}]");
            }
            if (path.endsWith("/products")) {
                return reply(200, "[{\"id\":7,\"ref\":\"PIN\","
                        + "\"label\":\"Planche sapin\",\"barcode\":\"1234\","
                        + "\"stock_warehouse\":{\"3\":{\"real\":8}}}]");
            }
            if (path.endsWith("/products/7/stock")) {
                return reply(200,
                        "{\"stock_warehouses\":{\"3\":{\"real\":8}}}");
            }
            if (path.endsWith("/stockmovements")) {
                if ("GET".equals(request.getMethod())) return reply(200, "[]");
                movement = new JSONObject(request.getBody().readUtf8());
                return reply(200, "17");
            }
            return reply(404, "{}");
        } catch (JSONException invalid) {
            return reply(400, "{}");
        }
    }
}
