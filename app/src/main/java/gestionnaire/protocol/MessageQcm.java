package gestionnaire.protocol;

import org.json.JSONObject;

public class MessageQcm {


    private final String service;
    private final String statut;        
    private final String codeErreur;    
    private final String messageErreur; 
    private final JSONObject contenu;

    public MessageQcm(String service, String statut, String codeErreur, String messageErreur, JSONObject contenu) {
        this.service = service;
        this.statut = statut;
        this.codeErreur = codeErreur;
        this.messageErreur = messageErreur;

        if (contenu == null) {
            this.contenu = new JSONObject();
        } else {
            this.contenu = contenu;
        }
    }

    public String service() { 
        return service; 
    }

    public String statut() { 
        return statut; 
    }

    public String codeErreur() { 
        return codeErreur; 
    }

    public String messageErreur() { 
        return messageErreur; 
    }

    public JSONObject contenu() { 
        return contenu; 
    }




    public boolean estReponse() { 
        return statut != null;
    }

    public boolean estSucces() { 
        return Status.OK.equals(statut); 
    }
    public boolean estErreur() { 
        return Status.ERREUR.equals(statut); 
    }

    

    public JSONObject versJson() {
        JSONObject json = new JSONObject()
                .put("service", service)
                .put("contenu", contenu);

        if (statut != null) json.put("statut", statut);
        if (codeErreur != null) json.put("codeErreur", codeErreur);
        if (messageErreur != null) json.put("messageErreur", messageErreur);

        return json;
    }

    @Override
    public String toString() {
        return versJson().toString();
    }
}
