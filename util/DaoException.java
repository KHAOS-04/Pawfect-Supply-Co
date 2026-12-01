package pawfectsupplyco.util;

/**
 * A technical database problem (connection lost, bad SQL, server down).
 * Wraps the original SQLException so the stack trace is kept for debugging.
 * The GUI shows a short "database error" dialog for these.
 */
public class DaoException extends RuntimeException {

    public DaoException(String message) {
        super(message);
    }

    public DaoException(String message, Throwable cause) {
        super(message, cause);
    }
}
