import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.Arrays;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;

class LoginPanel extends JPanel {
    private final DataStore store;
    private final Consumer<UserAccount> onLoginSuccess;
    private final JTextField usernameField = UiTheme.textField(20);
    private final JPasswordField passwordField = UiTheme.passwordField(20);
    private final JLabel errorLabel = new JLabel(" ");

    LoginPanel(DataStore store, Consumer<UserAccount> onLoginSuccess) {
        this.store = store;
        this.onLoginSuccess = onLoginSuccess;
        setBackground(UiTheme.BG);
        setLayout(new GridBagLayout());

        JPanel card = UiTheme.cardPanel();
        card.setLayout(new BorderLayout(0, 16));
        card.setPreferredSize(new Dimension(400, 320));
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UiTheme.BORDER, 1),
                BorderFactory.createEmptyBorder(28, 28, 24, 28)));

        JPanel header = new JPanel(new GridBagLayout());
        header.setOpaque(false);
        GridBagConstraints hg = new GridBagConstraints();
        hg.gridx = 0; hg.gridy = 0; hg.anchor = GridBagConstraints.WEST; hg.weightx = 1.0;
        JLabel title = new JLabel("Employee Time Management");
        title.setFont(UiTheme.FONT_TITLE);
        title.setForeground(UiTheme.TEXT);
        header.add(title, hg);

        hg.gridy = 1; hg.insets = new Insets(4, 0, 0, 0);
        JLabel sub = new JLabel("Sign in with your HR or employee account");
        sub.setFont(UiTheme.FONT_SMALL);
        sub.setForeground(UiTheme.MUTED);
        header.add(sub, hg);
        card.add(header, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = 0; g.fill = GridBagConstraints.HORIZONTAL; g.weightx = 1.0;

        g.gridy = 0; g.insets = new Insets(0, 0, 4, 0);
        form.add(new JLabel("Username"), g);

        g.gridy = 1; g.insets = new Insets(0, 0, 12, 0);
        form.add(usernameField, g);

        g.gridy = 2; g.insets = new Insets(0, 0, 4, 0);
        form.add(new JLabel("Password"), g);

        g.gridy = 3; g.insets = new Insets(0, 0, 6, 0);
        form.add(passwordField, g);

        char defaultEcho = passwordField.getEchoChar();
        JCheckBox showPw = new JCheckBox("Show password");
        showPw.setOpaque(false);
        showPw.setFont(UiTheme.FONT_SMALL);
        showPw.setForeground(UiTheme.MUTED);
        showPw.addActionListener(e -> passwordField.setEchoChar(showPw.isSelected() ? (char) 0 : defaultEcho));
        g.gridy = 4; g.insets = new Insets(0, 0, 8, 0);
        form.add(showPw, g);

        errorLabel.setFont(UiTheme.FONT_SMALL);
        errorLabel.setForeground(UiTheme.DANGER);
        g.gridy = 5; g.insets = new Insets(0, 0, 8, 0);
        form.add(errorLabel, g);

        JButton signInBtn = UiTheme.primaryButton("Sign In");
        g.gridy = 6; g.insets = new Insets(2, 0, 0, 0);
        form.add(signInBtn, g);

        card.add(form, BorderLayout.CENTER);
        add(card);

        signInBtn.addActionListener(e -> attemptLogin());
        passwordField.addActionListener(e -> attemptLogin());
        usernameField.addActionListener(e -> passwordField.requestFocusInWindow());
    }

    void resetForm() {
        usernameField.setText("");
        passwordField.setText("");
        errorLabel.setText(" ");
        usernameField.requestFocusInWindow();
    }

    private void attemptLogin() {
        String user = usernameField.getText().trim();
        char[] pw = passwordField.getPassword();
        try {
            Database.AuthResult result = store.authenticate(user, pw);
            if (result.outcome != Database.AuthResult.Outcome.SUCCESS) {
                errorLabel.setText(result.message);
                passwordField.setText("");
                return;
            }
            errorLabel.setText(" ");
            passwordField.setText("");
            UserAccount account = result.user;
            if (account.isMustChangePassword()) {
                UiTheme.promptChangePassword(this, store, account, true);
            }
            onLoginSuccess.accept(account);
        } finally {
            Arrays.fill(pw, '\0');
        }
    }
}
