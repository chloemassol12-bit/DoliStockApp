package fr.dolistocks.app.ui.sync;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentTransaction;

import fr.dolistocks.app.R;
import fr.dolistocks.app.data.local.MobileStore;
import fr.dolistocks.app.ui.home.HomeFragment;

import java.text.DateFormat;
import java.util.Date;

/**
 * Fragment affiché après la synchronisation.
 * Il présente le nombre de dépôts et d’articles disponibles et permet de
 * rejoindre l’accueil.
 */
public final class ReadyFragment extends Fragment {

    /** Crée l’écran de confirmation de la synchronisation. */
    public ReadyFragment() {
        super(R.layout.fragment_ready);
    }

    @Override
    public void onViewCreated(@NonNull View view,
            @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        org.json.JSONObject snapshot = MobileStore.snapshot(requireContext());
        if (snapshot.has("updated")) {
            int warehouses = snapshot.optJSONObject("warehouses").length();
            int products = snapshot.optJSONObject("products").length();
            TextView counts = view.findViewById(R.id.ready_counts);
            counts.setText(getString(R.string.catalog_counts, warehouses,
                    products));
            Date updated = new Date(snapshot.optLong("updated"));
            String timestamp = DateFormat.getDateTimeInstance().format(updated);
            TextView date = view.findViewById(R.id.ready_timestamp);
            date.setText(getString(R.string.sync_date, timestamp));
        }
        view.findViewById(R.id.open_home).setOnClickListener(button -> {
            FragmentTransaction transaction = getParentFragmentManager()
                    .beginTransaction()
                        .setReorderingAllowed(true)
                        .setTransition(FragmentTransaction
                                .TRANSIT_FRAGMENT_FADE)
                        .replace(R.id.page, HomeFragment.class, null);
            if (getParentFragmentManager().getBackStackEntryCount() > 0)
                    transaction.addToBackStack(null);
            transaction.commit();
        });
    }
}
