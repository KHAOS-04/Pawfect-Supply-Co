package pawfectsupplyco.service;

import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import javax.swing.JOptionPane;
import javax.swing.table.DefaultTableModel;
import pawfectsupplyco.FormHelper;
import pawfectsupplyco.Refreshable;
import pawfectsupplyco.StockAdjustmentDialog;
import pawfectsupplyco.StockManagementPanel;
import pawfectsupplyco.StockOutDialog;
import pawfectsupplyco.model.InventoryItem;
import pawfectsupplyco.model.StockMovement;
import pawfectsupplyco.util.Fmt;

/** Screen service for StockManagementPanel: stock-on-hand list, filters, stock card, stock-out, adjustment. */
public class StockManagementPanelService implements Refreshable {

    private final StockManagementPanel view;
    private final InventoryService inventoryService = new InventoryService();
    private final CategoryService categoryService = new CategoryService();
    private boolean loadingFilter = false;     // true while the category combo is being refilled
    private String movementsProductId = null;  // product whose movements are shown (null = none)

    public StockManagementPanelService(StockManagementPanel view) {
        this.view = view;
    }

    public void init() {
        view.btnStockOut.addActionListener(e -> onStockOut());
        view.btnAdjustStock.addActionListener(e -> onAdjustStock());
        // Stock In = receiving, which is always done against a purchase order.
        view.btnStockIn.addActionListener(e -> MainFrameService.showCard(MainFrameService.PURCHASES));
        view.btnGenerateStockReport.addActionListener(e -> MainFrameService.showCard(MainFrameService.REPORTS));
        view.cmbInventoryCategory.addActionListener(e -> {
            if (!loadingFilter) {
                loadInventory();   // category filter combined with the status filter and search text
            }
        });
        view.cmbStockStatus.addActionListener(e -> loadInventory());   // status + category + search
        view.btnSearchInventory.addActionListener(e -> loadInventory());   // product ID or name + both filters
        view.btnViewMovements.addActionListener(e -> onViewMovements());
        // Enter in the search box searches; double-clicking a product shows its movements.
        view.txtSearchInventory.addActionListener(e -> view.btnSearchInventory.doClick());
        view.tblInventory.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    view.btnViewMovements.doClick();
                }
            }
        });
        refreshData();
    }

    /** Called every time the screen opens: category filter, inventory list and movements. */
    @Override
    public void refreshData() {
        try {
            loadingFilter = true;
            FormHelper.fillCombo(view.cmbInventoryCategory, categoryService.getCategoryLookup());
        } catch (Exception ex) {
            FormHelper.showError(view, ex, "Stock Management");
        } finally {
            loadingFilter = false;
        }
        loadInventory();
        loadMovements(movementsProductId);
    }

    /** Fills tblInventory using the category filter, the stock status filter and the search text. */
    private void loadInventory() {
        try {
            String categoryId = FormHelper.selectedId(view.cmbInventoryCategory);            // null = All Categories
            String status = view.cmbStockStatus.getSelectedIndex() <= 0
                    ? null : String.valueOf(view.cmbStockStatus.getSelectedItem());           // null = All Status
            List<InventoryItem> items = inventoryService.getInventory(categoryId, status, view.txtSearchInventory.getText());
            DefaultTableModel model = FormHelper.clearTable(view.tblInventory);
            for (InventoryItem item : items) {
                model.addRow(new Object[]{
                    item.getProductId(),
                    item.getProductName(),
                    item.getCategoryName(),
                    item.getCurrentStock(),
                    item.getReorderLevel(),
                    item.getStockStatus()
                });
            }
            FormHelper.selectRowByKey(view.tblInventory, movementsProductId);
        } catch (Exception ex) {
            FormHelper.showError(view, ex, "Stock Management");
        }
    }

    /** Fills tblStockMovements with one product's stock card (empty when productId is null). */
    private void loadMovements(String productId) {
        movementsProductId = productId;
        DefaultTableModel model = FormHelper.clearTable(view.tblStockMovements);
        if (productId == null) {
            return;
        }
        try {
            for (StockMovement m : inventoryService.getMovements(productId)) {
                model.addRow(new Object[]{
                    Fmt.dateTime(m.getMovementDate()),
                    m.getMovementType(),
                    Fmt.signed(m.getQuantityChange()),
                    m.getQuantityBefore(),
                    m.getQuantityAfter(),
                    m.getReason(),
                    m.getEmployeeName()
                });
            }
        } catch (Exception ex) {
            FormHelper.showError(view, ex, "Stock Movements");
        }
    }

    private void onViewMovements() {
        String productId = FormHelper.selectedKey(view.tblInventory);
        if (productId == null) {
            JOptionPane.showMessageDialog(view, "Please select a product to view its movement history.");
            return;
        }
        loadMovements(productId);
    }

    private void onStockOut() {
        StockOutDialog dialog = new StockOutDialog(FormHelper.frameOf(view), true);
        StockOutDialogService dialogService = new StockOutDialogService(dialog);
        dialogService.init();
        dialog.setLocationRelativeTo(view);
        dialogService.selectProduct(FormHelper.selectedKey(view.tblInventory));   // pre-select the highlighted product
        dialog.setVisible(true);
        if (dialogService.isSaved()) {
            movementsProductId = FormHelper.selectedKey(view.tblInventory);
        }
        refreshData();   // new stock and its stock card row
    }

    private void onAdjustStock() {
        StockAdjustmentDialog dialog = new StockAdjustmentDialog(FormHelper.frameOf(view), true);
        StockAdjustmentDialogService dialogService = new StockAdjustmentDialogService(dialog);
        dialogService.init();
        dialog.setLocationRelativeTo(view);
        dialogService.selectProduct(FormHelper.selectedKey(view.tblInventory));   // pre-select the highlighted product
        dialog.setVisible(true);
        if (dialogService.isSaved()) {
            movementsProductId = FormHelper.selectedKey(view.tblInventory);
        }
        refreshData();
    }
}
