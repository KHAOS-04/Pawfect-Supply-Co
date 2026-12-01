package pawfectsupplyco.service;

import java.awt.CardLayout;
import java.util.HashMap;
import java.util.Map;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import pawfectsupplyco.DashboardPanel;
import pawfectsupplyco.EmployeeRegistryPanel;
import pawfectsupplyco.MainFrame;
import pawfectsupplyco.ProductMasterPanel;
import pawfectsupplyco.PurchaseManagementPanel;
import pawfectsupplyco.Refreshable;
import pawfectsupplyco.ReportsPanel;
import pawfectsupplyco.StockManagementPanel;
import pawfectsupplyco.SupplierRegistryPanel;
import pawfectsupplyco.UiStyle;

/**
 * Screen service for MainFrame: builds the seven screens (cards), wires the sidebar,
 * sets the page title and refreshes a screen every time it is shown.
 * MainFrame itself only holds the components (a passive view).
 */
public class MainFrameService {

    // Card names (one per screen).
    public static final String DASHBOARD = "DASHBOARD";
    public static final String PRODUCTS  = "PRODUCTS";
    public static final String STOCK     = "STOCK";
    public static final String PURCHASES = "PURCHASES";
    public static final String SUPPLIERS = "SUPPLIERS";
    public static final String EMPLOYEES = "EMPLOYEES";
    public static final String REPORTS   = "REPORTS";

    private static MainFrameService instance;   // so other screen services can navigate

    private final MainFrame frame;
    private final Map<String, Refreshable> screens = new HashMap<String, Refreshable>();
    private final Map<String, String[]> titles = new HashMap<String, String[]>();   // {title, description}

    public MainFrameService(MainFrame frame) {
        this.frame = frame;
    }

    /** Creates every screen with its screen service, then wires the sidebar buttons. */
    public void init() {
        instance = this;

        // Each screen = a passive panel (view) + its screen service (listeners and logic).
        // init() attaches the listeners and loads the screen's data.
        DashboardPanel dashboard = new DashboardPanel();
        DashboardPanelService dashboardService = new DashboardPanelService(dashboard);
        dashboardService.init();
        addCard(DASHBOARD, dashboard, dashboardService, "Dashboard", "Inventory System Overview");

        ProductMasterPanel products = new ProductMasterPanel();
        ProductMasterPanelService productsService = new ProductMasterPanelService(products);
        productsService.init();
        addCard(PRODUCTS, products, productsService, "Product Master", "Manage product records and categories");

        StockManagementPanel stock = new StockManagementPanel();
        StockManagementPanelService stockService = new StockManagementPanelService(stock);
        stockService.init();
        addCard(STOCK, stock, stockService, "Stock Management", "Track inventory quantities and stock movements");

        PurchaseManagementPanel purchases = new PurchaseManagementPanel();
        PurchaseManagementPanelService purchasesService = new PurchaseManagementPanelService(purchases);
        purchasesService.init();
        addCard(PURCHASES, purchases, purchasesService, "Purchase Management", "Create purchase orders and record deliveries");

        SupplierRegistryPanel suppliers = new SupplierRegistryPanel();
        SupplierRegistryPanelService suppliersService = new SupplierRegistryPanelService(suppliers);
        suppliersService.init();
        addCard(SUPPLIERS, suppliers, suppliersService, "Supplier Registry", "Manage supplier information");

        EmployeeRegistryPanel employees = new EmployeeRegistryPanel();
        EmployeeRegistryPanelService employeesService = new EmployeeRegistryPanelService(employees);
        employeesService.init();
        addCard(EMPLOYEES, employees, employeesService, "Employee Registry", "Manage employee records and roles");

        ReportsPanel reports = new ReportsPanel();
        ReportsPanelService reportsService = new ReportsPanelService(reports);
        reportsService.init();
        addCard(REPORTS, reports, reportsService, "Reports", "View inventory and purchasing summaries");

        // Highlights the sidebar button of the visible screen (needs the cards added first).
        UiStyle.installNavHighlight(frame.contentPanel, frame.btnDashboard, frame.btnItemMaster,
                frame.btnStockManagement, frame.btnPurchaseManagement, frame.btnSupplierRegistry,
                frame.btnEmployeeRegistry, frame.btnReports);

        // Sidebar navigation.
        frame.btnDashboard.addActionListener(e -> showCard(DASHBOARD));
        frame.btnItemMaster.addActionListener(e -> showCard(PRODUCTS));
        frame.btnStockManagement.addActionListener(e -> showCard(STOCK));
        frame.btnPurchaseManagement.addActionListener(e -> showCard(PURCHASES));
        frame.btnSupplierRegistry.addActionListener(e -> showCard(SUPPLIERS));
        frame.btnEmployeeRegistry.addActionListener(e -> showCard(EMPLOYEES));
        frame.btnReports.addActionListener(e -> showCard(REPORTS));
    }

    // Adds one screen to the card layout and remembers its service (for refresh) and its title.
    private void addCard(String name, JPanel panel, Refreshable screenService, String title, String description) {
        screens.put(name, screenService);
        titles.put(name, new String[]{title, description});
        frame.contentPanel.add(panel, name);
    }

    /**
     * Shows a screen (used by the sidebar and by other screens, e.g. the Dashboard's "View All").
     * The screen reloads first, so it always shows the latest records, and the page title follows it.
     */
    public static void showCard(String name) {
        instance.show(name);
    }

    private void show(String name) {
        Refreshable screen = screens.get(name);
        if (screen != null) {
            try {
                screen.refreshData();
            } catch (RuntimeException ex) {
                ex.printStackTrace();
                JOptionPane.showMessageDialog(frame,
                        "Could not load the latest data for this screen.\n" + ex.getMessage(),
                        "Database Error", JOptionPane.ERROR_MESSAGE);
            }
        }
        ((CardLayout) frame.contentPanel.getLayout()).show(frame.contentPanel, name);
        String[] t = titles.get(name);
        frame.lblPageTitle.setText(t[0]);
        frame.lblPageDescription.setText(t[1]);
    }
}
