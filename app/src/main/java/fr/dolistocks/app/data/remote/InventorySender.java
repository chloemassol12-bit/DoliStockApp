package fr.dolistocks.app.data.remote;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import fr.dolistocks.app.data.demo.DemoStock;
import fr.dolistocks.app.data.demo.DemoStock.StockList;
import fr.dolistocks.app.data.local.MobileStore;
import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONTokener;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class InventorySender {
    private InventorySender() {}

    public interface Completion { void finished(String error); }

    private static final class Line {
        final StockList list;
        final String reference;
        final String uuid;
        final int quantity;
        final int warehouse;
        final int product;

        Line(StockList list, String reference, int warehouse, int product) {
            this.list = list;
            this.reference = reference;
            this.quantity = list.lines.get(reference);
            this.uuid = UUID.fromString(list.lineIds.get(reference)).toString();
            this.warehouse = warehouse;
            this.product = product;
        }
    }

    public static void send(Context context, DemoStock session, Completion completion) {
        if (session.sending) return;
        String account = MobileStore.account(context);
        List<Line> lines = new ArrayList<>();
        MobileApi api;
        try {
            api = MobileApi.restore(context);
            JSONObject products = MobileStore.snapshot(context).getJSONObject("products");
            for (StockList list : session.selected) {
                if (!list.rejections.isEmpty()) {
                    completion.finished("Corrigez les lignes rejetées avant l’envoi.");
                    return;
                }
                Integer warehouse = session.warehouses.get(list.warehouse);
                if (warehouse == null || list.lines.isEmpty()) {
                    completion.finished("Liste vide ou dépôt indisponible.");
                    return;
                }
                for (String reference : list.lines.keySet()) {
                    JSONObject product = products.optJSONObject(reference);
                    int id = product == null ? 0 : product.optInt("id");
                    lines.add(new Line(list, reference, warehouse, id));
                }
            }
        } catch (Exception invalid) {
            completion.finished("Session ou catalogue indisponible. Synchronisez les données.");
            return;
        }

        session.sending = true;
        session.results.clear();
        Handler main = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            String failure = null;
            for (Line line : lines) {
                if (!account.equals(MobileStore.account(context))) break;
                String rejection = null;
                try {
                    if (line.product <= 0) rejection = "Référence absente du catalogue. Corrigez la ligne.";
                    else apply(api, line);
                } catch (Exception error) {
                    String message = error.getMessage();
                    if ("Dolibarr HTTP 400".equals(message) || "Dolibarr HTTP 422".equals(message)) {
                        rejection = "Mouvement refusé par Dolibarr. Vérifiez la ligne.";
                    } else {
                        failure = line.reference + " · " + (message != null && message.startsWith("Dolibarr HTTP")
                                ? message : "Envoi non confirmé");
                        break;
                    }
                }
                String reason = rejection;
                main.post(() -> {
                    if (!account.equals(MobileStore.account(context))) return;
                    StockList list = line.list;
                    Map<String, String> report = session.results.get(list);
                    if (report == null) {
                        report = new LinkedHashMap<>();
                        session.results.put(list, report);
                    }
                    report.put(line.reference, line.reference + " · " + line.quantity + "\n"
                            + (reason == null ? "Stock traité" : reason));
                    if (reason == null) list.lines.remove(line.reference);
                    else list.rejections.put(line.reference, reason);
                    if (list.lines.isEmpty()) session.queue.remove(list);
                    if (session.editing == list) { session.editing = null; session.draft = null; }
                    session.persist();
                });
            }
            String error = failure;
            main.post(() -> {
                session.sending = false;
                session.selected.retainAll(session.queue);
                if (account.equals(MobileStore.account(context))) completion.finished(error);
            });
        }).start();
    }

    private static void apply(MobileApi api, Line line) throws Exception {
        // Si la réponse précédente a été perdue, retrouver le mouvement avant toute écriture.
        String filter = android.net.Uri.encode("(t.inventorycode:=:'" + line.uuid + "')");
        JSONArray existing = new JSONArray(api.request("stockmovements?limit=1&sqlfilters=" + filter, null));
        if (existing.length() > 0) return;

        BigDecimal delta = BigDecimal.valueOf(line.quantity);
        if (line.list.replace) delta = delta.subtract(stockAt(api, line));
        if (delta.signum() == 0) return;

        JSONObject movement = new JSONObject()
                .put("product_id", line.product).put("warehouse_id", line.warehouse)
                .put("qty", delta).put("movementcode", line.uuid).put("movementlabel", line.list.label);
        Object result = new JSONTokener(api.request("stockmovements", movement)).nextValue();
        if (Long.parseLong(String.valueOf(result)) <= 0) throw new IOException("Mouvement non confirmé");
    }

    private static BigDecimal stockAt(MobileApi api, Line line) throws Exception {
        JSONObject stock = new JSONObject(api.request("products/" + line.product
                + "/stock?selected_warehouse_id=" + line.warehouse, null));
        Object levels = stock.get("stock_warehouses");
        // Dolibarr sérialise une collection vide sous la forme [].
        if (levels instanceof JSONArray && ((JSONArray) levels).length() == 0) return BigDecimal.ZERO;
        JSONObject warehouses = stock.getJSONObject("stock_warehouses");
        String key = Integer.toString(line.warehouse);
        if (!warehouses.has(key)) return BigDecimal.ZERO;
        return new BigDecimal(warehouses.getJSONObject(key).getString("real"));
    }
}
