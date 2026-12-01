package pawfectsupplyco.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import pawfectsupplyco.dao.PurchaseOrderDao;
import pawfectsupplyco.dao.SupplierDao;
import pawfectsupplyco.dao.impl.PurchaseOrderDaoImpl;
import pawfectsupplyco.dao.impl.SupplierDaoImpl;
import pawfectsupplyco.model.PurchaseOrder;
import pawfectsupplyco.model.PurchaseOrderItem;
import pawfectsupplyco.model.StatusChange;
import pawfectsupplyco.model.Supplier;
import pawfectsupplyco.util.BusinessRuleException;
import pawfectsupplyco.util.Fmt;

/**
 * Rules for purchase orders:
 *  - a PO needs a supplier, at least one line and an expected delivery date (today or later)
 *  - one line per product (adding the same product again adds to its quantity)
 *  - quantity > 0, unit cost >= 0 with at most 2 decimals
 *  - status lifecycle (which action each status allows is decided in PurchaseOrder.canX()):
 *      Draft -> Ordered (approved by a Manager/Admin) -> Partially Received -> Received
 *      Draft / Ordered with nothing received -> Cancelled
 *      Partially Received -> Closed (the balance is no longer expected)
 *  - cancelling an Ordered order and closing an order need a Manager/Admin and a reason
 *  - new orders (Draft or Ordered) and placing a Draft need an ACTIVE supplier;
 *    open orders of a supplier that later became Inactive can still be received, cancelled or closed
 */
public class PurchaseOrderService {

    /** The "Overdue" status filter. It is a warning worked out from the dates, never a stored status. */
    public static final String OVERDUE = "Overdue";
    public static final int REASON_MAX = 255;

    private final PurchaseOrderDao purchaseOrderDao = new PurchaseOrderDaoImpl();
    private final SupplierDao supplierDao = new SupplierDaoImpl();
    private final EmployeeService employeeService = new EmployeeService();

    // ------------------------------------------------------------------
    // Lists and KPIs
    // ------------------------------------------------------------------

    /**
     * filterOrNull = null for "All Statuses", a status, or OVERDUE (sent orders whose expected
     * date has passed). keyword matches PO number or supplier name.
     */
    public List<PurchaseOrder> searchOrders(String filterOrNull, String keyword) {
        boolean overdueOnly = OVERDUE.equals(filterOrNull);
        return purchaseOrderDao.findAll(overdueOnly ? null : filterOrNull, keyword, overdueOnly);
    }

    /** Number of orders per status (every status present, 0 when none). */
    public Map<String, Integer> getStatusCounts() {
        return purchaseOrderDao.getStatusCounts();
    }

    public List<PurchaseOrder> getRecentOrders(int limit) {
        return purchaseOrderDao.findRecent(limit);
    }

    /** One order, with its latest status-log row (for the Details dialog). */
    public PurchaseOrder getOrder(String poNumber) {
        PurchaseOrder po = purchaseOrderDao.findHeader(poNumber);
        if (po == null) {
            throw new BusinessRuleException("This purchase order no longer exists. The list will be refreshed.");
        }
        po.setLastChange(purchaseOrderDao.findLastStatusChange(poNumber));
        return po;
    }

    /** The latest status change of an order, or null when it has none (a Draft). */
    public StatusChange getLastStatusChange(String poNumber) {
        return purchaseOrderDao.findLastStatusChange(poNumber);
    }

    public List<PurchaseOrderItem> getOrderLines(String poNumber) {
        return purchaseOrderDao.findLines(poNumber);
    }

    public String peekNextPoNumber() {
        return purchaseOrderDao.peekNextPoNumber();
    }

    // ------------------------------------------------------------------
    // Building a new order (no database call: the lines live in the dialog until saved)
    // ------------------------------------------------------------------

    /**
     * Validates one line and adds it to the list. If the product is already in the
     * list, its quantity is increased instead (one line per product per PO).
     */
    public void addLine(List<PurchaseOrderItem> lines, String productId, String productName,
                        int quantity, String unitCostText) {
        InputValidator.requiredChoice(productId, "product", "product");
        if (quantity <= 0) {
            throw new BusinessRuleException("Quantity must be greater than 0.", "quantity");
        }
        BigDecimal unitCost = InputValidator.money(unitCostText, "Unit Cost", "unitCost");

        for (PurchaseOrderItem existing : lines) {
            if (existing.getProductId().equals(productId)) {
                // Same product again: merge, but only at the same cost, so the price stays clear.
                if (existing.getUnitCost().compareTo(unitCost) != 0) {
                    throw new BusinessRuleException(productName + " is already in this order at PHP "
                            + Fmt.money(existing.getUnitCost()) + ". Use the same unit cost, "
                            + "or remove the line first to change the cost.", "unitCost");
                }
                existing.setQuantity(existing.getQuantity() + quantity);
                return;
            }
        }

        PurchaseOrderItem line = new PurchaseOrderItem();
        line.setProductId(productId);
        line.setProductName(productName);
        line.setQuantity(quantity);
        line.setUnitCost(unitCost);
        lines.add(line);
    }

    /** Sum of all line subtotals (for lblPOTotalValue). */
    public BigDecimal computeTotal(List<PurchaseOrderItem> lines) {
        BigDecimal total = BigDecimal.ZERO;
        for (PurchaseOrderItem line : lines) {
            total = total.add(line.getSubtotal());
        }
        return total;
    }

    // ------------------------------------------------------------------
    // Saving and status changes
    // ------------------------------------------------------------------

    /**
     * Validates and saves a new order. approvedByOrNull = null saves it as a Draft;
     * otherwise it is approved by that Manager/Admin and saved as Ordered at once.
     * Returns the new PO number.
     */
    public String createOrder(String supplierId, String expectedDeliveryText,
                              List<PurchaseOrderItem> lines, String approvedByOrNull) {
        InputValidator.requiredChoice(supplierId, "supplier", "supplier");
        requireActiveSupplier(supplierId);   // the DAO checks again inside the transaction
        LocalDate expected = requireExpectedDate(expectedDeliveryText);
        requireLines(lines);
        if (approvedByOrNull != null) {
            requireApprover(approvedByOrNull, "approve a purchase order");
        }

        PurchaseOrder header = new PurchaseOrder();
        header.setSupplierId(supplierId);
        header.setOrderDate(LocalDate.now());
        header.setExpectedDelivery(expected);

        return approvedByOrNull == null
                ? purchaseOrderDao.createDraft(header, lines)
                : purchaseOrderDao.createOrdered(header, lines, approvedByOrNull);
    }

    /**
     * Place Order: Draft -> Ordered. In a real company this is the moment a manager
     * approves the order and it is sent to the supplier, so it needs an approver
     * and a delivery date the supplier can still meet.
     */
    public void placeOrder(String poNumber, String approvedBy, String expectedDeliveryText) {
        PurchaseOrder po = getOrder(requireSelected(poNumber, "place"));
        if (!po.canPlace()) {
            throw new BusinessRuleException("Only a Draft order can be placed. " + poNumber + " is " + po.getStatus() + ".");
        }
        requireLines(purchaseOrderDao.findLines(poNumber));
        requireActiveSupplier(po.getSupplierId());
        requireApprover(approvedBy, "approve a purchase order");
        LocalDate expected = requireExpectedDate(expectedDeliveryText);
        purchaseOrderDao.placeDraft(poNumber, approvedBy, expected);   // guarded UPDATE + log row
    }

    /**
     * Cancel: the order is stopped BEFORE any goods arrived.
     * A Draft is simply discarded (it was never sent): no approver or reason needed.
     * An Ordered order was already sent, so a Manager/Admin and a reason are required.
     */
    public void cancelOrder(String poNumber, String authorizedByOrNull, String reasonText) {
        PurchaseOrder po = getOrder(requireSelected(poNumber, "cancel"));
        if (!po.canCancel()) {
            if (po.canClose()) {
                throw new BusinessRuleException("An order that already received goods cannot be cancelled. "
                        + "Close the balance instead.");
            }
            throw new BusinessRuleException(poNumber + " is " + po.getStatus() + " and can no longer be cancelled.");
        }
        if (po.isDraft()) {
            String reason = InputValidator.optional(reasonText, "Reason", REASON_MAX, "reason");
            purchaseOrderDao.cancel(poNumber, null, reason == null ? "Draft discarded" : reason);
            return;
        }
        requireApprover(authorizedByOrNull, "cancel an order that was already sent");
        String reason = InputValidator.required(reasonText, "Reason", REASON_MAX, "reason");
        purchaseOrderDao.cancel(poNumber, authorizedByOrNull, reason);   // guarded UPDATE + log row
    }

    /**
     * Close (short-close): the supplier cannot deliver the rest of a partly delivered order,
     * so the company stops waiting for it. Stock already received stays; nothing is reversed.
     */
    public void closeOrder(String poNumber, String authorizedBy, String reasonText) {
        PurchaseOrder po = getOrder(requireSelected(poNumber, "close"));
        if (!po.canClose()) {
            throw new BusinessRuleException("Only a Partially Received order can be closed. "
                    + poNumber + " is " + po.getStatus() + ".");
        }
        requireApprover(authorizedBy, "close an order");
        String reason = InputValidator.required(reasonText, "Reason", REASON_MAX, "reason");
        purchaseOrderDao.close(poNumber, authorizedBy, reason);   // guarded UPDATE + log row
    }

    private static String requireSelected(String poNumber, String action) {
        if (poNumber == null) {
            throw new BusinessRuleException("Please select an order to " + action + ".");
        }
        return poNumber;
    }

    // A real order has products, positive quantities and a value.
    private void requireLines(List<PurchaseOrderItem> lines) {
        if (lines == null || lines.isEmpty()) {
            throw new BusinessRuleException("This order has no products. Add at least one product first.", "product");
        }
        for (PurchaseOrderItem line : lines) {
            if (line.getQuantity() <= 0) {
                throw new BusinessRuleException("Every product in the order needs a quantity greater than 0.", "product");
            }
        }
        if (computeTotal(lines).signum() <= 0) {
            throw new BusinessRuleException("The order total must be greater than 0.", "product");
        }
    }

    // The supplier must be told a date it can still meet.
    private static LocalDate requireExpectedDate(String text) {
        if (text == null || text.trim().isEmpty()) {
            throw new BusinessRuleException("Set an expected delivery date that is today or later.", "expectedDelivery");
        }
        LocalDate expected = InputValidator.date(text, "Expected Delivery", "expectedDelivery");
        if (expected.isBefore(LocalDate.now())) {
            throw new BusinessRuleException("Set an expected delivery date that is today or later.", "expectedDelivery");
        }
        return expected;
    }

    // Only an Active Manager or Admin may approve, cancel or close.
    private void requireApprover(String employeeId, String action) {
        if (employeeId == null) {
            throw new BusinessRuleException("Choose the Manager or Admin who will " + action + ".", "approver");
        }
        if (!employeeService.isApprover(employeeId)) {
            throw new BusinessRuleException("Only a Manager or Admin can " + action + ".", "approver");
        }
    }

    // Inactive suppliers are kept for history only: no new orders for them.
    private void requireActiveSupplier(String supplierId) {
        Supplier s = supplierDao.findById(supplierId);
        if (s == null) {
            throw new BusinessRuleException("The selected supplier no longer exists.", "supplier");
        }
        if (!SupplierService.ACTIVE.equals(s.getStatus())) {
            throw new BusinessRuleException("Supplier " + s.getSupplierName()
                    + " is inactive. Choose an active supplier.", "supplier");
        }
    }
}
