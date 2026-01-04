package gestionnaire.protocol;

import static org.junit.jupiter.api.Assertions.*;

import org.json.JSONObject;
import org.junit.jupiter.api.Test;

public class QcmJsonTest {

    @Test
    void testCreationMessageInscription() {
        MessageQcm msg = QcmJson.requeteInscription(
                "alice",
                "secret",
                "alice@mail.com"
        );

        assertNotNull(msg);
        assertEquals(Service.REGISTER, msg.service());
        assertFalse(msg.estReponse());

        JSONObject contenu = msg.contenu();
        assertEquals("alice", contenu.getString("pseudo"));
        assertEquals("secret", contenu.getString("motDePasse"));
        assertEquals("alice@mail.com", contenu.getString("email"));
    }

    @Test
    void testReponseSucces() {
        JSONObject contenu = new JSONObject();
        contenu.put("ok", true);

        MessageQcm msg = QcmJson.reponseSucces(Service.QCM_REQUETE, contenu);

        assertTrue(msg.estReponse());
        assertTrue(msg.estSucces());
        assertEquals(Service.QCM_REQUETE, msg.service());
        assertTrue(msg.contenu().getBoolean("ok"));
    }

    @Test
    void testSerialisationJson() {
        MessageQcm msg = QcmJson.requeteConnexion("bob", "pwd");

        String json = msg.toString();
        assertNotNull(json);

        MessageQcm lu = QcmJson.lireMessage(json);

        assertEquals(Service.AUTHENTIFICATION, lu.service());
        assertEquals("bob", lu.contenu().getString("pseudo"));
        assertEquals("pwd", lu.contenu().getString("motDePasse"));
        System.out.println("test passed");
    }
}