package fr.dolistocks.app.data.remote;

import fr.dolistocks.app.data.demo.DemoStock.StockList;

import java.io.IOException;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.List;

import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;

import static org.junit.Assert.*;

/**
 * Vérifie les requêtes réellement construites par le client sans modifier de
 * stock distant.
 */
public class StockMovementTest {
    private static final String UUID = "f51332c5-a553-48e5-ad6c-a9e02afb17f0";
    private final Server server = new Server();

    private static InventoryLine line(boolean replace, int quantity) {
        StockList list = new StockList("Comptage camion", "Camion 1", replace);
        list.lineIds.put("BOIS", UUID);
        return new InventoryLine(list, "BOIS", quantity, 3, 42);
    }

    private static final class Server implements StockMovement.DolibarrRequest {
        final List<JSONObject> movements = new ArrayList<>();
        int stockReads;
        String existing = "[]";
        String levels = "{\"3\":{\"real\":\"8.5\"},\"4\":{\"real\":102}}";
        String receipt = "17";
        boolean loseResponse;

        @Override
        public String request(String path, JSONObject body) throws Exception {
            if (path.startsWith("stockmovements?")) {
                assertNull(body);
                assertEquals(
                        "stockmovements?limit=1&sqlfilters=(t.inventorycode:=:'"
                        + UUID + "')",
                        URLDecoder.decode(path, "UTF-8"));
                return existing;
            }
            if (path.startsWith("products/")) {
                assertNull(body);
                assertEquals("products/42/stock?selected_warehouse_id=3", path);
                stockReads++;
                return "{\"stock_warehouses\":" + levels + "}";
            }
            assertEquals("stockmovements", path);
            movements.add(body);
            existing = "[{\"id\":17}]";
            if (loseResponse) throw new IOException("Réponse perdue");
            return receipt;
        }
    }

    @Test public void additionTargetsSelectedWarehouseAndKeepsIdentity()
            throws Exception {
        StockMovement.apply(server, line(false, 4));
        JSONObject movement = server.movements.get(0);
        assertEquals(42, movement.getInt("product_id"));
        assertEquals(3, movement.getInt("warehouse_id"));
        assertEquals(4, movement.getInt("qty"));
        assertEquals(UUID, movement.getString("movementcode"));
        assertEquals("Comptage camion", movement.getString("movementlabel"));
        assertEquals(0, server.stockReads);
    }

    @Test public void replacementCanIncreaseFractionalStock() throws Exception {
        StockMovement.apply(server, line(true, 12));
        assertEquals(3.5, server.movements.get(0).getDouble("qty"), 0);
    }

    @Test public void replacementCanEmptyWarehouse() throws Exception {
        StockMovement.apply(server, line(true, 0));
        assertEquals(-8.5, server.movements.get(0).getDouble("qty"), 0);
    }

    @Test public void replacementIgnoresOtherWarehouses() throws Exception {
        server.levels = "{\"4\":{\"real\":120}}";
        StockMovement.apply(server, line(true, 5));
        assertEquals(5, server.movements.get(0).getInt("qty"));
    }

    @Test public void emptyDolibarrArrayMeansZeroStock() throws Exception {
        server.levels = "[]";
        StockMovement.apply(server, line(true, 7));
        assertEquals(7, server.movements.get(0).getInt("qty"));
    }

    @Test public void unchangedStockNeedsNoMovement() throws Exception {
        server.levels = "{\"3\":{\"real\":4}}";
        StockMovement.apply(server, line(true, 4));
        assertTrue(server.movements.isEmpty());
    }

    @Test public void unreadableStockStopsBeforeWrite() {
        server.levels = "{\"3\":{}}";
        assertThrows(JSONException.class, () -> StockMovement.apply(server,
                line(true, 4)));
        assertTrue(server.movements.isEmpty());
    }

    @Test public void duplicateSkipsStockReadAndWrite() throws Exception {
        server.existing = "[{\"id\":94}]";
        StockMovement.apply(server, line(true, 4));
        assertEquals(0, server.stockReads);
        assertTrue(server.movements.isEmpty());
    }

    @Test public void retryAfterLostReceiptDoesNotAddTwice() throws Exception {
        InventoryLine entry = line(false, 3);
        server.loseResponse = true;
        assertThrows(IOException.class, () -> StockMovement.apply(server,
                entry));
        StockMovement.apply(server, entry);
        assertEquals(1, server.movements.size());
    }

    @Test public void zeroReceiptCannotConfirmLine() {
        server.receipt = "0";
        assertThrows(IOException.class, () -> StockMovement.apply(server,
                line(false, 1)));
    }

    @Test public void malformedReceiptCannotConfirmLine() {
        server.receipt = "{}";
        assertThrows(NumberFormatException.class, () -> StockMovement
                .apply(server, line(false, 1)));
    }

    @Test public void deniedLookupStopsBeforeAnyWrite() {
        assertThrows(DolibarrHttpException.class, () -> StockMovement
                .apply((path, body) -> {
            assertNull(body);
            throw new DolibarrHttpException(403);
        }, line(false, 1)));
    }

    @Test public void distinguishesValidationErrorsFromTemporaryFailures() {
        for (int code : new int[]{400, 422})
                assertTrue(new DolibarrHttpException(code).isValidationError());
        for (int code : new int[]{401, 403, 429, 500, 503}) {
            assertFalse(new DolibarrHttpException(code).isValidationError());
        }
    }
}
