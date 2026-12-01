package pawfectsupplyco.service;

import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Map;
import javax.swing.table.DefaultTableModel;
import pawfectsupplyco.CreatePurchaseOrderDialog;
import pawfectsupplyco.DashboardPanel;
import pawfectsupplyco.FormHelper;
import pawfectsupplyco.Refreshable;
import pawfectsupplyco.model.InventoryItem;
import pawfectsupplyco.model.PurchaseOrder;
import pawfectsupplyco.util.Fmt;

/** Screen service for DashboardPanel: KPI cards, the three tables, Create PO and the "View All" links. */
public class DashboardPanelService implements Refreshable {

    private static final int LOW_STOCK_ROWS = 10;
    private static final int RECENT_ORDER_ROWS = 5;

    private final DashboardPanel view;
    private final InventoryService inventoryService = new InventoryService();
    private final PurchaseOrderService purchaseOrderService = new PurchaseOrderService();

    public DashboardPanelService(DashboardPanel view) {
        this.view = view;
    }

    public void init() {
        // These three controls have no handlers in the designer, so they are connected here.
        view.btnDashCreatePO.addActionListener(e -> onCreatePO());
        view.lblDashViewAllInventory.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                MainFrameService.showCard(MainFrameService.STOCK);
            }
        });
        view.lblDashViewAllOrders.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                MainFrameService.showCard(MainFrameService.PURCHASES);
            }
        });
        refreshData();
    }

    /** Called every time the Dashboard opens: KPI cards and the three tables. */
    @Override
    public void refreshData() {
        try {
            // KPI cards: number of products in total and per stock status.
            Map<String, Integer> counts = inventoryService.getDashboardCounts();
            view.lblDashTotalProducts.setText(String.valueOf(counts.get("Total")));
            view.lblDashInStock.setText(String.valueOf(counts.get(InventoryItem.IN_STOCK)));
            view.lblDashLowStock.setText(String.valueOf(counts.get(InventoryItem.LOW_STOCK)));
            view.lblDashOutOfStock.setText(String.valueOf(counts.get(InventoryItem.OUT_OF_STOCK)));

            // Inventory summary: units on hand per status, with a bold Total row at the bottom.
            DefaultTableModel summary = FormHelper.clearTable(view.tblDashInventorySummary);
            int totalUnits = 0;
            for (Map.Entry<String, Integer> entry : inventoryService.getStockSummary().entrySet()) {
                summary.addRow(new Object[]{entry.getKey(), entry.getValue()});
                totalUnits += entry.getValue();
            }
            summary.addRow(new Object[]{"Total", totalUnits});

            // Low stock alerts: Active products that need re-ordering.
            DefaultTableModel alerts = FormHelper.clearTable(view.tblDashLowStockAlerts);
            for (InventoryItem item : inventoryService.getLowStockAlerts(LOW_STOCK_ROWS)) {
                alerts.addRow(new Object[]{
                    item.getProductId(),
                    item.getProductName(),
                    item.getCurrentStock(),
                    item.getReorderLevel(),
                    item.getStockStatus()
                });
            }

            // Recent purchase orders.
            DefaultTableModel orders = FormHelper.clearTable(view.tblDashRecentOrders);
            for (PurchaseOrder po : purchaseOrderService.getRecentOrders(RECENT_ORDER_ROWS)) {
                orders.addRow(new Object[]{
                    po.getPoNumber(),
                    po.getSupplierName(),
                    Fmt.date(po.getOrderDate()),
                    Fmt.money(po.getTotalAmount()),
                    po.getStatus()
                });
            }
        } catch (Exception ex) {
            FormHelper.showError(view, ex, "Dashboard");
        }
    }

    private void onCreatePO() {
        CreatePurchaseOrderDialog dialog = new CreatePurchaseOrderDialog(FormHelper.frameOf(view), true);
        new CreatePurchaseOrderDialogService(dialog).init();
        dialog.setLocationRelativeTo(view);
        dialog.setVisible(true);
        refreshData();   // the new order appears under Recent Orders
    }
}
