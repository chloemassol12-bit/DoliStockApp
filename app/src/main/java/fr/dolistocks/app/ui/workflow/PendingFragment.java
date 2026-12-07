package fr.dolistocks.app.ui.workflow;

import android.os.Bundle;
import android.view.View;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import fr.dolistocks.app.R;
import fr.dolistocks.app.data.demo.DemoStock.StockList;
import fr.dolistocks.app.data.demo.StockHistory;
import fr.dolistocks.app.data.remote.InventorySender;
import fr.dolistocks.app.ui.entry.EntryFragment;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Fragment des listes à envoyer.
 * Le magasinier sélectionne les listes à transmettre ou à supprimer. Il peut
 * aussi ouvrir
 * une liste en attente pour en modifier le contenu.
 */
public final class PendingFragment extends WorkflowFragment {
    /** Crée l’écran des listes à envoyer. */
    public PendingFragment() { super(R.layout.fragment_pending); }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        view.findViewById(R.id.select_all).setOnClickListener(button -> {
            session.selected.addAll(session.queue);
            render();
        });
        view.findViewById(R.id.edit_list).setOnClickListener(button -> {
            session.edit(session.selected.iterator().next());
            Bundle args = new Bundle();
            args.putBoolean(EntryFragment.EDIT_MODE, true);
            getParentFragmentManager().beginTransaction().setReorderingAllowed(
                    true)
                    .replace(R.id.page, EntryFragment.class,
                            args).addToBackStack(null).commit();
        });
        getChildFragmentManager().setFragmentResultListener(ConfirmationFragment
                .REQUEST,
                getViewLifecycleOwner(), (key, result) -> {
                    if (session.selected.isEmpty()) return;
                    if (result.getBoolean(ConfirmationFragment.DELETE)) {
                        session.queue.removeAll(session.selected);
                        session.persist();
                        session.selected.clear();
                        render();
                    } else if (online() && session.real()) {
                        InventorySender.send(requireContext()
                                .getApplicationContext(), session, error -> {
                            if (!isAdded() || getView() == null) return;
                            render();
                            if (error != null) Toast.makeText(requireContext(),
                                    getString(R.string.pending_send_error,
                                    error), Toast.LENGTH_LONG).show();
                            if (!session.results.isEmpty() && isResumed())
                                    open(ResultFragment.class);
                        });
                        updateActions();
                    } else if (online()) {
                        simulateSend();
                        open(ResultFragment.class);
                    }
                });
        view.findViewById(R.id.delete_lists).setOnClickListener(button ->
                confirm(true));
        view.findViewById(R.id.send_lists).setOnClickListener(button ->
                confirm(false));
        render();
        observeNetwork();
    }

    private void confirm(boolean delete) {
        if (session.selected.isEmpty() || getChildFragmentManager()
                .findFragmentByTag("confirm") != null) return;
        StringBuilder message = new StringBuilder(getString(delete
                ? R.string.delete_question : R.string.confirm_question));
        for (StockList list : session.selected) {
            message.append("\n\n").append(list.heading());
        }
        ConfirmationFragment.create(delete, message.toString())
                .show(getChildFragmentManager(), "confirm");
    }

    /**
     * Applique les comptages au stock de démonstration et conserve les rejets
     * dans la file.
     */
    private void simulateSend() {
        session.results.clear();
        long sentAt = System.currentTimeMillis();
        org.json.JSONArray history = new org.json.JSONArray();
        for (StockList list : session.selected) {
            Map<String, String> report = new LinkedHashMap<>();
            Map<String, Integer> levels = session.stockAt(list.warehouse);
            Iterator<Map.Entry<String, Integer>> lines = list.lines.entrySet()
                    .iterator();
            while (lines.hasNext()) {
                Map.Entry<String, Integer> line = lines.next();
                String reference = line.getKey();
                String summary = getString(R.string.line_format,
                        articleIdentity(reference), line.getValue()) + "\n";
                Integer before = levels.get(reference);
                if (before == null) {
                    list.rejections.put(reference,
                            getString(R.string.sent_error));
                    report.put(reference, summary
                            + getString(R.string.sent_error));
                    continue;
                }
                long after = list.replace ? line.getValue() : (long) before
                        + line.getValue();
                if (after > Integer.MAX_VALUE) {
                    list.rejections.put(reference,
                            getString(R.string.stock_limit));
                    report.put(reference, summary
                            + getString(R.string.stock_limit));
                    continue;
                }
                levels.put(reference, (int) after);
                report.put(reference, summary + getString(R.string.sent_ok)
                        + "\n"
                        + getString(R.string.stock_change, before, after));
                history.put(new org.json.JSONArray().put(sentAt).put(list.label)
                        .put(list.warehouse)
                        .put(line.getValue().intValue()).put(reference));
                lines.remove();
            }
            if (session.editing == list) {
                session.editing = null;
                session.draft = null;
            }
            session.results.put(list, report);
            if (list.lines.isEmpty()) session.queue.remove(list);
        }
        StockHistory.append(requireContext(), history);
        session.persist();
        session.selected.clear();
    }

    private void render() {
        LinearLayout rows = requireView().findViewById(R.id.queued);
        rows.removeAllViews();
        if (session.queue.isEmpty()) {
            TextView empty = new TextView(requireContext());
            empty.setText(R.string.empty_queue);
            rows.addView(empty);
        }
        for (StockList list : session.queue) {
            CheckBox check = (CheckBox) getLayoutInflater().inflate(R.layout
                    .row_select_list, rows, false);
            check.setText(listSummary(list));
            check.setChecked(session.selected.contains(list));
            check.setOnCheckedChangeListener((button, selected) -> {
                if (selected) session.selected.add(list);
                else session.selected.remove(list);
                updateActions();
            });
            rows.addView(check);
        }
        updateActions();
    }

    private String listSummary(StockList list) {
        StringBuilder summary = new StringBuilder(list.heading()).append('\n')
                .append(getResources().getQuantityString(R.plurals
                        .article_count,
                        list.lines.size(), list.lines.size()));
        for (Map.Entry<String, Integer> line : list.lines.entrySet()) {
            String reference = line.getKey();
            String article = articleIdentity(reference);
            summary.append('\n').append(getString(R.string.line_format, article,
                    line.getValue()));
        }
        if (!list.rejections.isEmpty()) summary.append("\n").append(getString(
                R.string.correct_rejections));
        return summary.toString();
    }

    private void updateActions() {
        View view = requireView();
        int count = session.selected.size();
        view.findViewById(R.id.select_all).setEnabled(count < session.queue
                .size());
        view.findViewById(R.id.edit_list).setEnabled(count == 1
                && !session.sending);
        view.findViewById(R.id.delete_lists).setEnabled(count > 0
                && !session.sending);
        TextView send = view.findViewById(R.id.send_lists);
        boolean needsCorrection = false;
        for (StockList list : session.selected) needsCorrection |= !list
                .rejections.isEmpty();
        send.setEnabled(online() && count > 0 && !session.sending
                && !needsCorrection);
        send.setText(online() ? getString(R.string.send_count, count)
                : getString(R.string.offline_send));
    }

    @Override
    protected void networkChanged(boolean connected) {
        ((TextView) requireView().findViewById(R.id.queue_title))
                .setText(connected
                ? R.string.queue_title : R.string.offline_queue);
        ((TextView) requireView().findViewById(R.id.queue_help))
                .setText(connected
                ? R.string.queue_help : R.string.offline_send);
        updateActions();
    }
}
