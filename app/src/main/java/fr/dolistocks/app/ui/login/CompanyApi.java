package fr.dolistocks.app.ui.login;

import fr.dolistocks.app.data.remote.DolibarrHttpException;
import fr.dolistocks.app.data.remote.MobileApi;

import org.json.JSONObject;

/** Identité et société accessibles à l’utilisateur authentifié. */
final class CompanyApi {
    final MobileApi api;
    final String name;
    final String login;

    private CompanyApi(MobileApi api, String name, String login) {
        this.api = api;
        this.name = name;
        this.login = login;
    }

    /**
     * Authentifie l’utilisateur et recherche le nom de sa société.
     *
     * @param base URL de base de l’API
     * @param user identifiant Dolibarr
     * @param secret mot de passe de l’utilisateur
     * @return identité et client authentifié, avec repli sur le login si le
     *     profil est interdit
     * @throws Exception si la connexion ou la lecture des métadonnées échoue
     */
    static CompanyApi fetch(String base, String user, String secret)
            throws Exception {
        MobileApi api = MobileApi.authenticate(base, user, secret);
        String login = readOptionalField(api, "users/info", "login", user);
        String name = readOptionalField(api, "setup/company", "name", login);
        return new CompanyApi(api, name, login);
    }

    /**
     * Un profil facultatif peut être interdit à un utilisateur déjà
     * authentifié.
     */
    private static String readOptionalField(MobileApi api, String path,
            String field, String fallback)
            throws Exception {
        try {
            return new JSONObject(api.request(path, null)).getString(field);
        } catch (DolibarrHttpException error) {
            if (error.getStatus() == 403) return fallback;
            throw error;
        }
    }
}
