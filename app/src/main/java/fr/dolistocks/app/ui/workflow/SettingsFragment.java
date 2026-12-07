package fr.dolistocks.app.ui.workflow;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.FragmentManager;

import fr.dolistocks.app.R;
import fr.dolistocks.app.data.local.MobileStore;
import fr.dolistocks.app.data.remote.SessionKey;
import fr.dolistocks.app.ui.login.LoginFragment;
import fr.dolistocks.app.ui.sync.SyncFragment;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;

/**
 * Fragment des paramètres du compte.
 * Le magasinier y choisit son dépôt par défaut et peut demander à changer
 * d’utilisateur.
 */
public final class SettingsFragment extends WorkflowFragment {
    /** Crée l’écran des paramètres du compte. */
    public SettingsFragment() { super(R.layout.fragment_settings); }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        if (session.real()) {
            SharedPreferences tablet = requireContext().getSharedPreferences(
                    "tablet", 0);
            String base = tablet.getString("api_base", "");
            String account = tablet.getString("account", "");
            String login = account.startsWith(base + "|")
                    ? account.substring(base.length() + 1) : "";
            ((TextView) view.findViewById(R.id.api_url)).setText(base);
            ((TextView) view.findViewById(R.id.account_name)).setText(login);
            long updated = MobileStore.snapshot(requireContext())
                    .optLong("updated");
            TextView summary = view.findViewById(R.id.sync_summary);
            if (updated > 0) summary.setText(getString(R.string.sync_date,
                    DateFormat.getDateTimeInstance().format(new Date(
                            updated))));
            else summary.setText(R.string.not_synced);
        }
        Spinner depot = view.findViewById(R.id.default_depot);
        List<String> choices = new ArrayList<>();
        choices.add(getString(R.string.no_depot));
        choices.addAll(session.real() ? session.warehouses.keySet()
                : Arrays.asList(getResources().getStringArray(R.array
                .entry_warehouses)));
        ArrayAdapter<String> adapter = new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_item, choices);
        adapter.setDropDownViewResource(android.R.layout
                .simple_spinner_dropdown_item);
        depot.setAdapter(adapter);
        int saved = defaultDepot();
        depot.setSelection(saved < choices.size() ? saved : 0);
        depot.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener()
                {
            public void onNothingSelected(AdapterView<?> parent) {}
            public void onItemSelected(AdapterView<?> parent, View item,
                    int position, long id) {
                if (session.real()) {
                    Integer warehouseId = session.warehouses.get(choices
                            .get(position));
                    accountPreferences().edit().putInt("default_warehouse_id",
                            warehouseId == null ? 0 : warehouseId).apply();
                } else {
                    requireContext().getSharedPreferences("tablet", 0).edit()
                            .putInt("default_depot", position).apply();
                }
            }
        });

        view.findViewById(R.id.change_account).setOnClickListener(button ->
                new AlertDialog.Builder(requireContext())
                .setTitle(R.string.change_account)
                .setMessage(R.string.confirm_account)
                .setNegativeButton(R.string.cancel_send, null)
                .setPositiveButton(R.string.change_account, (dialog, which) -> {
            session.selected.clear();
            SessionKey.clear(requireContext());
            host().setManualOffline(false);
            requireContext().getSharedPreferences("tablet", 0).edit()
                    .remove("api_base").remove("company").remove("account")
                    .remove("initialized").apply();
            FragmentManager manager = getParentFragmentManager();
            manager.popBackStackImmediate(null,
                    FragmentManager.POP_BACK_STACK_INCLUSIVE);
            manager.beginTransaction().replace(R.id.page, LoginFragment.class,
                    null).commit();
        }).show());
        observeNetwork();
    }

    @Override
    protected void networkChanged(boolean connected) {
        for (int id : new int[]{R.id.account_label, R.id.account_name,
                R.id.key_label,
                R.id.masked_key}) {
            requireView().findViewById(id).setVisibility(connected
                    ? View.VISIBLE : View.GONE);
        }
    }
}
