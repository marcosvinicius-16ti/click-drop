package desktop.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import javax.swing.JPanel;

public class SparklineChartPanel extends JPanel {
    public static final class BucketPoint {
        public final double min;
        public final double max;
        public final double last;

        public BucketPoint(double min, double max, double last) {
            this.min = min;
            this.max = max;
            this.last = last;
        }

        public static BucketPoint ofSingle(double value) {
            return new BucketPoint(value, value, value);
        }
    }

    public enum SeriesKind {
        COINS,
        DPS,
        STREAK
    }

    private List<BucketPoint> buckets = Collections.emptyList();
    private String seriesLabel = "Moedas acumuladas";
    private SeriesKind seriesKind = SeriesKind.COINS;
    private boolean recentScale = false;

    private boolean scaleInitialized = false;
    private double lockedMin = 0.0;
    private double lockedMax = 10.0;
    private double lockedStep = 2.0;
    private int stablePadL = 48;

    public SparklineChartPanel() {
        setOpaque(true);
        setBackground(DarkSlateTheme.BG_WINDOW);
        setPreferredSize(new Dimension(420, 175));
        setMaximumSize(new Dimension(Integer.MAX_VALUE, 200));
    }

    public void setRecentScale(boolean recentScale) {
        if (this.recentScale != recentScale) {
            this.recentScale = recentScale;
            recalculateScale();
        } else {
            repaint();
        }
    }

    public void setSeries(String label, List<Double> values) {
        List<BucketPoint> converted = new ArrayList<>();
        if (values != null) {
            for (Double v : values) {
                if (v != null) converted.add(BucketPoint.ofSingle(v));
            }
        }
        setBucketSeries(label, SeriesKind.COINS, converted);
    }

    public void setBucketSeries(String label, List<BucketPoint> points) {
        SeriesKind kind = inferKind(label);
        setBucketSeries(label, kind, points);
    }

    public void setBucketSeries(String label, SeriesKind kind, List<BucketPoint> points) {
        String nextLabel = label != null ? label : "Serie";
        SeriesKind nextKind = kind != null ? kind : inferKind(nextLabel);
        boolean labelOrKindChanged = !nextLabel.equals(this.seriesLabel) || nextKind != this.seriesKind;

        this.seriesLabel = nextLabel;
        this.seriesKind = nextKind;
        this.buckets = points != null ? points : Collections.emptyList();

        if (!scaleInitialized || labelOrKindChanged) {
            recalculateScale();
        } else {
            repaint();
        }
    }

    public void recalculateScale() {
        List<BucketPoint> view = getVisibleView();
        if (view.isEmpty()) {
            lockedMin = 0.0;
            lockedMax = (seriesKind == SeriesKind.DPS) ? 5.0 : 10.0;
            lockedStep = lockedMax / 5.0;
            scaleInitialized = true;
            repaint();
            return;
        }

        double rawMin = Double.MAX_VALUE;
        double rawMax = -Double.MAX_VALUE;
        for (BucketPoint p : view) {
            if (p.min < rawMin) rawMin = p.min;
            if (p.max > rawMax) rawMax = p.max;
        }
        if (rawMin == Double.MAX_VALUE) rawMin = 0.0;
        if (rawMax == -Double.MAX_VALUE) rawMax = 0.0;

        double minBound;
        if (seriesKind == SeriesKind.DPS || seriesKind == SeriesKind.STREAK) {
            minBound = 0.0;
        } else {
            minBound = recentScale ? Math.max(0.0, rawMin * 0.9) : 0.0;
        }

        double headroomMax = (rawMax > minBound) ? (rawMax * 2.0) : rawMax;
        double maxBound = Math.max(minBound + 1.0, headroomMax);
        double range = maxBound - minBound;
        double step = niceStep(range / 4.0);

        lockedMin = Math.floor(minBound / step) * step;
        if (seriesKind != SeriesKind.COINS && lockedMin < 0.0) lockedMin = 0.0;
        lockedMax = Math.ceil(maxBound / step) * step;
        if (lockedMax <= lockedMin) lockedMax = lockedMin + step;
        lockedStep = Math.max(1e-9, (lockedMax - lockedMin) / 4.0);
        scaleInitialized = true;

        updateStableLeftPadding();
        repaint();
    }

    private List<BucketPoint> getVisibleView() {
        if (buckets.isEmpty()) return Collections.emptyList();
        if (recentScale && buckets.size() > 90) {
            return buckets.subList(buckets.size() - 90, buckets.size());
        }
        return buckets;
    }

    private void updateStableLeftPadding() {
        FontMetrics fm = getFontMetrics(DarkSlateTheme.FONT_SMALL);
        int maxTextW = 0;
        int ticks = 4;
        for (int i = 0; i <= ticks; i++) {
            double val = lockedMin + lockedStep * i;
            int w = fm.stringWidth(formatAxisValue(val));
            if (w > maxTextW) maxTextW = w;
        }
        // Degraus discretos para evitar que a largura do eixo Y "dance"
        int needed = maxTextW + 16;
        if (needed <= 44) stablePadL = 44;
        else if (needed <= 58) stablePadL = 58;
        else if (needed <= 74) stablePadL = 74;
        else stablePadL = Math.min(96, needed);
    }

    private static double niceStep(double rough) {
        if (rough <= 0 || Double.isNaN(rough) || Double.isInfinite(rough)) return 1.0;
        double exp = Math.floor(Math.log10(rough));
        double pow10 = Math.pow(10.0, exp);
        double frac = rough / pow10;
        double niceFrac;
        if (frac <= 1.0) niceFrac = 1.0;
        else if (frac <= 2.0) niceFrac = 2.0;
        else if (frac <= 5.0) niceFrac = 5.0;
        else niceFrac = 10.0;
        return niceFrac * pow10;
    }

    private String formatAxisValue(double value) {
        double abs = Math.abs(value);
        if (seriesKind == SeriesKind.STREAK && abs < 1000.0) {
            return Long.toString(Math.round(value));
        }
        if (abs >= 1_000_000_000.0) return String.format(java.util.Locale.US, "%.1fB", value / 1_000_000_000.0);
        if (abs >= 1_000_000.0) return String.format(java.util.Locale.US, "%.1fM", value / 1_000_000.0);
        if (abs >= 10_000.0) return String.format(java.util.Locale.US, "%.0fk", value / 1_000.0);
        if (abs >= 1_000.0) return String.format(java.util.Locale.US, "%.1fk", value / 1_000.0);
        if (seriesKind == SeriesKind.DPS) {
            return (Math.abs(value - Math.rint(value)) < 0.05)
                    ? Long.toString(Math.round(value))
                    : String.format(java.util.Locale.US, "%.1f", value);
        }
        return Long.toString(Math.round(value));
    }

    private static SeriesKind inferKind(String label) {
        if (label == null) return SeriesKind.COINS;
        String l = label.toLowerCase(java.util.Locale.ROOT);
        if (l.contains("dps")) return SeriesKind.DPS;
        if (l.contains("sequ") || l.contains("streak")) return SeriesKind.STREAK;
        return SeriesKind.COINS;
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        int w = getWidth();
        int h = getHeight();
        int padL = Math.max(44, stablePadL);
        int padR = 14;
        int padT = 24;
        int padB = 24;

        g2.setColor(DarkSlateTheme.BORDER_SUBTLE);
        g2.drawRoundRect(1, 1, w - 3, h - 3, 8, 8);

        g2.setFont(DarkSlateTheme.FONT_SMALL);
        g2.setColor(DarkSlateTheme.TEXT_MUTED);
        String modeTag = recentScale ? " (escala recente)" : " (partida completa)";
        g2.drawString(seriesLabel + modeTag, padL, 16);

        int plotW = Math.max(1, w - padL - padR);
        int plotH = Math.max(1, h - padT - padB);

        // Eixo Y fixo durante o ciclo de 30s + grade horizontal
        FontMetrics fm = g2.getFontMetrics();
        int ticks = 4;
        double span = Math.max(1e-9, lockedMax - lockedMin);
        for (int i = 0; i <= ticks; i++) {
            double frac = i / (double) ticks;
            double val = lockedMin + span * frac;
            int gy = padT + plotH - (int) Math.round(plotH * frac);

            g2.setColor(new Color(90, 90, 112, i == 0 ? 110 : 65));
            g2.drawLine(padL, gy, w - padR, gy);

            // Pequeno tick no eixo esquerdo
            g2.setColor(DarkSlateTheme.BORDER_SUBTLE);
            g2.drawLine(padL - 5, gy, padL, gy);

            String label = formatAxisValue(val);
            int textW = fm.stringWidth(label);
            int textY = gy + (fm.getAscent() - fm.getDescent()) / 2;
            textY = Math.max(padT + fm.getAscent() - 2, Math.min(h - padB + 4, textY));
            g2.setColor(DarkSlateTheme.TEXT_MUTED);
            g2.drawString(label, Math.max(4, padL - 9 - textW), textY);
        }

        // Linha vertical do eixo Y
        g2.setColor(DarkSlateTheme.BORDER_SUBTLE);
        g2.drawLine(padL, padT, padL, padT + plotH);

        List<BucketPoint> view = getVisibleView();
        if (view.size() < 2) {
            g2.setColor(DarkSlateTheme.TEXT_MUTED);
            g2.drawString("Coletando historico da partida...", padL + 10, padT + plotH / 2);
            g2.dispose();
            return;
        }

        int cols = Math.min(plotW, view.size());
        int[] lineX = new int[cols];
        int[] lineY = new int[cols];
        boolean overflowDetected = false;

        for (int col = 0; col < cols; col++) {
            int i0 = (int) ((long) col * view.size() / cols);
            int i1 = (int) ((long) (col + 1) * view.size() / cols);
            if (i1 <= i0) i1 = Math.min(view.size(), i0 + 1);

            double colMin = Double.MAX_VALUE;
            double colMax = -Double.MAX_VALUE;
            double colLast = view.get(i1 - 1).last;

            for (int i = i0; i < i1; i++) {
                BucketPoint p = view.get(i);
                if (p.min < colMin) colMin = p.min;
                if (p.max > colMax) colMax = p.max;
            }
            if (colMax > lockedMax) overflowDetected = true;

            int x = padL + (cols == 1 ? 0 : (int) Math.round(plotW * (col / (double) (cols - 1))));

            // Permite ultrapassar o topo ate uma pequena folga (overflow), mantendo dentro do painel
            double clampedTop = Math.min(colMax, lockedMax + span * 0.16);
            double clampedBot = Math.max(colMin, lockedMin);
            double clampedLast = Math.min(colLast, lockedMax + span * 0.16);

            int yTop = padT + plotH - (int) Math.round(plotH * ((clampedTop - lockedMin) / span));
            int yBot = padT + plotH - (int) Math.round(plotH * ((clampedBot - lockedMin) / span));
            int yLast = padT + plotH - (int) Math.round(plotH * ((clampedLast - lockedMin) / span));

            yTop = Math.max(6, Math.min(h - 6, yTop));
            yBot = Math.max(6, Math.min(h - 6, yBot));
            yLast = Math.max(6, Math.min(h - 6, yLast));

            if (yBot > yTop) {
                g2.setColor(new Color(245, 200, 76, 85));
                g2.drawLine(x, yTop, x, yBot);
            }

            lineX[col] = x;
            lineY[col] = yLast;
        }

        // Area sutil sob a curva
        java.awt.geom.Path2D.Float area = new java.awt.geom.Path2D.Float();
        area.moveTo(lineX[0], padT + plotH);
        for (int i = 0; i < cols; i++) area.lineTo(lineX[i], lineY[i]);
        area.lineTo(lineX[cols - 1], padT + plotH);
        area.closePath();

        g2.setColor(new Color(245, 200, 76, 26));
        g2.fill(area);

        // Traco principal
        g2.setStroke(new BasicStroke(2.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.setColor(DarkSlateTheme.ACCENT_GOLD);
        for (int i = 1; i < cols; i++) {
            g2.drawLine(lineX[i - 1], lineY[i - 1], lineX[i], lineY[i]);
        }

        // Rodape discreto
        g2.setFont(DarkSlateTheme.FONT_SMALL);
        g2.setColor(overflowDetected ? DarkSlateTheme.ACCENT_GOLD : DarkSlateTheme.TEXT_MUTED);
        String foot = overflowDetected
                ? String.format("Acima do eixo (teto %s)  |  Pts: %d", formatAxisValue(lockedMax), buckets.size())
                : String.format("Eixo fixo ate proximo ciclo  |  Pts: %d", buckets.size());
        g2.drawString(foot, padL, h - 6);
        g2.dispose();
    }
}