package fr.dolistocks.app.ui.workflow;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import fr.dolistocks.app.MainActivity;
import fr.dolistocks.app.R;
import fr.dolistocks.app.data.demo.DemoStock;

/** Navigation commune aux écrans accessibles après la première synchronisation. */
public abstract class WorkflowFragment extends Fragment {
    protected DemoStock session;

    protected WorkflowFragment(int layout) {
        super(layout);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        session = new ViewModelProvider(requireActivity()).get(DemoStock.class);
        session.attach(requireContext());
    }

    protected void open(Class<? extends Fragment> screen) {
        getParentFragmentManager().beginTransaction().setReorderingAllowed(true)
                .setTransition(androidx.fragment.app.FragmentTransaction.TRANSIT_FRAGMENT_FADE)
                .replace(R.id.page, screen, null).addToBackStack(null).commit();
    }

    protected String articleIdentity(String reference) {
        String designation = session.catalog.get(reference);
        return getString(R.string.article_identity, reference,
                designation == null ? getString(R.string.missing_designation) : designation);
    }

    protected MainActivity host() {
        return (MainActivity) requireActivity();
    }

    protected void observeNetwork() {
        host().connected.observe(getViewLifecycleOwner(), this::networkChanged);
    }

    protected void networkChanged(boolean connected) {
    }

    protected boolean online() {
        return Boolean.TRUE.equals(host().connected.getValue());
    }

    protected android.content.SharedPreferences accountPreferences() {
        android.content.Context context = requireContext();
        return fr.dolistocks.app.data.local.MobileStore.file(context,
                fr.dolistocks.app.data.local.MobileStore.account(context));
    }

    protected int defaultDepot() {
        if (session.real()) {
            int savedId = accountPreferences().getInt("default_warehouse_id", 0);
            int position = 1;
            for (int warehouseId : session.warehouses.values()) {
                if (warehouseId == savedId) return position;
                position++;
            }
            return 0;
        }
        return requireContext().getSharedPreferences("tablet", 0).getInt("default_depot", 0);
    }
}
