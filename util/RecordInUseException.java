package pawfectsupplyco.util;

/**
 * A delete was blocked because other records still point to this one
 * (MySQL error 1451, foreign key ON DELETE RESTRICT).
 * It is a kind of BusinessRuleException, so the GUI can catch both the same way.
 */
public class RecordInUseException extends BusinessRuleException {

    public RecordInUseException(String message) {
        super(message);
    }
}
