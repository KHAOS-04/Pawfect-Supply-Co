package pawfectsupplyco;

/**
 * A screen that shows database data. MainFrame.showCard() calls refreshData()
 * every time the screen is opened, so it always shows the latest records
 * (for example, a product added on another screen).
 */
public interface Refreshable {

    void refreshData();
}
