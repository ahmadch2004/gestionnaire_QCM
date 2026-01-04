package gestionnaire.client;

import java.nio.charset.StandardCharsets;
import java.util.Scanner;
import java.util.UUID;

import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken;
import org.eclipse.paho.client.mqttv3.MqttCallback;
import org.eclipse.paho.client.mqttv3.MqttClient;
import org.eclipse.paho.client.mqttv3.MqttMessage;
import org.json.JSONArray;
import org.json.JSONObject;

import gestionnaire.protocol.MessageQcm;
import gestionnaire.protocol.QcmJson;

public class ClientQcmMqtt {

    private static final String TOPIC_REQ = "qcm/req";
    private static final String TOPIC_REP_PREFIX = "qcm/rep/";

    private final MqttClient mqtt;

    
    private String pseudo = null;
    private String motDePasse = null;

   
    private String idSession = null;
    private String idQcm = null;
    private int nbQuestions = 0;
    private int numeroQuestionCourant = -1;

    
    private final Object lock = new Object();
    private String lastPayload = null;

    public ClientQcmMqtt(String brokerUri) throws Exception {
        String clientId = "cli-" + UUID.randomUUID();
        this.mqtt = new MqttClient(brokerUri, clientId);
    }

    public void demarrer() throws Exception {
        mqtt.setCallback(new MqttCallback() {
            @Override
            public void connectionLost(Throwable cause) {}

            @Override
            public void messageArrived(String topic, MqttMessage message) {
                String payload = new String(message.getPayload(), StandardCharsets.UTF_8);
                synchronized (lock) {
                    lastPayload = payload;
                    lock.notifyAll();
                }
            }

            @Override
            public void deliveryComplete(IMqttDeliveryToken token) {}
        });

        mqtt.connect();
        System.out.println("Connecté au broker MQTT.");

       
        boucleConsole();
    }

    private void boucleConsole() throws Exception {
        Scanner sc = new Scanner(System.in);

        while (true) {
            afficherMenu();
            String choix = sc.nextLine().trim();

            try {
                if (choix.equals("0")) {
                    System.out.println("Bye.");
                    sc.close();
                    mqtt.disconnect();
                    mqtt.close();
                    System.exit(0);
                    return;
                }

                if (choix.equals("1")) { inscription(sc); continue; }
                if (choix.equals("2")) { authentification(sc); continue; }
                if (choix.equals("3")) { demarrerQcm(sc); continue; }
                if (choix.equals("5")) { historique(); continue; }
                if (choix.equals("6")) { scores(); continue; }
                if (choix.equals("7")) { suppression(); continue; }

                System.out.println("Choix invalide.");

            } catch (IllegalStateException e) {
                
                System.out.println("[ERREUR] " + e.getMessage());

            } catch (NumberFormatException e) {
                System.out.println("[ERREUR] Nombre invalide.");

            } catch (Exception e) {
               
                System.out.println("[ERREUR] " + e.getMessage());
            }
        }
    }

    private void afficherMenu() {
        System.out.println("\n=== CLIENT QCM MQTT ===");
        System.out.println("Pseudo courant: " + (pseudo == null ? "(non connecté)" : pseudo));
        System.out.println("Session QCM: " + (idSession == null ? "(aucune)" : idSession + " / " + idQcm));
        System.out.println("1) Inscription");
        System.out.println("2) Authentification");
        System.out.println("3) Démarrer un QCM (idQcm)");
        System.out.println("5) Historique");
        System.out.println("6) Scores");
        System.out.println("7) Suppression compte");
        System.out.println("0) Quitter");
        System.out.print("> ");
    }

    

    private void subscribeRepTopicOrDie(String pseudo) throws Exception {
        if (pseudo == null || pseudo.isBlank()) throw new IllegalArgumentException("pseudo vide");

        String repTopic = TOPIC_REP_PREFIX + pseudo;
        mqtt.subscribe(repTopic, 1);
        System.out.println("Abonné à: " + repTopic);
    }

    private MessageQcm envoyerEtAttendreReponse(MessageQcm req) throws Exception {
        
        synchronized (lock) {
            lastPayload = null;
        }

        
        String payload = req.toString();
        MqttMessage msg = new MqttMessage(payload.getBytes(StandardCharsets.UTF_8));
        msg.setQos(1);
        mqtt.publish(TOPIC_REQ, msg);

        
        String repBrut = attendrePayload(5000);
        if (repBrut == null) {
            throw new RuntimeException("Aucune réponse du serveur (timeout).");
        }

        return QcmJson.lireMessage(repBrut);
    }

    private String attendrePayload(long timeoutMs) throws Exception {
        long deadline = System.currentTimeMillis() + timeoutMs;

        synchronized (lock) {
            while (lastPayload == null) {
                long remain = deadline - System.currentTimeMillis();
                if (remain <= 0) return null;
                lock.wait(remain);
            }
            return lastPayload;
        }
    }

    private void afficherReponse(MessageQcm rep) {
        if (rep.estErreur()) {
            System.out.println("[ERREUR] " + rep.codeErreur() + " - " + rep.messageErreur());
            return;
        }

        JSONObject c = rep.contenu();
        if (c == null) return;

       
        if (c.has("intitule") && c.has("propositions")) {
            System.out.println();
            System.out.println("Question " + c.getInt("numeroQuestion") + " / " + c.getInt("nbQuestions"));
            System.out.println(c.getString("intitule"));

            JSONArray props = c.getJSONArray("propositions");
            for (int i = 0; i < props.length(); i++) {
                System.out.println((i + 1) + ") " + props.getString(i));
            }
            return;
        }

        
        if (c.has("scores")) {
            JSONArray arr = c.getJSONArray("scores");
            System.out.println("\n=== Scores (autres utilisateurs) ===");
            if (arr.length() == 0) {
                System.out.println("(aucun score)");
                return;
            }

            for (int i = 0; i < arr.length(); i++) {
                JSONObject it = arr.getJSONObject(i);

                String user = it.getString("pseudo");
                String idQcm = it.getString("idQcm");
                int bonnes = it.getInt("bonnes");
                int mauvaises = it.getInt("mauvaises");
                int nonRep = it.getInt("nonReponses");

                System.out.println("- " + user + " | " + idQcm + " : " + bonnes + " bonnes, " + mauvaises + " mauvaises, " + nonRep + " blancs");
            }
            return;
        }

        
        if (c.has("items")) {
            JSONArray arr = c.getJSONArray("items");
            System.out.println("\n=== Historique ===");
            if (arr.length() == 0) {
                System.out.println("(historique vide)");
                return;
            }
            for (int i = 0; i < arr.length(); i++) {
                JSONObject it = arr.getJSONObject(i);

                String idQcm = it.getString("idQcm");
                int bonnes = it.getInt("bonnes");
                int mauvaises = it.getInt("mauvaises");
                int nonRep = it.getInt("nonReponses");

                System.out.println("- " + idQcm + " : " + bonnes + " bonnes, " + mauvaises + " mauvaises, " + nonRep + " blancs");
            }
            return;
        }

        
        if (c.has("bonnes")) {
            System.out.println("\n=== Résultat QCM ===");
            System.out.println("Bonnes réponses   : " + c.getInt("bonnes"));
            System.out.println("Mauvaises réponses: " + c.getInt("mauvaises"));
            System.out.println("Sans réponse      : " + c.getInt("nonReponses"));

            double moy = c.getDouble("moyenneAutres");
            if (moy >= 0) {
                System.out.println("Moyenne des autres: " + moy);
            }
            return;
        }

       
        if (c.has("message")) {
            System.out.println(c.getString("message"));
            return;
        }

       
        System.out.println(c.toString(2));
    }

    private void exigerConnecte() {
        if (pseudo == null || motDePasse == null) {
            throw new IllegalStateException("Tu dois être authentifié avant (menu 2).");
        }
    }

   

    private void inscription(Scanner sc) throws Exception {
        System.out.print("Pseudo: ");
        String p = sc.nextLine().trim();
        System.out.print("Mot de passe: ");
        String mdp = sc.nextLine().trim();
        System.out.print("Email: ");
        String email = sc.nextLine().trim();

        String repTopic = TOPIC_REP_PREFIX + p;

        subscribeRepTopicOrDie(p);
        try {
            MessageQcm req = QcmJson.requeteInscription(p, mdp, email);
            MessageQcm rep = envoyerEtAttendreReponse(req);
            afficherReponse(rep);
        } finally {
            //ne pas enlever, ça me plantait le code sinon
            try { mqtt.unsubscribe(repTopic); } catch (Exception ignored) {}
        }
    }

    private void authentification(Scanner sc) throws Exception {
        System.out.print("Pseudo: ");
        String p = sc.nextLine().trim();
        System.out.print("Mot de passe: ");
        String mdp = sc.nextLine().trim();

        this.pseudo = p;
        this.motDePasse = mdp;

        subscribeRepTopicOrDie(p);

        MessageQcm req = QcmJson.requeteConnexion(p, mdp);
        MessageQcm rep = envoyerEtAttendreReponse(req);
        afficherReponse(rep);

        if (rep.estSucces()) {
            
        } else {
            
            this.pseudo = null;
            this.motDePasse = null;
        }
    }

    private void demarrerQcm(Scanner sc) throws Exception {
        exigerConnecte();

        System.out.print("idQcm (ex: qcm1): ");
        String id = sc.nextLine().trim();

        MessageQcm req = QcmJson.requeteQcm(pseudo, motDePasse, id);
        MessageQcm rep = envoyerEtAttendreReponse(req);
        afficherReponse(rep);

        if (!rep.estSucces()) return;

       
        JSONObject c = rep.contenu();

        
        if (!c.has("idSession")) throw new RuntimeException("Réponse serveur sans idSession");
        if (!c.has("idQcm")) throw new RuntimeException("Réponse serveur sans idQcm");
        if (!c.has("nbQuestions")) throw new RuntimeException("Réponse serveur sans nbQuestions");
        if (!c.has("numeroQuestion")) throw new RuntimeException("Réponse serveur sans numeroQuestion");

        this.idSession = c.getString("idSession");
        this.idQcm = c.getString("idQcm");
        this.nbQuestions = c.getInt("nbQuestions");
        this.numeroQuestionCourant = c.getInt("numeroQuestion");

        boucleQcm(sc);
    }

    private void repondreQuestion(Scanner sc) throws Exception {
        exigerConnecte();

        if (idSession == null) {
            System.out.println("Aucun QCM en cours. Lance un QCM (menu 3).");
            return;
        }

        System.out.print("Ton choix (0=blanc, 1..3): ");
        int choix = Integer.parseInt(sc.nextLine().trim());

       
        MessageQcm req = QcmJson.requeteReponse(pseudo, idSession, numeroQuestionCourant, choix);
        MessageQcm rep = envoyerEtAttendreReponse(req);
        afficherReponse(rep);

        if (!rep.estSucces()) return;

        JSONObject c = rep.contenu();

       
        if (c.has("intitule")) {
            // prochaine question
            if (!c.has("numeroQuestion")) throw new RuntimeException("Réponse question sans numeroQuestion");
            numeroQuestionCourant = c.getInt("numeroQuestion");
            return;
        }

        if (c.has("bonnes")) {
            
            System.out.println("QCM terminé.");
            idSession = null;
            idQcm = null;
            nbQuestions = 0;
            numeroQuestionCourant = -1;
            return;
        }

        
        throw new RuntimeException("Réponse QCM inattendue: " + c.toString());
    }

    private void historique() throws Exception {
        exigerConnecte();
        MessageQcm req = QcmJson.requeteHistorique(pseudo, motDePasse);
        MessageQcm rep = envoyerEtAttendreReponse(req);
        afficherReponse(rep);
    }

    private void scores() throws Exception {
        exigerConnecte();
        MessageQcm req = QcmJson.requeteScores(pseudo, motDePasse);
        MessageQcm rep = envoyerEtAttendreReponse(req);
        afficherReponse(rep);
    }

    private void suppression() throws Exception {
        exigerConnecte();
        MessageQcm req = QcmJson.requeteSuppression(pseudo, motDePasse);
        MessageQcm rep = envoyerEtAttendreReponse(req);
        afficherReponse(rep);

        if (rep.estSucces()) {
            
            pseudo = null;
            motDePasse = null;
            idSession = null;
            idQcm = null;
            nbQuestions = 0;
            numeroQuestionCourant = -1;
        }
    }

    private void boucleQcm(Scanner sc) throws Exception {
        while (idSession != null) {
            System.out.print("Ton choix (0=blanc, 1..3): ");
            int choix = Integer.parseInt(sc.nextLine().trim());

            MessageQcm req = QcmJson.requeteReponse(pseudo, idSession, numeroQuestionCourant, choix);
            MessageQcm rep = envoyerEtAttendreReponse(req);
            afficherReponse(rep);

            if (!rep.estSucces()) continue;

            JSONObject c = rep.contenu();
            if (c.has("intitule")) {
                numeroQuestionCourant = c.getInt("numeroQuestion");
            } else if (c.has("bonnes")) {
                idSession = null;
                idQcm = null;
                nbQuestions = 0;
                numeroQuestionCourant = -1;
            }
        }
    }

    public static void main(String[] args) throws Exception {
        
        String broker = "tcp://10.11.43.107:1883";

        ClientQcmMqtt c = new ClientQcmMqtt(broker);
        c.demarrer();

       
        for (;;) Thread.sleep(60_000);
    }
}