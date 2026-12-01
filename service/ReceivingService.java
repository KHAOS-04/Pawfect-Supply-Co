package pawfectsupplyco.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import pawfectsupplyco.dao.GoodsReceiptDao;
import pawfectsupplyco.dao.PurchaseOrderDao;
import pawfectsupplyco.dao.impl.GoodsReceiptDaoImpl;
import pawfectsupplyco.dao.impl.PurchaseOrderDaoImpl;
import pawfectsupplyco.model.GoodsReceipt;
import pawfectsupplyco.model.GoodsReceiptItem;
import pawfectsupplyco.model.PurchaseOrder;
import pawfectsupplyco.util.BusinessRuleException;
import pawfectsupplyco.util.Fmt;

/**
 * Sub-module 1: Goods Receiving. A delivery is always recorded against a PO
 * that is Ordered or Partially Received. Receiving INCREASES stock.
 */
public class ReceivingService {

    public static final int REFERENCE_MAX = 50;

    private final GoodsReceiptDao goodsReceiptDao = new GoodsReceiptDaoImpl();
    private final PurchaseOrderDao purchaseOrderDao = new PurchaseOrderDaoImpl();

    /** Loads a PO for the delivery dialog, refusing orders that cannot receive goods. */
    public PurchaseOrder getReceivableOrder(String poNumber) {
        PurchaseOrder po = purchaseOrderDao.findHeader(poNumber);
        if (po == null) {
            throw new BusinessRuleException("This purchase order no longer exists. The list will be refreshed.");
        }
        if (!po.canReceive()) {   // only Ordered or Partially Received orders can receive goods
            throw new BusinessRuleException("Deliveries can only be recorded for Ordered or Partially Received orders. "
                    + poNumber + " is " + po.getStatus() + ".");
        }
        return po;
    }

    /**
     * Validates the delivery form and records it.
     * receivingNow: one entry per PO line; lines with 0 are skipped.
     * Returns the new receipt ID.
     */
    public String recordDelivery(PurchaseOrder po, String deliveryDateText, String referenceText,
                                 String employeeId, List<GoodsReceiptItem> receivingNow) {
        LocalDate deliveryDate = InputValidator.date(deliveryDateText, "Delivery Date", "date");
        // A delivery cannot be recorded before it happens, or before the goods were ordered.
        if (deliveryDate.isAfter(LocalDate.now())) {
            throw new BusinessRuleException("Delivery Date cannot be in the future.", "date");
        }
        if (deliveryDate.isBefore(po.getOrderDate())) {
            throw new BusinessRuleException("Delivery Date cannot be before the order date ("
                    + Fmt.date(po.getOrderDate()) + ").", "date");
        }
        String reference = InputValidator.required(referenceText, "Receipt Reference", REFERENCE_MAX, "reference");
        InputValidator.requiredChoice(employeeId, "employee (Received By)", "employee");

        // Keep only the lines that actually receive something.
        List<GoodsReceiptItem> lines = new ArrayList<GoodsReceiptItem>();
        for (GoodsReceiptItem item : receivingNow) {
            if (item.getQuantityReceived() < 0) {
                throw new BusinessRuleException("Receiving Now for " + item.getProductName() + " cannot be negative.", "lines");
            }
            if (item.getQuantityReceived() > 0) {
                lines.add(item);
            }
        }
        if (lines.isEmpty()) {
            throw new BusinessRuleException("Enter a Receiving Now quantity greater than 0 for at least one product.", "lines");
        }

        GoodsReceipt receipt = new GoodsReceipt();
        receipt.setPoNumber(po.getPoNumber());
        receipt.setReceiptDate(deliveryDate);
        receipt.setReceiptReference(reference);
        receipt.setReceivedBy(employeeId);
        // The DAO re-checks the PO status and each remaining quantity inside the transaction.
        return goodsReceiptDao.recordReceipt(receipt, lines);
    }
}
