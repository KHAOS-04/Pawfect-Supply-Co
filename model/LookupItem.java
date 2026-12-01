package pawfectsupplyco.model;

/**
 * One choice in a combo box: the database ID plus the name the user sees.
 * The combo box displays toString() (the name), and the code reads getId().
 *
 * equals() compares IDs only, so cmb.setSelectedItem(new LookupItem("CAT-002", ""))
 * selects the matching entry when editing an existing record.
 */
public class LookupItem {

    private final String id;
    private final String name;

    public LookupItem(String id, String name) {
        this.id = id;
        this.name = name;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    @Override
    public String toString() {
        return name;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof LookupItem)) {
            return false;
        }
        LookupItem that = (LookupItem) other;
        return id == null ? that.id == null : id.equals(that.id);
    }

    @Override
    public int hashCode() {
        return id == null ? 0 : id.hashCode();
    }
}
