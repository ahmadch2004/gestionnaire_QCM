package gestionnaire.protocol;

import org.json.JSONArray;
import org.json.JSONObject;

public class QcmJson {

    private QcmJson() {}


    private static JSONObject contenuOuVide(JSONObject json) {

        if (json.isNull("contenu")) {
            return new JSONObject();
        }
        return json.getJSONObject("contenu");

    }

    private static JSONObject contenuVide() {
        return new JSONObject();
    }

    private static JSONArray propositions(String p1, String p2, String p3) {
        JSONArray arr = new JSONArray();
        arr.put(p1);
        arr.put(p2);
        arr.put(p3);
        return arr;
    }


    public static MessageQcm requeteInscription(String pseudo, String motDePasse, String email) {
        JSONObject contenu = new JSONObject();
        contenu.put("pseudo", pseudo);
        contenu.put("motDePasse", motDePasse);
        contenu.put("email", email);

        return new MessageQcm(Service.REGISTER, null, null, null, contenu);
    }

   
    public static MessageQcm requeteConnexion(String pseudo, String motDePasse) {
        JSONObject contenu = new JSONObject();
        contenu.put("pseudo", pseudo);
        contenu.put("motDePasse", motDePasse);

        return new MessageQcm(Service.AUTHENTIFICATION, null, null, null, contenu);
    }

   
    public static MessageQcm requeteQcm(String pseudo, String motDePasse, String idQcm) {
        JSONObject contenu = new JSONObject();
        contenu.put("pseudo", pseudo);
        contenu.put("motDePasse", motDePasse);
        contenu.put("idQcm", idQcm);
        return new MessageQcm(Service.QCM_REQUETE, null, null, null, contenu);
    }
   
    public static MessageQcm requeteReponse(String pseudo, String idSession, int numeroQuestion, int choix) {
        JSONObject contenu = new JSONObject();
        contenu.put("pseudo", pseudo);
        contenu.put("idSession", idSession);
        contenu.put("numeroQuestion", numeroQuestion);
        contenu.put("choix", choix);

        return new MessageQcm(Service.QCM_REQUETE, null, null, null, contenu);
    }

   
    public static MessageQcm requeteHistorique(String pseudo, String motDePasse) {
        JSONObject contenu = new JSONObject();
        contenu.put("pseudo", pseudo);
        contenu.put("motDePasse", motDePasse);
        return new MessageQcm(Service.HISTORIQUE, null, null, null, contenu);
    }

   
    public static MessageQcm requeteScores(String pseudo, String motDePasse) {
        JSONObject contenu = new JSONObject();
        contenu.put("pseudo", pseudo);
        contenu.put("motDePasse", motDePasse);
        return new MessageQcm(Service.SCORES, null, null, null, contenu);
    }

   
    // public static MessageQcm requeteLogout() {
    //     return new MessageQcm(Service.LOGOUT, null, null, null, contenuVide());
    // }

  

    public static MessageQcm reponseSucces(String serviceRequete, JSONObject contenu) {
        return new MessageQcm(serviceRequete, Status.OK, null, null, contenu);
    }

    public static MessageQcm reponseErreur(String serviceRequete, String codeErreur, String messageErreur) {
        return new MessageQcm(serviceRequete, Status.ERREUR, codeErreur, messageErreur, new JSONObject());
    }

   
    public static MessageQcm reponseAuthentOk() {
        JSONObject contenu = new JSONObject();
        contenu.put("message", "AUTH_OK");
        return reponseSucces(Service.AUTHENTIFICATION, contenu);
    }

    
    public static MessageQcm reponseRegisterOk() {
        JSONObject contenu = new JSONObject();
        contenu.put("message", "REGISTER_OK");
        return reponseSucces(Service.REGISTER, contenu);
    }

    
    // public static MessageQcm reponseDebutQcm(String idSession, String idQcm, int nbQuestions) {
    //     JSONObject contenu = new JSONObject();
    //     contenu.put("idSession", idSession);
    //     contenu.put("idQcm", idQcm);
    //     contenu.put("nbQuestions", nbQuestions);

    //     return reponseSucces(Service.QCM_REQUETE, contenu);
    // }

    
    public static MessageQcm reponseQuestion(String idSession, int numeroQuestion, String intitule, String prop1, String prop2, String prop3) {
        JSONObject contenu = new JSONObject();
        contenu.put("idSession", idSession);
        contenu.put("numeroQuestion", numeroQuestion);
        contenu.put("intitule", intitule);
        contenu.put("propositions", propositions(prop1, prop2, prop3));

       
        return reponseSucces(Service.QCM_REQUETE, contenu);
    }

    
    // public static MessageQcm reponseReponseRecue(String idSession, int numeroQuestion) {
    //     JSONObject contenu = new JSONObject();
    //     contenu.put("idSession", idSession);
    //     contenu.put("numeroQuestion", numeroQuestion);
    //     contenu.put("message", "REPONSE_RECUE");

    //     return reponseSucces(Service.QCM_REQUETE, contenu);
    // }

    
    public static MessageQcm reponseCorrection(
            String idSession,
            int bonnes,
            int mauvaises,
            int nonReponses,
            double moyenneAutres
    ) {
        JSONObject contenu = new JSONObject();
        contenu.put("idSession", idSession);
        contenu.put("bonnes", bonnes);
        contenu.put("mauvaises", mauvaises);
        contenu.put("nonReponses", nonReponses);
        contenu.put("moyenneAutres", moyenneAutres);


        return reponseSucces(Service.QCM_REQUETE, contenu);
    }


    public static MessageQcm reponseHistorique(JSONArray items) {
        JSONObject contenu = new JSONObject();
        if (items == null) {
            contenu.put("items", new JSONArray());
        } else {
            contenu.put("items", items);
        }
        return reponseSucces(Service.HISTORIQUE, contenu);
    }

    public static MessageQcm reponseScores(JSONArray scores) {
        JSONObject contenu = new JSONObject();
        if (scores == null) {
            contenu.put("scores", new JSONArray());
        } else {
            contenu.put("scores", scores);
        }
        return reponseSucces(Service.SCORES, contenu);
    }

    public static MessageQcm lireMessage(String brut) {
        JSONObject json = new JSONObject(brut);

        String service = json.getString("service");

        String statut = null;
        if (!json.isNull("statut")) {
            statut = json.getString("statut");
        }

        String codeErreur = null;
        if (!json.isNull("codeErreur")) {
            codeErreur = json.getString("codeErreur");
        }

        String messageErreur = null;
        if (!json.isNull("messageErreur")) {
            messageErreur = json.getString("messageErreur");
        }

        JSONObject contenu = contenuOuVide(json);

        return new MessageQcm(service, statut, codeErreur, messageErreur, contenu);
    }

    public static MessageQcm requeteSuppression(String pseudo, String motDePasse) {
        JSONObject contenu = new JSONObject();
        contenu.put("pseudo", pseudo);
        contenu.put("motDePasse", motDePasse);
        return new MessageQcm(Service.SUPPRESSION, null, null, null, contenu);
    }
}