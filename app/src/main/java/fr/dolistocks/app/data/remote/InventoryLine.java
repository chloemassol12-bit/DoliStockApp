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

    /**
     * Capture les données nécessaires à l’envoi d’une ligne.
     *
     * @param list liste propriétaire de la ligne
     * @param reference référence produit
     * @param quantity quantité saisie
     * @param warehouse identifiant Dolibarr du dépôt
     * @param product identifiant Dolibarr du produit
     */
    InventoryLine(StockList list, String reference, int quantity, int warehouse, int product) {
        this.list = list;
        this.reference = reference;
        this.quantity = quantity;
        this.uuid = UUID.fromString(list.lineIds.get(reference)).toString();
        this.warehouse = warehouse;
        this.product = product;
    }
}
