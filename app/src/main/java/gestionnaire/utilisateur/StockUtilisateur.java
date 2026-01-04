package gestionnaire.utilisateur;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class StockUtilisateur {
    private Map<String, Utilisateur> utilisateurs = new HashMap<>();
    private Path fichier;

    public StockUtilisateur(Path fichier) {
        this.fichier = fichier;
        charger();
    }

    public Iterable<Utilisateur> tousLesUtilisateurs() {
        return utilisateurs.values(); 
    }

    public boolean existe(String pseudo) {
        return utilisateurs.containsKey(pseudo);
    }

    public Utilisateur get(String pseudo) {
        return utilisateurs.get(pseudo);
    }

    public Collection<Utilisateur> tous() {
        return new ArrayList<>(utilisateurs.values());
    }


    public boolean creerUtilisateur(String pseudo, String motDePasse, String email) {
        if (pseudo == null || pseudo.isBlank()) return false;
        if (motDePasse == null || motDePasse.isBlank()) return false;
        if (email == null || email.isBlank()) return false;

        if (existe(pseudo)) return false;

        Utilisateur u = new Utilisateur(pseudo, motDePasse, email);
        utilisateurs.put(pseudo, u);
        sauvegarder();
        return true;
    }

    public boolean authentifier(String pseudo, String motDePasse) {
        Utilisateur u = utilisateurs.get(pseudo);
        if (u == null) return false;
        if (motDePasse == null) return false;
        return motDePasse.equals(u.motDePasse);
    }

    public boolean supprimerUtilisateur(String pseudo, String motDePasse) {
        if (!authentifier(pseudo, motDePasse)) return false;
        utilisateurs.remove(pseudo);
        sauvegarder();
        return true;
    }

    public boolean ajouterTentative(String pseudo, TentativeQcm t) {
        Utilisateur u = utilisateurs.get(pseudo);
        if (u == null) return false;
        if (t == null) return false;

        u.historique.add(t);
        sauvegarder();
        return true;
    }

    public List<TentativeQcm> historique(String pseudo) {
        Utilisateur u = utilisateurs.get(pseudo);
        if (u == null) return new ArrayList<>();
        return new ArrayList<>(u.historique);
    }

    
    public Double moyenneAutres(String idQcm, String pseudoExclu) {
        if (idQcm == null || idQcm.isBlank()) return null;

        int somme = 0;
        int nb = 0;

        for (Utilisateur u : utilisateurs.values()) {
            if (pseudoExclu != null && pseudoExclu.equals(u.pseudo)) continue;

            for (TentativeQcm t : u.historique) {
                if (idQcm.equals(t.idQcm)) {
                    somme += t.bonnes;
                    nb++;
                }
            }
        }

        if (nb == 0) return null;
        return (double) somme / nb;
    }



    public void sauvegarder() {
        JSONObject root = new JSONObject();
        JSONArray arr = new JSONArray();

        for (Utilisateur u : utilisateurs.values()) {
            JSONObject ju = new JSONObject();
            ju.put("pseudo", u.pseudo);
            ju.put("motDePasse", u.motDePasse);
            ju.put("email", u.email);

            JSONArray hist = new JSONArray();
            for (TentativeQcm t : u.historique) {
                JSONObject jt = new JSONObject();
                jt.put("idQcm", t.idQcm);
                jt.put("bonnes", t.bonnes);
                jt.put("mauvaises", t.mauvaises);
                jt.put("nonReponses", t.nonReponses);
                jt.put("timestamp", t.timestamp);
                hist.put(jt);
            }
            ju.put("historique", hist);

            arr.put(ju);
        }

        root.put("utilisateurs", arr);

        try {
            Path parent = fichier.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.writeString(fichier, root.toString(2));
        } catch (IOException e) {
            throw new RuntimeException("Impossible de sauvegarder: " + e.getMessage());
        }
    }

    public void charger() {
        utilisateurs.clear();

        if (!Files.exists(fichier)) return;

        try {
            String brut = Files.readString(fichier);
            JSONObject root = new JSONObject(brut);
            JSONArray arr = root.getJSONArray("utilisateurs");

            for (int i = 0; i < arr.length(); i++) {
                JSONObject ju = arr.getJSONObject(i);
                Utilisateur u = new Utilisateur(
                        ju.getString("pseudo"),
                        ju.getString("motDePasse"),
                        ju.getString("email")
                );

                if (!ju.isNull("historique")) {
                    JSONArray hist = ju.getJSONArray("historique");
                    for (int j = 0; j < hist.length(); j++) {
                        JSONObject jt = hist.getJSONObject(j);
                        u.historique.add(new TentativeQcm(
                                jt.getString("idQcm"),
                                jt.getInt("bonnes"),
                                jt.getInt("mauvaises"),
                                jt.getInt("nonReponses"),
                                jt.getLong("timestamp")
                        ));
                    }
                }

                utilisateurs.put(u.pseudo, u);
            }

        } catch (Exception e) {
            throw new RuntimeException("Impossible de charger: " + e.getMessage());
        }
    }

    public JSONArray moyennesAutresParQcm(String pseudoExclu) {
        Map<String, int[]> agg = new HashMap<>(); 

        for (Utilisateur u : utilisateurs.values()) {
            if (pseudoExclu != null && pseudoExclu.equals(u.pseudo)) continue;

            for (TentativeQcm t : u.historique) {
                agg.putIfAbsent(t.idQcm, new int[]{0, 0});
                int[] v = agg.get(t.idQcm);
                v[0] += t.bonnes;
                v[1] += 1;
            }
        }

        JSONArray out = new JSONArray();
        for (Map.Entry<String, int[]> e : agg.entrySet()) {
            String idQcm = e.getKey();
            int somme = e.getValue()[0];
            int nb = e.getValue()[1];

            JSONObject o = new JSONObject();
            o.put("idQcm", idQcm);
            o.put("moyenneAutres", nb == 0 ? -1.0 : ((double) somme / nb));
            out.put(o);
        }
        return out;
    }
}