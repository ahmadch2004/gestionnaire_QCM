package gestionnaire.qcm;

public class SessionQcm {
    public final String idSession;
    public final String pseudo;
    public final String idQcm;

    public int indexCourant; // 0 à 19, la question actuelle
    public final int[] choix; // 0 = non repondu, 1 à 3 sinon
    

    public SessionQcm(String idSession, String pseudo, String idQcm, int nbQuestions) {
        this.idSession = idSession;
        this.pseudo = pseudo;
        this.idQcm = idQcm;
        this.indexCourant = 0;
        this.choix = new int[nbQuestions];
    }
}