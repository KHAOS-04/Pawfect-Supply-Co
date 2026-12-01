package pawfectsupplyco.model;

import java.time.LocalDate;

/** One delivery received against a purchase order (goods_receipts). */
public class GoodsReceipt {

    private String receiptId;          // GR-2026-0001
    private String poNumber;
    private LocalDate receiptDate;
    private String receiptReference;   // supplier's delivery receipt / invoice no., unique
    private String receivedBy;         // employee ID

    public String getReceiptId() {
        return receiptId;
    }

    public void setReceiptId(String receiptId) {
        this.receiptId = receiptId;
    }

    public String getPoNumber() {
        return poNumber;
    }

    public void setPoNumber(String poNumber) {
        this.poNumber = poNumber;
    }

    public LocalDate getReceiptDate() {
        return receiptDate;
    }

    public void setReceiptDate(LocalDate receiptDate) {
        this.receiptDate = receiptDate;
    }

    public String getReceiptReference() {
        return receiptReference;
    }

    public void setReceiptReference(String receiptReference) {
        this.receiptReference = receiptReference;
    }

    public String getReceivedBy() {
        return receivedBy;
    }

    public void setReceivedBy(String receivedBy) {
        this.receivedBy = receivedBy;
    }
}
