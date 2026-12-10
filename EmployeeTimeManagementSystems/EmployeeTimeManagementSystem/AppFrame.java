import java.awt.CardLayout;
import java.awt.Dimension;
import javax.swing.JFrame;
import javax.swing.JPanel;

class AppFrame extends JFrame {
    private static final String CARD_LOGIN = "login";
    private static final String CARD_DASHBOARD = "dashboard";

    private final DataStore store;
    private final CardLayout cards = new CardLayout();
    private final JPanel root = new JPanel(cards);
    private final LoginPanel loginPanel;
    private JPanel activeDashboard;

    AppFrame(DataStore store) {
        super("Employee Time Management System");
        this.store = store;

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1020, 680));
        setSize(1120, 740);
        setLocationRelativeTo(null);

        this.loginPanel = new LoginPanel(store, this::openDashboard);
        root.add(loginPanel, CARD_LOGIN);
        setContentPane(root);
        cards.show(root, CARD_LOGIN);
    }

    private void openDashboard(UserAccount user) {
        if (activeDashboard != null) {
            root.remove(activeDashboard);
        }
        if (user.getRole() == UserAccount.Role.HR) {
            activeDashboard = new HrDashboardPanel(store, user, this::logout);
        } else {
            Employee emp = user.getEmployeeId() == null ? null : store.findEmployee(user.getEmployeeId());
            if (emp == null) {
                UiTheme.showError(this, "No employee profile linked to account " + user.getUsername() + ".");
                return;
            }
            activeDashboard = new EmployeeDashboardPanel(store, user, emp, this::logout);
        }
        root.add(activeDashboard, CARD_DASHBOARD);
        cards.show(root, CARD_DASHBOARD);
        revalidate();
        repaint();
    }

    private void logout() {
        if (activeDashboard != null) {
            root.remove(activeDashboard);
            activeDashboard = null;
        }
        loginPanel.resetForm();
        cards.show(root, CARD_LOGIN);
    }
}
