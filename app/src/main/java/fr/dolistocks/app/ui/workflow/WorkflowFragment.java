package fr.dolistocks.app.ui.workflow;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentTransaction;
import androidx.lifecycle.ViewModelProvider;

import fr.dolistocks.app.MainActivity;
import fr.dolistocks.app.R;
import fr.dolistocks.app.data.demo.DemoStock;
import fr.dolistocks.app.data.local.MobileStore;

/**
 * Navigation commune aux écrans accessibles après la première synchronisation.
 */
public abstract class WorkflowFragment extends Fragment {
    /** État de saisie partagé par les fragments de l’activité. */
    protected DemoStock session;

    /**
     * Associe le fragment à sa disposition XML.
     *
     * @param layout identifiant de la ressource de disposition
     */
    protected WorkflowFragment(int layout) {
        super(layout);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        session = new ViewModelProvider(requireActivity()).get(DemoStock.class);
        session.attach(requireContext());
    }

    /**
     * Ouvre un écran et conserve la page courante dans la pile de retour.
     *
     * @param screen classe du fragment de destination
     */
    protected void open(Class<? extends Fragment> screen) {
        getParentFragmentManager().beginTransaction().setReorderingAllowed(true)
                .setTransition(FragmentTransaction.TRANSIT_FRAGMENT_FADE)
                .replace(R.id.page, screen, null).addToBackStack(null).commit();
    }

    /**
     * Compose le texte d’identification d’un article du catalogue.
     *
     * @param reference référence du produit
     * @return référence et désignation, avec un libellé de secours si
     *     nécessaire
     */
    protected String articleIdentity(String reference) {
        String designation = session.catalog.get(reference);
        return getString(R.string.article_identity, reference,
                designation == null ? getString(R.string.missing_designation)
                        : designation);
    }

    /**
     * Retrouve l’activité qui héberge le parcours.
     *
     * @return activité DoliStocks attachée au fragment
     */
    protected MainActivity host() {
        return (MainActivity) requireActivity();
    }

    /** Observe le mode de connexion pendant la durée de vie de la vue. */
    protected void observeNetwork() {
        host().connected.observe(getViewLifecycleOwner(), this::networkChanged);
    }

    /**
     * Permet à l’écran d’adapter ses actions à la connexion.
     *
     * @param connected vrai lorsque le parcours peut utiliser le réseau
     */
    protected void networkChanged(boolean connected) {
    }

    /**
     * Consulte le mode réseau de la session.
     *
     * @return vrai lorsque le parcours peut utiliser le réseau
     */
    protected boolean online() {
        return Boolean.TRUE.equals(host().connected.getValue());
    }

    /**
     * Ouvre les préférences d’inventaire du compte courant.
     *
     * @return préférences privées du compte
     */
    protected SharedPreferences accountPreferences() {
        Context context = requireContext();
        return MobileStore.file(context,
                MobileStore.account(context));
    }

    /**
     * Recherche le dépôt présélectionné pour la saisie.
     *
     * @return position du dépôt à partir de un, ou zéro en l’absence de
     *     présélection
     */
    protected int defaultDepot() {
        if (session.real()) {
            int savedId = accountPreferences().getInt("default_warehouse_id",
                    0);
            int position = 1;
            for (int warehouseId : session.warehouses.values()) {
                if (warehouseId == savedId) return position;
                position++;
            }
            return 0;
        }
        return requireContext().getSharedPreferences("tablet",
                0).getInt("default_depot", 0);
    }
}
