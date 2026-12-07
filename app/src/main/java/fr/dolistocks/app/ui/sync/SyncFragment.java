package fr.dolistocks.app.ui.sync;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import fr.dolistocks.app.R;
import fr.dolistocks.app.MainActivity;

/**
 * Fragment de synchronisation.
 * Le bouton de synchronisation permet de télécharger le catalogue nécessaire à la saisie hors ligne.
 */
public final class SyncFragment extends Fragment {

    /** Crée l’écran de synchronisation des données hors ligne. */
    public SyncFragment() {
        super(R.layout.fragment_sync);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        ((MainActivity) requireActivity()).connected.observe(getViewLifecycleOwner(),
                connected -> view.findViewById(R.id.sync_now).setEnabled(connected));
        view.findViewById(R.id.sync_now).setOnClickListener(button -> {
            android.content.Context context = requireContext().getApplicationContext();
            String account = fr.dolistocks.app.data.local.MobileStore.account(context);
            if (account.isEmpty()) { finishSync(); return; }
            button.setEnabled(false);
            new Thread(() -> {
                Exception error = null;
                try {
                    org.json.JSONObject catalog = fr.dolistocks.app.data.local.MobileStore.download(
                            fr.dolistocks.app.data.remote.MobileApi.restore(context));
                    if (!fr.dolistocks.app.data.local.MobileStore.file(context, account).edit()
                            .putString("catalog", catalog.toString()).commit()) throw new java.io.IOException();
                } catch (Exception failed) { error = failed; }
                final Exception failure = error;
                new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
                    // On vérifie que la vue qui a lancé le téléchargement est toujours affichée.
                    if (getView() != view) return;
                    button.setEnabled(Boolean.TRUE.equals(((MainActivity) requireActivity()).connected.getValue()));
                    if (failure == null) finishSync();
                    else android.widget.Toast.makeText(context, "Synchronisation impossible. Vérifiez la connexion et les droits Dolibarr.", android.widget.Toast.LENGTH_LONG).show();
                });
            }).start();
        });
    }

    private void finishSync() {
            requireContext().getSharedPreferences("tablet", 0).edit().putBoolean("initialized", true).apply();
            androidx.fragment.app.FragmentTransaction transaction = getParentFragmentManager().beginTransaction()
                        .setReorderingAllowed(true)
                        .setTransition(androidx.fragment.app.FragmentTransaction.TRANSIT_FRAGMENT_FADE)
                        .replace(R.id.page, ReadyFragment.class, null);
            if (getParentFragmentManager().getBackStackEntryCount() > 0) transaction.addToBackStack(null);
            transaction.commit();
    }
}
