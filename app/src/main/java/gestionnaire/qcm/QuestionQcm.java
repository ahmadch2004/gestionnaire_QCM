package gestionnaire.qcm;

public class QuestionQcm {
    public String intitule;
    public String p1;
    public String p2;
    public String p3;
    public int bonne; //bonne reponse

    public QuestionQcm(String intitule, String p1, String p2, String p3, int bonne) {
        this.intitule = intitule;
        this.p1 = p1;
        this.p2 = p2;
        this.p3 = p3;
        this.bonne = bonne;
    }
}