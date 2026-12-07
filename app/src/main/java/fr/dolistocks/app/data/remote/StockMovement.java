package fr.dolistocks.app.data.remote;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URLEncoder;

import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONTokener;

/** Applique un comptage au dépôt désigné et rapproche les reprises par UUID. */
final class StockMovement {
    private StockMovement() {}

    /** Accès JSON utilisé pour consulter ou créer un mouvement de stock. */
    interface DolibarrRequest {
        /**
         * Interroge une ressource de l’API Dolibarr.
         *
         * @param path chemin relatif à l’API
         * @param body corps JSON du POST, ou {@code null} pour un GET
         * @return réponse de l’API
         * @throws Exception si la requête échoue
         */
        String request(String path, JSONObject body) throws Exception;
    }

    /**
     * Rapproche la ligne par UUID puis applique l’écart au stock du dépôt si
     * nécessaire.
     *
     * @param api transport des requêtes Dolibarr
     * @param line comptage à appliquer
     * @throws Exception si le stock est illisible ou si le mouvement ne peut
     *     pas être confirmé
     */
    static void apply(DolibarrRequest api, InventoryLine line)
            throws Exception {
        // Si la réponse précédente a été perdue, retrouver le mouvement avant
        // toute écriture.
        String filter = URLEncoder.encode("(t.inventorycode:=:'" + line.uuid
                + "')", "UTF-8");
        JSONArray existing = new JSONArray(api
                .request("stockmovements?limit=1&sqlfilters=" + filter, null));
        if (existing.length() > 0) return;

        BigDecimal delta = BigDecimal.valueOf(line.quantity);
        // En remplacement, on envoie la différence entre le comptage et le
        // stock actuel du dépôt.
        if (line.list.replace) delta = delta.subtract(stockAt(api, line));
        if (delta.signum() == 0) return;

        JSONObject movement = new JSONObject()
                .put("product_id", line.product).put("warehouse_id",
                        line.warehouse)
                .put("qty", delta).put("movementcode", line.uuid)
                        .put("movementlabel", line.list.label);
        Object result = new JSONTokener(api.request("stockmovements", movement))
                .nextValue();
        if (Long.parseLong(String.valueOf(result)) <= 0) throw new IOException(
                "Mouvement non confirmé");
    }

    private static BigDecimal stockAt(DolibarrRequest api, InventoryLine line)
            throws Exception {
        JSONObject stock = new JSONObject(api.request("products/" + line.product
                + "/stock?selected_warehouse_id=" + line.warehouse, null));
        Object levels = stock.get("stock_warehouses");
        // Dolibarr sérialise une collection vide sous la forme [].
        if (levels instanceof JSONArray && ((JSONArray) levels).length() == 0)
                return BigDecimal.ZERO;
        JSONObject warehouses = stock.getJSONObject("stock_warehouses");
        String key = Integer.toString(line.warehouse);
        if (!warehouses.has(key)) return BigDecimal.ZERO;
        return new BigDecimal(warehouses.getJSONObject(key).get("real")
                .toString());
    }
}
