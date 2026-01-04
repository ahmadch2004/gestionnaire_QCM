package gestionnaire.protocol;

import static org.junit.jupiter.api.Assertions.*;

import org.json.JSONObject;
import org.json.JSONArray;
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

    //ce test échoue
    // @Test
    // void testSerialisationJson() {
    //     MessageQcm msg = QcmJson.requeteConnexion("bob", "pwd");

    //     String json = msg.toString();
    //     assertNotNull(json);

    //     MessageQcm lu = QcmJson.lireMessage(json);

    //     assertEquals(Service.AUTHENTIFICATION, lu.service());
    //     assertEquals("bob", lu.contenu().getString("pseudo"));

        
    //     assertEquals("nop", lu.contenu().getString("motDePasse"));

    //     System.out.println("test passed"); // won't run
    // }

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

    @Test
    void testRequeteQcmContientChampsAttendus() {
        MessageQcm msg = QcmJson.requeteQcm("bob", "pwd", "qcm1");

        assertNotNull(msg);
        assertEquals(Service.QCM_REQUETE, msg.service());
        assertFalse(msg.estReponse());

        JSONObject c = msg.contenu();
        assertEquals("bob", c.getString("pseudo"));
        assertEquals("pwd", c.getString("motDePasse"));
        assertEquals("qcm1", c.getString("idQcm"));
    }

    @Test
    void testRequeteReponseContientChampsAttendus() {
        MessageQcm msg = QcmJson.requeteReponse("bob", "S_123", 7, 2);

        assertNotNull(msg);
        assertEquals(Service.QCM_REQUETE, msg.service());
        assertFalse(msg.estReponse());

        JSONObject c = msg.contenu();
        assertEquals("bob", c.getString("pseudo"));
        assertEquals("S_123", c.getString("idSession"));
        assertEquals(7, c.getInt("numeroQuestion"));
        assertEquals(2, c.getInt("choix"));
    }

    @Test
    void testRequeteHistoriqueContientChampsAttendus() {
        MessageQcm msg = QcmJson.requeteHistorique("alice", "secret");

        assertNotNull(msg);
        assertEquals(Service.HISTORIQUE, msg.service());
        assertFalse(msg.estReponse());

        JSONObject c = msg.contenu();
        assertEquals("alice", c.getString("pseudo"));
        assertEquals("secret", c.getString("motDePasse"));
    }

    @Test
    void testRequeteScoresContientChampsAttendus() {
        MessageQcm msg = QcmJson.requeteScores("alice", "secret");

        assertNotNull(msg);
        assertEquals(Service.SCORES, msg.service());
        assertFalse(msg.estReponse());

        JSONObject c = msg.contenu();
        assertEquals("alice", c.getString("pseudo"));
        assertEquals("secret", c.getString("motDePasse"));
    }

    @Test
    void testRequeteSuppressionContientChampsAttendus() {
        MessageQcm msg = QcmJson.requeteSuppression("alice", "secret");

        assertNotNull(msg);
        assertEquals(Service.SUPPRESSION, msg.service());
        assertFalse(msg.estReponse());

        JSONObject c = msg.contenu();
        assertEquals("alice", c.getString("pseudo"));
        assertEquals("secret", c.getString("motDePasse"));
    }

    @Test
    void testReponseErreurRemplitChampsErreur() {
        MessageQcm rep = QcmJson.reponseErreur(Service.AUTHENTIFICATION, CodeErreur.MAUVAIS_IDENTIFIANTS, "nope");

        assertTrue(rep.estReponse());
        assertTrue(rep.estErreur());
        assertFalse(rep.estSucces());

        assertEquals(Service.AUTHENTIFICATION, rep.service());
        assertEquals(Status.ERREUR, rep.statut());
        assertEquals(CodeErreur.MAUVAIS_IDENTIFIANTS, rep.codeErreur());
        assertEquals("nope", rep.messageErreur());

        assertNotNull(rep.contenu());
        assertEquals(0, rep.contenu().length()); // contenu vide
    }

    @Test
    void testReponseQuestionContientPropositionsDansLeBonOrdre() {
        MessageQcm rep = QcmJson.reponseQuestion("S_1", 3, "Q?", "A", "B", "C");

        assertTrue(rep.estReponse());
        assertTrue(rep.estSucces());
        assertEquals(Service.QCM_REQUETE, rep.service());

        JSONObject c = rep.contenu();
        assertEquals("S_1", c.getString("idSession"));
        assertEquals(3, c.getInt("numeroQuestion"));
        assertEquals("Q?", c.getString("intitule"));

        JSONArray props = c.getJSONArray("propositions");
        assertEquals(3, props.length());
        assertEquals("A", props.getString(0));
        assertEquals("B", props.getString(1));
        assertEquals("C", props.getString(2));
    }

    @Test
    void testReponseCorrectionContientTousLesChamps() {
        MessageQcm rep = QcmJson.reponseCorrection("S_9", 12, 6, 2, 10.5);

        assertTrue(rep.estReponse());
        assertTrue(rep.estSucces());
        assertEquals(Service.QCM_REQUETE, rep.service());

        JSONObject c = rep.contenu();
        assertEquals("S_9", c.getString("idSession"));
        assertEquals(12, c.getInt("bonnes"));
        assertEquals(6, c.getInt("mauvaises"));
        assertEquals(2, c.getInt("nonReponses"));
        assertEquals(10.5, c.getDouble("moyenneAutres"), 1e-9);
    }

    @Test
    void testReponseHistoriqueNullDonneTableauVide() {
        MessageQcm rep = QcmJson.reponseHistorique(null);

        assertTrue(rep.estReponse());
        assertTrue(rep.estSucces());
        assertEquals(Service.HISTORIQUE, rep.service());

        JSONObject c = rep.contenu();
        assertTrue(c.has("items"));
        assertEquals(0, c.getJSONArray("items").length());
    }

    @Test
    void testSerialisationDeserialisationConserveErreurEtChamps() {
        MessageQcm original = QcmJson.reponseErreur(Service.SCORES, CodeErreur.UTILISATEUR_NON_AUTHENTIFIE, "stop");

        String json = original.toString();
        assertNotNull(json);

        MessageQcm lu = QcmJson.lireMessage(json);

        assertEquals(original.service(), lu.service());
        assertEquals(original.statut(), lu.statut());
        assertEquals(original.codeErreur(), lu.codeErreur());
        assertEquals(original.messageErreur(), lu.messageErreur());
        assertTrue(lu.estReponse());
        assertTrue(lu.estErreur());
        assertNotNull(lu.contenu());
    }

}