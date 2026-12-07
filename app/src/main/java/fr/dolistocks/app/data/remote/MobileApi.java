package fr.dolistocks.app.data.remote;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import org.json.*;

public final class MobileApi {
    public static final String TEST_BASE = "http://doli-info.iut-rodez.fr/dolibarr2026-SAEGD2/htdocs/api/index.php";
    public final String base;
    private final String token;

    public MobileApi(String base, String token) {
        this.base = base;
        this.token = token;
    }

    public String request(String path, JSONObject body) throws Exception {
        URL url = new URL(base + "/" + path);
        if (!"https".equals(url.getProtocol()) && !TEST_BASE.equals(base)) throw new IOException("HTTPS requis");
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        try {
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(20000);
            connection.setRequestProperty("Accept", "application/json");
            if (token != null) connection.setRequestProperty("DOLAPIKEY", token);
            if (body != null) {
                byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
                connection.setRequestMethod("POST");
                connection.setDoOutput(true);
                connection.setFixedLengthStreamingMode(bytes.length);
                connection.setRequestProperty("Content-Type","application/json");
                try (OutputStream out = connection.getOutputStream()) { out.write(bytes); }
            }
            int status = connection.getResponseCode();
            if (status < 200 || status >= 300) throw new IOException("Dolibarr HTTP " + status);
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
                StringBuilder data = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) data.append(line);
                return data.toString();
            }
        } finally { connection.disconnect(); }
    }

    public JSONArray pages(String resource) throws Exception {
        JSONArray result = new JSONArray();
        for (int page = 0; ; page++) {
            String separator = resource.contains("?") ? "&" : "?";
            JSONArray batch = new JSONArray(request(resource + separator + "sortfield=t.rowid&sortorder=ASC&limit=100&page=" + page, null));
            for (int index = 0; index < batch.length(); index++) result.put(batch.getJSONObject(index));
            if (batch.length() < 100) return result;
        }
    }

    public static MobileApi authenticate(String base, String username, String password) throws Exception {
        if (username.trim().isEmpty() || password.isEmpty()) throw new IOException("Identifiants requis");
        JSONObject credentials = new JSONObject().put("login", username).put("password", password);
        String response = new MobileApi(base, null).request("login", credentials);
        JSONObject success = new JSONObject(response).getJSONObject("success");
        Object key = success.opt("token");
        if (!(key instanceof String) || ((String) key).trim().isEmpty()) {
            throw new IOException("Clé de session absente");
        }
        String token = (String) key;
        return new MobileApi(base, token);
    }

    public void remember(android.content.Context context) throws Exception {
        SessionKey.save(context, token);
    }

    public static MobileApi restore(android.content.Context context) throws Exception {
        String base = context.getSharedPreferences("tablet", 0).getString("api_base", "");
        return new MobileApi(base, SessionKey.read(context));
    }
}
