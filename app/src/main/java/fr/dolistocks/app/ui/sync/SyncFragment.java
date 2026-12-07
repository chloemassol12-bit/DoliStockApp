package fr.dolistocks.app.ui.sync;

import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentTransaction;

import fr.dolistocks.app.MainActivity;
import fr.dolistocks.app.R;
import fr.dolistocks.app.data.local.MobileStore;
import fr.dolistocks.app.data.remote.MobileApi;

import java.io.IOException;

/**
 * Fragment de synchronisation.
 * Le bouton de synchronisation permet de télécharger le catalogue nécessaire à
 * la saisie hors ligne.
 */
public final class SyncFragment extends Fragment {

    /** Crée l’écran de synchronisation des données hors ligne. */
    public SyncFragment() {
        super(R.layout.fragment_sync);
    }

    @Override
    public void onViewCreated(@NonNull View view,
            @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        ((MainActivity) requireActivity()).connected
                .observe(getViewLifecycleOwner(),
                connected -> view.findViewById(R.id.sync_now).setEnabled(
                        connected));
        view.findViewById(R.id.sync_now).setOnClickListener(button -> {
            Context context = requireContext().getApplicationContext();
            String account = MobileStore.account(context);
            if (account.isEmpty()) { finishSync(); return; }
            button.setEnabled(false);
            new Thread(() -> {
                Exception error = null;
                try {
                    org.json.JSONObject catalog = MobileStore.download(
                            MobileApi.restore(context));
                    if (!MobileStore.file(context, account).edit()
                            .putString("catalog", catalog.toString()).commit())
                                    throw new IOException();
                } catch (Exception failed) { error = failed; }
                final Exception failure = error;
                new Handler(Looper.getMainLooper()).post(() -> {
                    // On vérifie que la vue qui a lancé le téléchargement est
                    // toujours affichée.
                    if (getView() != view) return;
                    button.setEnabled(Boolean.TRUE.equals(((MainActivity)
                            requireActivity()).connected.getValue()));
                    if (failure == null) finishSync();
                    else Toast.makeText(context, R.string.catalog_sync_error,
                            Toast.LENGTH_LONG).show();
                });
            }).start();
        });
    }

    private void finishSync() {
            requireContext().getSharedPreferences("tablet", 0).edit()
                    .putBoolean("initialized", true).apply();
            FragmentTransaction transaction = getParentFragmentManager()
                    .beginTransaction()
                        .setReorderingAllowed(true)
                        .setTransition(FragmentTransaction
                                .TRANSIT_FRAGMENT_FADE)
                        .replace(R.id.page, ReadyFragment.class, null);
            if (getParentFragmentManager().getBackStackEntryCount() > 0)
                    transaction.addToBackStack(null);
            transaction.commit();
    }
}
