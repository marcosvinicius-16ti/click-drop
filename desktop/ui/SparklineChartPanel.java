package desktop.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.Collections;
import java.util.List;
import javax.swing.JPanel;

public class SparklineChartPanel extends JPanel {
    private List<Double> series = Collections.emptyList();
    private String seriesLabel = "Moedas acumuladas";

    public SparklineChartPanel() {
        setOpaque(true);
        setBackground(DarkSlateTheme.BG_WINDOW);
        setPreferredSize(new Dimension(400, 150));
        setMaximumSize(new Dimension(Integer.MAX_VALUE, 170));
    }

    public void setSeries(String label, List<Double> values) {
        this.seriesLabel = label != null ? label : "Serie";
        this.series = values != null ? values : Collections.emptyList();
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        int w = getWidth();
        int h = getHeight();
        int padL = 14;
        int padR = 14;
        int padT = 24;
        int padB = 22;

        g2.setColor(DarkSlateTheme.BORDER_SUBTLE);
        g2.drawRoundRect(1, 1, w - 3, h - 3, 8, 8);

        g2.setFont(DarkSlateTheme.FONT_SMALL);
        g2.setColor(DarkSlateTheme.TEXT_MUTED);
        g2.drawString(seriesLabel, padL, 16);

        if (series.size() < 2) {
            g2.drawString("Coletando amostras da partida...", padL, h / 2);
            g2.dispose();
            return;
        }

        double min = Double.MAX_VALUE;
        double max = -Double.MAX_VALUE;
        for (double v : series) {
            if (v < min) min = v;
            if (v > max) max = v;
        }
        double span = Math.max(1e-9, max - min);

        int plotW = Math.max(1, w - padL - padR);
        int plotH = Math.max(1, h - padT - padB);

        // Linhas horizontais de referencia
        g2.setColor(new Color(90, 90, 112, 65));
        for (int i = 0; i <= 2; i++) {
            int gy = padT + (int) (plotH * (i / 2.0));
            g2.drawLine(padL, gy, w - padR, gy);
        }

        int n = series.size();
        int[] xs = new int[n];
        int[] ys = new int[n];
        for (int i = 0; i < n; i++) {
            double norm = (series.get(i) - min) / span;
            xs[i] = padL + (int) (plotW * (i / (double) (n - 1)));
            ys[i] = padT + plotH - (int) (plotH * norm);
        }

        java.awt.geom.Path2D.Float area = new java.awt.geom.Path2D.Float();
        area.moveTo(xs[0], padT + plotH);
        for (int i = 0; i < n; i++) area.lineTo(xs[i], ys[i]);
        area.lineTo(xs[n - 1], padT + plotH);
        area.closePath();

        g2.setColor(new Color(245, 200, 76, 36));
        g2.fill(area);

        g2.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.setColor(DarkSlateTheme.ACCENT_GOLD);
        for (int i = 1; i < n; i++) {
            g2.drawLine(xs[i - 1], ys[i - 1], xs[i], ys[i]);
        }

        g2.setFont(DarkSlateTheme.FONT_SMALL);
        g2.setColor(DarkSlateTheme.TEXT_MUTED);
        g2.drawString(String.format("Max: %.1f", max), padL, h - 6);
        g2.dispose();
    }
}