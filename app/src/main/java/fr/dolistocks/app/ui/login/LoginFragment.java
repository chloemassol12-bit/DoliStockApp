package fr.dolistocks.app.ui.login;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import fr.dolistocks.app.R;
import fr.dolistocks.app.ui.sync.SyncFragment;
import fr.dolistocks.app.MainActivity;
import fr.dolistocks.app.ui.home.HomeFragment;
import android.widget.Toast;

/**
 * Fragment de connexion à Dolibarr.
 * Lors de la première connexion, le magasinier renseigne l’URL, son identifiant et son mot
 * de passe. La connexion réussie ouvre la page de synchronisation.
 */
public final class LoginFragment extends Fragment {

    /** Crée l’écran de première connexion. */
    public LoginFragment() {
        super(R.layout.fragment_login);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        view.findViewById(R.id.connect).setOnClickListener(button -> {
            boolean online = Boolean.TRUE.equals(((MainActivity) requireActivity()).connected.getValue());
            boolean initialized = requireContext().getSharedPreferences("tablet", 0)
                    .getBoolean("initialized", false);
            if (!online) {
                if (initialized && requireContext().getSharedPreferences("tablet", 0).contains("account")) {
                    advance(false);
                } else {
                    Toast.makeText(requireContext(), R.string.sync_required, Toast.LENGTH_SHORT).show();
                }
                return;
            }
            android.widget.EditText server = view.findViewById(R.id.server);
            android.widget.EditText userField = view.findViewById(R.id.username);
            android.widget.EditText passwordField = view.findViewById(R.id.password);
            String base = server.getText().toString().trim().replaceAll("/+$", "");
            String username = userField.getText().toString().trim();
            String password = passwordField.getText().toString();
            if (username.isEmpty()) {
                userField.setError(getString(R.string.username_hint));
                userField.requestFocus();
                return;
            }
            if (password.isEmpty()) {
                passwordField.setError(getString(R.string.password_required));
                passwordField.requestFocus();
                return;
            }
            android.net.Uri uri = android.net.Uri.parse(base);
            if ((!"https".equals(uri.getScheme()) && !fr.dolistocks.app.data.remote.MobileApi.TEST_BASE.equals(base)) || uri.getHost() == null || !base.endsWith("/api/index.php")
                    || uri.getQuery() != null || uri.getFragment() != null || uri.getUserInfo() != null) {
                server.setError(getString(R.string.server_hint));
                return;
            }
            button.setEnabled(false);
            new Thread(() -> {
                CompanyApi company = null;
                try {
                    company = CompanyApi.fetch(base, username, password);
                } catch (Exception unavailable) {
                    // La vue présente l’erreur sans exposer les identifiants.
                }
                CompanyApi result = company;
                new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
                    if (getView() != view) return;
                    button.setEnabled(true);
                    if (result == null) {
                        server.setError(getString(R.string.company_error));
                        return;
                    }
                    try { result.api.remember(requireContext()); }
                    catch (Exception failure) { server.setError(getString(R.string.company_error)); return; }
                    android.content.SharedPreferences prefs = requireContext().getSharedPreferences("tablet", 0);
                    String account = base + "|" + result.login;
                    prefs.edit().putString("company", result.name).putString("account", account)
                            .putString("api_base", base).putBoolean("initialized", false).apply();
                    advance(true);
                });
            }).start();
        });
    }

    private void advance(boolean online) {
            getParentFragmentManager().beginTransaction()
                        .setReorderingAllowed(true)
                        .setTransition(androidx.fragment.app.FragmentTransaction.TRANSIT_FRAGMENT_FADE)
                        .replace(R.id.page, online ? SyncFragment.class : HomeFragment.class, null)
                        .commit();
    }
}
