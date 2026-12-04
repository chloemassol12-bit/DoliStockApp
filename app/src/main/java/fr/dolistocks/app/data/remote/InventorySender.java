package fr.dolistocks.app.data.remote;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import fr.dolistocks.app.data.demo.DemoStock;
import fr.dolistocks.app.data.demo.DemoStock.StockList;
import fr.dolistocks.app.data.local.MobileStore;
import org.json.*;
import java.util.*;

public final class InventorySender {
    private InventorySender() {}

    public interface Completion { void finished(String error); }

    public static void send(Context context, DemoStock session, Completion completion) {
        if (session.sending) return;
        String account = MobileStore.account(context);
        Map<StockList,List<JSONObject>> batches = new LinkedHashMap<>();
        try {
            for (StockList list : session.selected) {
                if (!list.rejections.isEmpty()) throw new JSONException("Corrigez les lignes rejetées avant l’envoi.");
                Integer warehouse = session.warehouses.get(list.warehouse);
                if (warehouse == null || list.lines.isEmpty()) throw new JSONException("Liste vide ou dépôt indisponible");
                List<JSONObject> payloads = new ArrayList<>();
                batches.put(list, payloads);
                JSONArray lines = null;
                for (Map.Entry<String,Integer> line : list.lines.entrySet()) {
                    if (lines == null || lines.length() == 100) {
                        lines = new JSONArray();
                        payloads.add(new JSONObject().put("uuid", list.uuid).put("libelle", list.label)
                                .put("entrepotId", warehouse).put("mode", list.replace ? "REMPLACEMENT" : "AJOUT")
                                .put("lignes", lines));
                    }
                    lines.put(new JSONObject().put("uuid", list.lineIds.get(line.getKey()))
                            .put("code", line.getKey()).put("qte", line.getValue()));
                }
            }
        } catch (JSONException invalid) { completion.finished(invalid.getMessage()); return; }
        session.sending = true;
        session.results.clear();
        Handler main = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            String failure = null;
            try {
                MobileApi api = MobileApi.restore(context);
                for (Map.Entry<StockList,List<JSONObject>> entry : batches.entrySet()) {
                    for (JSONObject batch : entry.getValue()) {
                        JSONArray response = new JSONArray(api.request("dolistock/inventaires", batch));
                        JSONArray sent = batch.getJSONArray("lignes");
                        Map<String,JSONObject> byId = new HashMap<>();
                        for (int i = 0; i < response.length(); i++) {
                            JSONObject item = response.getJSONObject(i);
                            String status = item.getString("status");
                            if (!status.equals("ok") && !status.equals("error")) throw new JSONException("Résultat inconnu");
                            if (byId.put(item.getString("uuid"), item) != null) throw new JSONException("UUID répété");
                        }
                        if (byId.size() != sent.length()) throw new JSONException("Réponse incomplète");
                        Map<String,String> rejected = new LinkedHashMap<>();
                        Map<String,String> report = new LinkedHashMap<>();
                        for (int i = 0; i < sent.length(); i++) {
                            JSONObject line = sent.getJSONObject(i);
                            JSONObject item = byId.get(line.getString("uuid"));
                            if (item == null) throw new JSONException("UUID absent");
                            if ("error".equals(item.getString("status"))) rejected.put(line.getString("code"), item.getString("reason"));
                            report.put(line.getString("code"), line.getString("code") + " · " + line.getInt("qte")
                                    + "\n" + (item.getString("status").equals("ok") ? "Stock traité" : item.getString("reason")));
                        }
                        main.post(() -> {
                            if (!account.equals(MobileStore.account(context))) return;
                            StockList list = entry.getKey();
                            Map<String,String> previous = session.results.get(list);
                            if (previous == null) session.results.put(list, report);
                            else previous.putAll(report);
                            for (String code : report.keySet()) {
                                if (rejected.containsKey(code)) list.rejections.put(code, rejected.get(code));
                                else list.lines.remove(code);
                            }
                            if (list.lines.isEmpty()) session.queue.remove(list);
                            if (session.editing == list) { session.editing = null; session.draft = null; }
                            session.persist();
                        });
                    }
                }
            } catch (Exception failed) {
                failure = failed instanceof java.io.IOException && failed.getMessage() != null
                        && failed.getMessage().startsWith("Dolibarr HTTP") ? failed.getMessage() : "Envoi non confirmé";
            }
            String error = failure;
            main.post(() -> {
                session.sending = false;
                session.selected.retainAll(session.queue);
                if (account.equals(MobileStore.account(context))) completion.finished(error);
            });
        }).start();
    }
}
