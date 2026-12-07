package fr.dolistocks.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Build;
import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;
import android.widget.PopupMenu;
import android.widget.TextView;

import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;
import androidx.lifecycle.MutableLiveData;

import fr.dolistocks.app.ui.home.HomeFragment;
import fr.dolistocks.app.ui.sync.ReadyFragment;
import fr.dolistocks.app.ui.sync.SyncFragment;
import fr.dolistocks.app.ui.workflow.PendingFragment;
import fr.dolistocks.app.ui.workflow.SettingsFragment;
import fr.dolistocks.app.ui.workflow.WorkflowFragment;

/**
 * Héberge les écrans de saisie et coordonne leur navigation et leur état de
 * connexion.
 */
public class MainActivity extends FragmentActivity {
    private static final String MANUAL_OFFLINE = "manual_offline";
    private boolean manualOffline;
    /**
     * Disponibilité du réseau pour la session, compte tenu du choix hors ligne.
     */
    public final MutableLiveData<Boolean> connected = new MutableLiveData<>();
    private final BroadcastReceiver networkReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            refreshNetwork();
        }
    };

    @Override
    protected void onStart() {
        super.onStart();
        registerReceiver(networkReceiver, new IntentFilter(ConnectivityManager
                .CONNECTIVITY_ACTION));
        refreshNetwork();
    }

    @Override
    protected void onStop() {
        unregisterReceiver(networkReceiver);
        super.onStop();
    }

    private void refreshNetwork() {
        ConnectivityManager manager = (ConnectivityManager) getSystemService(
                CONNECTIVITY_SERVICE);
        boolean available;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            available = manager.getActiveNetwork() != null;
        } else {
            NetworkInfo network = manager.getActiveNetworkInfo();
            available = network != null && network.isConnected();
        }
        if (!available && getSharedPreferences("tablet", MODE_PRIVATE)
                .getBoolean("initialized", false)) {
            manualOffline = true;
        }
        boolean online = available && !manualOffline;
        if (!Boolean.valueOf(online).equals(connected.getValue())) {
            connected.setValue(online);
            updateHeader();
        }
    }

    /** Crée l’activité qui héberge les fragments de DoliStocks. */
    public MainActivity() {
        super(R.layout.activity_main);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        manualOffline = savedInstanceState != null && savedInstanceState
                .getBoolean(MANUAL_OFFLINE);
        super.onCreate(savedInstanceState);
        findViewById(R.id.back).setOnClickListener(button ->
                getOnBackPressedDispatcher().onBackPressed());
        findViewById(R.id.navigation_menu).setOnClickListener(
                this::showNavigation);
        getSupportFragmentManager().registerFragmentLifecycleCallbacks(
                new FragmentManager.FragmentLifecycleCallbacks() {
                    @Override
                    public void onFragmentResumed(FragmentManager manager,
                            Fragment fragment) {
                        updateHeader();
                    }
                }, false);
        updateHeader();
    }

    private void updateHeader() {
        Fragment page = getSupportFragmentManager().findFragmentById(R.id.page);
        findViewById(R.id.navigation_menu).setVisibility(
                page instanceof WorkflowFragment ? View.VISIBLE : View.GONE);
        boolean canGoBack = getSupportFragmentManager().getBackStackEntryCount()
                > 0
                && !(page instanceof HomeFragment);
        findViewById(R.id.back).setVisibility(canGoBack ? View.VISIBLE
                : View.GONE);
        TextView companyName = findViewById(R.id.company_name);
        companyName.setText(getSharedPreferences("tablet", MODE_PRIVATE)
                .getString("company", getString(R.string.app_name)));
        boolean showStatus = page instanceof SyncFragment
                || page instanceof ReadyFragment
                || page instanceof WorkflowFragment;
        TextView status = findViewById(R.id.connection_status);
        status.setVisibility(showStatus ? View.VISIBLE : View.GONE);
        boolean offline = Boolean.FALSE.equals(connected.getValue());
        status.setText(offline ? R.string.offline : R.string.sync_connected);
        status.setBackgroundResource(offline ? R.drawable.status_offline
                : R.drawable.status_online);
        status.setTextColor(ContextCompat.getColor(this,
                offline ? R.color.warning_ink : R.color.accent));
    }

    private void showNavigation(View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        addDestination(menu, R.string.home, HomeFragment.class);
        addDestination(menu, R.string.lists, PendingFragment.class);
        addDestination(menu, R.string.settings, SettingsFragment.class);
        menu.getMenu().add(manualOffline ? R.string.resume_network
                : R.string.work_offline)
                .setOnMenuItemClickListener(item -> {
                    setManualOffline(!manualOffline);
                    return true;
                });
        menu.show();
    }

    /**
     * Actualise le mode de connexion choisi par l’utilisateur.
     *
     * @param enabled vrai pour travailler hors ligne, faux pour utiliser le
     *     réseau disponible
     */
    public void setManualOffline(boolean enabled) {
        manualOffline = enabled;
        refreshNetwork();
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean(MANUAL_OFFLINE, manualOffline);
    }

    private void addDestination(PopupMenu menu, int label,
            Class<? extends Fragment> destination) {
        MenuItem item = menu.getMenu().add(label);
        item.setEnabled(!destination.isInstance(getSupportFragmentManager()
                .findFragmentById(R.id.page)));
        item.setOnMenuItemClickListener(selected -> {
            getSupportFragmentManager().beginTransaction().setReorderingAllowed(
                    true)
                    .setTransition(FragmentTransaction.TRANSIT_FRAGMENT_FADE)
                    .replace(R.id.page, destination, null).addToBackStack(null)
                            .commit();
            return true;
        });
    }
}
