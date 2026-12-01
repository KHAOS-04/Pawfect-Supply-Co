package pawfectsupplyco.util;

/**
 * A rule was broken by the user's input, e.g. "Only 5 units available."
 * The message is written for the user and is shown as-is in a warning dialog.
 *
 * The optional "field" names the input that caused the problem (for example
 * "name" or "price"), so the dialog can put the cursor in that field.
 */
public class BusinessRuleException extends RuntimeException {

    private final String field;

    public BusinessRuleException(String message) {
        this(message, null);
    }

    public BusinessRuleException(String message, String field) {
        super(message);
        this.field = field;
    }

    /** The input field to focus, or null when no single field is to blame. */
    public String getField() {
        return field;
    }
}
