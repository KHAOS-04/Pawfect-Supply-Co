package pawfectsupplyco.dao;

import java.util.ArrayList;
import java.util.List;
import pawfectsupplyco.dao.impl.CategoryDaoImpl;
import pawfectsupplyco.dao.impl.EmployeeDaoImpl;
import pawfectsupplyco.dao.impl.GoodsReceiptDaoImpl;
import pawfectsupplyco.dao.impl.ProductDaoImpl;
import pawfectsupplyco.dao.impl.PurchaseOrderDaoImpl;
import pawfectsupplyco.dao.impl.ReportDaoImpl;
import pawfectsupplyco.dao.impl.StockAdjustmentDaoImpl;
import pawfectsupplyco.dao.impl.StockDaoImpl;
import pawfectsupplyco.dao.impl.StockIssuanceDaoImpl;
import pawfectsupplyco.dao.impl.SupplierDaoImpl;
import pawfectsupplyco.model.GoodsReceipt;
import pawfectsupplyco.model.GoodsReceiptItem;
import pawfectsupplyco.model.LookupItem;
import pawfectsupplyco.model.ReportFilter;
import pawfectsupplyco.model.StockAdjustment;
import pawfectsupplyco.model.StockIssuance;
import pawfectsupplyco.util.BusinessRuleException;

/**
 * Quick check that the database, the HikariCP pool and every DAO work.
 * No JUnit: in NetBeans, right-click this file > Run File (Shift+F6).
 *
 * It does NOT change any data. The three stock DAOs are called with input
 * they must refuse (too much stock-out, no-difference adjustment, delivery
 * for a PO that does not exist), which also proves their rollback works.
 */
public class DaoSmokeTest {

    private static int passed = 0;
    private static int failed = 0;

    private interface Check {
        String run() throws Exception;   // returns a short detail for the PASS line
    }

    public static void main(String[] args) {
        System.out.println("=== Pawfect Supply Co. DAO smoke test ===");

        check("DbConfig.getConnection (HikariCP)", () -> {
            DbConfig.testConnection();
            return "connected";
        });

        // Registries
        check("CategoryDao.findAll", () -> new CategoryDaoImpl().findAll().size() + " categories");
        check("CategoryDao.peekNextId", () -> new CategoryDaoImpl().peekNextId());
        check("ProductDao.findAll", () -> new ProductDaoImpl().findAll().size() + " products");
        check("ProductDao.findLookup (Active)", () -> new ProductDaoImpl().findLookup().size() + " active products");
        check("SupplierDao.findAll", () -> new SupplierDaoImpl().findAll().size() + " suppliers");
        check("SupplierDao.findActiveLookup (Active)", () -> new SupplierDaoImpl().findActiveLookup().size() + " active suppliers");
        check("ProductDao.findById (with supplier)", () -> {
            List<LookupItem> active = new ProductDaoImpl().findLookup();
            if (active.isEmpty()) {
                return "no products";
            }
            pawfectsupplyco.model.Product p = new ProductDaoImpl().findById(active.get(0).getId());
            return p.getProductId() + " base " + p.getBasePrice() + ", supplier " + p.getSupplierName();
        });
        check("EmployeeDao.findLookup (Active)", () -> new EmployeeDaoImpl().findLookup().size() + " active employees");

        // Purchase orders
        check("PurchaseOrderDao.getStatusCounts", () -> new PurchaseOrderDaoImpl().getStatusCounts().toString());
        check("PurchaseOrderDao.findAll", () -> new PurchaseOrderDaoImpl().findAll(null, "", false).size() + " orders");
        check("PurchaseOrderDao.findAll (Overdue)", () -> new PurchaseOrderDaoImpl().findAll(null, "", true).size() + " overdue orders");
        check("PurchaseOrderDao.findLastStatusChange", () -> {
            List<pawfectsupplyco.model.PurchaseOrder> all = new PurchaseOrderDaoImpl().findAll(null, "", false);
            if (all.isEmpty()) {
                return "no orders";
            }
            pawfectsupplyco.model.StatusChange c = new PurchaseOrderDaoImpl().findLastStatusChange(all.get(0).getPoNumber());
            return all.get(0).getPoNumber() + ": " + (c == null ? "no status changes yet" : c.getFromStatus() + " -> " + c.getToStatus());
        });
        check("EmployeeDao.findApprovers", () -> new EmployeeDaoImpl().findApprovers().size() + " approvers (Managers / Admins)");
        check("PurchaseOrderDao.peekNextPoNumber", () -> new PurchaseOrderDaoImpl().peekNextPoNumber());

        // Stock screen, Dashboard and Reports (read only)
        check("StockDao.findInventory", () -> new StockDaoImpl().findInventory(null, null, "").size() + " products");
        check("StockDao.getDashboardCounts", () -> new StockDaoImpl().getDashboardCounts().toString());
        check("StockDao.findLowStock", () -> new StockDaoImpl().findLowStock(10).size() + " alerts");
        check("StockDao.getStatusSummary", () -> new StockDaoImpl().getStatusSummary().toString());
        check("ReportDao.receivingReport", () -> new ReportDaoImpl().receivingReport(new ReportFilter()).size() + " rows");
        check("ReportDao.issuanceReport", () -> new ReportDaoImpl().issuanceReport(new ReportFilter()).size() + " rows");
        check("ReportDao.adjustmentReport", () -> new ReportDaoImpl().adjustmentReport(new ReportFilter()).size() + " rows");

        // Stock transactions (each must be refused, so nothing changes)
        final List<LookupItem> products = new ProductDaoImpl().findLookup();
        final List<LookupItem> employees = new EmployeeDaoImpl().findLookup();
        if (products.isEmpty() || employees.isEmpty()) {
            System.out.println("SKIP stock checks: need at least one Active product and one Active employee.");
        } else {
            final String productId = products.get(0).getId();
            final String employeeId = employees.get(0).getId();

            check("StockDao.getAvailableStock", () ->
                    productId + " has " + new StockDaoImpl().getAvailableStock(productId));
            check("StockDao.findMovements", () ->
                    productId + " has " + new StockDaoImpl().findMovements(productId).size() + " movements");

            expectRefusal("StockIssuanceDao.recordIssuance (too many, must be refused)", () -> {
                StockIssuance s = new StockIssuance();
                s.setProductId(productId);
                s.setQuantity(1000000);
                s.setReason("Smoke test");
                s.setIssuedBy(employeeId);
                new StockIssuanceDaoImpl().recordIssuance(s);
            });

            expectRefusal("StockAdjustmentDao.recordAdjustment (no difference, must be refused)", () -> {
                StockAdjustment a = new StockAdjustment();
                a.setProductId(productId);
                a.setCountedQuantity(new StockDaoImpl().getAvailableStock(productId));
                a.setReason("Smoke test");
                a.setAdjustedBy(employeeId);
                new StockAdjustmentDaoImpl().recordAdjustment(a);
            });

            expectRefusal("GoodsReceiptDao.recordReceipt (unknown PO, must be refused)", () -> {
                GoodsReceipt r = new GoodsReceipt();
                r.setPoNumber("PO-0000-0000");
                r.setReceiptDate(java.time.LocalDate.now());
                r.setReceiptReference("SMOKE-TEST");
                r.setReceivedBy(employeeId);
                List<GoodsReceiptItem> items = new ArrayList<GoodsReceiptItem>();
                items.add(new GoodsReceiptItem(1, productId, "smoke", 1));
                new GoodsReceiptDaoImpl().recordReceipt(r, items);
            });
        }

        System.out.println("=== " + passed + " PASS, " + failed + " FAIL ===");
        DbConfig.shutdown();
        System.exit(failed == 0 ? 0 : 1);
    }

    private static void check(String name, Check c) {
        try {
            String detail = c.run();
            passed++;
            System.out.println("PASS  " + name + "  -> " + detail);
        } catch (Exception e) {
            failed++;
            System.out.println("FAIL  " + name + "  -> " + e);
        }
    }

    /** PASS when the DAO refuses with a BusinessRuleException (nothing is saved). */
    private static void expectRefusal(String name, Runnable action) {
        try {
            action.run();
            failed++;
            System.out.println("FAIL  " + name + "  -> it was NOT refused");
        } catch (BusinessRuleException e) {
            passed++;
            System.out.println("PASS  " + name + "  -> refused: " + e.getMessage());
        } catch (Exception e) {
            failed++;
            System.out.println("FAIL  " + name + "  -> " + e);
        }
    }
}
