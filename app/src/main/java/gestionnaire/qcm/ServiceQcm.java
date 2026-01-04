package gestionnaire.qcm;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

import org.json.JSONArray;
import org.json.JSONObject;

import gestionnaire.protocol.CodeErreur;
import gestionnaire.protocol.MessageQcm;
import gestionnaire.protocol.QcmJson;
import gestionnaire.protocol.Service;
import gestionnaire.utilisateur.StockUtilisateur;
import gestionnaire.utilisateur.TentativeQcm;
import gestionnaire.utilisateur.Utilisateur;

public class ServiceQcm {

    private final Map<String, QcmList> qcms; // chargés une fois au démarrage
    private final StockUtilisateur stockUtilisateur;

    private final Map<String, SessionQcm> sessions = new HashMap<>();
    private final Random rng = new Random();

    public ServiceQcm(Map<String, QcmList> qcms, StockUtilisateur stockUtilisateur) {
        if (qcms == null) throw new IllegalArgumentException("qcms null");
        if (stockUtilisateur == null) throw new IllegalArgumentException("stockUtilisateur null");
        this.qcms = qcms;
        this.stockUtilisateur = stockUtilisateur;
    }

    public MessageQcm traiterQcmRequete(JSONObject contenu) {
        if (!contenu.has("pseudo")) {
            return QcmJson.reponseErreur(Service.QCM_REQUETE, CodeErreur.CHAMP_MANQUANT, "pseudo manquant");
        }
        if (!contenu.has("idQcm")) {
            return QcmJson.reponseErreur(Service.QCM_REQUETE, CodeErreur.CHAMP_MANQUANT, "idQcm manquant");
        }

        String pseudo = contenu.getString("pseudo");
        String idQcm = contenu.getString("idQcm");

        if (pseudo == null || pseudo.isBlank() || idQcm == null || idQcm.isBlank()) {
            return QcmJson.reponseErreur(Service.QCM_REQUETE, CodeErreur.CHAMP_INVALIDE, "pseudo/idQcm vide");
        }

        Utilisateur u = stockUtilisateur.get(pseudo);
        if (u == null) {
            return QcmJson.reponseErreur(Service.QCM_REQUETE, CodeErreur.UTILISATEUR_NON_AUTHENTIFIE, "Utilisateur inconnu");
        }

        QcmList qcm = qcms.get(idQcm);
        if (qcm == null) {
            return QcmJson.reponseErreur(Service.QCM_REQUETE, CodeErreur.QCM_INTROUVABLE, "QCM introuvable");
        }

        String idSession = genererIdSession();
        SessionQcm s = new SessionQcm(idSession, pseudo, idQcm, qcm.questions.size());
        sessions.put(idSession, s);

        return reponseQuestion(s);
    }

    public MessageQcm traiterReponse(JSONObject contenu) {
        if (!contenu.has("idSession")) {
            return QcmJson.reponseErreur(Service.QCM_REQUETE, CodeErreur.CHAMP_MANQUANT, "idSession manquant");
        }
        if (!contenu.has("numeroQuestion")) {
            return QcmJson.reponseErreur(Service.QCM_REQUETE, CodeErreur.CHAMP_MANQUANT, "numeroQuestion manquant");
        }
        if (!contenu.has("choix")) {
            return QcmJson.reponseErreur(Service.QCM_REQUETE, CodeErreur.CHAMP_MANQUANT, "choix manquant");
        }

        String idSession = contenu.getString("idSession");
        int numeroQuestion = contenu.getInt("numeroQuestion");
        int choix = contenu.getInt("choix");

        if (idSession == null || idSession.isBlank()) {
            return QcmJson.reponseErreur(Service.QCM_REQUETE, CodeErreur.CHAMP_INVALIDE, "idSession vide");
        }
        if (numeroQuestion < 0 || numeroQuestion > 19) {
            return QcmJson.reponseErreur(Service.QCM_REQUETE, CodeErreur.CHAMP_INVALIDE, "numeroQuestion invalide");
        }
        if (choix < 0 || choix > 3) {
            return QcmJson.reponseErreur(Service.QCM_REQUETE, CodeErreur.CHAMP_INVALIDE, "choix invalide (0..3)");
        }

        SessionQcm s = sessions.get(idSession);
        if (s == null) {
            return QcmJson.reponseErreur(Service.QCM_REQUETE, CodeErreur.MESSAGE_INVALIDE, "Session inconnue");
        }

        QcmList qcm = qcms.get(s.idQcm);
        if (qcm == null) {
            sessions.remove(idSession);
            return QcmJson.reponseErreur(Service.QCM_REQUETE, CodeErreur.QCM_INTROUVABLE, "QCM introuvable");
        }

        s.choix[numeroQuestion] = choix;
        s.indexCourant = numeroQuestion + 1;

        if (s.indexCourant < qcm.questions.size()) {
            return reponseQuestion(s);
        }

        return correctionFinaleEtSave(s, qcm);
    }

    private MessageQcm reponseQuestion(SessionQcm s) {
        QcmList qcm = qcms.get(s.idQcm);
        QuestionQcm q = qcm.questions.get(s.indexCourant);

        JSONObject out = new JSONObject();
        out.put("idSession", s.idSession);
        out.put("idQcm", s.idQcm);
        out.put("nbQuestions", qcm.questions.size());
        out.put("numeroQuestion", s.indexCourant);
        out.put("intitule", q.intitule);

        JSONArray props = new JSONArray();
        props.put(q.p1);
        props.put(q.p2);
        props.put(q.p3);
        out.put("propositions", props);

        return QcmJson.reponseSucces(Service.QCM_REQUETE, out);
    }

    private MessageQcm correctionFinaleEtSave(SessionQcm s, QcmList qcm) {
        int bonnes = 0, mauvaises = 0, nonReponses = 0;

        for (int i = 0; i < qcm.questions.size(); i++) {
            int c = s.choix[i];
            if (c == 0) nonReponses++;
            else if (c == qcm.questions.get(i).bonne) bonnes++;
            else mauvaises++;
        }

        stockUtilisateur.ajouterTentative(
            s.pseudo,
            new TentativeQcm(s.idQcm, bonnes, mauvaises, nonReponses, System.currentTimeMillis())
        );

        Double m = stockUtilisateur.moyenneAutres(s.idQcm, s.pseudo);
        double moyenneAutres = (m == null) ? -1.0 : m;

        JSONObject out = new JSONObject();
        out.put("idSession", s.idSession);
        out.put("bonnes", bonnes);
        out.put("mauvaises", mauvaises);
        out.put("nonReponses", nonReponses);
        out.put("moyenneAutres", moyenneAutres);

        sessions.remove(s.idSession);

        return QcmJson.reponseSucces(Service.QCM_REQUETE, out);
    }

    private String genererIdSession() {
        long t = System.currentTimeMillis();
        int r = 10000 + rng.nextInt(90000);
        return "S_" + t + "_" + r;
    }
}