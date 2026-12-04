package fr.dolistocks.app.data.demo;

import androidx.lifecycle.ViewModel;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Données de démonstration partagées pendant la session, y compris après rotation. */
public final class DemoStock extends ViewModel {
    public final Map<String, String> catalog = new LinkedHashMap<>();


    public static final class StockList {
        public String uuid = java.util.UUID.randomUUID().toString();
        public final Map<String,String> rejections = new LinkedHashMap<>();
        public final Map<String,String> lineIds = new LinkedHashMap<>();
        public final String label;
        public final String warehouse;
        public final boolean replace;
        public final Map<String, Integer> lines = new LinkedHashMap<>();

        public StockList(String label, String warehouse, boolean replace) {
            this.label = label;
            this.warehouse = warehouse;
            this.replace = replace;
        }

        public String heading() {
            return label + " · " + warehouse;
        }
    }

    public final List<StockList> queue = new ArrayList<>();
    public final Set<StockList> selected = new LinkedHashSet<>();
    public final Map<StockList, Map<String, String>> results = new LinkedHashMap<>();
    private final Map<String, Map<String, Integer>> warehouseStocks = new LinkedHashMap<>();
    public StockList draft;
    public StockList editing;
    public String latestLabel;
    public int latestLines;

    public final Map<String,Integer> warehouses = new LinkedHashMap<>();
    public final Map<String,String> aliases = new LinkedHashMap<>();
    private fr.dolistocks.app.data.local.InventoryFile inventoryFile;
    private String account;
    public boolean sending;
    public boolean real() { return account != null && !account.isEmpty(); }

    public void attach(android.content.Context context) {
        String current = fr.dolistocks.app.data.local.MobileStore.account(context);
        if (!current.equals(account)) {
            account = current;
            warehouseStocks.clear();
            inventoryFile = new fr.dolistocks.app.data.local.InventoryFile(context, current);
            String persisted = inventoryFile.read();
            selected.clear(); queue.clear(); results.clear();
            draft = null; editing = null; latestLabel = null;
            if (!real() && persisted == null) seedQueue();
            try {
                org.json.JSONArray lists = new org.json.JSONArray(persisted == null ? "[]" : persisted);
                for (int i = 0; i < lists.length(); i++) {
                    org.json.JSONObject data = lists.getJSONObject(i);
                    StockList list = new StockList(data.getString("label"), data.getString("warehouse"), data.getBoolean("replace"));
                    list.uuid = data.getString("uuid");
                    org.json.JSONObject lines = data.getJSONObject("lines");
                    java.util.Iterator<String> keys = lines.keys();
                    while (keys.hasNext()) {
                        String key = keys.next();
                        list.lines.put(key, lines.getInt(key));
                        org.json.JSONObject errors = data.optJSONObject("rejections");
                        if (errors != null && errors.has(key)) list.rejections.put(key, errors.getString(key));
                        list.lineIds.put(key, data.getJSONObject("ids").getString(key));
                    }
                    queue.add(list);
                }
            } catch (org.json.JSONException invalid) { throw new IllegalStateException(invalid); }
        }
        if (!real()) {
            catalog.clear(); aliases.clear(); warehouses.clear();
            catalog.put("ART001", "Vis inox"); catalog.put("ART002", "Gants");
            return;
        }
        org.json.JSONObject snapshot = fr.dolistocks.app.data.local.MobileStore.snapshot(context);
        org.json.JSONObject depots = snapshot.optJSONObject("warehouses");
        org.json.JSONObject products = snapshot.optJSONObject("products");
        warehouses.clear(); catalog.clear(); aliases.clear(); warehouseStocks.clear();
        if (depots == null || products == null) return;
        java.util.Iterator<String> names = depots.keys();
        while (names.hasNext()) {
            String name = names.next();
            warehouses.put(name, depots.optInt(name));
            warehouseStocks.put(name, new LinkedHashMap<>());
        }
        java.util.Iterator<String> refs = products.keys();
        while (refs.hasNext()) {
            String ref = refs.next();
            org.json.JSONObject product = products.optJSONObject(ref);
            catalog.put(ref, product.optString("label"));
            aliases.put(ref.toUpperCase(java.util.Locale.ROOT), ref);
            String barcode = product.optString("barcode");
            if (!barcode.isEmpty()) aliases.put(barcode.toUpperCase(java.util.Locale.ROOT), ref);
            org.json.JSONObject levels = product.optJSONObject("levels");
            for (Map.Entry<String,Integer> depot : warehouses.entrySet()) {
                org.json.JSONObject level = levels == null ? null : levels.optJSONObject(depot.getValue().toString());
                warehouseStocks.get(depot.getKey()).put(ref, level == null ? 0 : level.optInt("real"));
            }
        }
    }

    public void persist() {
        org.json.JSONArray data = new org.json.JSONArray();
        try {
            for (StockList list : queue) {
                for (String code : list.lines.keySet()) {
                    if (!list.lineIds.containsKey(code)) list.lineIds.put(code, java.util.UUID.randomUUID().toString());
                }
                data.put(new org.json.JSONObject().put("uuid", list.uuid).put("label", list.label)
                        .put("warehouse", list.warehouse).put("replace", list.replace)
                        .put("rejections", new org.json.JSONObject(list.rejections))
                        .put("lines", new org.json.JSONObject(list.lines)).put("ids", new org.json.JSONObject(list.lineIds)));
            }
        } catch (org.json.JSONException invalid) { throw new IllegalStateException(invalid); }
        inventoryFile.write(data.toString());
    }

    private void seedQueue() {
        StockList first = new StockList("Liste 10/08/2026", "Rodez", false);
        first.lines.put("ART001", 8);
        first.lines.put("ART999", 1);
        StockList second = new StockList("Liste 22/08/2026", "Rodez", false);
        second.lines.put("ART002", 5);
        queue.add(first);
        queue.add(second);
    }

    public Map<String, Integer> stockAt(String warehouse) {
        Map<String, Integer> levels = warehouseStocks.get(warehouse);
        if (levels == null) {
            levels = new LinkedHashMap<>();
            if (real()) return levels;
            levels.put("ART001", 42);
            levels.put("ART002", 15);
            warehouseStocks.put(warehouse, levels);
        }
        return levels;
    }

    public void start(StockList header) {
        editing = null;
        draft = header;
    }

    public void edit(StockList original) {
        start(new StockList(original.label, original.warehouse, original.replace));
        editing = original;
        draft.lines.putAll(original.lines);
        draft.rejections.putAll(original.rejections);
    }

    public void saveDraft() {
        if (editing != null && queue.contains(editing)) {
            queue.set(queue.indexOf(editing), draft);
            selected.remove(editing);
        } else if (!queue.contains(draft)) {
            queue.add(draft);
        }
        latestLabel = draft.label;
        latestLines = draft.lines.size();
        if (editing != null) {
            draft.uuid = editing.uuid;
            for (Map.Entry<String,Integer> line : draft.lines.entrySet()) {
                if (line.getValue().equals(editing.lines.get(line.getKey())) && draft.replace == editing.replace
                        && draft.warehouse.equals(editing.warehouse) && draft.label.equals(editing.label)
                        && editing.lineIds.containsKey(line.getKey())) {
                    draft.lineIds.put(line.getKey(), editing.lineIds.get(line.getKey()));
                    if (editing.rejections.containsKey(line.getKey())) draft.rejections.put(line.getKey(), editing.rejections.get(line.getKey()));
                } else draft.rejections.remove(line.getKey());
            }
        }
        draft.rejections.keySet().retainAll(draft.lines.keySet());
        persist();
        edit(draft);
    }
}
