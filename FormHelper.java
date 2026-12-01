package pawfectsupplyco;

import java.awt.Component;
import java.util.List;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JComboBox;
import javax.swing.JOptionPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import pawfectsupplyco.model.LookupItem;
import pawfectsupplyco.util.BusinessRuleException;

/**
 * Small GUI helpers so every screen handles messages, tables and combo boxes
 * the same way. GUI layer only: no SQL here, just Swing.
 */
public final class FormHelper {

    private FormHelper() {
    }

    /** The window (main frame or dialog) a component sits in, used as the parent of a new dialog. */
    public static java.awt.Frame frameOf(Component c) {
        java.awt.Window w = javax.swing.SwingUtilities.getWindowAncestor(c);
        return w instanceof java.awt.Frame ? (java.awt.Frame) w : null;
    }

    // ------------------------------------------------------------------
    // Messages
    // ------------------------------------------------------------------

    /**
     * Shows an exception to the user.
     * BusinessRuleException / RecordInUseException: a warning with the rule message.
     * Anything else (DaoException, bugs): a short error dialog, and the stack trace is logged.
     */
    public static void showError(Component parent, Exception ex, String title) {
        if (ex instanceof BusinessRuleException) {
            JOptionPane.showMessageDialog(parent, ex.getMessage(), title, JOptionPane.WARNING_MESSAGE);
        } else {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(parent,
                    "Something went wrong while talking to the database. Please try again.\n\nDetails: " + ex.getMessage(),
                    "Database Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    /** The field to focus for a validation error, or null. */
    public static String fieldOf(Exception ex) {
        return ex instanceof BusinessRuleException ? ((BusinessRuleException) ex).getField() : null;
    }

    /** "Are you sure?" Yes/No question. Returns true only when the user clicks Yes. */
    public static boolean confirm(Component parent, String message) {
        int answer = JOptionPane.showConfirmDialog(parent, message, "Are you sure?",
                JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
        return answer == JOptionPane.YES_OPTION;
    }

    public static void info(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "Success", JOptionPane.INFORMATION_MESSAGE);
    }

    // ------------------------------------------------------------------
    // Tables
    // ------------------------------------------------------------------

    /** Empties a table and returns its EXISTING model (the model object is never replaced). */
    public static DefaultTableModel clearTable(JTable table) {
        DefaultTableModel model = (DefaultTableModel) table.getModel();
        model.setRowCount(0);
        return model;
    }

    /** The value in column 0 (the ID) of the selected row, or null when nothing is selected. */
    public static String selectedKey(JTable table) {
        int viewRow = table.getSelectedRow();
        if (viewRow == -1) {
            return null;
        }
        int modelRow = table.convertRowIndexToModel(viewRow);   // correct row even if the table is sorted
        Object value = table.getModel().getValueAt(modelRow, 0);
        return value == null ? null : value.toString();
    }

    /** The value of a column in the selected row (e.g. the name for a confirm message). */
    public static String selectedValue(JTable table, int column) {
        int viewRow = table.getSelectedRow();
        if (viewRow == -1) {
            return "";
        }
        Object value = table.getModel().getValueAt(table.convertRowIndexToModel(viewRow), column);
        return value == null ? "" : value.toString();
    }

    /** Selects the row whose column 0 equals the key (e.g. after saving), and scrolls to it. */
    public static void selectRowByKey(JTable table, String key) {
        if (key == null) {
            return;
        }
        for (int modelRow = 0; modelRow < table.getModel().getRowCount(); modelRow++) {
            if (key.equals(String.valueOf(table.getModel().getValueAt(modelRow, 0)))) {
                int viewRow = table.convertRowIndexToView(modelRow);
                if (viewRow >= 0) {
                    table.setRowSelectionInterval(viewRow, viewRow);
                    table.scrollRectToVisible(table.getCellRect(viewRow, 0, true));
                }
                return;
            }
        }
    }

    // ------------------------------------------------------------------
    // Combo boxes
    // The combos were designed as JComboBox<String> in the GUI builder. Java
    // generics only exist at compile time, so we can still store LookupItem
    // objects (ID + name) in their models. The first item (the placeholder,
    // e.g. "Select category" or "All Categories") is always kept.
    // ------------------------------------------------------------------

    /**
     * Replaces every item after the placeholder with the given items.
     * Keeps the user's current choice selected when it still exists.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void fillCombo(JComboBox combo, List<LookupItem> items) {
        Object previous = combo.getSelectedItem();
        DefaultComboBoxModel model = (DefaultComboBoxModel) combo.getModel();
        while (model.getSize() > 1) {
            model.removeElementAt(model.getSize() - 1);
        }
        for (LookupItem item : items) {
            model.addElement(item);
        }
        if (previous instanceof LookupItem && model.getIndexOf(previous) >= 0) {
            combo.setSelectedItem(previous);
        } else {
            combo.setSelectedIndex(0);
        }
    }

    /** Adds one extra item at the end of a combo (e.g. a record's own Inactive supplier). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void addItem(JComboBox combo, LookupItem item) {
        ((DefaultComboBoxModel) combo.getModel()).addElement(item);
    }

    /** The ID of the selected LookupItem, or null when the placeholder ("Select ...", "All ...") is selected. */
    public static String selectedId(JComboBox<?> combo) {
        Object selected = combo.getSelectedItem();
        return selected instanceof LookupItem ? ((LookupItem) selected).getId() : null;
    }

    /** Selects the item with this ID (LookupItem.equals compares IDs). Falls back to the placeholder. */
    public static void selectById(JComboBox<?> combo, String id) {
        LookupItem wanted = new LookupItem(id, "");
        for (int i = 0; i < combo.getItemCount(); i++) {
            if (wanted.equals(combo.getItemAt(i))) {
                combo.setSelectedIndex(i);
                return;
            }
        }
        combo.setSelectedIndex(0);
    }
}
