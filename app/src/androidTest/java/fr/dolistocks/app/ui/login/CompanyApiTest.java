package fr.dolistocks.app.ui.login;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import fr.dolistocks.app.data.remote.DolibarrFixture;
import fr.dolistocks.app.data.remote.DolibarrHttpException;
import fr.dolistocks.app.data.remote.MobileApi;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

/** Vérifie les droits du compte indépendamment des écrans Android. */
@RunWith(AndroidJUnit4.class)
public class CompanyApiTest {
    private final DolibarrFixture server = new DolibarrFixture();

    @Before public void startServer() throws Exception {
        server.start();
    }

    @After public void closeServer() throws Exception {
        server.close();
    }

    private CompanyApi connect(String password) throws Exception {
        return CompanyApi.fetch(MobileApi.TEST_BASE, server.login(), password);
    }

    @Test public void forbiddenMetadataFallsBackToLogin() throws Exception {
        server.reject("/api/index.php/users/info", 403);
        server.reject("/api/index.php/setup/company", 403);
        CompanyApi company = connect("recette");
        assertEquals(server.login(), company.login);
        assertEquals(server.login(), company.name);
    }

    @Test public void unavailableCompanyPropagatesFailure() throws Exception {
        server.reject("/api/index.php/setup/company", 503);
        try {
            connect("recette");
            fail("La panne du serveur doit être signalée.");
        } catch (DolibarrHttpException error) {
            assertEquals(503, error.getStatus());
        }
    }

    @Test public void invalidPasswordPreventsLogin() throws Exception {
        try {
            connect("incorrect");
            fail("Le mot de passe incorrect doit être refusé.");
        } catch (DolibarrHttpException error) {
            assertEquals(403, error.getStatus());
        }
    }
}
