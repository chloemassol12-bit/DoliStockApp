package fr.dolistocks.app.data.remote;

import java.io.IOException;

/**
 * Échec HTTP de Dolibarr. Le corps de la réponse peut contenir des données
 * privées.
 */
public final class DolibarrHttpException extends IOException {
    private final int status;

    /**
     * Construit une erreur à partir du statut renvoyé par le serveur.
     *
     * @param status code de réponse HTTP
     */
    DolibarrHttpException(int status) {
        super("Dolibarr HTTP " + status);
        this.status = status;
    }

    /**
     * Renvoie le statut fourni par Dolibarr.
     *
     * @return code de réponse HTTP
     */
    public int getStatus() {
        return status;
    }

    /**
     * Indique si le serveur a refusé la saisie.
     *
     * @return vrai pour les statuts 400 et 422
     */
    boolean isValidationError() {
        return status == 400 || status == 422;
    }
}
