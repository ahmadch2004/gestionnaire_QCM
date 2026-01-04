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
import gestionnaire.protocol.Service;
import gestionnaire.protocol.Status;

public class ClientQcmMqtt {

    private static final String TOPIC_REQ = "qcm/req";
    private static final String TOPIC_REP_PREFIX = "qcm/rep/";

    private final MqttClient mqtt;

    // Etat client
    private String pseudo = null;
    private String motDePasse = null;

    // Etat QCM en cours
    private String idSession = null;
    private String idQcm = null;
    private int nbQuestions = 0;
    private int numeroQuestionCourant = -1;

    // “Boite mail” bloquante (sans opt*, sans queue fancy)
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

        // On ne peut s'abonner qu'après avoir choisi un pseudo (topic dépend du pseudo)
        boucleConsole();
    }

    private void boucleConsole() throws Exception {
        Scanner sc = new Scanner(System.in);

        while (true) {
            afficherMenu();
            String choix = sc.nextLine().trim();

            if (choix.equals("0")) {
                System.out.println("Bye.");
                sc.close();    // beugue sinon 

                mqtt.disconnect();
                mqtt.close();

                System.exit(0); // continue a s'executer sans cette ligne
                return;
            }

            if (choix.equals("1")) {
                inscription(sc);
                continue;
            }

            if (choix.equals("2")) {
                authentification(sc);
                continue;
            }

            if (choix.equals("3")) {
                demarrerQcm(sc);
                continue;
            }

            if (choix.equals("5")) {
                historique();
                continue;
            }

            if (choix.equals("6")) {
                scores();
                continue;
            }

            if (choix.equals("7")) {
                suppression();
                continue;
            }

            System.out.println("Choix invalide.");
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

    // ---------------- MQTT helpers ----------------

    private void subscribeRepTopicOrDie(String pseudo) throws Exception {
        if (pseudo == null || pseudo.isBlank()) throw new IllegalArgumentException("pseudo vide");

        String repTopic = TOPIC_REP_PREFIX + pseudo;
        mqtt.subscribe(repTopic, 1);
        System.out.println("Abonné à: " + repTopic);
    }

    private MessageQcm envoyerEtAttendreReponse(MessageQcm req) throws Exception {
        // reset mailbox
        synchronized (lock) {
            lastPayload = null;
        }

        // publish
        String payload = req.toString();
        MqttMessage msg = new MqttMessage(payload.getBytes(StandardCharsets.UTF_8));
        msg.setQos(1);
        mqtt.publish(TOPIC_REQ, msg);

        // wait response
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

        // ---- SCORES ----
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

        // ---- HISTORIQUE ----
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

        // ---- QCM FINAL RESULT ----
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

        // ---- GENERIC OK ----
        if (c.has("message")) {
            System.out.println(c.getString("message"));
            return;
        }

        // fallback (should never happen if protocol is respected)
        System.out.println(c.toString(2));
    }

    private void exigerConnecte() {
        if (pseudo == null || motDePasse == null) {
            throw new IllegalStateException("Tu dois être authentifié avant (menu 2).");
        }
    }

    // ---------------- Actions ----------------

    private void inscription(Scanner sc) throws Exception {
        System.out.print("Pseudo: ");
        String p = sc.nextLine().trim();
        System.out.print("Mot de passe: ");
        String mdp = sc.nextLine().trim();
        System.out.print("Email: ");
        String email = sc.nextLine().trim();

        // Pour recevoir la réponse, il faut être abonné au topic de réponse
        // => on fixe pseudo local + subscribe
        // (si tu veux autoriser inscription sans subscribe, il faudrait topic rep "inconnu", etc. mais toi tu veux strict)
        this.pseudo = p;
        subscribeRepTopicOrDie(p);

        MessageQcm req = QcmJson.requeteInscription(p, mdp, email);
        MessageQcm rep = envoyerEtAttendreReponse(req);
        afficherReponse(rep);

        // pas de login automatique ici (à toi de voir)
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
            // ok
        } else {
            // reset si auth échoue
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

        // Le serveur renvoie directement une question dans ton ServiceQcm actuel
        JSONObject c = rep.contenu();

        // strict: champs obligatoires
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

        // IMPORTANT: on inclut pseudo + idSession + numeroQuestion + choix
        MessageQcm req = QcmJson.requeteReponse(pseudo, idSession, numeroQuestionCourant, choix);
        MessageQcm rep = envoyerEtAttendreReponse(req);
        afficherReponse(rep);

        if (!rep.estSucces()) return;

        JSONObject c = rep.contenu();

        // Deux cas:
        // - question suivante (contient "numeroQuestion" + "intitule" + "propositions")
        // - correction finale (contient "bonnes"/"mauvaises"/...)
        if (c.has("intitule")) {
            // prochaine question
            if (!c.has("numeroQuestion")) throw new RuntimeException("Réponse question sans numeroQuestion");
            numeroQuestionCourant = c.getInt("numeroQuestion");
            return;
        }

        if (c.has("bonnes")) {
            // fin QCM
            System.out.println("QCM terminé.");
            idSession = null;
            idQcm = null;
            nbQuestions = 0;
            numeroQuestionCourant = -1;
            return;
        }

        // sinon format inattendu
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
            // reset local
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
        // Mets l'IP du broker (VM mosquitto)
        String broker = "tcp://10.11.43.107:1883";

        ClientQcmMqtt c = new ClientQcmMqtt(broker);
        c.demarrer();

        // pour garder l'appli vivante, même si tu sors du menu par erreur
        for (;;) Thread.sleep(60_000);
    }
}