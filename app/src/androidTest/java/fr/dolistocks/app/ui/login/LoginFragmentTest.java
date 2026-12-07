package fr.dolistocks.app.ui.login;

import android.content.Context;

import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import fr.dolistocks.app.MainActivity;
import fr.dolistocks.app.R;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static org.hamcrest.Matchers.not;

/**
 * Parcours de connexion et accès hors ligne sur l’application de test isolée.
 */
@RunWith(AndroidJUnit4.class)
public class LoginFragmentTest {
    private final Context context = ApplicationProvider.getApplicationContext();

    @Before public void resetSession() {
        context.getSharedPreferences("tablet", 0).edit().clear().commit();
    }

    @Test public void emptyLoginHighlightsUsername() {
        try (ActivityScenario<MainActivity> activity = ActivityScenario
                .launch(MainActivity.class)) {
            activity.onActivity(screen -> screen.connected.setValue(true));
            onView(withId(R.id.connect)).perform(closeSoftKeyboard(),
                    scrollTo(), click());
            onView(withId(R.id.username)).check(matches(hasErrorText(context
                    .getString(R.string.username_hint))));
        }
    }

    @Test public void passwordIsRequiredEvenWithUsername() {
        try (ActivityScenario<MainActivity> activity = ActivityScenario
                .launch(MainActivity.class)) {
            activity.onActivity(screen -> screen.connected.setValue(true));
            onView(withId(R.id.username)).perform(replaceText("magasinier"),
                    closeSoftKeyboard());
            onView(withId(R.id.connect)).perform(closeSoftKeyboard(),
                    scrollTo(), click());
            onView(withId(R.id.password)).check(matches(hasErrorText(context
                    .getString(R.string.password_required))));
        }
    }

    @Test public void invalidServerStopsBeforeAuthentication() {
        try (ActivityScenario<MainActivity> activity = ActivityScenario
                .launch(MainActivity.class)) {
            activity.onActivity(screen -> screen.connected.setValue(true));
            onView(withId(R.id.server)).perform(replaceText("serveur"));
            onView(withId(R.id.username)).perform(replaceText("magasinier"));
            onView(withId(R.id.password)).perform(replaceText("exemple"),
                    closeSoftKeyboard());
            onView(withId(R.id.connect)).perform(closeSoftKeyboard(),
                    scrollTo(), click());
            onView(withId(R.id.server)).check(matches(hasErrorText(context
                    .getString(R.string.server_hint))));
        }
    }

    @Test public void firstConnectionCannotProceedOffline() {
        try (ActivityScenario<MainActivity> activity = ActivityScenario
                .launch(MainActivity.class)) {
            activity.onActivity(screen -> screen.setManualOffline(true));
            onView(withId(R.id.connect)).perform(closeSoftKeyboard(),
                    scrollTo(), click()).check(matches(isDisplayed()));
            onView(withId(R.id.navigation_menu)).check(matches(not(isDisplayed(
                    ))));
        }
    }

    @Test public void initializedAccountCanOpenHomeOfflineAfterRecreation() {
        context.getSharedPreferences("tablet", 0).edit().putString("account",
                "compte-test")
                .putBoolean("initialized", true).commit();
        try (ActivityScenario<MainActivity> activity = ActivityScenario
                .launch(MainActivity.class)) {
            activity.onActivity(screen -> screen.setManualOffline(true));
            onView(withId(R.id.connect)).perform(closeSoftKeyboard(),
                    scrollTo(), click());
            activity.recreate();
            onView(withId(R.id.connection_status)).check(matches(withText(
                    R.string.offline)));
            onView(withId(R.id.navigation_menu)).check(matches(isDisplayed()));
        }
    }
}
