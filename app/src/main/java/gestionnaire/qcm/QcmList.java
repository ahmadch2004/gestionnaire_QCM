package gestionnaire.qcm;

import java.util.List;

public class QcmList {
    public final String idQcm;
    public final List<QuestionQcm> questions;

    public QcmList(String idQcm, List<QuestionQcm> questions) {
        this.idQcm = idQcm;
        this.questions = questions;
    }
}