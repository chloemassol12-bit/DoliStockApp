package fr.dolistocks.app.data.demo;

import android.content.Context;

import androidx.lifecycle.ViewModel;

import fr.dolistocks.app.data.local.InventoryFile;
import fr.dolistocks.app.data.local.MobileStore;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Conserve le catalogue, les brouillons et les listes à envoyer pendant la vie
 * de l’activité.
 */
public final class DemoStock extends ViewModel {
    /** Désignations des produits indexées par référence. */
    public final Map<String, String> catalog = new LinkedHashMap<>();


    /**
     * Regroupe les quantités comptées dans un seul dépôt selon le mode choisi à
     * la création.
     */
    public static final class StockList {
        /** Identifiant stable de la liste entre deux enregistrements. */
        public String uuid = UUID.randomUUID().toString();
        /** Motifs des rejets indexés par référence. */
        public final Map<String,String> rejections = new LinkedHashMap<>();
        /**
         * Identifiants des lignes utilisés pour rapprocher les mouvements lors
         * d’un nouvel envoi.
         */
        public final Map<String,String> lineIds = new LinkedHashMap<>();
        /** Libellé choisi pour la liste. */
        public final String label;
        /** Nom du dépôt de la liste. */
        public final String warehouse;
        /** Vrai si la quantité comptée représente le stock cible. */
        public final boolean replace;
        /** Quantités saisies par référence dans l’ordre de saisie. */
        public final Map<String, Integer> lines = new LinkedHashMap<>();

        /**
         * Crée une liste vide pour un dépôt.
         *
         * @param label libellé de la liste
         * @param warehouse dépôt auquel s’applique le comptage
         * @param replace vrai pour fixer le stock à la quantité comptée, faux
         *     pour l’incrémenter
         */
        public StockList(String label, String warehouse, boolean replace) {
            this.label = label;
            this.warehouse = warehouse;
            this.replace = replace;
        }

        /**
         * Compose le titre affiché dans la file.
         *
         * @return libellé de la liste suivi du dépôt
         */
        public String heading() {
            return label + " · " + warehouse;
        }
    }

    /** Listes en attente pour le compte actif. */
    public final List<StockList> queue = new ArrayList<>();
    /** Listes sélectionnées pour la prochaine action groupée. */
    public final Set<StockList> selected = new LinkedHashSet<>();
    /** Résultats du dernier envoi par liste et par référence. */
    public final Map<StockList, Map<String, String>> results =
            new LinkedHashMap<>();
    private final Map<String, Map<String, Integer>> warehouseStocks =
            new LinkedHashMap<>();
    /** Brouillon de saisie courant, éventuellement {@code null}. */
    public StockList draft;
    /** Liste d’origine lors d’une modification, éventuellement {@code null}. */
    public StockList editing;
    /** Libellé du dernier brouillon enregistré. */
    public String latestLabel;
    /** Nombre de références dans le dernier brouillon enregistré. */
    public int latestLines;

    /** Identifiants Dolibarr indexés par nom de dépôt. */
    public final Map<String,Integer> warehouses = new LinkedHashMap<>();
    /**
     * Références des produits indexées par référence normalisée ou code-barres.
     */
    public final Map<String,String> aliases = new LinkedHashMap<>();
    private InventoryFile inventoryFile;
    private String account;
    /** Vrai pendant le traitement d’un envoi. */
    public boolean sending;
    /**
     * Indique si la session est associée à un compte Dolibarr.
     *
     * @return vrai si un identifiant de compte est présent
     */
    public boolean real() { return account != null && !account.isEmpty(); }

    /**
     * Charge la file du compte actif lors d’un changement de compte et
     * actualise son catalogue.
     *
     * @param context contexte donnant accès aux données locales
     * @throws IllegalStateException si la file persistée est illisible
     */
    public void attach(Context context) {
        String current = MobileStore.account(context);
        if (!current.equals(account)) {
            account = current;
            warehouseStocks.clear();
            inventoryFile = new InventoryFile(context, current);
            String persisted = inventoryFile.read();
            selected.clear(); queue.clear(); results.clear();
            draft = null; editing = null; latestLabel = null;
            if (!real() && persisted == null) seedQueue();
            try {
                org.json.JSONArray lists = new org.json.JSONArray(
                        persisted == null ? "[]" : persisted);
                for (int i = 0; i < lists.length(); i++) {
                    org.json.JSONObject data = lists.getJSONObject(i);
                    StockList list = new StockList(data.getString("label"),
                            data.getString("warehouse"),
                            data.getBoolean("replace"));
                    list.uuid = data.getString("uuid");
                    org.json.JSONObject lines = data.getJSONObject("lines");
                    Iterator<String> keys = lines.keys();
                    while (keys.hasNext()) {
                        String key = keys.next();
                        list.lines.put(key, lines.getInt(key));
                        org.json.JSONObject errors = data.optJSONObject(
                                "rejections");
                        if (errors != null && errors.has(key)) list.rejections
                                .put(key, errors.getString(key));
                        list.lineIds.put(key, data.getJSONObject("ids")
                                .getString(key));
                    }
                    queue.add(list);
                }
            } catch (org.json.JSONException invalid)
                    { throw new IllegalStateException(invalid); }
        }
        if (!real()) {
            catalog.clear(); aliases.clear(); warehouses.clear();
            catalog.put("ART001", "Vis inox"); catalog.put("ART002", "Gants");
            return;
        }
        org.json.JSONObject snapshot = MobileStore.snapshot(context);
        org.json.JSONObject depots = snapshot.optJSONObject("warehouses");
        org.json.JSONObject products = snapshot.optJSONObject("products");
        warehouses.clear(); catalog.clear(); aliases.clear(); warehouseStocks
                .clear();
        if (depots == null || products == null) return;
        Iterator<String> names = depots.keys();
        while (names.hasNext()) {
            String name = names.next();
            warehouses.put(name, depots.optInt(name));
            warehouseStocks.put(name, new LinkedHashMap<>());
        }
        Iterator<String> refs = products.keys();
        while (refs.hasNext()) {
            String ref = refs.next();
            org.json.JSONObject product = products.optJSONObject(ref);
            catalog.put(ref, product.optString("label"));
            aliases.put(ref.toUpperCase(Locale.ROOT), ref);
            String barcode = product.optString("barcode");
            if (!barcode.isEmpty()) aliases.put(barcode.toUpperCase(
                    Locale.ROOT), ref);
            org.json.JSONObject levels = product.optJSONObject("levels");
            for (Map.Entry<String,Integer> depot : warehouses.entrySet()) {
                org.json.JSONObject level = levels == null ? null
                        : levels.optJSONObject(depot.getValue().toString());
                warehouseStocks.get(depot.getKey()).put(ref, level == null ? 0
                        : level.optInt("real"));
            }
        }
    }

    /**
     * Enregistre la file et attribue un UUID aux lignes qui en sont dépourvues.
     *
     * @throws IllegalStateException si la sauvegarde échoue
     */
    public void persist() {
        org.json.JSONArray data = new org.json.JSONArray();
        try {
            for (StockList list : queue) {
                for (String code : list.lines.keySet()) {
                    if (!list.lineIds.containsKey(code)) list.lineIds.put(code,
                            UUID.randomUUID().toString());
                }
                data.put(new org.json.JSONObject().put("uuid", list.uuid)
                        .put("label", list.label)
                        .put("warehouse", list.warehouse).put("replace",
                                list.replace)
                        .put("rejections", new org.json.JSONObject(
                                list.rejections))
                        .put("lines", new org.json.JSONObject(list.lines))
                                .put("ids", new org.json.JSONObject(
                                list.lineIds)));
            }
        } catch (org.json.JSONException invalid)
                { throw new IllegalStateException(invalid); }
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

    /**
     * Consulte les quantités disponibles dans le catalogue local.
     *
     * @param warehouse nom du dépôt
     * @return quantités par référence pour ce dépôt
     */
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

    /**
     * Commence une saisie à partir de l’en-tête fourni.
     *
     * @param header liste utilisée comme nouveau brouillon
     */
    public void start(StockList header) {
        editing = null;
        draft = header;
    }

    /**
     * Ouvre une copie modifiable des lignes et des rejets.
     *
     * @param original liste en attente à modifier
     */
    public void edit(StockList original) {
        start(new StockList(original.label, original.warehouse,
                original.replace));
        editing = original;
        draft.lines.putAll(original.lines);
        draft.rejections.putAll(original.rejections);
    }

    /**
     * Enregistre le brouillon dans la file et le rouvre pour la suite de la
     * saisie.
     *
     * @throws IllegalStateException si la file ne peut pas être enregistrée
     */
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
                // On conserve l’identifiant d’envoi si la ligne et son en-tête
                // sont inchangés.
                if (line.getValue().equals(editing.lines.get(line.getKey()))
                        && draft.replace == editing.replace
                        && draft.warehouse.equals(editing.warehouse)
                                && draft.label.equals(editing.label)
                        && editing.lineIds.containsKey(line.getKey())) {
                    draft.lineIds.put(line.getKey(), editing.lineIds.get(line
                            .getKey()));
                    if (editing.rejections.containsKey(line.getKey()))
                            draft.rejections.put(line.getKey(),
                            editing.rejections.get(line.getKey()));
                } else draft.rejections.remove(line.getKey());
            }
        }
        draft.rejections.keySet().retainAll(draft.lines.keySet());
        persist();
        edit(draft);
    }
}
