package fr.dolistocks.app.data.remote;

import fr.dolistocks.app.data.demo.DemoStock.StockList;
import java.util.UUID;

/** Capture la ligne à envoyer avant de quitter le thread de l’interface. */
final class InventoryLine {
    final StockList list;
    final String reference;
    final String uuid;
    final int quantity;
    final int warehouse;
    final int product;

    InventoryLine(StockList list, String reference, int quantity, int warehouse, int product) {
        this.list = list;
        this.reference = reference;
        this.quantity = quantity;
        this.uuid = UUID.fromString(list.lineIds.get(reference)).toString();
        this.warehouse = warehouse;
        this.product = product;
    }
}
