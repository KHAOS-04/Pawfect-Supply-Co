package pawfectsupplyco.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import pawfectsupplyco.util.BusinessRuleException;
import pawfectsupplyco.util.Fmt;

/**
 * Input checks shared by all services. Each method either returns the clean
 * value or throws BusinessRuleException with a message for the user and the
 * name of the field to focus.
 *
 * "label" is the field name as the user sees it, e.g. "Product Name".
 * "field" is a short key the dialog uses to put the cursor back, e.g. "name".
 */
public final class InputValidator {

    // DECIMAL(12,2) holds at most 10 digits before the point.
    private static final BigDecimal MAX_MONEY = new BigDecimal("9999999999.99");

    private InputValidator() {
    }

    /** Required text: trimmed, not blank, not longer than the column. */
    public static String required(String text, String label, int maxLength, String field) {
        String value = Fmt.trim(text);
        if (value.isEmpty()) {
            throw new BusinessRuleException(label + " is required.", field);
        }
        checkLength(value, label, maxLength, field);
        return value;
    }

    /** Optional text: trimmed, or null when blank (stored as NULL). */
    public static String optional(String text, String label, int maxLength, String field) {
        String value = Fmt.emptyToNull(text);
        if (value != null) {
            checkLength(value, label, maxLength, field);
        }
        return value;
    }

    /** A combo box choice: the LookupItem ID, or null when the placeholder is selected. */
    public static String requiredChoice(String id, String label, String field) {
        if (id == null || id.trim().isEmpty()) {
            String article = "aeiou".indexOf(Character.toLowerCase(label.charAt(0))) >= 0 ? "an " : "a ";
            throw new BusinessRuleException("Please select " + article + label + ".", field);
        }
        return id;
    }

    /** One of a fixed list, e.g. status must be "Active" or "Inactive". */
    public static String oneOf(String value, String label, String field, String... allowed) {
        for (String a : allowed) {
            if (a.equals(value)) {
                return value;
            }
        }
        throw new BusinessRuleException("Please select a valid " + label + ".", field);
    }

    /** Money: required, a number, not negative, at most 2 decimal places. */
    public static BigDecimal money(String text, String label, String field) {
        if (Fmt.isBlank(text)) {
            throw new BusinessRuleException(label + " is required.", field);
        }
        BigDecimal value = Fmt.parseMoney(text);
        if (value == null) {
            throw new BusinessRuleException(label + " must be a number, for example 250 or 250.50.", field);
        }
        if (value.signum() < 0) {
            throw new BusinessRuleException(label + " cannot be negative.", field);
        }
        if (value.scale() > 2 && value.stripTrailingZeros().scale() > 2) {
            throw new BusinessRuleException(label + " can have at most 2 decimal places.", field);
        }
        if (value.compareTo(MAX_MONEY) > 0) {
            throw new BusinessRuleException(label + " is too large.", field);
        }
        return value.setScale(2, BigDecimal.ROUND_UNNECESSARY);
    }

    /** Whole number: required, digits only, at least "min" (0 for reorder level, 1 for quantities). */
    public static int wholeNumber(String text, String label, int min, String field) {
        if (Fmt.isBlank(text)) {
            throw new BusinessRuleException(label + " is required.", field);
        }
        Integer value = Fmt.parseWholeNumber(text);
        if (value == null) {
            throw new BusinessRuleException(label + " must be a whole number, for example 10.", field);
        }
        if (value < min) {
            throw new BusinessRuleException(min == 0
                    ? label + " cannot be negative."
                    : label + " must be greater than 0.", field);
        }
        return value;
    }

    /** Optional email: null when blank, otherwise must look like name@domain.com. */
    public static String optionalEmail(String text, String label, String field) {
        String value = optional(text, label, 100, field);
        if (value != null && !value.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            throw new BusinessRuleException(label + " is not a valid email address, for example name@example.com.", field);
        }
        return value;
    }

    /**
     * Optional phone: null when blank. Allows digits, spaces, + - ( ) only,
     * with 7 to 15 digits in total (covers 0917 123 4567 and (033) 320 1234).
     */
    public static String optionalPhone(String text, String label, String field) {
        String value = optional(text, label, 20, field);
        if (value == null) {
            return null;
        }
        if (!value.matches("[0-9 +()\\-]+")) {
            throw new BusinessRuleException(label + " may contain only digits, spaces, +, - and parentheses.", field);
        }
        int digits = value.replaceAll("[^0-9]", "").length();
        if (digits < 7 || digits > 15) {
            throw new BusinessRuleException(label + " must have 7 to 15 digits.", field);
        }
        return value;
    }

    /** Required email: must be filled in and look like name@domain.com. */
    public static String requiredEmail(String text, String label, String field) {
        if (Fmt.isBlank(text)) {
            throw new BusinessRuleException(label + " is required.", field);
        }
        return optionalEmail(text, label, field);
    }

    /** Required phone: must be filled in, digits / spaces / + - ( ), 7 to 15 digits. */
    public static String requiredPhone(String text, String label, String field) {
        if (Fmt.isBlank(text)) {
            throw new BusinessRuleException(label + " is required.", field);
        }
        return optionalPhone(text, label, field);
    }

    /** Required date in YYYY-MM-DD format. */
    public static LocalDate date(String text, String label, String field) {
        if (Fmt.isBlank(text)) {
            throw new BusinessRuleException(label + " is required.", field);
        }
        LocalDate value = Fmt.parseDate(text);
        if (value == null) {
            throw new BusinessRuleException(label + " must be a valid date in YYYY-MM-DD format, for example 2026-12-01.", field);
        }
        return value;
    }

    /** Optional date: null when blank, otherwise YYYY-MM-DD. */
    public static LocalDate optionalDate(String text, String label, String field) {
        if (Fmt.isBlank(text)) {
            return null;
        }
        return date(text, label, field);
    }

    private static void checkLength(String value, String label, int maxLength, String field) {
        if (value.length() > maxLength) {
            throw new BusinessRuleException(label + " must be at most " + maxLength + " characters.", field);
        }
    }
}
