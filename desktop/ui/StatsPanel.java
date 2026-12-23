package desktop.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.Collections;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;

public class StatsPanel extends JPanel {
    public static final class Snapshot {
        public final String areaName;
        public final double totalCoinsEarned;
        public final double clickValue;
        public final double dps;
        public final String playTimeFormatted;
        public final long totalClicks;
        public final int achievementsUnlocked;
        public final int achievementsTotal;
        public final int buffsBought;
        public final int buffsTotal;
        public final int bestHitStreak;
        public final int bestMissStreak;
        public final double bestSingleClick;
        public final double peakCoinsHeld;
        public final double peakDps;
        public final String timelineText;
        public final List<Double> coinsSeries;
        public final List<Double> dpsSeries;
        public final List<Double> streakSeries;
        public final List<SparklineChartPanel.BucketPoint> coinsBuckets;
        public final List<SparklineChartPanel.BucketPoint> dpsBuckets;
        public final List<SparklineChartPanel.BucketPoint> streakBuckets;

        public Snapshot(
                String areaName,
                double totalCoinsEarned,
                double clickValue,
                double dps,
                String playTimeFormatted,
                long totalClicks,
                int achievementsUnlocked,
                int achievementsTotal,
                int buffsBought,
                int buffsTotal,
                int bestHitStreak,
                int bestMissStreak,
                double bestSingleClick,
                double peakCoinsHeld,
                double peakDps,
                String timelineText,
                List<Double> coinsSeries,
                List<Double> dpsSeries,
                List<Double> streakSeries) {
            this(areaName, totalCoinsEarned, clickValue, dps, playTimeFormatted, totalClicks, achievementsUnlocked, achievementsTotal, buffsBought, buffsTotal, bestHitStreak, bestMissStreak, bestSingleClick, peakCoinsHeld, peakDps, timelineText, coinsSeries, dpsSeries, streakSeries, Collections.emptyList(), Collections.emptyList(), Collections.emptyList());
        }

        public Snapshot(
                String areaName,
                double totalCoinsEarned,
                double clickValue,
                double dps,
                String playTimeFormatted,
                long totalClicks,
                int achievementsUnlocked,
                int achievementsTotal,
                int buffsBought,
                int buffsTotal,
                int bestHitStreak,
                int bestMissStreak,
                double bestSingleClick,
                double peakCoinsHeld,
                double peakDps,
                String timelineText,
                List<Double> coinsSeries,
                List<Double> dpsSeries,
                List<Double> streakSeries,
                List<SparklineChartPanel.BucketPoint> coinsBuckets,
                List<SparklineChartPanel.BucketPoint> dpsBuckets,
                List<SparklineChartPanel.BucketPoint> streakBuckets) {
            this.areaName = areaName;
            this.totalCoinsEarned = totalCoinsEarned;
            this.clickValue = clickValue;
            this.dps = dps;
            this.playTimeFormatted = playTimeFormatted;
            this.totalClicks = totalClicks;
            this.achievementsUnlocked = achievementsUnlocked;
            this.achievementsTotal = achievementsTotal;
            this.buffsBought = buffsBought;
            this.buffsTotal = buffsTotal;
            this.bestHitStreak = bestHitStreak;
            this.bestMissStreak = bestMissStreak;
            this.bestSingleClick = bestSingleClick;
            this.peakCoinsHeld = peakCoinsHeld;
            this.peakDps = peakDps;
            this.timelineText = timelineText;
            this.coinsSeries = coinsSeries != null ? coinsSeries : Collections.emptyList();
            this.dpsSeries = dpsSeries != null ? dpsSeries : Collections.emptyList();
            this.streakSeries = streakSeries != null ? streakSeries : Collections.emptyList();
            this.coinsBuckets = coinsBuckets != null ? coinsBuckets : Collections.emptyList();
            this.dpsBuckets = dpsBuckets != null ? dpsBuckets : Collections.emptyList();
            this.streakBuckets = streakBuckets != null ? streakBuckets : Collections.emptyList();
        }
    }

    private final JLabel kpiCoinsValue = new JLabel("0");
    private final JLabel kpiClickValue = new JLabel("0");
    private final JLabel kpiDpsValue = new JLabel("0.00/s");
    private final JLabel kpiTimeValue = new JLabel("00:00");

    private final JLabel areaValueLabel = new JLabel("Area: -");
    private final JLabel achSummaryLabel = new JLabel("0 / 0 (0%)");
    private final JProgressBar achProgressBar = new JProgressBar(0, 100);
    private final JLabel buffsSummaryLabel = new JLabel("Buffs comprados: 0 / 0");

    private final JLabel recHitStreak = new JLabel("0");
    private final JLabel recMissStreak = new JLabel("0");
    private final JLabel recBestClick = new JLabel("0");
    private final JLabel recPeakCoins = new JLabel("0");
    private final JLabel recPeakDps = new JLabel("0.00/s");
    private final JLabel recTotalClicks = new JLabel("0");

    private final JTextArea timelineArea = new JTextArea(6, 40);
    private final SparklineChartPanel chartPanel = new SparklineChartPanel();

    private final JButton btnSeriesCoins = new JButton("Moedas");
    private final JButton btnSeriesDps = new JButton("DPS");
    private final JButton btnSeriesStreak = new JButton("Sequencia");

    private Snapshot lastSnapshot;
    private final JButton btnScaleMode = new JButton("Escala: Completa");
    private final JLabel axisCountdownLabel = new JLabel("Atualizacao do grafico: 30s");
    private int axisCountdownSeconds = 30;
    private javax.swing.Timer axisScaleTimer;
    private int activeSeriesMode = 0;

    public StatsPanel() {
        setLayout(new BorderLayout());
        setOpaque(true);
        setBackground(DarkSlateTheme.BG_WINDOW);

        JPanel content = new JPanel();
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setOpaque(true);
        content.setBackground(DarkSlateTheme.BG_WINDOW);
        content.setBorder(BorderFactory.createEmptyBorder(16, 18, 22, 18));

        content.add(buildHeader());
        content.add(Box.createVerticalStrut(14));
        content.add(buildKpiRow());
        content.add(Box.createVerticalStrut(14));
        content.add(buildMiddleGrid());
        content.add(Box.createVerticalStrut(14));
        content.add(buildBottomGrid());

        JScrollPane scroll = new JScrollPane(content);
        scroll.setBorder(null);
        scroll.setOpaque(true);
        scroll.getViewport().setBackground(DarkSlateTheme.BG_WINDOW);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        add(scroll, BorderLayout.CENTER);
    }

    private Component buildHeader() {
        JPanel p = new JPanel(new BorderLayout());
        p.setOpaque(false);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 52));

        JLabel title = new JLabel("Estatisticas");
        title.setFont(DarkSlateTheme.FONT_TITLE);
        title.setForeground(DarkSlateTheme.TEXT_PRIMARY);

        JLabel sub = new JLabel("Desempenho de cliques, recordes pessoais e marcos da partida.");
        sub.setFont(DarkSlateTheme.FONT_BODY);
        sub.setForeground(DarkSlateTheme.TEXT_MUTED);

        JPanel text = new JPanel();
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
        text.setOpaque(false);
        text.add(title);
        text.add(sub);

        p.add(text, BorderLayout.WEST);
        return p;
    }

    private Component buildKpiRow() {
        JPanel row = new JPanel(new GridLayout(1, 4, 12, 0));
        row.setOpaque(false);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 96));

        row.add(makeKpiCard("Moedas Totais", kpiCoinsValue, DarkSlateTheme.ACCENT_GOLD));
        row.add(makeKpiCard("Peso do Clique", kpiClickValue, DarkSlateTheme.TEXT_PRIMARY));
        row.add(makeKpiCard("DPS Atual", kpiDpsValue, DarkSlateTheme.ACCENT_MINT));
        row.add(makeKpiCard("Tempo de Jogo", kpiTimeValue, DarkSlateTheme.TEXT_PRIMARY));
        return row;
    }

    private JPanel makeKpiCard(String caption, JLabel valueLabel, Color accent) {
        JPanel card = DarkSlateTheme.createCardPanel(null);
        JLabel cap = new JLabel(caption);
        cap.setFont(DarkSlateTheme.FONT_SMALL);
        cap.setForeground(DarkSlateTheme.TEXT_MUTED);
        cap.setAlignmentX(Component.LEFT_ALIGNMENT);

        valueLabel.setFont(DarkSlateTheme.FONT_KPI);
        valueLabel.setForeground(accent);
        valueLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        card.add(cap);
        card.add(Box.createVerticalStrut(6));
        card.add(valueLabel);
        return card;
    }

    private Component buildMiddleGrid() {
        JPanel grid = new JPanel(new GridLayout(1, 2, 12, 0));
        grid.setOpaque(false);
        grid.setMaximumSize(new Dimension(Integer.MAX_VALUE, 170));

        JPanel progressCard = DarkSlateTheme.createCardPanel("Progresso Geral");
        areaValueLabel.setFont(DarkSlateTheme.FONT_BODY);
        areaValueLabel.setForeground(DarkSlateTheme.TEXT_PRIMARY);
        areaValueLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        achSummaryLabel.setFont(DarkSlateTheme.FONT_BODY);
        achSummaryLabel.setForeground(DarkSlateTheme.TEXT_MUTED);
        achSummaryLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        achProgressBar.setStringPainted(true);
        achProgressBar.setBackground(DarkSlateTheme.BG_WINDOW);
        achProgressBar.setForeground(DarkSlateTheme.ACCENT_GOLD);
        achProgressBar.setBorder(BorderFactory.createLineBorder(DarkSlateTheme.BORDER_SUBTLE, 1));
        achProgressBar.setAlignmentX(Component.LEFT_ALIGNMENT);
        achProgressBar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 18));

        buffsSummaryLabel.setFont(DarkSlateTheme.FONT_BODY);
        buffsSummaryLabel.setForeground(DarkSlateTheme.TEXT_PRIMARY);
        buffsSummaryLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        progressCard.add(areaValueLabel);
        progressCard.add(Box.createVerticalStrut(8));
        progressCard.add(achSummaryLabel);
        progressCard.add(Box.createVerticalStrut(4));
        progressCard.add(achProgressBar);
        progressCard.add(Box.createVerticalStrut(10));
        progressCard.add(buffsSummaryLabel);

        JPanel recordsCard = DarkSlateTheme.createCardPanel("Recordes Pessoais");
        JPanel recsGrid = new JPanel(new GridLayout(3, 2, 10, 8));
        recsGrid.setOpaque(false);
        recsGrid.setAlignmentX(Component.LEFT_ALIGNMENT);

        recsGrid.add(makeRecordPair("Maior sequencia de acertos", recHitStreak));
        recsGrid.add(makeRecordPair("Maior sequencia de erros", recMissStreak));
        recsGrid.add(makeRecordPair("Maior ganho em 1 clique", recBestClick));
        recsGrid.add(makeRecordPair("Pico de moedas na carteira", recPeakCoins));
        recsGrid.add(makeRecordPair("Maior DPS alcancado", recPeakDps));
        recsGrid.add(makeRecordPair("Cliques executados", recTotalClicks));

        recordsCard.add(recsGrid);

        grid.add(progressCard);
        grid.add(recordsCard);
        return grid;
    }

    private JPanel makeRecordPair(String label, JLabel value) {
        JPanel p = new JPanel(new BorderLayout());
        p.setOpaque(false);
        JLabel l = new JLabel(label);
        l.setFont(DarkSlateTheme.FONT_SMALL);
        l.setForeground(DarkSlateTheme.TEXT_MUTED);
        value.setFont(new java.awt.Font("SansSerif", java.awt.Font.BOLD, 12));
        value.setForeground(DarkSlateTheme.TEXT_PRIMARY);
        p.add(l, BorderLayout.WEST);
        p.add(value, BorderLayout.EAST);
        return p;
    }

    private Component buildBottomGrid() {
        JPanel grid = new JPanel(new GridLayout(1, 2, 12, 0));
        grid.setOpaque(false);
        grid.setMaximumSize(new Dimension(Integer.MAX_VALUE, 240));

        JPanel chartCard = DarkSlateTheme.createCardPanel("Evolucao");
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        buttons.setOpaque(false);
        buttons.setAlignmentX(Component.LEFT_ALIGNMENT);

        DarkSlateTheme.styleGhostButton(btnSeriesCoins, DarkSlateTheme.BORDER_GHOST, DarkSlateTheme.TEXT_PRIMARY);
        DarkSlateTheme.styleGhostButton(btnSeriesDps, DarkSlateTheme.BORDER_GHOST, DarkSlateTheme.TEXT_PRIMARY);
        DarkSlateTheme.styleGhostButton(btnSeriesStreak, DarkSlateTheme.BORDER_GHOST, DarkSlateTheme.TEXT_PRIMARY);

        btnSeriesCoins.addActionListener(e -> { activeSeriesMode = 0; applyChartMode(); });
        btnSeriesDps.addActionListener(e -> { activeSeriesMode = 1; applyChartMode(); });
        btnSeriesStreak.addActionListener(e -> { activeSeriesMode = 2; applyChartMode(); });

        buttons.add(btnSeriesCoins);
        buttons.add(btnSeriesDps);
        buttons.add(btnSeriesStreak);
        DarkSlateTheme.styleGhostButton(btnScaleMode, DarkSlateTheme.ACCENT_GOLD, DarkSlateTheme.ACCENT_GOLD);
        btnScaleMode.addActionListener(e -> {
            boolean nextRecent = !"Escala: Recente".equals(btnScaleMode.getText());
            btnScaleMode.setText(nextRecent ? "Escala: Recente" : "Escala: Completa");
            chartPanel.setRecentScale(nextRecent);
        });
        buttons.add(btnScaleMode);
        axisCountdownLabel.setFont(DarkSlateTheme.FONT_SMALL);
        axisCountdownLabel.setForeground(DarkSlateTheme.TEXT_MUTED);
        buttons.add(javax.swing.Box.createHorizontalStrut(8));
        buttons.add(axisCountdownLabel);
        startAxisCountdownTimer();

        chartPanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        chartCard.add(buttons);
        chartCard.add(Box.createVerticalStrut(8));
        chartCard.add(chartPanel);

        JPanel historyCard = DarkSlateTheme.createCardPanel("Linha do Tempo");
        timelineArea.setEditable(false);
        timelineArea.setLineWrap(true);
        timelineArea.setWrapStyleWord(true);
        timelineArea.setFont(DarkSlateTheme.FONT_BODY);
        timelineArea.setBackground(DarkSlateTheme.BG_WINDOW);
        timelineArea.setForeground(DarkSlateTheme.TEXT_PRIMARY);
        timelineArea.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        JScrollPane tlScroll = new JScrollPane(timelineArea);
        tlScroll.setBorder(BorderFactory.createLineBorder(DarkSlateTheme.BORDER_SUBTLE, 1));
        tlScroll.setAlignmentX(Component.LEFT_ALIGNMENT);
        historyCard.add(tlScroll);

        grid.add(chartCard);
        grid.add(historyCard);
        return grid;
    }

    public void update(Snapshot snap) {
        if (snap == null) return;
        this.lastSnapshot = snap;

        kpiCoinsValue.setText(String.format("%.0f", snap.totalCoinsEarned));
        kpiClickValue.setText(String.format("%.0f", snap.clickValue));
        kpiDpsValue.setText(String.format("%.2f/s", snap.dps));
        kpiTimeValue.setText(snap.playTimeFormatted != null ? snap.playTimeFormatted : "00:00");

        areaValueLabel.setText("Area: " + (snap.areaName != null ? snap.areaName : "-"));
        int pct = snap.achievementsTotal > 0
                ? (int) Math.round((snap.achievementsUnlocked * 100.0) / snap.achievementsTotal)
                : 0;
        achSummaryLabel.setText("Conquistas: " + snap.achievementsUnlocked + " / " + snap.achievementsTotal + " (" + pct + "%)");
        achProgressBar.setValue(Math.max(0, Math.min(100, pct)));
        buffsSummaryLabel.setText("Buffs / tiers comprados: " + snap.buffsBought + " / " + snap.buffsTotal);

        recHitStreak.setText(String.valueOf(snap.bestHitStreak));
        recMissStreak.setText(String.valueOf(snap.bestMissStreak));
        recBestClick.setText(String.format("%.0f", snap.bestSingleClick));
        recPeakCoins.setText(String.format("%.0f", snap.peakCoinsHeld));
        recPeakDps.setText(String.format("%.2f/s", snap.peakDps));
        recTotalClicks.setText(String.valueOf(snap.totalClicks));

        timelineArea.setText(snap.timelineText != null && !snap.timelineText.isBlank()
                ? snap.timelineText
                : "Nenhum marco registrado ainda.");
        timelineArea.setCaretPosition(0);

        applyChartMode();
    }

    private void applyChartMode() {
        btnSeriesCoins.setSelected(activeSeriesMode == 0);
        btnSeriesDps.setSelected(activeSeriesMode == 1);
        btnSeriesStreak.setSelected(activeSeriesMode == 2);
        btnSeriesCoins.repaint();
        btnSeriesDps.repaint();
        btnSeriesStreak.repaint();

        if (lastSnapshot == null) return;
        if (activeSeriesMode == 1) {
            if (!lastSnapshot.dpsBuckets.isEmpty()) {
                chartPanel.setBucketSeries("DPS (auto + manual)", SparklineChartPanel.SeriesKind.DPS, lastSnapshot.dpsBuckets);
            } else {
                chartPanel.setSeries("DPS (auto + manual)", lastSnapshot.dpsSeries);
            }
        } else if (activeSeriesMode == 2) {
            if (!lastSnapshot.streakBuckets.isEmpty()) {
                chartPanel.setBucketSeries("Sequencia de acertos", SparklineChartPanel.SeriesKind.STREAK, lastSnapshot.streakBuckets);
            } else {
                chartPanel.setSeries("Sequencia de acertos", lastSnapshot.streakSeries);
            }
        } else {
            if (!lastSnapshot.coinsBuckets.isEmpty()) {
                chartPanel.setBucketSeries("Moedas acumuladas", SparklineChartPanel.SeriesKind.COINS, lastSnapshot.coinsBuckets);
            } else {
                chartPanel.setSeries("Moedas acumuladas", lastSnapshot.coinsSeries);
            }
        }
    }

    private void startAxisCountdownTimer() {
        if (axisScaleTimer != null) return;
        axisScaleTimer = new javax.swing.Timer(1000, e -> {
            if (!isShowing()) return;
            axisCountdownSeconds--;
            if (axisCountdownSeconds <= 0) {
                axisCountdownSeconds = 30;
                chartPanel.recalculateScale();
            }
            axisCountdownLabel.setText("Atualizacao do grafico: " + axisCountdownSeconds + "s");
        });
        axisScaleTimer.start();
    }
}