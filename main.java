package pawfectsupplyco;

import javax.swing.JOptionPane;
import pawfectsupplyco.dao.DbConfig;
import pawfectsupplyco.service.MainFrameService;

/**
 *
 * @author Kia
 */
public class main {

    public static void main(String[] args) {
        java.awt.EventQueue.invokeLater(new Runnable() {
            public void run() {
                // Startup check: every screen needs the database, so test it first.
                // If it is not reachable, explain what to fix and exit cleanly
                // instead of opening a window full of errors.
                try {
                    DbConfig.testConnection();
                } catch (RuntimeException ex) {
                    ex.printStackTrace();
                    JOptionPane.showMessageDialog(null,
                            "Pawfect Supply Co. cannot connect to the database.\n\n"
                            + ex.getMessage() + "\n\n"
                            + "Please check that:\n"
                            + "  1. MySQL is running (XAMPP Control Panel > MySQL > Start).\n"
                            + "  2. The database was created (run database/schema.sql, then seed.sql).\n"
                            + "  3. The URL, username and password in db.properties (src/db.properties) are correct.",
                            "Database Connection Failed", JOptionPane.ERROR_MESSAGE);
                    DbConfig.shutdown();
                    System.exit(1);
                    return;
                }
                // The window is a passive view; its screen service builds the screens and wires the buttons.
                MainFrame frame = new MainFrame();
                new MainFrameService(frame).init();
                frame.setVisible(true);
            }
        });
    }
}
