package pawfectsupplyco.service;

import javax.swing.JOptionPane;
import javax.swing.table.DefaultTableModel;
import pawfectsupplyco.CategoryDialog;
import pawfectsupplyco.FormHelper;
import pawfectsupplyco.model.Category;

/** Screen service for CategoryDialog: add, rename and delete categories. */
public class CategoryDialogService {

    private final CategoryDialog view;
    private final CategoryService categoryService = new CategoryService();

    public CategoryDialogService(CategoryDialog view) {
        this.view = view;
    }

    public void init() {
        view.btnAddCategory.addActionListener(e -> onAdd());
        view.btnUpdateCategory.addActionListener(e -> onRename());
        view.btnDeleteCategory.addActionListener(e -> onDelete());
        view.btnCloseCategory.addActionListener(e -> view.dispose());
        // Clicking a row copies its name into the text field, ready to rename.
        view.tblCategories.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && view.tblCategories.getSelectedRow() != -1) {
                view.txtCategoryName.setText(FormHelper.selectedValue(view.tblCategories, 1));
            }
        });
        // Pressing Enter in the name field adds the category.
        view.txtCategoryName.addActionListener(e -> view.btnAddCategory.doClick());
        loadCategories();
    }

    /** Reloads tblCategories from the database. */
    private void loadCategories() {
        try {
            DefaultTableModel model = FormHelper.clearTable(view.tblCategories);
            for (Category c : categoryService.getAllCategories()) {
                model.addRow(new Object[]{c.getCategoryId(), c.getCategoryName()});
            }
        } catch (Exception ex) {
            FormHelper.showError(view, ex, "Categories");
        }
    }

    private void onAdd() {
        try {
            String newId = categoryService.addCategory(view.txtCategoryName.getText());
            loadCategories();
            FormHelper.selectRowByKey(view.tblCategories, newId);
            view.txtCategoryName.setText("");
            FormHelper.info(view, "Category " + newId + " was added.");
        } catch (Exception ex) {
            FormHelper.showError(view, ex, "Cannot Add Category");
            view.txtCategoryName.requestFocusInWindow();
        }
    }

    private void onRename() {
        String categoryId = FormHelper.selectedKey(view.tblCategories);
        if (categoryId == null) {
            JOptionPane.showMessageDialog(view, "Please select a category to update.");
            return;
        }
        try {
            categoryService.renameCategory(categoryId, view.txtCategoryName.getText());
            loadCategories();
            FormHelper.selectRowByKey(view.tblCategories, categoryId);
            FormHelper.info(view, "Category " + categoryId + " was updated.");
        } catch (Exception ex) {
            FormHelper.showError(view, ex, "Cannot Update Category");
            view.txtCategoryName.requestFocusInWindow();
        }
    }

    private void onDelete() {
        String categoryId = FormHelper.selectedKey(view.tblCategories);
        if (categoryId == null) {
            JOptionPane.showMessageDialog(view, "Please select a category to delete.");
            return;
        }
        String name = FormHelper.selectedValue(view.tblCategories, 1);
        if (!FormHelper.confirm(view, "Delete category " + categoryId + " (" + name + ")?")) {
            return;
        }
        try {
            categoryService.deleteCategory(categoryId);
            loadCategories();
            view.txtCategoryName.setText("");
            FormHelper.info(view, "Category " + categoryId + " was deleted.");
        } catch (Exception ex) {
            FormHelper.showError(view, ex, "Cannot Delete Category");
        }
    }
}
