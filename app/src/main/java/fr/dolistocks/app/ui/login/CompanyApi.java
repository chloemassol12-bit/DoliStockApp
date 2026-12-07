package fr.dolistocks.app.ui.login;

import fr.dolistocks.app.data.remote.MobileApi;
import org.json.JSONObject;

final class CompanyApi {
    final MobileApi api;
    final String name;
    final String login;

    private CompanyApi(MobileApi api, String name, String login) {
        this.api = api;
        this.name = name;
        this.login = login;
    }

    static CompanyApi fetch(String base, String user, String secret) throws Exception {
        MobileApi api = MobileApi.authenticate(base, user, secret);
        String login;
        try {
            login = new JSONObject(api.request("users/info", null)).getString("login");
        } catch (java.io.IOException denied) {
            if (!"Dolibarr HTTP 403".equals(denied.getMessage())) throw denied;
            // Dolibarr a déjà authentifié cet identifiant, même sans droit de lecture du profil.
            login = user;
        }
        String name;
        try {
            name = new JSONObject(api.request("setup/company", null)).getString("name");
        } catch (java.io.IOException denied) {
            if (!"Dolibarr HTTP 403".equals(denied.getMessage())) throw denied;
            name = login;
        }
        return new CompanyApi(api, name, login);
    }
}
