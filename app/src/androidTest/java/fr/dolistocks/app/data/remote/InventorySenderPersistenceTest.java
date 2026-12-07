package fr.dolistocks.app.data.remote;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import fr.dolistocks.app.data.demo.DemoStock.StockList;
import fr.dolistocks.app.data.demo.DemoStock;

import java.util.UUID;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.*;

/**
 * Vérifie la file persistée sur Android après fermeture, correction et
 * changement de compte.
 */
@RunWith(AndroidJUnit4.class)
public class InventorySenderPersistenceTest {
    private final Context context = ApplicationProvider.getApplicationContext();
    private DemoStock session;
    private StockList list;

    @Before public void createAccountAndList() {
        switchAccount(UUID.randomUUID().toString());
        session = reopen();
        list = new StockList("Comptage", "Camion 2", true);
        list.lines.put("BOIS", 4);
        list.lines.put("PIN", 3);
        session.start(list);
        session.saveDraft();
    }

    private void switchAccount(String account) {
        context.getSharedPreferences("tablet", 0).edit().putString("account",
                account).commit();
    }

    private DemoStock reopen() {
        DemoStock restored = new DemoStock();
        restored.attach(context);
        return restored;
    }

    private InventoryLine line(String reference) {
        return new InventoryLine(list, reference, list.lines.get(reference), 2,
                1);
    }

    @Test public void reloadKeepsWarehouseModeQuantitiesAndIdentifiers() {
        StockList restored = reopen().queue.get(0);
        assertEquals(list.uuid, restored.uuid);
        assertEquals("Camion 2", restored.warehouse);
        assertTrue(restored.replace);
        assertEquals(list.lines, restored.lines);
        assertEquals(list.lineIds, restored.lineIds);
    }

    @Test public void correctionChangesOnlyTheEditedLineIdentifier() {
        session.draft.lines.put("BOIS", 9);
        session.saveDraft();
        StockList restored = reopen().queue.get(0);
        assertEquals(2, restored.lines.size());
        assertEquals(Integer.valueOf(9), restored.lines.get("BOIS"));
        assertNotEquals(list.lineIds.get("BOIS"), restored.lineIds.get("BOIS"));
        assertEquals(list.lineIds.get("PIN"), restored.lineIds.get("PIN"));
    }

    @Test public void rejectionSurvivesReopeningAndIsClearedByCorrection() {
        InventorySender.recordResult(session, line("BOIS"), "Quantité refusée");
        DemoStock restored = reopen();
        assertEquals("Quantité refusée", restored.queue.get(0).rejections
                .get("BOIS"));
        restored.edit(restored.queue.get(0));
        restored.draft.lines.put("BOIS", 2);
        restored.saveDraft();
        assertTrue(reopen().queue.get(0).rejections.isEmpty());
    }

    @Test public void partialSuccessLeavesOnlyUnconfirmedLine() {
        InventorySender.recordResult(session, line("BOIS"), null);
        StockList remaining = reopen().queue.get(0);
        assertFalse(remaining.lines.containsKey("BOIS"));
        assertEquals(Integer.valueOf(3), remaining.lines.get("PIN"));
        assertEquals(list.lineIds.get("PIN"), remaining.lineIds.get("PIN"));
    }

    @Test public void finalSuccessRemovesListAndRetainsBothResults() {
        InventorySender.recordResult(session, line("BOIS"), null);
        InventorySender.recordResult(session, line("PIN"), null);
        assertTrue(reopen().queue.isEmpty());
        assertEquals(2, session.results.get(list).size());
    }

    @Test public void accountsHaveIndependentQueues() {
        String original = context.getSharedPreferences("tablet",
                0).getString("account", "");
        switchAccount(UUID.randomUUID().toString());
        assertTrue(reopen().queue.isEmpty());
        switchAccount(original);
        assertEquals(list.uuid, reopen().queue.get(0).uuid);
    }
}
