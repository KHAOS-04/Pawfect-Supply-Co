package pawfectsupplyco.service;

import java.awt.Component;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JOptionPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableColumn;
import pawfectsupplyco.CategoryDialog;
import pawfectsupplyco.FormHelper;
import pawfectsupplyco.ProductDetailsDialog;
import pawfectsupplyco.ProductFormDialog;
import pawfectsupplyco.ProductMasterPanel;
import pawfectsupplyco.Refreshable;
import pawfectsupplyco.model.Product;
import pawfectsupplyco.util.Fmt;

/** Screen service for ProductMasterPanel: product list, search, filter, add, edit, delete. */
public class ProductMasterPanelService implements Refreshable {

    private final ProductMasterPanel view;
    private final ProductService productService = new ProductService();
    private final CategoryService categoryService = new CategoryService();
    private boolean loadingFilter = false;   // true while the filter combo is being refilled

    public ProductMasterPanelService(ProductMasterPanel view) {
        this.view = view;
    }

    public void init() {
        // The table is for viewing only; changes go through the Edit dialog.
        view.tblProducts.setDefaultEditor(Object.class, null);
        fitColumns();
        view.btnAddProduct.addActionListener(e -> onAdd());
        view.btnEditProduct.addActionListener(e -> onEdit());
        view.btnViewProductDetails.addActionListener(e -> onViewDetails());
        view.btnDeleteProduct.addActionListener(e -> onDelete());
        view.btnManageCategories.addActionListener(e -> onManageCategories());
        view.btnSearchProduct.addActionListener(e -> loadProducts());   // ID or name + category filter
        // Enter in the search box searches; picking a category filters right away.
        view.txtSearchProduct.addActionListener(e -> view.btnSearchProduct.doClick());
        view.cmbCategoryFilter.addActionListener(e -> {
            if (!loadingFilter) {
                loadProducts();
            }
        });
        refreshData();
    }

    /**
     * Column widths that fit the table without a horizontal scroll bar, down to a 960 px window.
     * Each minimum is the real width of its header, so every header stays fully readable;
     * a long product name ends in "..." and its full text shows as a tooltip.
     */
    private void fitColumns() {
        JTable table = view.tblProducts;
        table.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        int[] widths = {130, 300, 160, 150, 90, 150, 150};   // ID, Name, Category, Price, Stock, Reorder, Status
        TableCellRenderer headerRenderer = table.getTableHeader().getDefaultRenderer();
        for (int i = 0; i < widths.length; i++) {
            TableColumn column = table.getColumnModel().getColumn(i);
            int headerWidth = headerRenderer.getTableCellRendererComponent(
                    table, column.getHeaderValue(), false, false, -1, i).getPreferredSize().width;
            column.setMinWidth(headerWidth);   // the header renderer already has 10 px padding each side
            column.setPreferredWidth(Math.max(widths[i], column.getMinWidth()));
        }
        // Same 10 px cell padding as the other tables, plus the full text as a tooltip.
        table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object value, boolean isSelected,
                                                           boolean hasFocus, int row, int col) {
                super.getTableCellRendererComponent(t, value, isSelected, false, row, col);
                setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
                setToolTipText(value == null || value.toString().isEmpty() ? null : value.toString());
                return this;
            }
        });
    }

    /** Called when the screen opens: reload the category filter and the product list. */
    @Override
    public void refreshData() {
        try {
            loadingFilter = true;
            FormHelper.fillCombo(view.cmbCategoryFilter, categoryService.getCategoryLookup());
        } catch (Exception ex) {
            FormHelper.showError(view, ex, "Products");
        } finally {
            loadingFilter = false;
        }
        loadProducts();
    }

    /** Fills tblProducts using the search text and the category filter. */
    private void loadProducts() {
        try {
            String categoryId = FormHelper.selectedId(view.cmbCategoryFilter);   // null = All Categories
            List<Product> products = productService.searchProducts(view.txtSearchProduct.getText(), categoryId);
            DefaultTableModel model = FormHelper.clearTable(view.tblProducts);
            for (Product p : products) {
                model.addRow(new Object[]{
                    p.getProductId(),
                    p.getProductName(),
                    p.getCategoryName(),
                    Fmt.money(p.getSellingPrice()),
                    p.getCurrentStock(),
                    p.getReorderLevel(),
                    p.getStatus()
                });
            }
        } catch (Exception ex) {
            FormHelper.showError(view, ex, "Products");
        }
    }

    private void onAdd() {
        ProductFormDialog dialog = new ProductFormDialog(FormHelper.frameOf(view), true);
        ProductFormDialogService dialogService = new ProductFormDialogService(dialog);
        dialogService.init();
        dialog.setLocationRelativeTo(view);
        dialog.setVisible(true);
        refreshData();
        FormHelper.selectRowByKey(view.tblProducts, dialogService.getSavedId());
    }

    private void onEdit() {
        if (view.tblProducts.getSelectedRow() == -1) {
            JOptionPane.showMessageDialog(view, "Please select a product to edit.");
            return;
        }
        ProductFormDialog dialog = new ProductFormDialog(FormHelper.frameOf(view), true);
        ProductFormDialogService dialogService = new ProductFormDialogService(dialog);
        dialogService.init();
        dialog.setLocationRelativeTo(view);
        String productId = FormHelper.selectedKey(view.tblProducts);
        try {
            dialogService.loadProduct(productService.getProduct(productId));
        } catch (Exception ex) {
            FormHelper.showError(view, ex, "Cannot Edit Product");
            dialog.dispose();
            refreshData();
            return;
        }
        dialog.setVisible(true);
        refreshData();
        FormHelper.selectRowByKey(view.tblProducts, productId);
    }

    private void onViewDetails() {
        if (view.tblProducts.getSelectedRow() == -1) {
            JOptionPane.showMessageDialog(view, "Please select a product to view.");
            return;
        }
        ProductDetailsDialog dialog = new ProductDetailsDialog(FormHelper.frameOf(view), true);
        ProductDetailsDialogService dialogService = new ProductDetailsDialogService(dialog);
        dialogService.init();
        dialog.setLocationRelativeTo(view);
        String productId = FormHelper.selectedKey(view.tblProducts);
        try {
            dialogService.loadProduct(productService.getProduct(productId));
        } catch (Exception ex) {
            FormHelper.showError(view, ex, "Product Details");
            dialog.dispose();
            refreshData();
            return;
        }
        dialog.setVisible(true);
    }

    private void onDelete() {
        if (view.tblProducts.getSelectedRow() == -1) {
            JOptionPane.showMessageDialog(view, "Please select a product to delete.");
            return;
        }
        String productId = FormHelper.selectedKey(view.tblProducts);
        String name = FormHelper.selectedValue(view.tblProducts, 1);
        if (!FormHelper.confirm(view, "Delete product " + productId + " (" + name + ")?")) {
            return;
        }
        try {
            productService.deleteProduct(productId);
            loadProducts();
            FormHelper.info(view, "Product " + productId + " was deleted.");
        } catch (Exception ex) {
            FormHelper.showError(view, ex, "Cannot Delete Product");
        }
    }

    private void onManageCategories() {
        CategoryDialog dialog = new CategoryDialog(FormHelper.frameOf(view), true);
        new CategoryDialogService(dialog).init();
        dialog.setLocationRelativeTo(view);
        dialog.setVisible(true);
        refreshData();   // categories may have been added or renamed
    }
}
