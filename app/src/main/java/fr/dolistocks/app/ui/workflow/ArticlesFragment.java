package fr.dolistocks.app.ui.workflow;

import android.app.AlertDialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import fr.dolistocks.app.R;
import fr.dolistocks.app.data.demo.DemoStock;
import fr.dolistocks.app.ui.entry.EntryFragment;

import java.util.Locale;
import java.util.Map;

/**
 * Fragment de saisie des articles.
 * Le magasinier sélectionne un article et saisit sa quantité. Si la référence
 * figure déjà
 * dans la liste, la vue affiche la quantité enregistrée pour permettre sa
 * correction.
 */
public final class ArticlesFragment extends WorkflowFragment {
    /** Dernière référence affichée dans la zone de saisie. */
    private String previousReference = "";

    /** Crée l’écran de saisie des articles. */
    public ArticlesFragment() { super(R.layout.fragment_articles); }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        if (session.draft == null) {
            open(EntryFragment.class);
            return;
        }
        TextView heading = view.findViewById(R.id.draft_heading);
        heading.setText(getString(R.string.mode_caption,
                getString(session.draft.replace
                ? R.string.mode_replace : R.string.mode_add)) + "\n"
                        + session.draft.heading());
        ((Button) view.findViewById(R.id.add_line)).setText(session.draft
                .replace
                ? R.string.replace_line : R.string.add_line);
        view.findViewById(R.id.catalog).setOnClickListener(button -> {
            String[] keys = session.catalog.keySet().toArray(new String[0]);
            String[] labels = new String[keys.length];
            for (int index = 0; index < keys.length; index++) labels[index] =
                    articleIdentity(keys[index]);
            new AlertDialog.Builder(requireContext()).setTitle(R.string
                    .catalog_access)
                    .setItems(labels, (dialog, index) -> pick(keys[index]))
                            .show();
        });
        bindQuantityButtons(view, this::reference);
        EditText reference = view.findViewById(R.id.reference);
        EditText amount = view.findViewById(R.id.quantity);
        // On actualise l’aperçu quand la référence ou la quantité change.
        TextWatcher update = new TextWatcher() {
            public void beforeTextChanged(CharSequence text, int start,
                    int count, int after) {}
            public void onTextChanged(CharSequence text, int start, int before,
                    int count) { updatePreview(); }
            public void afterTextChanged(Editable text) {}
        };
        reference.addTextChangedListener(update);
        amount.addTextChangedListener(update);
        view.findViewById(R.id.add_line).setOnClickListener(button ->
                addLine());
        view.findViewById(R.id.save_list).setOnClickListener(button -> {
            if (session.draft.lines.isEmpty()) {
                Toast.makeText(requireContext(), R.string.empty_list,
                        Toast.LENGTH_SHORT).show();
                return;
            }
            session.saveDraft();
            open(PendingFragment.class);
        });
        renderLines();
        observeNetwork();
    }

    private void pick(String reference) {
        previousReference = "";
        ((EditText) requireView().findViewById(R.id.reference))
                .setText(reference);
        requireView().findViewById(R.id.quantity).requestFocus();
    }

    private String reference() {
        EditText input = requireView().findViewById(R.id.reference);
        String key = input.getText().toString().trim().toUpperCase(Locale.ROOT);
        String ref = session.aliases.get(key);
        return ref == null ? key : ref;
    }

    private void updatePreview() {
        View root = requireView();
        TextView details = root.findViewById(R.id.article_details);
        String key = reference();
        Integer saved = session.draft.lines.get(key);
        // On reprend la quantité enregistrée seulement quand le magasinier
        // change d’article.
        if (!key.equals(previousReference)) {
            boolean leavingSavedLine = session.draft.lines.containsKey(
                    previousReference);
            previousReference = key;
            EditText quantity = root.findViewById(R.id.quantity);
            if (saved != null) quantity.setText(String.valueOf(saved));
            else if (leavingSavedLine) quantity.setText("");
        }
        boolean known = session.catalog.containsKey(key);
        int value = parsedQuantity(root.findViewById(R.id.quantity));
        boolean valid = value >= minimumQuantity() && !key.isEmpty()
                && (!online() || known);
        LinearLayout matches = root.findViewById(R.id.matches);
        matches.removeAllViews();
        String preview = "";
        if (online() && known) {
            Integer before = session.stockAt(session.draft.warehouse).get(key);
            if (before == null) before = 0;
            preview = getString(R.string.stock_format, key, session.catalog
                    .get(key), before);
            if (value >= minimumQuantity()) {
                long after = session.draft.replace ? value : (long) before
                        + value;
                valid = after <= Integer.MAX_VALUE;
                preview += "\n" + (valid ? getString(R.string.projected_stock,
                        after)
                        : getString(R.string.stock_limit));
            }
        } else if (online() && key.length() >= 3 && !showMatches(key)) {
            preview = getString(R.string.no_match);
        }
        if (saved != null) preview += (preview.isEmpty() ? "" : "\n")
                + getString(R.string.existing_line, saved);
        details.setVisibility(preview.isEmpty() ? View.GONE : View.VISIBLE);
        if (!preview.contentEquals(details.getText())) details.setText(preview);
        root.findViewById(R.id.add_line).setEnabled(valid);
    }

    /**
     * Affiche un bouton pour chaque article dont la référence ou la désignation
     * contient le texte saisi.
     *
     * @param query texte recherché, déjà converti en majuscules
     * @return vrai si au moins un article est proposé
     */
    private boolean showMatches(String query) {
        LinearLayout matches = requireView().findViewById(R.id.matches);
        for (Map.Entry<String, String> article : session.catalog.entrySet()) {
            String key = article.getKey();
            String name = article.getValue();
            if (!key.toUpperCase(Locale.ROOT).contains(query)
                    && !name.toUpperCase(Locale.ROOT).contains(query)) continue;
            Button choice = new Button(requireContext());
            choice.setText(getString(R.string.stock_format, key, name,
                    session.stockAt(session.draft.warehouse).get(key)));
            choice.setOnClickListener(button -> pick(key));
            matches.addView(choice);
        }
        return matches.getChildCount() > 0;
    }

    private interface ReferenceSource {
        String current();
    }

    private int maximumQuantity(String key) {
        Integer stock = online() && !session.draft.replace
                ? session.stockAt(session.draft.warehouse).get(key) : null;
        return stock == null ? Integer.MAX_VALUE : Integer.MAX_VALUE - stock;
    }

    private void bindQuantityButtons(View editor, ReferenceSource reference) {
        EditText amount = editor.findViewById(R.id.quantity);
        editor.findViewById(R.id.decrease_quantity).setOnClickListener(button ->
                {
            int value = parsedQuantity(amount);
            if (value > minimumQuantity()) amount.setText(String
                    .valueOf(value - 1));
        });
        editor.findViewById(R.id.increase_quantity).setOnClickListener(button ->
                {
            int value = parsedQuantity(amount);
            value = Math.max(0, value);
            if (value < maximumQuantity(reference.current())) amount
                    .setText(String.valueOf(value + 1));
        });
    }

    private int minimumQuantity() {
        return session.draft.replace ? 0 : 1;
    }

    /**
     * Lit la quantité saisie dans la zone de texte.
     *
     * @param input zone de saisie de la quantité
     * @return entier positif ou nul, ou -1 si la saisie est vide, négative ou
     *     hors limites
     */
    private int parsedQuantity(EditText input) {
        try {
            int value = Integer.parseInt(input.getText().toString());
            if (value >= 0) return value;
        } catch (NumberFormatException ignored) {
            // Une saisie vide ou trop grande reste modifiable.
        }
        return -1;
    }

    private int quantity(EditText input) {
        int value = parsedQuantity(input);
        if (value < minimumQuantity()) input.setError(getString(session.draft
                .replace ? R.string.invalid_count : R.string.invalid_qty));
        return value;
    }

    private void addLine() {
        EditText input = requireView().findViewById(R.id.reference);
        String key = reference();
        if (key.isEmpty() || (online() && !session.catalog.containsKey(key))) {
            input.setError(getString(key.isEmpty() ? R.string.required_ref
                    : R.string.unknown_ref));
            return;
        }
        EditText amount = requireView().findViewById(R.id.quantity);
        int value = quantity(amount);
        if (value < minimumQuantity()) return;
        session.draft.lines.put(key, value);
        input.setText("");
        amount.setText("");
        input.requestFocus();
        renderLines();
    }

    private void renderLines() {
        LinearLayout rows = requireView().findViewById(R.id.lines);
        requireView().findViewById(R.id.save_list).setEnabled(!session.draft
                .lines.isEmpty());
        rows.removeAllViews();
        for (Map.Entry<String, Integer> line : session.draft.lines.entrySet()) {
            Button edit = new Button(requireContext());
            edit.setAllCaps(false);
            edit.setText(getString(R.string.line_format, articleIdentity(line
                    .getKey()), line.getValue()));
            if (session.draft.rejections.containsKey(line.getKey()))
                    edit.append("\n" + session.draft.rejections.get(line
                    .getKey()));
            edit.setOnClickListener(button -> editQuantity(line.getKey()));
            rows.addView(edit);
        }
    }

    private void editQuantity(String key) {
        View editor = getLayoutInflater().inflate(R.layout.quantity_editor,
                (ViewGroup) requireView(), false);
        bindQuantityButtons(editor, () -> key);
        EditText amount = editor.findViewById(R.id.quantity);
        amount.setText(String.valueOf(session.draft.lines.get(key)));
        EditText correctedCode = new EditText(requireContext());
        boolean rejected = session.draft.rejections.containsKey(key);
        LinearLayout form = new LinearLayout(requireContext());
        form.setOrientation(LinearLayout.VERTICAL);
        if (rejected) {
            TextView reason = new TextView(requireContext());
            reason.setText(session.draft.rejections.get(key));
            form.addView(reason);
            correctedCode.setSingleLine(true);
            correctedCode.setHint(R.string.reference_label);
            correctedCode.setText(key);
            form.addView(correctedCode);
        }
        form.addView(editor);
        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle(R.string.edit_quantity)
                .setView(form).setPositiveButton(R.string.save, null)
                .setNegativeButton(R.string.cancel_send, null)
                .setNeutralButton(R.string.remove, (current, which) -> {
                    if (session.draft.lines.size() == 1) {
                        new AlertDialog.Builder(requireContext()).setMessage(
                                R.string.empty_question)
                                .setPositiveButton(R.string.keep_list, (d, w) ->
                                        {
                                    session.draft.lines.clear();
                                    session.saveDraft();
                                    open(PendingFragment.class);
                                }).setNegativeButton(R.string.discard_list,
                                        (d, w) -> {
                                    session.queue.remove(session.editing);
                                    session.persist();
                                    session.selected.remove(session.editing);
                                    session.editing = null;
                                    session.draft = null;
                                    open(PendingFragment.class);
                                }).show();
                    } else {
                        session.draft.lines.remove(key);
                        renderLines();
                        updatePreview();
                    }
                }).create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(
                button -> {
            int value = quantity(amount);
            String code = key;
            if (rejected) {
                String typed = correctedCode.getText().toString().trim()
                        .toUpperCase(Locale.ROOT);
                String canonical = session.aliases.get(typed);
                code = canonical == null ? typed : canonical;
                if (code.isEmpty() || (online() && !session.catalog.containsKey(
                        code))) {
                    correctedCode.setError(getString(R.string.unknown_ref));
                    return;
                }
                if (!code.equals(key) && session.draft.lines.containsKey(code))
                        {
                    correctedCode.setError(getString(R.string
                            .duplicate_reference));
                    return;
                }
            }
            if (value > maximumQuantity(code)) {
                amount.setError(getString(R.string.stock_limit));
                return;
            }
            if (value >= minimumQuantity()) {
                if (!code.equals(key)) session.draft.lines.remove(key);
                if (!code.equals(key) || !Integer.valueOf(value)
                        .equals(session.draft.lines.get(key)))
                        session.draft.rejections.remove(key);
                session.draft.lines.put(code, value);
                renderLines();
                dialog.dismiss();
            }
        });
    }

    @Override
    protected void networkChanged(boolean connected) {
        View root = requireView();
        root.findViewById(R.id.catalog).setVisibility(connected ? View.GONE
                : View.VISIBLE);
        ((TextView) root.findViewById(R.id.article_title)).setText(connected
                ? R.string.article_title : R.string.offline_entry);
        ((TextView) root.findViewById(R.id.stock_note)).setText(connected
                ? R.string.stock_note : R.string.offline_stock);
        ((TextView) root.findViewById(R.id.reference_label)).setText(connected
                ? R.string.search_label : R.string.reference_label);
        ((EditText) root.findViewById(R.id.reference)).setHint(connected
                ? R.string.unified_hint : R.string.reference);
        updatePreview();
    }
}
