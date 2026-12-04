package fr.dolistocks.app.data.local;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.*;
import java.util.UUID;
import java.nio.charset.StandardCharsets;

public final class MobileStore {
    private MobileStore() {}
    public static String account(Context context) {
        return context.getSharedPreferences("tablet", 0).getString("account", "");
    }
    public static SharedPreferences file(Context context, String account) {
        String suffix = UUID.nameUUIDFromBytes(account.getBytes(StandardCharsets.UTF_8)).toString();
        return context.getSharedPreferences("inventory_" + suffix, 0);
    }
    public static JSONObject snapshot(Context context) {
        try {
            return new JSONObject(file(context, account(context)).getString("catalog", "{}"));
        } catch (JSONException failure) { throw new IllegalStateException(failure); }
    }
    public static JSONObject download(fr.dolistocks.app.data.remote.MobileApi api) throws Exception {
        JSONArray depots = api.pages("warehouses");
        JSONArray products = api.pages("products?includestockdata=1");
        JSONObject warehouses = new JSONObject();
        JSONObject catalog = new JSONObject();
        for (int i = 0; i < depots.length(); i++) {
            JSONObject depot = depots.getJSONObject(i);
            String name = depot.optString("ref", depot.optString("label"));
            warehouses.put(name + " (#" + depot.getInt("id") + ")", depot.getInt("id"));
        }
        for (int i = 0; i < products.length(); i++) {
            JSONObject item = products.getJSONObject(i);
            if (item.optInt("type") != 0) continue;
            JSONObject product = new JSONObject().put("label", item.getString("label"))
                    .put("id", item.getInt("id")).put("barcode", item.optString("barcode", ""));
            product.put("levels", item.optJSONObject("stock_warehouse"));
            catalog.put(item.getString("ref"), product);
        }
        return new JSONObject().put("warehouses", warehouses).put("products", catalog)
                .put("updated", System.currentTimeMillis());
    }
}
