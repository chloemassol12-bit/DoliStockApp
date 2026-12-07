package fr.dolistocks.app.data.local;

import android.content.Context;
import android.content.SharedPreferences;

import fr.dolistocks.app.data.remote.MobileApi;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import org.json.*;

/** Gère le catalogue local des produits et des dépôts de chaque compte. */
public final class MobileStore {
    private MobileStore() {}
    /**
     * Lit l’identité du compte actif.
     *
     * @param context contexte de l’application
     * @return identifiant du compte, ou chaîne vide en l’absence de compte
     */
    public static String account(Context context) {
        return context.getSharedPreferences("tablet", 0).getString("account",
                "");
    }
    /**
     * Ouvre les préférences privées d’un inventaire.
     *
     * @param context contexte de l’application
     * @param account identifiant du compte
     * @return préférences associées à ce compte
     */
    public static SharedPreferences file(Context context, String account) {
        String suffix = UUID.nameUUIDFromBytes(account.getBytes(StandardCharsets
                .UTF_8)).toString();
        return context.getSharedPreferences("inventory_" + suffix, 0);
    }
    /**
     * Lit le dernier catalogue enregistré du compte actif.
     *
     * @param context contexte de l’application
     * @return catalogue JSON, vide avant la première synchronisation
     * @throws IllegalStateException si le catalogue enregistré est invalide
     */
    public static JSONObject snapshot(Context context) {
        try {
            return new JSONObject(file(context, account(context)).getString(
                    "catalog", "{}"));
        } catch (JSONException failure) { throw new IllegalStateException(
                failure); }
    }
    /**
     * Télécharge les dépôts et les produits stockables avec leurs niveaux de
     * stock.
     *
     * @param api client Dolibarr authentifié
     * @return catalogue horodaté prêt à enregistrer
     * @throws Exception si la lecture de l’API ou le décodage du catalogue
     *     échoue
     */
    public static JSONObject download(MobileApi api) throws Exception {
        JSONArray depots = api.pages("warehouses");
        JSONArray products = api.pages("products?includestockdata=1");
        JSONObject warehouses = new JSONObject();
        JSONObject catalog = new JSONObject();
        for (int i = 0; i < depots.length(); i++) {
            JSONObject depot = depots.getJSONObject(i);
            String name = depot.optString("ref", depot.optString("label"));
            warehouses.put(name + " (#" + depot.getInt("id") + ")",
                    depot.getInt("id"));
        }
        for (int i = 0; i < products.length(); i++) {
            JSONObject item = products.getJSONObject(i);
            if (item.optInt("type") != 0) continue;
            JSONObject product = new JSONObject().put("label",
                    item.getString("label"))
                    .put("id", item.getInt("id")).put("barcode",
                            item.optString("barcode", ""));
            product.put("levels", item.optJSONObject("stock_warehouse"));
            catalog.put(item.getString("ref"), product);
        }
        return new JSONObject().put("warehouses", warehouses).put("products",
                catalog)
                .put("updated", System.currentTimeMillis());
    }
}
