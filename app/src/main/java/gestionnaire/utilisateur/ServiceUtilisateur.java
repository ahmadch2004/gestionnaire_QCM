package gestionnaire.utilisateur;

import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;

import gestionnaire.protocol.CodeErreur;

public class ServiceUtilisateur {

    private final StockUtilisateur stock;

    public ServiceUtilisateur(StockUtilisateur stock) {
        if (stock == null) throw new IllegalArgumentException("stock null");
        this.stock = stock;
    }

    public void inscription(String pseudo, String motDePasse, String email) {
        boolean ok = stock.creerUtilisateur(pseudo, motDePasse, email);
        if (!ok) {
            if (pseudo != null && stock.existe(pseudo)) {
                throw new ServiceException(CodeErreur.PSEUDO_DEJA_UTILISE, "Pseudo déjà utilisé");
            }
            throw new ServiceException(CodeErreur.CHAMP_INVALIDE, "Champs invalides");
        }
    }

    public void authentifier(String pseudo, String motDePasse) {
        boolean ok = stock.authentifier(pseudo, motDePasse);
        if (!ok) {
            throw new ServiceException(CodeErreur.MAUVAIS_IDENTIFIANTS, "Mauvais identifiants");
        }
        // Rien à stocker, pas de token.
    }

    public void supprimerUtilisateur(String pseudo, String motDePasse) {
        boolean ok = stock.supprimerUtilisateur(pseudo, motDePasse);
        if (!ok) {
            throw new ServiceException(CodeErreur.MAUVAIS_IDENTIFIANTS, "Suppression refusée");
        }
    }

    public JSONArray historique(String pseudo, String motDePasse) {
       
        if (!stock.authentifier(pseudo, motDePasse)) {
            throw new ServiceException(CodeErreur.UTILISATEUR_NON_AUTHENTIFIE, "Non authentifié");
        }

        List<TentativeQcm> hist = stock.historique(pseudo);
        JSONArray items = new JSONArray();

        for (TentativeQcm t : hist) {
            Double m = stock.moyenneAutres(t.idQcm, pseudo);

            JSONObject it = new JSONObject();
            it.put("idQcm", t.idQcm);
            it.put("bonnes", t.bonnes);
            it.put("mauvaises", t.mauvaises);
            it.put("nonReponses", t.nonReponses);
            it.put("moyenneAutres", (m == null) ? -1.0 : m);

            items.put(it);
        }
        return items;
    }

    public JSONArray scoresAutresUtilisateurs(String pseudo, String motDePasse) {
        if (!stock.authentifier(pseudo, motDePasse)) {
            throw new ServiceException(CodeErreur.UTILISATEUR_NON_AUTHENTIFIE, "Non authentifié");
        }

        JSONArray out = new JSONArray();

        for (Utilisateur u : stock.tousLesUtilisateurs()) {
            if (u == null) continue;
            if (u.pseudo != null && u.pseudo.equals(pseudo)) continue; // exclure moi

            for (TentativeQcm t : u.historique) {
                JSONObject o = new JSONObject();
                o.put("pseudo", u.pseudo);
                o.put("idQcm", t.idQcm);
                o.put("bonnes", t.bonnes);
                o.put("mauvaises", t.mauvaises);
                o.put("nonReponses", t.nonReponses);
                o.put("timestamp", t.timestamp);
                out.put(o);
            }
        }

        return out;
    }
}