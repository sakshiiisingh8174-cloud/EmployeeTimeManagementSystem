import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import javax.swing.JPanel;

/**
 * Custom Graphics2D horizontal bar chart showing hours worked per employee.
 */
class ReportChartPanel extends JPanel {
    private List<ReportService.EmployeeSummary> summaries = Collections.emptyList();

    ReportChartPanel() {
        setBackground(Color.WHITE);
        setPreferredSize(new Dimension(520, 220));
    }

    void setSummaries(List<ReportService.EmployeeSummary> summaries) {
        this.summaries = summaries == null ? Collections.emptyList() : summaries;
        int prefH = Math.max(160, this.summaries.size() * 30 + 44);
        setPreferredSize(new Dimension(520, prefH));
        revalidate();
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            int w = getWidth();
            int h = getHeight();

            if (summaries.isEmpty()) {
                g2.setColor(UiTheme.MUTED);
                g2.setFont(UiTheme.FONT_BODY);
                String msg = "No work log data for this period.";
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(msg, (w - fm.stringWidth(msg)) / 2, h / 2);
                return;
            }

            double maxHours = 1.0;
            for (ReportService.EmployeeSummary s : summaries) {
                maxHours = Math.max(maxHours, s.totalHours);
            }

            int leftMargin = 145;
            int rightMargin = 78;
            int topMargin = 12;
            int bottomMargin = 26;
            int plotW = Math.max(80, w - leftMargin - rightMargin);
            int plotH = Math.max(40, h - topMargin - bottomMargin);

            // Subtle vertical grid lines
            g2.setFont(UiTheme.FONT_SMALL);
            int ticks = 4;
            for (int i = 0; i <= ticks; i++) {
                int x = leftMargin + (plotW * i) / ticks;
                g2.setColor(new Color(235, 240, 246));
                g2.drawLine(x, topMargin, x, topMargin + plotH);
                double val = (maxHours * i) / ticks;
                String lbl = maxHours < 10
                        ? String.format(Locale.ROOT, "%.1fh", val)
                        : String.format(Locale.ROOT, "%.0fh", val);
                g2.setColor(UiTheme.MUTED);
                g2.drawString(lbl, x - 8, topMargin + plotH + 16);
            }

            int count = summaries.size();
            int rowH = Math.min(36, Math.max(24, plotH / Math.max(1, count)));
            int barH = Math.max(12, rowH - 12);

            for (int i = 0; i < count; i++) {
                ReportService.EmployeeSummary s = summaries.get(i);
                int y = topMargin + i * rowH;

                g2.setFont(UiTheme.FONT_BODY);
                g2.setColor(UiTheme.TEXT);
                String name = s.name.length() > 18 ? s.name.substring(0, 16) + ".." : s.name;
                FontMetrics fm = g2.getFontMetrics();
                int textY = y + (rowH + fm.getAscent() - fm.getDescent()) / 2;
                g2.drawString(name, 12, textY);

                int barW = (int) Math.round((s.totalHours / maxHours) * plotW);
                if (s.totalHours > 0 && barW < 3) barW = 3;

                g2.setColor(UiTheme.PRIMARY);
                g2.fillRoundRect(leftMargin, y + (rowH - barH) / 2, barW, barH, 6, 6);

                g2.setColor(UiTheme.TEXT);
                g2.setFont(UiTheme.FONT_SMALL);
                g2.drawString(String.format(Locale.ROOT, "%.2f h", s.totalHours),
                        leftMargin + barW + 8, textY);
            }
        } finally {
            g2.dispose();
        }
    }
}
