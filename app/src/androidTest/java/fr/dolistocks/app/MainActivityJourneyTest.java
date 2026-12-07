package fr.dolistocks.app;

import android.app.AlertDialog;
import android.content.Context;
import android.os.SystemClock;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.Fragment;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import fr.dolistocks.app.data.remote.DolibarrFixture;
import fr.dolistocks.app.data.remote.MobileApi;
import fr.dolistocks.app.ui.sync.SyncFragment;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.concurrent.atomic.AtomicBoolean;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.RootMatchers.isPlatformPopup;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.junit.Assert.*;

/** Parcours Android avec un serveur HTTP local et des sessions isolées. */
@RunWith(AndroidJUnit4.class)
public class MainActivityJourneyTest {
    private final Context context = ApplicationProvider.getApplicationContext();
    private final DolibarrFixture api = new DolibarrFixture();
    private ActivityScenario<MainActivity> activity;

    @Before public void launch() throws Exception {
        api.start();
        context.getSharedPreferences("tablet", 0).edit().clear().commit();
        activity = ActivityScenario.launch(MainActivity.class);
    }

    @After public void close() throws Exception {
        if (activity != null) activity.close();
        api.close();
    }

    private void enter(int id, String value) {
        activity.onActivity(a -> ((EditText) a.findViewById(id))
                .setText(value));
    }

    private void press(int id) {
        activity.onActivity(a -> {
            View button = a.findViewById(id);
            assertNotNull(button);
            assertTrue(context.getResources().getResourceName(id),
                    button.isEnabled());
            button.performClick();
        });
    }

    private void pressRow(int id, int index) {
        activity.onActivity(a -> {
            LinearLayout rows = a.findViewById(id);
            assertNotNull(rows.getChildAt(index));
            rows.getChildAt(index).performClick();
        });
    }

    private void await(int id) {
        AtomicBoolean visible = new AtomicBoolean();
        long deadline = SystemClock.elapsedRealtime() + 10000;
        while (SystemClock.elapsedRealtime() < deadline) {
            activity.onActivity(a -> {
                Fragment page = a.getSupportFragmentManager()
                        .findFragmentById(R.id.page);
                if (page == null || !page.isResumed()) return;
                View v = page.requireView().findViewById(id);
                visible.set(v != null && v.isShown());
            });
            if (visible.get()) return;
            SystemClock.sleep(50);
        }
        fail("Écran attendu : " + context.getResources().getResourceName(id));
    }

    private void assertLabel(int id, String expected) {
        activity.onActivity(a -> {
            String actual = ((TextView) a.findViewById(id)).getText()
                    .toString();
            assertTrue("Attendu " + expected + ", affiché " + actual,
                    actual.contains(expected));
        });
    }

    private void signIn() {
        enter(R.id.server, MobileApi.TEST_BASE);
        enter(R.id.username, api.login());
        enter(R.id.password, "recette");
        press(R.id.connect);
        await(R.id.sync_now);
        assertLabel(R.id.company_name, "Bois de test");
        press(R.id.sync_now);
        await(R.id.open_home);
        assertLabel(R.id.ready_counts, "1");
        press(R.id.open_home);
        await(R.id.new_list);
    }

    private void createList(boolean replace) {
        press(R.id.new_list);
        await(R.id.add_articles);
        enter(R.id.entry_label, "Comptage camion");
        press(replace ? R.id.entry_replace : R.id.entry_add);
        press(R.id.add_articles);
        await(R.id.reference);
    }

    private void saveLine(String reference, String quantity) {
        enter(R.id.reference, reference);
        enter(R.id.quantity, quantity);
        press(R.id.add_line);
        press(R.id.save_list);
        await(R.id.queued);
    }

    private void confirm() {
        AtomicBoolean handled = new AtomicBoolean();
        activity.onActivity(a -> {
            Fragment page = a.getSupportFragmentManager()
                    .findFragmentById(R.id.page);
            page.getChildFragmentManager().executePendingTransactions();
            Fragment popup = page.getChildFragmentManager()
                    .findFragmentByTag("confirm");
            if (popup instanceof DialogFragment) {
                AlertDialog dialog = (AlertDialog) ((DialogFragment) popup)
                        .requireDialog();
                View accept = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
                assertTrue(accept.isEnabled());
                accept.performClick();
                handled.set(true);
            }
        });
        if (handled.get()) return;
        onView(withId(android.R.id.button1)).inRoot(isDialog())
                .perform(click());
    }

    private void menu(int item) {
        press(R.id.navigation_menu);
        onView(withText(item)).inRoot(isPlatformPopup()).perform(click());
    }

    @Test public void searchEditAndSendReplacement() throws Exception {
        signIn();
        createList(true);
        enter(R.id.reference, "sap");
        pressRow(R.id.matches, 0);
        assertLabel(R.id.article_details, "Planche sapin");
        enter(R.id.quantity, "4");
        press(R.id.increase_quantity);
        press(R.id.decrease_quantity);
        press(R.id.add_line);
        enter(R.id.reference, "1234");
        assertLabel(R.id.quantity, "4");
        press(R.id.save_list);
        await(R.id.queued);
        pressRow(R.id.queued, 0);
        press(R.id.edit_list);
        await(R.id.save_header);
        assertLabel(R.id.entry_mode_caption,
                context.getString(R.string.mode_replace));
        press(R.id.add_articles);
        await(R.id.lines);
        pressRow(R.id.lines, 0);
        onView(withId(R.id.quantity)).inRoot(isDialog())
                .perform(replaceText("5"));
        confirm();
        press(R.id.save_list);
        await(R.id.queued);
        press(R.id.select_all);
        press(R.id.send_lists);
        confirm();
        await(R.id.result_home);
        assertEquals(7, api.lastMovement().getInt("product_id"));
        assertEquals(3, api.lastMovement().getInt("warehouse_id"));
        assertEquals(-3, api.lastMovement().getInt("qty"));
        press(R.id.result_home);
        await(R.id.new_list);
        press(R.id.pending_lists);
        await(R.id.queued);
        activity.onActivity(a ->
                assertFalse(a.findViewById(R.id.send_lists).isEnabled()));
    }

    @Test public void correctRejectedOfflineLineBeforeSending() {
        signIn();
        activity.onActivity(a -> a.setManualOffline(true));
        createList(false);
        saveLine("INCONNU", "2");
        press(R.id.select_all);
        activity.onActivity(a ->
                assertFalse(a.findViewById(R.id.send_lists).isEnabled()));
        activity.onActivity(a -> a.setManualOffline(false));
        press(R.id.send_lists);
        confirm();
        await(R.id.result_home);
        onView(withText(R.string.correct_rejections)).perform(click());
        await(R.id.lines);
        pressRow(R.id.lines, 0);
        onView(withText("INCONNU")).inRoot(isDialog())
                .perform(replaceText("PIN"));
        confirm();
        press(R.id.save_list);
        await(R.id.queued);
        press(R.id.select_all);
        press(R.id.send_lists);
        confirm();
        await(R.id.result_home);
        assertNotNull(api.lastMovement());
    }

    @Test public void settingsKeepDepotAndConfirmUserChange() {
        signIn();
        menu(R.string.settings);
        await(R.id.default_depot);
        assertLabel(R.id.account_name, api.login());
        activity.onActivity(a -> ((Spinner) a.findViewById(R.id.default_depot))
                .setSelection(1));
        menu(R.string.home);
        press(R.id.new_list);
        await(R.id.add_articles);
        activity.onActivity(a -> assertTrue(((Spinner) a.findViewById(
                R.id.entry_warehouse)).getSelectedItem().toString()
                .contains("Camion")));
        menu(R.string.settings);
        press(R.id.change_account);
        onView(withId(android.R.id.button2)).inRoot(isDialog())
                .perform(click());
        assertLabel(R.id.account_name, api.login());
        press(R.id.change_account);
        onView(withId(android.R.id.button1)).inRoot(isDialog())
                .check(androidx.test.espresso.assertion.ViewAssertions.matches(
                        withText(R.string.change_account)))
                .perform(click());
        await(R.id.connect);
        assertFalse(context.getSharedPreferences("tablet", 0)
                .contains("account"));
    }

    private void removeOnlyLine(int decision) {
        signIn();
        createList(false);
        saveLine("PIN", "2");
        pressRow(R.id.queued, 0);
        press(R.id.edit_list);
        await(R.id.save_header);
        press(R.id.add_articles);
        await(R.id.lines);
        pressRow(R.id.lines, 0);
        onView(withId(android.R.id.button3)).inRoot(isDialog())
                .perform(click());
        onView(withText(decision)).inRoot(isDialog()).perform(click());
        await(R.id.queued);
    }

    @Test public void keepEmptyListAfterRemovingLastArticle() {
        removeOnlyLine(R.string.keep_list);
        pressRow(R.id.queued, 0);
        press(R.id.edit_list);
        await(R.id.save_header);
        press(R.id.add_articles);
        await(R.id.lines);
        activity.onActivity(a -> assertEquals(0,
                ((LinearLayout) a.findViewById(R.id.lines)).getChildCount()));
    }

    @Test public void discardEmptyListAfterRemovingLastArticle() {
        removeOnlyLine(R.string.discard_list);
        activity.onActivity(a ->
                assertFalse(a.findViewById(R.id.select_all).isEnabled()));
    }

    @Test public void demoReportsSuccessAndUnknownProductSeparately() {
        activity.onActivity(a -> {
            Fragment fragment = new SyncFragment();
            a.getSupportFragmentManager().beginTransaction()
                    .replace(R.id.page, fragment).commitNow();
        });
        press(R.id.sync_now);
        await(R.id.open_home);
        press(R.id.open_home);
        await(R.id.new_list);
        press(R.id.pending_lists);
        await(R.id.queued);
        press(R.id.select_all);
        press(R.id.send_lists);
        confirm();
        await(R.id.result_home);
        assertTrue(fr.dolistocks.app.data.demo.StockHistory.read(context)
                .length() >= 2);
        press(R.id.result_home);
        await(R.id.new_list);
        press(R.id.pending_lists);
        await(R.id.queued);
        press(R.id.select_all);
        press(R.id.delete_lists);
        confirm();
        activity.onActivity(a ->
                assertFalse(a.findViewById(R.id.select_all).isEnabled()));
    }
}
