package fr.dolistocks.app;

import android.os.Bundle;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.widget.TextView;
import android.widget.PopupMenu;
import android.view.MenuItem;
import fr.dolistocks.app.ui.home.HomeFragment;
import fr.dolistocks.app.ui.workflow.PendingFragment;
import fr.dolistocks.app.ui.workflow.SettingsFragment;
import androidx.lifecycle.MutableLiveData;
import fr.dolistocks.app.ui.workflow.WorkflowFragment;
import android.view.View;

import androidx.fragment.app.FragmentActivity;

import androidx.fragment.app.Fragment;

import fr.dolistocks.app.ui.sync.ReadyFragment;
import fr.dolistocks.app.ui.sync.SyncFragment;

public class MainActivity extends FragmentActivity {
    private static final String MANUAL_OFFLINE = "manual_offline";
    private boolean manualOffline;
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
        registerReceiver(networkReceiver, new IntentFilter(ConnectivityManager.CONNECTIVITY_ACTION));
        refreshNetwork();
    }

    @Override
    protected void onStop() {
        unregisterReceiver(networkReceiver);
        super.onStop();
    }

    private void refreshNetwork() {
        ConnectivityManager manager = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
        boolean available;
        if (android.os.Build.VERSION.SDK_INT >= 23) {
            available = manager.getActiveNetwork() != null;
        } else {
            NetworkInfo network = manager.getActiveNetworkInfo();
            available = network != null && network.isConnected();
        }
        if (!available && getSharedPreferences("tablet", 0).getBoolean("initialized", false)) manualOffline = true;
        boolean online = available && !manualOffline;
        if (!Boolean.valueOf(online).equals(connected.getValue())) {
            connected.setValue(online);
            updateHeader();
        }
    }
    public MainActivity() {
        super(R.layout.activity_main);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        manualOffline = savedInstanceState != null && savedInstanceState.getBoolean(MANUAL_OFFLINE);
        super.onCreate(savedInstanceState);
        findViewById(R.id.back).setOnClickListener(button -> getOnBackPressedDispatcher().onBackPressed());
        findViewById(R.id.navigation_menu).setOnClickListener(this::showNavigation);
        getSupportFragmentManager().registerFragmentLifecycleCallbacks(
                new androidx.fragment.app.FragmentManager.FragmentLifecycleCallbacks() {
                    @Override
                    public void onFragmentResumed(androidx.fragment.app.FragmentManager manager, Fragment fragment) {
                        updateHeader();
                    }
                }, false);
        updateHeader();
    }

    private void updateHeader() {
        Fragment page = getSupportFragmentManager().findFragmentById(R.id.page);
        findViewById(R.id.navigation_menu).setVisibility(page instanceof WorkflowFragment ? View.VISIBLE : View.GONE);
        findViewById(R.id.back).setVisibility(getSupportFragmentManager().getBackStackEntryCount() > 0 && !(page instanceof HomeFragment) ? View.VISIBLE : View.GONE);
        ((TextView) findViewById(R.id.company_name)).setText(getSharedPreferences("tablet", 0).getString("company", getString(R.string.app_name)));
        boolean showStatus = page instanceof SyncFragment || page instanceof ReadyFragment
                || page instanceof WorkflowFragment;
        TextView status = findViewById(R.id.connection_status);
        status.setVisibility(showStatus ? View.VISIBLE : View.GONE);
        boolean offline = Boolean.FALSE.equals(connected.getValue());
        status.setText(offline ? R.string.offline : R.string.sync_connected);
        status.setBackgroundResource(offline ? R.drawable.status_offline : R.drawable.status_online);
        status.setTextColor(androidx.core.content.ContextCompat.getColor(this,
                offline ? R.color.warning_ink : R.color.accent));
    }

    private void showNavigation(View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        addDestination(menu, R.string.home, HomeFragment.class);
        addDestination(menu, R.string.lists, PendingFragment.class);
        addDestination(menu, R.string.settings, SettingsFragment.class);
        menu.getMenu().add(manualOffline ? R.string.resume_network : R.string.work_offline)
                .setOnMenuItemClickListener(item -> {
                    setManualOffline(!manualOffline);
                    return true;
                });
        menu.getMenu().add(R.string.stock_history).setOnMenuItemClickListener(item -> {
            org.json.JSONArray history = fr.dolistocks.app.data.demo.StockHistory.read(this);
            String[] lines = new String[history.length()];
            java.text.DateFormat format = java.text.DateFormat.getDateTimeInstance();
            for (int index = 0; index < lines.length; index++) {
                org.json.JSONArray row = history.optJSONArray(lines.length - index - 1);
                lines[index] = row.optString(4) + "\n" + getString(R.string.history_detail,
                        format.format(new java.util.Date(row.optLong(0))), row.optString(1),
                        row.optString(2), row.optInt(3));
            }
            new android.app.AlertDialog.Builder(this).setTitle(R.string.stock_history)
                    .setItems(lines, null).setPositiveButton(android.R.string.ok, null).show();
            return true;
        });
        menu.show();
    }

    public void setManualOffline(boolean enabled) {
        manualOffline = enabled;
        refreshNetwork();
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean(MANUAL_OFFLINE, manualOffline);
    }

    private void addDestination(PopupMenu menu, int label, Class<? extends Fragment> destination) {
        MenuItem item = menu.getMenu().add(label);
        item.setEnabled(!destination.isInstance(getSupportFragmentManager().findFragmentById(R.id.page)));
        item.setOnMenuItemClickListener(selected -> {
            getSupportFragmentManager().beginTransaction().setReorderingAllowed(true)
                    .setTransition(androidx.fragment.app.FragmentTransaction.TRANSIT_FRAGMENT_FADE)
                    .replace(R.id.page, destination, null).addToBackStack(null).commit();
            return true;
        });
    }
}
