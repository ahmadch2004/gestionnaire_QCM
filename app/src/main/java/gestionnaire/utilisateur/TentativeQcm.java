package gestionnaire.utilisateur;

public class TentativeQcm {
    public String idQcm;
    public int bonnes;
    public int mauvaises;
    public int nonReponses;
    public long timestamp;

    public TentativeQcm(String idQcm, int bonnes, int mauvaises, int nonReponses, long timestamp) {
        this.idQcm = idQcm;
        this.bonnes = bonnes;
        this.mauvaises = mauvaises;
        this.nonReponses = nonReponses;
        this.timestamp = timestamp;
    }
}