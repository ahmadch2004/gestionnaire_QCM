package gestionnaire.serveur;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;

import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken;
import org.eclipse.paho.client.mqttv3.MqttCallback;
import org.eclipse.paho.client.mqttv3.MqttClient;

import org.eclipse.paho.client.mqttv3.MqttException;
import org.eclipse.paho.client.mqttv3.MqttMessage;

import org.json.JSONArray;
import org.json.JSONObject;

import gestionnaire.protocol.CodeErreur;
import gestionnaire.protocol.MessageQcm;
import gestionnaire.protocol.QcmJson;
import gestionnaire.protocol.Service;
import gestionnaire.qcm.ChargeurQcm;
import gestionnaire.qcm.QcmList;
import gestionnaire.qcm.ServiceQcm;
import gestionnaire.utilisateur.ServiceException;
import gestionnaire.utilisateur.ServiceUtilisateur;
import gestionnaire.utilisateur.StockUtilisateur;

public class ServeurQcmMqtt {

    private static final String TOPIC_REQ = "qcm/req";
    private static final String TOPIC_REP_PREFIX = "qcm/rep/";

    private final MqttClient mqtt;
    private final ServiceUtilisateur serviceUtilisateur;
    private final ServiceQcm serviceQcm;

    public ServeurQcmMqtt(String brokerUri, Path usersFile, Path qcmsFile) throws Exception {
        StockUtilisateur stockUtilisateur = new StockUtilisateur(usersFile);
        this.serviceUtilisateur = new ServiceUtilisateur(stockUtilisateur);

        Map<String, QcmList> qcms = ChargeurQcm.chargerDepuisFichier(qcmsFile);
        this.serviceQcm = new ServiceQcm(qcms, stockUtilisateur);

        String clientId = "srv-" + UUID.randomUUID();
        this.mqtt = new MqttClient(brokerUri, clientId);
    }

    public void demarrer() throws Exception {

        mqtt.setCallback(new MqttCallback() {
            @Override
            public void connectionLost(Throwable cause) {}

            @Override
            public void messageArrived(String topic, MqttMessage message) throws Exception {
                String brut = new String(message.getPayload(), StandardCharsets.UTF_8);

                MessageQcm req;
                try {
                    req = QcmJson.lireMessage(brut);
                } catch (Exception e) {
                    MessageQcm rep = QcmJson.reponseErreur(
                            Service.AUTHENTIFICATION,
                            CodeErreur.MESSAGE_INVALIDE,
                            "JSON invalide"
                    );
                    publierVersPseudo("inconnu", rep.toString());
                    return;
                }

                
                String pseudo = extrairePseudoStrict(req);

                MessageQcm rep = traiter(req);
                publierVersPseudo(pseudo, rep.toString());
            }

            @Override
            public void deliveryComplete(IMqttDeliveryToken token) {}
        });

        mqtt.connect();
        mqtt.subscribe(TOPIC_REQ, 1);
    }

    private void publierVersPseudo(String pseudo, String payload) throws MqttException {
        if (pseudo == null || pseudo.isBlank()) pseudo = "inconnu";

        String topicRep = TOPIC_REP_PREFIX + pseudo;
        MqttMessage msg = new MqttMessage(payload.getBytes(StandardCharsets.UTF_8));
        msg.setQos(1);
        mqtt.publish(topicRep, msg);
    }

    private String extrairePseudoStrict(MessageQcm req) {
        JSONObject c = req.contenu();

        if (!c.has("pseudo")) {
            throw new IllegalArgumentException("Champ 'pseudo' manquant");
        }

        String p = c.getString("pseudo"); 
        if (p == null || p.isBlank()) {
            throw new IllegalArgumentException("Champ 'pseudo' vide");
        }

        return p;
    }

    private MessageQcm traiter(MessageQcm req) {
        String service = req.service();
        JSONObject contenu = req.contenu();

        try {
            if (Service.REGISTER.equals(service)) return traiterRegister(contenu);
            if (Service.AUTHENTIFICATION.equals(service)) return traiterAuth(contenu);
            if (Service.SUPPRESSION.equals(service)) return traiterSuppression(contenu);
            if (Service.HISTORIQUE.equals(service)) return traiterHistorique(contenu);
            if (Service.SCORES.equals(service)) return traiterScores(contenu);
            if (Service.QCM_REQUETE.equals(service)) return traiterQcm(contenu);

            return QcmJson.reponseErreur(service, CodeErreur.MESSAGE_INVALIDE, "Service inconnu");

        } catch (ServiceException e) {
            return QcmJson.reponseErreur(service, e.codeErreur, e.getMessage());

        } catch (Exception e) {
            return QcmJson.reponseErreur(service, CodeErreur.MESSAGE_INVALIDE, "Erreur serveur: " + e.getMessage());
        }
    }

    private MessageQcm traiterRegister(JSONObject contenu) {
        if (!contenu.has("pseudo")) throw new IllegalArgumentException("pseudo manquant");
        if (!contenu.has("motDePasse")) throw new IllegalArgumentException("motDePasse manquant");
        if (!contenu.has("email")) throw new IllegalArgumentException("email manquant");

        String pseudo = contenu.getString("pseudo");
        String motDePasse = contenu.getString("motDePasse");
        String email = contenu.getString("email");

        serviceUtilisateur.inscription(pseudo, motDePasse, email);
        return QcmJson.reponseRegisterOk();
    }

    private MessageQcm traiterAuth(JSONObject contenu) {
        if (!contenu.has("pseudo")) throw new IllegalArgumentException("pseudo manquant");
        if (!contenu.has("motDePasse")) throw new IllegalArgumentException("motDePasse manquant");

        String pseudo = contenu.getString("pseudo");
        String motDePasse = contenu.getString("motDePasse");

        serviceUtilisateur.authentifier(pseudo, motDePasse);
        return QcmJson.reponseAuthentOk();
    }

    private MessageQcm traiterSuppression(JSONObject contenu) {
        if (!contenu.has("pseudo")) throw new IllegalArgumentException("pseudo manquant");
        if (!contenu.has("motDePasse")) throw new IllegalArgumentException("motDePasse manquant");

        String pseudo = contenu.getString("pseudo");
        String motDePasse = contenu.getString("motDePasse");

        serviceUtilisateur.supprimerUtilisateur(pseudo, motDePasse);

        JSONObject ok = new JSONObject();
        ok.put("message", "SUPPR_OK");
        return QcmJson.reponseSucces(Service.SUPPRESSION, ok);
    }

    private MessageQcm traiterHistorique(JSONObject contenu) {
        if (!contenu.has("pseudo")) throw new IllegalArgumentException("pseudo manquant");
        if (!contenu.has("motDePasse")) throw new IllegalArgumentException("motDePasse manquant");

        String pseudo = contenu.getString("pseudo");
        String motDePasse = contenu.getString("motDePasse");

        JSONArray items = serviceUtilisateur.historique(pseudo, motDePasse);
        return QcmJson.reponseHistorique(items);
    }

    private MessageQcm traiterScores(JSONObject contenu) {
        if (!contenu.has("pseudo")) throw new IllegalArgumentException("pseudo manquant");
        if (!contenu.has("motDePasse")) throw new IllegalArgumentException("motDePasse manquant");

        String pseudo = contenu.getString("pseudo");
        String motDePasse = contenu.getString("motDePasse");

        JSONArray scores = serviceUtilisateur.scoresMoyensAutres(pseudo, motDePasse);
        
        return QcmJson.reponseScores(scores);
    }

    private MessageQcm traiterQcm(JSONObject contenu) {
       
        if (!contenu.isNull("idSession")) {
            return serviceQcm.traiterReponse(contenu);
        }

      
        if (!contenu.has("pseudo")) throw new IllegalArgumentException("pseudo manquant");
        if (!contenu.has("motDePasse")) throw new IllegalArgumentException("motDePasse manquant");
        if (!contenu.has("idQcm")) throw new IllegalArgumentException("idQcm manquant");

        String pseudo = contenu.getString("pseudo");
        String motDePasse = contenu.getString("motDePasse");
      

        serviceUtilisateur.authentifier(pseudo, motDePasse);
        return serviceQcm.traiterQcmRequete(contenu);
    }

    public static void main(String[] args) throws Exception {
        String broker = "tcp://10.11.43.107:1883";

        Path usersFile = Path.of("Json_files", "utilisateurs.json");
        Path qcmsFile = Path.of("Json_files", "qcms.json");

        ServeurQcmMqtt s = new ServeurQcmMqtt(broker, usersFile, qcmsFile);
        s.demarrer();

        for (;;) Thread.sleep(60_000);
    }
}