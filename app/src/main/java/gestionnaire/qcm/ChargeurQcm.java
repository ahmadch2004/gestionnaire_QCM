package gestionnaire.qcm;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;

public class ChargeurQcm {

    private ChargeurQcm() {}

    public static Map<String, QcmList> chargerDepuisFichier(Path fichier) {
        try {
            String brut = Files.readString(fichier);
            JSONObject root = new JSONObject(brut);

            JSONArray arr = root.getJSONArray("qcms");
            Map<String, QcmList> res = new HashMap<>();

            for (int i = 0; i < arr.length(); i++) {
                JSONObject jq = arr.getJSONObject(i);
                String idQcm = jq.getString("idQcm");

                JSONArray qs = jq.getJSONArray("questions");
                if (qs.length() != 20) {
                    throw new RuntimeException("QCM " + idQcm + " doit contenir exactement 20 questions");
                }

                List<QuestionQcm> questions = new ArrayList<>();
                for (int j = 0; j < qs.length(); j++) {
                    JSONObject q = qs.getJSONObject(j);

                    String intitule = q.getString("intitule");
                    String p1 = q.getString("p1");
                    String p2 = q.getString("p2");
                    String p3 = q.getString("p3");
                    int bonne = q.getInt("bonne");

                    if (bonne < 1 || bonne > 3) {
                        throw new RuntimeException("QCM " + idQcm + " question " + j + ": 'bonne' doit etre 1..3");
                    }

                    questions.add(new QuestionQcm(intitule, p1, p2, p3, bonne));
                }

                res.put(idQcm, new QcmList(idQcm, questions));
            }

            return res;

        } catch (Exception e) {
            throw new RuntimeException("Impossible de charger les QCM: " + e.getMessage());
        }
    }
}