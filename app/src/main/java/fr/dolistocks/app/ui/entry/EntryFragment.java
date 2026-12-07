package fr.dolistocks.app.ui.entry;

import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import fr.dolistocks.app.R;
import fr.dolistocks.app.data.demo.DemoStock.StockList;
import fr.dolistocks.app.ui.workflow.ArticlesFragment;
import fr.dolistocks.app.ui.workflow.WorkflowFragment;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Fragment de création et de modification d’une liste.
 * À la création, le magasinier choisit le dépôt et le mode de mise à jour. À la
 * modification,
 * le fragment affiche le mode choisi lors de la création.
 */
public final class EntryFragment extends WorkflowFragment {
    /** Argument du fragment indiquant la modification d’une liste existante. */
    public static final String EDIT_MODE = "edit_mode";

    /** Crée l’écran de saisie de l’en-tête d’une liste. */
    public EntryFragment() {
        super(R.layout.fragment_entry);
    }

    @Override
    public void onViewCreated(@NonNull View view,
            @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        Spinner warehouse = view.findViewById(R.id.entry_warehouse);
        List<String> choices = session.real()
                ? new ArrayList<>(session.warehouses.keySet())
                : Arrays.asList(getResources().getStringArray(R.array
                        .entry_warehouses));
        boolean edit = getArguments() != null && getArguments().getBoolean(
                EDIT_MODE);
        // On garde le dépôt de la liste parmi les choix, même s’il a disparu du
        // catalogue.
        if (edit && session.draft != null && !choices.contains(session.draft
                .warehouse)) {
            choices = new ArrayList<>(choices);
            choices.add(session.draft.warehouse);
        }
        warehouse.setAdapter(new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_dropdown_item, choices));
        view.findViewById(R.id.add_articles).setEnabled(!choices.isEmpty());
        view.findViewById(R.id.save_header).setEnabled(!choices.isEmpty());
        if (edit && (session.editing == null || session.draft == null)) {
            getParentFragmentManager().popBackStack();
            return;
        }
        if (edit) {
            view.findViewById(R.id.entry_mode).setVisibility(View.GONE);
            view.findViewById(R.id.entry_mode_label).setVisibility(View.GONE);
            view.findViewById(R.id.entry_mode_help).setVisibility(View.GONE);
            ((TextView) view.findViewById(R.id.entry_heading)).setText(R.string
                    .modify_heading);
            ((TextView) view.findViewById(R.id.add_articles)).setText(R.string
                    .modify_articles);
            view.findViewById(R.id.save_header).setVisibility(View.VISIBLE);
            if (savedInstanceState == null) {
                StockList draft = session.draft;
                ((EditText) view.findViewById(R.id.entry_label))
                        .setText(draft.label);
                ((RadioButton) view.findViewById(draft.replace
                        ? R.id.entry_replace : R.id.entry_add)).setChecked(
                        true);
                warehouse.setSelection(choices
                        .indexOf(draft.warehouse));
            }
        } else if (savedInstanceState == null && defaultDepot() > 0) {
            int index = defaultDepot() - 1;
            if (index < choices.size()) warehouse.setSelection(index);
        }
        RadioGroup modes = view.findViewById(R.id.entry_mode);
        TextView caption = view.findViewById(R.id.entry_mode_caption);
        modes.setOnCheckedChangeListener((group, id) -> showMode(caption, id));
        showMode(caption, modes.getCheckedRadioButtonId());
        view.findViewById(R.id.add_articles).setOnClickListener(button -> {
            updateDraft(view, edit);
            open(ArticlesFragment.class);
        });
        view.findViewById(R.id.save_header).setOnClickListener(button -> {
            updateDraft(view, true);
            session.saveDraft();
            getParentFragmentManager().popBackStack();
        });
    }

    private void showMode(TextView caption, int id) {
        caption.setText(getString(R.string.mode_caption,
                getString(id == R.id.entry_replace
                ? R.string.mode_replace : R.string.mode_add)));
    }

    private void updateDraft(View view, boolean edit) {
        EditText label = view.findViewById(R.id.entry_label);
        Spinner warehouse = view.findViewById(R.id.entry_warehouse);
        RadioButton replace = view.findViewById(R.id.entry_replace);
        StockList header = new StockList(label.getText().toString(),
                warehouse.getSelectedItem().toString(),
                edit ? session.editing.replace : replace.isChecked());
        if (edit) {
            header.lines.putAll(session.draft.lines);
            header.rejections.putAll(session.draft.rejections);
            session.draft = header;
        } else {
            session.start(header);
        }
    }
}
