package fr.dolistocks.app.ui.sync;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import fr.dolistocks.app.R;
import fr.dolistocks.app.ui.home.HomeFragment;

/**
 * Fragment affiché après la synchronisation.
 * Il présente le nombre de dépôts et d’articles disponibles et permet de rejoindre l’accueil.
 */
public final class ReadyFragment extends Fragment {

    /** Crée l’écran de confirmation de la synchronisation. */
    public ReadyFragment() {
        super(R.layout.fragment_ready);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        org.json.JSONObject snapshot = fr.dolistocks.app.data.local.MobileStore.snapshot(requireContext());
        if (snapshot.has("updated")) {
            ((android.widget.TextView) view.findViewById(R.id.ready_counts)).setText(
                    snapshot.optJSONObject("warehouses").length() + " dépôts · " + snapshot.optJSONObject("products").length() + " articles");
            ((android.widget.TextView) view.findViewById(R.id.ready_timestamp)).setText("Dernière synchronisation : "
                    + java.text.DateFormat.getDateTimeInstance().format(new java.util.Date(snapshot.optLong("updated"))));
        }
        view.findViewById(R.id.open_home).setOnClickListener(button -> {
            androidx.fragment.app.FragmentTransaction transaction = getParentFragmentManager().beginTransaction()
                        .setReorderingAllowed(true)
                        .setTransition(androidx.fragment.app.FragmentTransaction.TRANSIT_FRAGMENT_FADE)
                        .replace(R.id.page, HomeFragment.class, null);
            if (getParentFragmentManager().getBackStackEntryCount() > 0) transaction.addToBackStack(null);
            transaction.commit();
        });
    }
}
