package gestionnaire.utilisateur;

import java.util.ArrayList;
import java.util.List;


public class Utilisateur {
    public String pseudo;
    public String motDePasse;
    public String email;
    public List<TentativeQcm> historique;

    public Utilisateur(String pseudo, String motDePasse, String email) {
        this.pseudo = pseudo;
        this.motDePasse = motDePasse;
        this.email = email;
        this.historique = new ArrayList<>();
    }
}
