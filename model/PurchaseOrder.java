package pawfectsupplyco.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * One row of purchase_orders (plus the supplier and approver names for display).
 *
 * The status says where the order is in its life and what may be done with it now.
 * It only changes because something real happened (an approval, a delivery, a decision
 * to stop). The methods canPlace(), canReceive(), canCancel() and canClose() below are
 * the ONE place that decides which action each status allows:
 *
 *   Status              Place  Receive  Cancel  Close
 *   Draft               yes    no       yes     no
 *   Ordered             no     yes      yes     no
 *   Partially Received  no     yes      no      yes
 *   Received            no     no       no      no      (final)
 *   Closed              no     no       no      no      (final)
 *   Cancelled           no     no       no      no      (final)
 */
public class PurchaseOrder {

    // The six PO statuses, exactly as stored and as shown in the status pills.
    public static final String DRAFT = "Draft";                            // prepared, not yet approved
    public static final String ORDERED = "Ordered";                        // approved and sent to the supplier
    public static final String PARTIALLY_RECEIVED = "Partially Received"; // some goods arrived, some still due
    public static final String RECEIVED = "Received";                      // every line complete (final)
    public static final String CLOSED = "Closed";                          // balance no longer expected (final)
    public static final String CANCELLED = "Cancelled";                    // stopped before anything arrived (final)

    private String poNumber;            // PO-2026-0001
    private String supplierId;
    private String supplierName;        // from suppliers, read-only
    private LocalDate orderDate;
    private LocalDate expectedDelivery; // required when the order is created or placed
    private String status;
    private BigDecimal totalAmount;     // always the sum of the line subtotals
    // Read-only details of the status (filled by the DAO, never typed in).
    private String approvedByName;      // "Kaye Emperado"; null while Draft
    private LocalDateTime orderedAt;
    private LocalDateTime approvedAt;
    private LocalDateTime closedAt;
    private LocalDateTime cancelledAt;
    private String statusReason;        // why it was cancelled or closed
    private StatusChange lastChange;    // latest row of the status log (Details dialog)

    // ------------------------------------------------------------------
    // What may be done with the order now (the action matrix above)
    // ------------------------------------------------------------------

    /** Place Order = a Manager/Admin approves a Draft and it is sent to the supplier. */
    public boolean canPlace() {
        return DRAFT.equals(status);
    }

    /** Deliveries can only arrive for an order that was sent and is not finished. */
    public boolean canReceive() {
        return ORDERED.equals(status) || PARTIALLY_RECEIVED.equals(status);
    }

    /** Cancel only before any goods arrived (a Draft is simply discarded). */
    public boolean canCancel() {
        return DRAFT.equals(status) || ORDERED.equals(status);
    }

    /** Close (short-close) = stop waiting for the balance of a partly delivered order. */
    public boolean canClose() {
        return PARTIALLY_RECEIVED.equals(status);
    }

    public boolean isDraft() {
        return DRAFT.equals(status);
    }

    public boolean isPartiallyReceived() {
        return PARTIALLY_RECEIVED.equals(status);
    }

    /** Open = still in progress (Draft, Ordered or Partially Received). */
    public boolean isOpen() {
        return canPlace() || canReceive();
    }

    /** Final = Received, Closed or Cancelled: nothing more can happen to it. */
    public boolean isFinal() {
        return !isOpen();
    }

    /**
     * Overdue is a warning, never a stored status: an order that was sent (Ordered or
     * Partially Received) whose expected delivery date is before today.
     */
    public boolean isOverdue(LocalDate today) {
        return canReceive() && expectedDelivery != null && expectedDelivery.isBefore(today);
    }

    /** How many days late an overdue order is (0 when it is not overdue). */
    public long daysOverdue(LocalDate today) {
        return isOverdue(today) ? ChronoUnit.DAYS.between(expectedDelivery, today) : 0;
    }

    // ------------------------------------------------------------------
    // Getters and setters
    // ------------------------------------------------------------------

    public String getApprovedByName() {
        return approvedByName;
    }

    public void setApprovedByName(String approvedByName) {
        this.approvedByName = approvedByName;
    }

    public LocalDateTime getOrderedAt() {
        return orderedAt;
    }

    public void setOrderedAt(LocalDateTime orderedAt) {
        this.orderedAt = orderedAt;
    }

    public LocalDateTime getApprovedAt() {
        return approvedAt;
    }

    public void setApprovedAt(LocalDateTime approvedAt) {
        this.approvedAt = approvedAt;
    }

    public LocalDateTime getClosedAt() {
        return closedAt;
    }

    public void setClosedAt(LocalDateTime closedAt) {
        this.closedAt = closedAt;
    }

    public LocalDateTime getCancelledAt() {
        return cancelledAt;
    }

    public void setCancelledAt(LocalDateTime cancelledAt) {
        this.cancelledAt = cancelledAt;
    }

    public String getStatusReason() {
        return statusReason;
    }

    public void setStatusReason(String statusReason) {
        this.statusReason = statusReason;
    }

    public StatusChange getLastChange() {
        return lastChange;
    }

    public void setLastChange(StatusChange lastChange) {
        this.lastChange = lastChange;
    }

    public String getPoNumber() {
        return poNumber;
    }

    public void setPoNumber(String poNumber) {
        this.poNumber = poNumber;
    }

    public String getSupplierId() {
        return supplierId;
    }

    public void setSupplierId(String supplierId) {
        this.supplierId = supplierId;
    }

    public String getSupplierName() {
        return supplierName;
    }

    public void setSupplierName(String supplierName) {
        this.supplierName = supplierName;
    }

    public LocalDate getOrderDate() {
        return orderDate;
    }

    public void setOrderDate(LocalDate orderDate) {
        this.orderDate = orderDate;
    }

    public LocalDate getExpectedDelivery() {
        return expectedDelivery;
    }

    public void setExpectedDelivery(LocalDate expectedDelivery) {
        this.expectedDelivery = expectedDelivery;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public void setTotalAmount(BigDecimal totalAmount) {
        this.totalAmount = totalAmount;
    }
}
