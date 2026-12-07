package fr.dolistocks.app.data.demo;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;

/** Conserve l’historique local des comptages par compte. */
public final class StockHistory {
    private StockHistory() {}

    private static SharedPreferences preferences(Context context) {
        return context.getSharedPreferences("history", 0);
    }

    private static String account(Context context) {
        return context.getSharedPreferences("tablet", 0).getString("account",
                "demo");
    }

    /**
     * Lit l’historique du compte actif.
     *
     * @param context contexte de l’application
     * @return entrées enregistrées, ou tableau vide au premier accès
     * @throws IllegalStateException si le JSON enregistré est invalide
     */
    public static JSONArray read(Context context) {
        try {
            return new JSONArray(preferences(context).getString(account(
                    context), "[]"));
        } catch (JSONException invalid) {
            throw new IllegalStateException(invalid);
        }
    }

    /**
     * Ajoute les entrées à la suite de l’historique du compte actif.
     *
     * @param context contexte de l’application
     * @param batch entrées à ajouter dans leur ordre d’origine
     */
    public static void append(Context context, JSONArray batch) {
        JSONArray history = read(context);
        for (int index = 0; index < batch.length(); index++) history.put(batch
                .optJSONArray(index));
        preferences(context).edit().putString(account(context),
                history.toString()).apply();
    }
}
