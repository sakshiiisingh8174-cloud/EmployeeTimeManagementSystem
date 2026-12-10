import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.Arrays;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.UIManager;
import javax.swing.border.Border;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;

final class UiTheme {
    static final Color BG = new Color(245, 247, 250);
    static final Color CARD_BG = Color.WHITE;
    static final Color SURFACE_ALT = new Color(248, 250, 252);
    static final Color BORDER = new Color(220, 226, 234);
    static final Color TEXT = new Color(30, 41, 59);
    static final Color MUTED = new Color(100, 116, 139);
    static final Color PRIMARY = new Color(29, 78, 216);
    static final Color PRIMARY_TEXT = Color.WHITE;
    static final Color SUCCESS_BG = new Color(220, 252, 231);
    static final Color SUCCESS_FG = new Color(22, 101, 52);
    static final Color WARN_BG = new Color(254, 249, 195);
    static final Color WARN_FG = new Color(133, 77, 14);
    static final Color DANGER = new Color(185, 28, 28);
    static final Color DANGER_BG = new Color(254, 226, 226);

    static final Font FONT_TITLE = new Font(Font.SANS_SERIF, Font.BOLD, 20);
    static final Font FONT_HEADING = new Font(Font.SANS_SERIF, Font.BOLD, 14);
    static final Font FONT_BODY = new Font(Font.SANS_SERIF, Font.PLAIN, 13);
    static final Font FONT_BOLD = new Font(Font.SANS_SERIF, Font.BOLD, 13);
    static final Font FONT_SMALL = new Font(Font.SANS_SERIF, Font.PLAIN, 12);

    private UiTheme() {}

    static void applyGlobalDefaults() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {}
        UIManager.put("Panel.background", BG);
        UIManager.put("OptionPane.background", CARD_BG);
        UIManager.put("Label.font", FONT_BODY);
        UIManager.put("Button.font", FONT_BODY);
        UIManager.put("TextField.font", FONT_BODY);
        UIManager.put("PasswordField.font", FONT_BODY);
        UIManager.put("ComboBox.font", FONT_BODY);
        UIManager.put("Table.font", FONT_BODY);
        UIManager.put("TabbedPane.font", FONT_BOLD);
    }

    static JPanel cardPanel() {
        JPanel p = new JPanel();
        p.setBackground(CARD_BG);
        p.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER, 1),
                BorderFactory.createEmptyBorder(16, 16, 16, 16)));
        return p;
    }

    static Border inputBorder() {
        return BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER, 1),
                BorderFactory.createEmptyBorder(6, 9, 6, 9));
    }

    static JTextField textField(int cols) {
        JTextField tf = new JTextField(cols);
        tf.setFont(FONT_BODY);
        tf.setBorder(inputBorder());
        return tf;
    }

    static JPasswordField passwordField(int cols) {
        JPasswordField pf = new JPasswordField(cols);
        pf.setFont(FONT_BODY);
        pf.setBorder(inputBorder());
        return pf;
    }

    static JButton primaryButton(String text) {
        JButton b = new JButton(text);
        b.setFont(FONT_BOLD);
        b.setBackground(PRIMARY);
        b.setForeground(PRIMARY_TEXT);
        b.setOpaque(true);
        b.setBorderPainted(false);
        b.setFocusPainted(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 14));
        return b;
    }

    static JButton secondaryButton(String text) {
        JButton b = new JButton(text);
        b.setFont(FONT_BODY);
        b.setBackground(Color.WHITE);
        b.setForeground(TEXT);
        b.setOpaque(true);
        b.setFocusPainted(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER, 1),
                BorderFactory.createEmptyBorder(7, 12, 7, 12)));
        return b;
    }

    static JButton dangerButton(String text) {
        JButton b = new JButton(text);
        b.setFont(FONT_BODY);
        b.setBackground(DANGER_BG);
        b.setForeground(DANGER);
        b.setOpaque(true);
        b.setFocusPainted(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(252, 165, 165), 1),
                BorderFactory.createEmptyBorder(7, 12, 7, 12)));
        return b;
    }

    static void styleTable(JTable table) {
        table.setFont(FONT_BODY);
        table.setRowHeight(28);
        table.setGridColor(BORDER);
        table.setShowHorizontalLines(true);
        table.setShowVerticalLines(false);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setSelectionBackground(new Color(219, 234, 254));
        table.setSelectionForeground(TEXT);
        table.setFillsViewportHeight(true);
        table.setAutoCreateRowSorter(true);
        table.setIntercellSpacing(new Dimension(10, 1));

        DefaultTableCellRenderer padded = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object val,
                    boolean sel, boolean focus, int r, int c) {
                JLabel l = (JLabel) super.getTableCellRendererComponent(t, val, sel, focus, r, c);
                l.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));
                l.setHorizontalAlignment(val instanceof Number ? RIGHT : LEFT);
                return l;
            }
        };
        table.setDefaultRenderer(Object.class, padded);
        table.setDefaultRenderer(Integer.class, padded);
        table.setDefaultRenderer(String.class, padded);

        JTableHeader header = table.getTableHeader();
        header.setFont(FONT_BOLD);
        header.setBackground(SURFACE_ALT);
        header.setForeground(TEXT);
        header.setPreferredSize(new Dimension(header.getPreferredSize().width, 32));
    }

    static DefaultTableCellRenderer statusRenderer() {
        return new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value,
                    boolean isSelected, boolean hasFocus, int row, int col) {
                JLabel lbl = (JLabel) super.getTableCellRendererComponent(
                        table, value, isSelected, hasFocus, row, col);
                lbl.setHorizontalAlignment(CENTER);
                lbl.setFont(FONT_SMALL.deriveFont(Font.BOLD));
                if (!isSelected && value != null) {
                    String s = value.toString();
                    switch (s) {
                        case "APPROVED" -> { lbl.setBackground(SUCCESS_BG); lbl.setForeground(SUCCESS_FG); }
                        case "PENDING" -> { lbl.setBackground(WARN_BG); lbl.setForeground(WARN_FG); }
                        case "DENIED" -> { lbl.setBackground(DANGER_BG); lbl.setForeground(DANGER); }
                        default -> { lbl.setBackground(Color.WHITE); lbl.setForeground(TEXT); }
                    }
                }
                return lbl;
            }
        };
    }

    static void showError(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "Error", JOptionPane.ERROR_MESSAGE);
    }

    static void showInfo(Component parent, String title, String message) {
        JOptionPane.showMessageDialog(parent, message, title, JOptionPane.INFORMATION_MESSAGE);
    }

    static boolean promptChangePassword(Component parent, DataStore store, UserAccount user, boolean forced) {
        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(CARD_BG);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.WEST;

        JPasswordField curField = passwordField(18);
        JPasswordField newField = passwordField(18);
        JPasswordField confirmField = passwordField(18);

        int row = 0;
        if (forced) {
            gbc.gridx = 0; gbc.gridy = row++; gbc.gridwidth = 2;
            JLabel note = new JLabel("You are using a temporary password. Please set a new password.");
            note.setForeground(WARN_FG);
            form.add(note, gbc);
            gbc.gridwidth = 1;
        }
        addFormRow(form, gbc, row++, "Current password:", curField);
        addFormRow(form, gbc, row++, "New password (min 6 chars):", newField);
        addFormRow(form, gbc, row, "Confirm new password:", confirmField);

        while (true) {
            int res = JOptionPane.showConfirmDialog(parent, form, "Change Password",
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
            if (res != JOptionPane.OK_OPTION) {
                Arrays.fill(curField.getPassword(), '\0');
                Arrays.fill(newField.getPassword(), '\0');
                Arrays.fill(confirmField.getPassword(), '\0');
                return false;
            }
            char[] cur = curField.getPassword();
            char[] next = newField.getPassword();
            char[] conf = confirmField.getPassword();
            try {
                if (!Arrays.equals(next, conf)) {
                    showError(parent, "New passwords do not match.");
                    continue;
                }
                String err = store.changePassword(user.getId(), cur, next);
                if (err != null) {
                    showError(parent, err);
                    continue;
                }
                showInfo(parent, "Password Updated", "Your password has been updated securely.");
                return true;
            } finally {
                Arrays.fill(cur, '\0');
                Arrays.fill(next, '\0');
                Arrays.fill(conf, '\0');
            }
        }
    }

    static void addFormRow(JPanel panel, GridBagConstraints gbc, int row, String label, JComponent field) {
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 0;
        JLabel l = new JLabel(label);
        l.setForeground(TEXT);
        panel.add(l, gbc);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        panel.add(field, gbc);
    }
}
