package desktop.ui;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.border.Border;
import javax.swing.plaf.basic.BasicButtonUI;

public final class DarkSlateTheme {
    public static final Color BG_WINDOW = new Color(24, 24, 32);       // #181820
    public static final Color BG_CARD = new Color(36, 36, 48);         // #242430
    public static final Color BG_ELEVATED = new Color(44, 44, 58);
    public static final Color BORDER_SUBTLE = new Color(90, 90, 112);  // #5A5A70
    public static final Color BORDER_GHOST = new Color(95, 95, 115);
    public static final Color TEXT_PRIMARY = new Color(230, 232, 242); // #E6E8F2
    public static final Color TEXT_MUTED = new Color(156, 162, 182);
    public static final Color ACCENT_GOLD = new Color(245, 200, 76);   // #F5C84C
    public static final Color ACCENT_MINT = new Color(110, 231, 160);  // #6EE7A0

    public static final Font FONT_TITLE = new Font("SansSerif", Font.BOLD, 20);
    public static final Font FONT_SECTION = new Font("SansSerif", Font.BOLD, 14);
    public static final Font FONT_KPI = new Font("SansSerif", Font.BOLD, 22);
    public static final Font FONT_BODY = new Font("SansSerif", Font.PLAIN, 12);
    public static final Font FONT_SMALL = new Font("SansSerif", Font.PLAIN, 11);

    private DarkSlateTheme() {}

    public static JPanel createCardPanel(String title) {
        JPanel card = new JPanel();
        card.setLayout(new javax.swing.BoxLayout(card, javax.swing.BoxLayout.Y_AXIS));
        card.setOpaque(true);
        card.setBackground(BG_CARD);
        Border line = BorderFactory.createLineBorder(BORDER_SUBTLE, 1);
        Border pad = BorderFactory.createEmptyBorder(12, 14, 12, 14);
        card.setBorder(BorderFactory.createCompoundBorder(line, pad));

        if (title != null && !title.isBlank()) {
            javax.swing.JLabel lbl = new javax.swing.JLabel(title);
            lbl.setFont(FONT_SECTION);
            lbl.setForeground(ACCENT_GOLD);
            lbl.setAlignmentX(JComponent.LEFT_ALIGNMENT);
            card.add(lbl);
            card.add(javax.swing.Box.createVerticalStrut(8));
        }
        return card;
    }

    public static void styleGhostButton(JButton btn, Color borderColor, Color textColor) {
        if (btn == null) return;
        Color borderBase = borderColor != null ? borderColor : BORDER_GHOST;
        Color textBase = textColor != null ? textColor : TEXT_PRIMARY;

        btn.putClientProperty("ghostBorder", borderBase);
        btn.putClientProperty("ghostText", textBase);
        btn.setFocusPainted(false);
        btn.setContentAreaFilled(false);
        btn.setOpaque(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setFont(new Font("SansSerif", Font.BOLD, 11));
        btn.setForeground(textBase);
        btn.setBorder(BorderFactory.createEmptyBorder(5, 10, 5, 10));

        btn.setUI(new BasicButtonUI() {
            @Override
            public void paint(Graphics g, JComponent c) {
                JButton b = (JButton) c;
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

                Color gb = (Color) b.getClientProperty("ghostBorder");
                Color gt = (Color) b.getClientProperty("ghostText");
                if (gb == null) gb = BORDER_GHOST;
                if (gt == null) gt = TEXT_PRIMARY;

                boolean hover = b.getModel().isRollover();
                boolean pressed = b.getModel().isArmed();

                if (pressed) {
                    g2.setColor(new Color(gb.getRed(), gb.getGreen(), gb.getBlue(), 65));
                    g2.fillRoundRect(0, 0, b.getWidth() - 1, b.getHeight() - 1, 8, 8);
                } else if (hover) {
                    g2.setColor(new Color(gb.getRed(), gb.getGreen(), gb.getBlue(), 32));
                    g2.fillRoundRect(0, 0, b.getWidth() - 1, b.getHeight() - 1, 8, 8);
                }

                g2.setColor(b.isSelected() ? ACCENT_GOLD : gb);
                g2.drawRoundRect(0, 0, b.getWidth() - 1, b.getHeight() - 1, 8, 8);

                g2.setColor(b.isSelected() ? ACCENT_GOLD : gt);
                java.awt.FontMetrics fm = g2.getFontMetrics(b.getFont());
                int tx = (b.getWidth() - fm.stringWidth(b.getText())) / 2;
                int ty = (b.getHeight() + fm.getAscent() - fm.getDescent()) / 2;
                g2.setFont(b.getFont());
                g2.drawString(b.getText(), tx, ty);
                g2.dispose();
            }
        });
    }
}