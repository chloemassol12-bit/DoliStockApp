package fr.dolistocks.app.data.remote;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import fr.dolistocks.app.R;
import fr.dolistocks.app.data.demo.DemoStock.StockList;
import fr.dolistocks.app.data.demo.DemoStock;
import fr.dolistocks.app.data.local.MobileStore;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONObject;

/** Coordonne la file locale avec les mouvements confirmés par Dolibarr. */
public final class InventorySender {
    private InventorySender() {}

    /** Reçoit le résultat global de l’envoi des listes sélectionnées. */
    public interface Completion {
        /**
         * Signale la fin du traitement ou une interruption.
         *
         * @param error message d’interruption, ou {@code null} si chaque ligne
         *     possède un résultat
         */
        void finished(String error);
    }

    /**
     * Envoie les lignes sélectionnées dans leur ordre et publie les résultats
     * sur le thread principal.
     *
     * @param context contexte du compte connecté
     * @param session file d’inventaires et sélection courante
     * @param completion rappel de fin pour le compte actif, ignoré si un envoi
     *     est déjà en cours
     */
    public static void send(Context context, DemoStock session,
            Completion completion) {
        if (session.sending) return;
        String account = MobileStore.account(context);
        List<InventoryLine> lines = new ArrayList<>();
        MobileApi api;
        try {
            api = MobileApi.restore(context);
            JSONObject products = MobileStore.snapshot(context).getJSONObject(
                    "products");
            for (StockList list : session.selected) {
                if (!list.rejections.isEmpty()) {
                    completion
                            .finished(
                            "Corrigez les lignes rejetées avant l’envoi.");
                    return;
                }
                Integer warehouse = session.warehouses.get(list.warehouse);
                if (warehouse == null || list.lines.isEmpty()) {
                    completion.finished("Liste vide ou dépôt indisponible.");
                    return;
                }
                for (Map.Entry<String, Integer> entry : list.lines.entrySet()) {
                    String reference = entry.getKey();
                    JSONObject product = products.optJSONObject(reference);
                    int id = product == null ? 0 : product.optInt("id");
                    lines.add(new InventoryLine(list, reference,
                            entry.getValue(), warehouse, id));
                }
            }
        } catch (Exception invalid) {
            completion
                    .finished(
                    context.getString(R.string.send_catalog_unavailable));
            return;
        }

        session.sending = true;
        session.results.clear();
        Handler main = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            String failure = null;
            for (InventoryLine line : lines) {
                if (!account.equals(MobileStore.account(context))) break;
                String rejection = null;
                try {
                    if (line.product <= 0) {
                        rejection =
                                context.getString(R.string
                                        .send_unknown_reference);
                    } else {
                        StockMovement.apply(api::request, line);
                    }
                } catch (Exception error) {
                    String message = error.getMessage();
                    if (error instanceof DolibarrHttpException
                            && ((DolibarrHttpException) error)
                            .isValidationError()) {
                        rejection =
                                context.getString(R.string
                                        .send_invalid_movement);
                    } else {
                        failure = line.reference + " · "
                                + (error instanceof DolibarrHttpException
                                ? message : "Envoi non confirmé");
                        break;
                    }
                }
                String reason = rejection;
                main.post(() -> {
                    if (account.equals(MobileStore.account(context))) {
                        recordResult(session, line, reason);
                    }
                });
            }
            String error = failure;
            main.post(() -> {
                session.sending = false;
                session.selected.retainAll(session.queue);
                if (account.equals(MobileStore.account(context))) completion
                        .finished(error);
            });
        }).start();
    }

    /**
     * Enregistre le résultat d’une ligne dans la file locale.
     *
     * @param session session propriétaire de la liste
     * @param line ligne traitée
     * @param reason motif du rejet, ou {@code null} si la ligne est confirmée
     */
    static void recordResult(DemoStock session, InventoryLine line,
            String reason) {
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
        if (session.editing == list) {
            session.editing = null;
            session.draft = null;
        }
        session.persist();
    }
}
