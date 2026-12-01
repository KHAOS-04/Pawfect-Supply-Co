package pawfectsupplyco.dao;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import pawfectsupplyco.model.PurchaseOrder;
import pawfectsupplyco.model.PurchaseOrderItem;
import pawfectsupplyco.model.StatusChange;

/**
 * SQL for purchase orders and their lines (one-to-many).
 * Every status change runs in ONE transaction together with its row in
 * purchase_order_status_log, and uses an UPDATE ... WHERE status = ... so the
 * same change can never be applied twice.
 */
public interface PurchaseOrderDao {

    /** Saves a new PO with status Draft and its lines in ONE transaction. Returns the PO number. */
    String createDraft(PurchaseOrder header, List<PurchaseOrderItem> lines);

    /**
     * Saves a new PO that is approved at once (status Ordered), its lines and its log row
     * in ONE transaction. approvedBy must be an Active Manager or Admin. Returns the PO number.
     */
    String createOrdered(PurchaseOrder header, List<PurchaseOrderItem> lines, String approvedBy);

    /** Draft -> Ordered, approved by approvedBy, with the expected delivery date. */
    void placeDraft(String poNumber, String approvedBy, LocalDate expectedDelivery);

    /**
     * Draft -> Cancelled (discard), or Ordered -> Cancelled when nothing was received.
     * authorizedByOrNull is null for a Draft discard.
     */
    void cancel(String poNumber, String authorizedByOrNull, String reason);

    /** Partially Received -> Closed: the balance is no longer expected. Received stock stays. */
    void close(String poNumber, String authorizedBy, String reason);

    /**
     * statusOrNull = null means all statuses; overdueOnly = true keeps only sent orders
     * (Ordered / Partially Received) whose expected date is before today.
     * keyword matches PO number or supplier name. Newest first.
     */
    List<PurchaseOrder> findAll(String statusOrNull, String keyword, boolean overdueOnly);

    /** Returns null when not found. */
    PurchaseOrder findHeader(String poNumber);

    List<PurchaseOrderItem> findLines(String poNumber);

    /** The newest orders, for the Dashboard. */
    List<PurchaseOrder> findRecent(int limit);

    /** Number of POs per status, e.g. {"Draft"=1, "Ordered"=2, ...}. Every status is present. */
    Map<String, Integer> getStatusCounts();

    /** The latest row of the status log, or null when there is none. */
    StatusChange findLastStatusChange(String poNumber);

    /** The PO number the next new order will probably get, e.g. PO-2026-0007 (display only). */
    String peekNextPoNumber();
}
