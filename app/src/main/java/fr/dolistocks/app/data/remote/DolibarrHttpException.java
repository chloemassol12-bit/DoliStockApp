package fr.dolistocks.app.data.remote;

import java.io.IOException;

/** Échec HTTP de Dolibarr. Le corps de la réponse peut contenir des données privées. */
public final class DolibarrHttpException extends IOException {
    private final int status;

    DolibarrHttpException(int status) {
        super("Dolibarr HTTP " + status);
        this.status = status;
    }

    public int getStatus() {
        return status;
    }

    boolean isValidationError() {
        return status == 400 || status == 422;
    }
}
