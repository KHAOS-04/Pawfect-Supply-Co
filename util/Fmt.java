package pawfectsupplyco.util;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * Formatting and parsing helpers shared by the Service layer and the GUI.
 * Money is shown as 1,250.00 and dates as YYYY-MM-DD.
 *
 * The parse methods return null when the text is blank or not valid,
 * so the Service can decide which friendly message to show.
 */
public final class Fmt {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private Fmt() {
        // static helpers only
    }

    // ------------------------------------------------------------------
    // Formatting (model value -> text for the screen)
    // ------------------------------------------------------------------

    /** 1250.5 -> "1,250.50". null -> "0.00". */
    public static String money(BigDecimal amount) {
        if (amount == null) {
            amount = BigDecimal.ZERO;
        }
        // A new DecimalFormat each time, because DecimalFormat is not thread-safe.
        return new DecimalFormat("#,##0.00").format(amount);
    }

    /** 2026-11-05 -> "2026-11-05". null -> "". */
    public static String date(LocalDate date) {
        return date == null ? "" : date.toString();
    }

    /** -> "2026-11-05 14:30". null -> "". */
    public static String dateTime(LocalDateTime dateTime) {
        return dateTime == null ? "" : dateTime.format(DATE_TIME);
    }

    /** Signed number for differences: 3 -> "+3", -2 -> "-2", 0 -> "0". */
    public static String signed(int value) {
        return value > 0 ? "+" + value : String.valueOf(value);
    }

    // ------------------------------------------------------------------
    // Text helpers
    // ------------------------------------------------------------------

    /** Trims text; null becomes "". */
    public static String trim(String text) {
        return text == null ? "" : text.trim();
    }

    public static boolean isBlank(String text) {
        return text == null || text.trim().isEmpty();
    }

    /** Trimmed text, or null when blank (for optional database columns). */
    public static String emptyToNull(String text) {
        return isBlank(text) ? null : text.trim();
    }

    // ------------------------------------------------------------------
    // Parsing (text typed by the user -> value). null = not valid.
    // ------------------------------------------------------------------

    /** Accepts only YYYY-MM-DD, e.g. "2026-12-01". */
    public static LocalDate parseDate(String text) {
        if (isBlank(text)) {
            return null;
        }
        try {
            return LocalDate.parse(text.trim());   // ISO format YYYY-MM-DD
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    /**
     * Accepts digits with an optional decimal part and optional commas,
     * e.g. "1250", "1,250.50", "-5". Rejects letters and "1e5".
     * The sign and the number of decimals are checked by the Service.
     */
    public static BigDecimal parseMoney(String text) {
        if (isBlank(text)) {
            return null;
        }
        String clean = text.trim().replace(",", "");
        if (!clean.matches("-?\\d+(\\.\\d+)?")) {
            return null;
        }
        return new BigDecimal(clean);
    }

    /** Accepts whole numbers only, e.g. "12" or "-3". Rejects "1.5", "abc", and numbers too big for int. */
    public static Integer parseWholeNumber(String text) {
        if (isBlank(text)) {
            return null;
        }
        String clean = text.trim();
        if (!clean.matches("-?\\d+")) {
            return null;
        }
        try {
            return Integer.valueOf(clean);
        } catch (NumberFormatException e) {
            return null;   // too large
        }
    }
}
