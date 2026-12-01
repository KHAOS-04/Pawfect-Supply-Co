package pawfectsupplyco;

/**
 * Small visual helpers shared by the screens. Nothing here touches data or business logic.
 */
public class UiStyle {

    private static final java.awt.Color TEAL = new java.awt.Color(86, 158, 162);
    private static final java.awt.Color TEAL_DARK = new java.awt.Color(31, 111, 120);
    private static final java.awt.Color BORDER = new java.awt.Color(217, 212, 204);
    private static final java.awt.Color TOTAL_ROW = new java.awt.Color(253, 240, 225);
    // Look of a switched-off action button (the app's light grey field colour and grey text).
    private static final java.awt.Color DISABLED_FILL = new java.awt.Color(230, 225, 218);
    private static final java.awt.Color DISABLED_TEXT = new java.awt.Color(107, 107, 107);

    
    public static void styleTableHeader(javax.swing.JTable table) {
        table.getTableHeader().setDefaultRenderer(headerRenderer(24, javax.swing.SwingConstants.LEFT, null));
        table.getTableHeader().setPreferredSize(
                new java.awt.Dimension(table.getTableHeader().getPreferredSize().width, 54));
    }

    private static javax.swing.table.TableCellRenderer headerRenderer(final int size, final int align, final int[] rightCols) {
        return new javax.swing.table.DefaultTableCellRenderer() {
            @Override
            public java.awt.Component getTableCellRendererComponent(javax.swing.JTable t, Object value,
                    boolean isSelected, boolean hasFocus, int row, int column) {
                super.getTableCellRendererComponent(t, value, isSelected, hasFocus, row, column);
                setOpaque(true);
                setBackground(TEAL);
                setForeground(java.awt.Color.WHITE);
                setFont(new java.awt.Font("Dialog", java.awt.Font.BOLD, size));
                setHorizontalAlignment(isIn(rightCols, column) ? javax.swing.SwingConstants.RIGHT : align);
                setBorder(javax.swing.BorderFactory.createCompoundBorder(
                        javax.swing.BorderFactory.createMatteBorder(0, 0, 1, 1, BORDER),
                        javax.swing.BorderFactory.createEmptyBorder(0, 10, 0, 10)));
                return this;
            }
        };
    }

    private static boolean isIn(int[] cols, int c) {
        if (cols == null) {
            return false;
        }
        for (int i = 0; i < cols.length; i++) {
            if (cols[i] == c) {
                return true;
            }
        }
        return false;
    }

    /**
     * Compact 18 px table used on the dashboard.
     * totalRow: draw the last row bold on a tinted background.
     * pillCol: column drawn as a colored status pill (-1 for none).
     * rightCols: columns aligned to the right (numbers, amounts).
     * widths: preferred width of each column.
     */
    public static void compactTable(final javax.swing.JTable t, final boolean totalRow, int pillCol, final int[] rightCols, int[] widths) {
        compactTable(t, totalRow, pillCol, rightCols, widths, 18, 28);   // the original look
    }

    /**
     * Same compact table with a chosen cell font size and row height (the Dashboard uses 24 px text, 40 px rows).
     * The header text stays 18 px. A status pill keeps its full width, so its text is never cut.
     */
    public static void compactTable(final javax.swing.JTable t, final boolean totalRow, int pillCol, final int[] rightCols, int[] widths,
                                    final int fontSize, int rowHeight) {
        t.setRowHeight(rowHeight);
        t.setFont(new java.awt.Font("Dialog", java.awt.Font.PLAIN, fontSize));
        t.setShowGrid(true);
        t.setGridColor(BORDER);
        t.setIntercellSpacing(new java.awt.Dimension(1, 1));
        t.getTableHeader().setReorderingAllowed(false);
        t.getTableHeader().setDefaultRenderer(headerRenderer(18, javax.swing.SwingConstants.LEFT, rightCols));
        t.getTableHeader().setPreferredSize(new java.awt.Dimension(t.getTableHeader().getPreferredSize().width, 32));
        t.setDefaultRenderer(Object.class, new javax.swing.table.DefaultTableCellRenderer() {
            @Override
            public java.awt.Component getTableCellRendererComponent(javax.swing.JTable tb, Object value,
                    boolean isSelected, boolean hasFocus, int row, int column) {
                super.getTableCellRendererComponent(tb, value, isSelected, false, row, column);
                setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 10, 0, 10));
                setHorizontalAlignment(isIn(rightCols, column) ? javax.swing.SwingConstants.RIGHT : javax.swing.SwingConstants.LEFT);
                boolean last = totalRow && row == tb.getRowCount() - 1;
                setFont(new java.awt.Font("Dialog", last ? java.awt.Font.BOLD : java.awt.Font.PLAIN, fontSize));
                if (!isSelected) {
                    setBackground(last ? TOTAL_ROW : java.awt.Color.WHITE);
                    setForeground(new java.awt.Color(43, 43, 43));
                }
                return this;
            }
        });
        if (pillCol >= 0) {
            t.getColumnModel().getColumn(pillCol).setCellRenderer(new StatusPillRenderer(fontSize));
        }
        // preferred widths; every column keeps at least its header width, the widest column may shrink further
        int flex = 0;
        for (int i = 0; i < widths.length; i++) {
            if (widths[i] > widths[flex]) {
                flex = i;
            }
        }
        java.awt.FontMetrics fm = t.getFontMetrics(new java.awt.Font("Dialog", java.awt.Font.BOLD, 18));
        for (int i = 0; i < widths.length && i < t.getColumnCount(); i++) {
            javax.swing.table.TableColumn col = t.getColumnModel().getColumn(i);
            col.setPreferredWidth(widths[i]);
            col.setMinWidth(i == flex ? 80 : fm.stringWidth(String.valueOf(col.getHeaderValue())) + 24);
            if (i == pillCol && fontSize > 18) {
                col.setMinWidth(widths[i]);   // larger pills: never squeeze them below the width they were given
            }
        }
    }

    /** Draws a status text as a small rounded colored pill (Low Stock, Received, Ordered ...). */
    public static class StatusPillRenderer extends javax.swing.JLabel implements javax.swing.table.TableCellRenderer {
        private java.awt.Color pillBg = java.awt.Color.LIGHT_GRAY;
        private java.awt.Color rowBg = java.awt.Color.WHITE;

        private final int pillHeight;

        public StatusPillRenderer() {
            this(18);   // the original 18 px pill
        }

        /** A pill with fontSize text; the pill is 6 px taller than the text size (24 px for 18 px text). */
        public StatusPillRenderer(int fontSize) {
            setOpaque(false);
            setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
            setFont(new java.awt.Font("Dialog", java.awt.Font.BOLD, fontSize));
            pillHeight = fontSize + 6;
        }

        public java.awt.Component getTableCellRendererComponent(javax.swing.JTable t, Object value,
                boolean isSelected, boolean hasFocus, int row, int column) {
            String s = value == null ? "" : value.toString();
            setText(s);
            String k = s.toLowerCase();
            java.awt.Color fg;
            if (k.equals("closed")) {                       // a purchase order whose balance was written off
                pillBg = new java.awt.Color(108, 117, 125); fg = java.awt.Color.WHITE;
            } else if (k.contains("inactive") || k.contains("discontinu") || k.contains("resign")) {
                pillBg = new java.awt.Color(234, 230, 224); fg = new java.awt.Color(80, 80, 80);
            } else if (k.equals("active")) {
                pillBg = new java.awt.Color(220, 245, 214); fg = new java.awt.Color(36, 110, 44);
            } else if (k.contains("partial") || k.contains("low")) {
                pillBg = new java.awt.Color(255, 228, 199); fg = new java.awt.Color(176, 84, 8);
            } else if (k.contains("receiv") || k.contains("in stock") || k.contains("complete")) {
                pillBg = new java.awt.Color(220, 245, 214); fg = new java.awt.Color(36, 110, 44);
            } else if (k.contains("order") || k.contains("pending")) {
                pillBg = new java.awt.Color(219, 234, 254); fg = new java.awt.Color(30, 64, 175);
            } else if (k.contains("out") || k.contains("cancel")) {
                pillBg = new java.awt.Color(254, 226, 226); fg = new java.awt.Color(179, 38, 30);
            } else {
                pillBg = new java.awt.Color(234, 230, 224); fg = new java.awt.Color(80, 80, 80);
            }
            setForeground(fg);
            rowBg = isSelected ? t.getSelectionBackground() : java.awt.Color.WHITE;
            return this;
        }

        @Override
        protected void paintComponent(java.awt.Graphics g) {
            java.awt.Graphics2D g2 = (java.awt.Graphics2D) g.create();
            g2.setColor(rowBg);
            g2.fillRect(0, 0, getWidth(), getHeight());
            g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
            int textW = getFontMetrics(getFont()).stringWidth(getText()) + 24;
            int w = Math.min(getWidth() - 8, Math.max(textW, 60));
            int h = Math.min(getHeight() - 2, pillHeight);
            int x = (getWidth() - w) / 2;
            int y = (getHeight() - h) / 2;
            g2.setColor(pillBg);
            g2.fillRoundRect(x, y, w, h, h, h);
            g2.dispose();
            super.paintComponent(g);
        }
    }


    /** Gives a text field comfortable inner padding (the text no longer touches the border). */
    public static void padField(javax.swing.JTextField t) {
        t.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                javax.swing.BorderFactory.createLineBorder(BORDER, 1),
                javax.swing.BorderFactory.createEmptyBorder(0, 14, 0, 14)));
    }

    /** Same inner padding for a read-only value label (the grey display boxes). */
    public static void padLabel(javax.swing.JLabel l) {
        l.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                javax.swing.BorderFactory.createLineBorder(BORDER, 1),
                javax.swing.BorderFactory.createEmptyBorder(0, 14, 0, 14)));
    }

    /** Gives a JSpinner the same look as the text fields (bigger text, inner padding, light border). */
    public static void styleSpinner(javax.swing.JSpinner s) {
        s.setBorder(javax.swing.BorderFactory.createLineBorder(BORDER, 1));
        javax.swing.JComponent ed = s.getEditor();
        if (ed instanceof javax.swing.JSpinner.DefaultEditor) {
            javax.swing.JTextField tf = ((javax.swing.JSpinner.DefaultEditor) ed).getTextField();
            tf.setFont(new java.awt.Font("Dialog", java.awt.Font.PLAIN, 20));
            tf.setForeground(new java.awt.Color(43, 43, 43));
            tf.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 14, 0, 8));
        }
    }

    /** Makes the cell editor of an editable table column match the table text (size 20, padded). */
    public static void styleEditor(javax.swing.JTable t) {
        javax.swing.JTextField tf = new javax.swing.JTextField();
        tf.setFont(new java.awt.Font("Dialog", java.awt.Font.PLAIN, 20));
        tf.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                javax.swing.BorderFactory.createLineBorder(TEAL, 1),
                javax.swing.BorderFactory.createEmptyBorder(0, 9, 0, 9)));
        t.setDefaultEditor(Object.class, new javax.swing.DefaultCellEditor(tf));
    }

    /**
     * Switches an action button on or off. A switched-off button gets a grey fill and grey
     * (still readable) text, so it clearly LOOKS unavailable; switched on, it gets back the
     * colours it was designed with. Used by the Purchase Management screen.
     */
    public static void setActionEnabled(javax.swing.JButton b, boolean on) {
        if (b.getClientProperty("designColor") == null) {
            // First call: remember the designed colour, and use a button look whose
            // disabled text colour we can choose (the default one is too pale to read).
            b.putClientProperty("designColor", b.getBackground());
            b.setUI(new javax.swing.plaf.metal.MetalButtonUI() {
                @Override
                protected java.awt.Color getDisabledTextColor() {
                    return DISABLED_TEXT;
                }
            });
        }
        b.setEnabled(on);
        b.setBackground(on ? (java.awt.Color) b.getClientProperty("designColor") : DISABLED_FILL);
        b.setCursor(java.awt.Cursor.getPredefinedCursor(on ? java.awt.Cursor.HAND_CURSOR : java.awt.Cursor.DEFAULT_CURSOR));
    }

    /** Draws one column of a table as colored status pills (Active, In Stock, Low Stock ...). */
    public static void statusColumn(javax.swing.JTable t, int col) {
        javax.swing.table.TableColumn c = t.getColumnModel().getColumn(col);
        c.setCellRenderer(new StatusPillRenderer());
        c.setMinWidth(140);
        c.setPreferredWidth(150);
    }

    /**
     * Full-size table that never cuts a header: every column keeps at least its header width.
     * When the window is wide the columns share the space; when it is narrower than the minimum
     * the table gets a horizontal scroll bar instead of cutting text.
     * prefWidths: preferred width per column (same order as the columns).
     */
    public static void fitColumns(final javax.swing.JTable t, int... prefWidths) {
        java.awt.FontMetrics fm = t.getFontMetrics(new java.awt.Font("Dialog", java.awt.Font.BOLD, 20));
        int min = 0;
        int pref = 0;
        final int[] mins = new int[t.getColumnCount()];
        final int[] prefs = new int[t.getColumnCount()];
        for (int i = 0; i < t.getColumnCount(); i++) {
            javax.swing.table.TableColumn c = t.getColumnModel().getColumn(i);
            int m = Math.max(fm.stringWidth(String.valueOf(c.getHeaderValue())) + 24, c.getMinWidth());
            int p = i < prefWidths.length ? Math.max(prefWidths[i], m) : m;
            c.setMinWidth(m);
            c.setPreferredWidth(p);
            mins[i] = m;
            prefs[i] = p;
            min += m;
            pref += p;
        }
        t.setDefaultRenderer(Object.class, new javax.swing.table.DefaultTableCellRenderer() {
            @Override
            public java.awt.Component getTableCellRendererComponent(javax.swing.JTable tb, Object value,
                    boolean isSelected, boolean hasFocus, int row, int column) {
                super.getTableCellRendererComponent(tb, value, isSelected, false, row, column);
                setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 10, 0, 10));
                return this;
            }
        });
        final int totalMin = min;
        final int totalPref = pref;
        final java.awt.Container vp = t.getParent();
        if (vp == null) {
            return;
        }
        final Runnable apply = new Runnable() {
            public void run() {
                int w = vp.getWidth() - 2;
                t.setAutoResizeMode(javax.swing.JTable.AUTO_RESIZE_OFF);
                int n = t.getColumnCount();
                for (int i = 0; i < n; i++) {
                    javax.swing.table.TableColumn c = t.getColumnModel().getColumn(i);
                    int mn = mins[i];
                    int pf = prefs[i];
                    int target;
                    if (w <= 0) {
                        target = pf;
                    } else if (w >= totalPref) {
                        target = (int) Math.round(pf * (double) w / totalPref);
                    } else if (w >= totalMin) {
                        target = mn + (int) Math.round((pf - mn) * (double) (w - totalMin) / Math.max(1, totalPref - totalMin));
                    } else {
                        target = mn;
                    }
                    c.setPreferredWidth(target);
                    c.setWidth(target);
                }
                t.revalidate();
            }
        };
        vp.addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent e) {
                apply.run();
            }
        });
        apply.run();
    }

    /** Smooth vertical scrolling and a flat look for a screen-level scroll pane. */
    public static void styleScroll(javax.swing.JScrollPane sp) {
        sp.getVerticalScrollBar().setUnitIncrement(24);
        sp.setBorder(javax.swing.BorderFactory.createEmptyBorder());
        sp.getViewport().setBackground(new java.awt.Color(253, 240, 225));
    }

    /** Puts today's date (for example Nov 29, 2026) into a label. */
    public static void showToday(javax.swing.JLabel label) {
        label.setText(new java.text.SimpleDateFormat("MMM d, yyyy", java.util.Locale.ENGLISH).format(new java.util.Date()));
    }

    /**
     * Highlights the sidebar button of the page that is currently shown (white pill, teal text and icon).
     * pages: the CardLayout container; buttons: one per page, in the same order the pages were added.
     * It only listens for a page being shown, so the button handlers stay untouched.
     */
    public static void installNavHighlight(java.awt.Container pages, final javax.swing.JButton... buttons) {
        final javax.swing.Icon[] normal = new javax.swing.Icon[buttons.length];
        final javax.swing.Icon[] tinted = new javax.swing.Icon[buttons.length];
        for (int i = 0; i < buttons.length; i++) {
            normal[i] = buttons[i].getIcon();
            tinted[i] = tint(normal[i], TEAL_DARK);
        }
        java.awt.Component[] cards = pages.getComponents();
        for (int i = 0; i < cards.length && i < buttons.length; i++) {
            final int idx = i;
            cards[i].addComponentListener(new java.awt.event.ComponentAdapter() {
                @Override
                public void componentShown(java.awt.event.ComponentEvent e) {
                    setActive(buttons, normal, tinted, idx);
                }
            });
        }
        setActive(buttons, normal, tinted, 0);
    }

    private static void setActive(javax.swing.JButton[] b, javax.swing.Icon[] normal, javax.swing.Icon[] tinted, int active) {
        for (int i = 0; i < b.length; i++) {
            boolean on = i == active;
            b[i].setOpaque(on);
            b[i].setContentAreaFilled(on);
            b[i].setBackground(java.awt.Color.WHITE);
            b[i].setForeground(on ? TEAL_DARK : java.awt.Color.WHITE);
            b[i].setIcon(on ? tinted[i] : normal[i]);
        }
    }

    private static javax.swing.Icon tint(javax.swing.Icon icon, java.awt.Color c) {
        if (!(icon instanceof javax.swing.ImageIcon)) {
            return icon;
        }
        java.awt.Image src = ((javax.swing.ImageIcon) icon).getImage();
        int w = icon.getIconWidth();
        int h = icon.getIconHeight();
        java.awt.image.BufferedImage out = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D g = out.createGraphics();
        g.drawImage(src, 0, 0, null);
        g.dispose();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int a = (out.getRGB(x, y) >>> 24) & 0xFF;
                out.setRGB(x, y, (a << 24) | (c.getRGB() & 0x00FFFFFF));
            }
        }
        return new javax.swing.ImageIcon(out);
    }

    /** Keeps a dialog inside the visible screen (taskbar excluded). Call right after initComponents(). */
    public static void fitToScreen(java.awt.Window w) {
        java.awt.Rectangle area = java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getMaximumWindowBounds();
        int maxW = area.width - 40;
        int maxH = area.height - 40;
        java.awt.Dimension d = w.getSize();
        if (d.width > maxW || d.height > maxH) {
            w.setSize(Math.min(d.width, maxW), Math.min(d.height, maxH));
        }
    }

    /** Shows grey hint text inside an empty text field. Call right after padField(...). */
    public static void placeholder(final javax.swing.JTextField t, final String hint) {
        final javax.swing.border.Border inner = t.getBorder();
        t.setBorder(new javax.swing.border.AbstractBorder() {
            @Override
            public java.awt.Insets getBorderInsets(java.awt.Component c) {
                return inner.getBorderInsets(c);
            }

            @Override
            public java.awt.Insets getBorderInsets(java.awt.Component c, java.awt.Insets i) {
                java.awt.Insets s = inner.getBorderInsets(c);
                i.set(s.top, s.left, s.bottom, s.right);
                return i;
            }

            @Override
            public void paintBorder(java.awt.Component c, java.awt.Graphics g, int x, int y, int w, int h) {
                inner.paintBorder(c, g, x, y, w, h);
                if (t.getText().length() == 0 && !t.hasFocus()) {
                    java.awt.Insets in = inner.getBorderInsets(c);
                    java.awt.Graphics2D g2 = (java.awt.Graphics2D) g.create();
                    g2.setRenderingHint(java.awt.RenderingHints.KEY_TEXT_ANTIALIASING,
                            java.awt.RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                    g2.setFont(t.getFont());
                    g2.setColor(new java.awt.Color(150, 150, 150));
                    java.awt.FontMetrics fm = g2.getFontMetrics();
                    int ty = in.top + (h - in.top - in.bottom - fm.getHeight()) / 2 + fm.getAscent();
                    g2.drawString(hint, in.left, ty);
                    g2.dispose();
                }
            }
        });
        t.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override
            public void focusGained(java.awt.event.FocusEvent e) {
                t.repaint();
            }

            @Override
            public void focusLost(java.awt.event.FocusEvent e) {
                t.repaint();
            }
        });
        t.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                t.repaint();
            }

            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                t.repaint();
            }

            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                t.repaint();
            }
        });
    }
}
