package gestionnaire.utilisateur;

public class ServiceException extends RuntimeException {
    public final String codeErreur;
    public ServiceException(String codeErreur, String message) {
        super(message);
        this.codeErreur = codeErreur;
    }
}