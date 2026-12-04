package fr.dolistocks.app.data.demo;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONException;

public final class StockHistory {
    private StockHistory() {}

    private static SharedPreferences preferences(Context context) {
        return context.getSharedPreferences("history", 0);
    }

    private static String account(Context context) {
        return context.getSharedPreferences("tablet", 0).getString("account", "demo");
    }

    public static JSONArray read(Context context) {
        try {
            return new JSONArray(preferences(context).getString(account(context), "[]"));
        } catch (JSONException invalid) {
            throw new IllegalStateException(invalid);
        }
    }

    public static void append(Context context, JSONArray batch) {
        JSONArray history = read(context);
        for (int index = 0; index < batch.length(); index++) history.put(batch.optJSONArray(index));
        preferences(context).edit().putString(account(context), history.toString()).apply();
    }
}
