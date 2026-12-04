package fr.dolistocks.app.ui.login;

import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import javax.net.ssl.HttpsURLConnection;

final class CompanyApi {
    private CompanyApi() {}

    static String fetch(String base, String user, String password) throws Exception {
        JSONObject credentials = new JSONObject().put("login", user).put("password", password);
        String token = request(base + "/login", credentials, null).getJSONObject("success").getString("token");
        String name = request(base + "/setup/company", null, token).getString("name").trim();
        if (name.isEmpty()) throw new java.io.IOException("Missing company name");
        return name;
    }

    private static JSONObject request(String url, JSONObject body, String token) throws Exception {
        HttpsURLConnection connection = (HttpsURLConnection) new URL(url).openConnection();
        try {
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(10000);
            connection.setRequestProperty("Accept", "application/json");
            if (token != null) connection.setRequestProperty("DOLAPIKEY", token);
            if (body != null) {
                connection.setRequestMethod("POST");
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/json");
                try (OutputStream output = connection.getOutputStream()) {
                    output.write(body.toString().getBytes(StandardCharsets.UTF_8));
                }
            }
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                    connection.getInputStream(), StandardCharsets.UTF_8))) {
                StringBuilder json = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) json.append(line);
                return new JSONObject(json.toString());
            }
        } finally {
            connection.disconnect();
        }
    }
}
