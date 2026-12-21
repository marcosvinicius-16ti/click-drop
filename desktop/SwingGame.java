package desktop;

import core.engine.GameEngine;
import core.model.AchievementDefinition;
import core.model.ClickResult;
import core.model.GameState;
import core.model.TierDefinition;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

public class SwingGame {
    private static final long MANUAL_DPS_WINDOW_MS = 5000L;
    private static final int ACHIEVEMENTS_TAB_INDEX = 2;

    private final GameEngine engine;
    private JFrame frame;
    private JTabbedPane tabs;
    private AchievementTabIcon achievementsTabIcon;

    private JLabel areaLabel;
    private JLabel coinsLabel;
    private JLabel luckLabel;
    private JLabel statusBannerLabel;
    private JButton clickButton;
    private JTextArea logArea;
    private JTextArea statsArea;

    private JLabel coinPowerTitleLabel;
    private JLabel coinPowerDescLabel;
    private JButton coinPowerButton;

    private JLabel achievementsCountLabel;
    private JPanel achievementsGridPanel;
    private JLabel detailTitleLabel;
    private JLabel detailDescLabel;
    private JLabel detailBuffLabel;
    private JButton claimAchievementButton;
    private String selectedAchievementId;

    private final List<JButton> shopButtons = new ArrayList<>();
    private final Deque<long[]> recentManualGains = new ArrayDeque<>();
    private Timer autoClickTimer;
    private Timer hudTimer;

    public SwingGame(GameEngine engine) {
        this.engine = engine;
    }

    public void start() {
        frame = new JFrame("Click Drop (v0.5)");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setSize(820, 580);
        frame.setLocationRelativeTo(null);

        achievementsTabIcon = new AchievementTabIcon("Conquistas");

        tabs = new JTabbedPane();
        tabs.addTab("Jogo", buildPlayTab());
        tabs.addTab("Loja", buildShopTab());
        tabs.addTab(null, achievementsTabIcon, buildAchievementsTab());
        tabs.addTab("Estatisticas", buildStatsTab());

        frame.setContentPane(tabs);
        refreshAll();
        setupTimers();

        frame.setVisible(true);
    }

    private JPanel buildPlayTab() {
        JPanel panel = new JPanel(new BorderLayout(12, 12));
        panel.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));

        JPanel topBar = new JPanel(new GridLayout(1, 3, 10, 0));
        areaLabel = new JLabel("", SwingConstants.LEFT);
        coinsLabel = new JLabel("", SwingConstants.CENTER);
        luckLabel = new JLabel("", SwingConstants.RIGHT);

        Font hudFont = new Font("SansSerif", Font.BOLD, 14);
        areaLabel.setFont(hudFont);
        coinsLabel.setFont(hudFont);
        luckLabel.setFont(hudFont);

        topBar.add(areaLabel);
        topBar.add(coinsLabel);
        topBar.add(luckLabel);
        panel.add(topBar, BorderLayout.NORTH);

        JPanel center = new JPanel();
        center.setLayout(new BoxLayout(center, BoxLayout.Y_AXIS));

        statusBannerLabel = new JLabel("Pronto para clicar.", SwingConstants.CENTER);
        statusBannerLabel.setAlignmentX(JLabel.CENTER_ALIGNMENT);
        statusBannerLabel.setFont(new Font("SansSerif", Font.PLAIN, 14));

        clickButton = new JButton("CLICAR");
        clickButton.setAlignmentX(JButton.CENTER_ALIGNMENT);
        clickButton.setPreferredSize(new Dimension(240, 90));
        clickButton.setMaximumSize(new Dimension(240, 90));
        clickButton.setFont(new Font("SansSerif", Font.BOLD, 22));
        clickButton.setFocusPainted(false);
        clickButton.addActionListener(e -> handleManualClick());

        center.add(Box.createVerticalStrut(24));
        center.add(statusBannerLabel);
        center.add(Box.createVerticalStrut(18));
        center.add(clickButton);
        center.add(Box.createVerticalStrut(20));

        logArea = new JTextArea(10, 40);
        logArea.setEditable(false);
        logArea.setFont(new Font("Monospaced", Font.PLAIN, 12));
        JScrollPane logScroll = new JScrollPane(logArea);
        logScroll.setBorder(BorderFactory.createTitledBorder("Registro de cliques"));
        center.add(logScroll);

        panel.add(center, BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildShopTab() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));

        JPanel listPanel = new JPanel();
        listPanel.setLayout(new BoxLayout(listPanel, BoxLayout.Y_AXIS));

        JPanel powerRow = new JPanel(new BorderLayout(10, 4));
        powerRow.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createEtchedBorder(),
                BorderFactory.createEmptyBorder(10, 12, 10, 12)));

        coinPowerTitleLabel = new JLabel("");
        coinPowerTitleLabel.setFont(new Font("SansSerif", Font.BOLD, 14));
        coinPowerDescLabel = new JLabel("");
        coinPowerDescLabel.setFont(new Font("SansSerif", Font.PLAIN, 12));

        JPanel powerInfo = new JPanel(new GridLayout(2, 1));
        powerInfo.add(coinPowerTitleLabel);
        powerInfo.add(coinPowerDescLabel);

        coinPowerButton = new JButton("Comprar");
        coinPowerButton.setPreferredSize(new Dimension(150, 38));
        coinPowerButton.addActionListener(e -> handleBuyCoinPower());

        powerRow.add(powerInfo, BorderLayout.CENTER);
        powerRow.add(coinPowerButton, BorderLayout.EAST);

        listPanel.add(powerRow);
        listPanel.add(Box.createVerticalStrut(10));

        List<TierDefinition> catalog = engine.getCatalog();
        for (TierDefinition tier : catalog) {
            JPanel row = new JPanel(new BorderLayout(10, 4));
            row.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createEtchedBorder(),
                    BorderFactory.createEmptyBorder(10, 12, 10, 12)));

            JLabel title = new JLabel(tier.getName() + " (" + tier.getCost() + " moedas)");
            title.setFont(new Font("SansSerif", Font.BOLD, 14));

            JLabel desc = new JLabel(tier.getDescription());
            desc.setFont(new Font("SansSerif", Font.PLAIN, 12));

            JPanel info = new JPanel(new GridLayout(2, 1));
            info.add(title);
            info.add(desc);

            JButton buyBtn = new JButton("Comprar");
            buyBtn.setPreferredSize(new Dimension(150, 38));
            buyBtn.addActionListener(e -> handleBuyTier(tier));

            shopButtons.add(buyBtn);
            row.add(info, BorderLayout.CENTER);
            row.add(buyBtn, BorderLayout.EAST);

            listPanel.add(row);
            listPanel.add(Box.createVerticalStrut(8));
        }

        panel.add(new JScrollPane(listPanel), BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildAchievementsTab() {
        JPanel panel = new JPanel(new BorderLayout(12, 12));
        panel.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));

        achievementsCountLabel = new JLabel("Resgatadas: 0 / 0");
        achievementsCountLabel.setFont(new Font("SansSerif", Font.BOLD, 14));
        panel.add(achievementsCountLabel, BorderLayout.NORTH);

        achievementsGridPanel = new JPanel(new GridLayout(0, 8, 10, 10));
        achievementsGridPanel.setBackground(new Color(28, 28, 32));

        JPanel gridWrapper = new JPanel(new BorderLayout());
        gridWrapper.setBackground(new Color(28, 28, 32));
        gridWrapper.add(achievementsGridPanel, BorderLayout.NORTH);

        JScrollPane gridScroll = new JScrollPane(gridWrapper);
        gridScroll.setBorder(BorderFactory.createTitledBorder("Mural de conquistas (clique em um icone)"));
        panel.add(gridScroll, BorderLayout.CENTER);

        JPanel detailPanel = new JPanel(new BorderLayout(12, 4));
        detailPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createTitledBorder("Detalhes"),
                BorderFactory.createEmptyBorder(8, 12, 8, 12)));

        JPanel textCol = new JPanel(new GridLayout(3, 1, 4, 4));
        detailTitleLabel = new JLabel("Selecione um quadradinho acima.");
        detailTitleLabel.setFont(new Font("SansSerif", Font.BOLD, 15));
        detailDescLabel = new JLabel(" ");
        detailDescLabel.setFont(new Font("SansSerif", Font.PLAIN, 13));
        detailBuffLabel = new JLabel(" ");
        detailBuffLabel.setFont(new Font("SansSerif", Font.BOLD, 13));
        detailBuffLabel.setForeground(new Color(30, 120, 45));

        textCol.add(detailTitleLabel);
        textCol.add(detailDescLabel);
        textCol.add(detailBuffLabel);

        claimAchievementButton = new JButton("Resgatar conquista");
        claimAchievementButton.setPreferredSize(new Dimension(180, 42));
        claimAchievementButton.setVisible(false);
        claimAchievementButton.setEnabled(false);
        claimAchievementButton.addActionListener(e -> handleClaimSelectedAchievement());

        detailPanel.add(textCol, BorderLayout.CENTER);
        detailPanel.add(claimAchievementButton, BorderLayout.EAST);
        panel.add(detailPanel, BorderLayout.SOUTH);

        return panel;
    }

    private JPanel buildStatsTab() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));

        statsArea = new JTextArea();
        statsArea.setEditable(false);
        statsArea.setFont(new Font("Monospaced", Font.PLAIN, 14));

        panel.add(new JScrollPane(statsArea), BorderLayout.CENTER);
        return panel;
    }

    private double getManualDps() {
        long now = System.currentTimeMillis();
        while (!recentManualGains.isEmpty() && (now - recentManualGains.peekFirst()[0]) > MANUAL_DPS_WINDOW_MS) {
            recentManualGains.removeFirst();
        }
        long sum = 0L;
        for (long[] entry : recentManualGains) {
            sum += entry[1];
        }
        return sum / (MANUAL_DPS_WINDOW_MS / 1000.0);
    }

    private double getCombinedDps() {
        return engine.getEstimatedDps() + getManualDps();
    }

    private void updateCoinsLabel() {
        coinsLabel.setText(String.format("Moedas: %d | DPS: %.2f/s", engine.getState().getCoins(), getCombinedDps()));
    }

    private void setupTimers() {
        int intervalMs = Math.max(1, engine.getAutoClickIntervalSeconds()) * 1000;
        autoClickTimer = new Timer(intervalMs, e -> {
            if (!engine.hasAutoClicker()) {
                return;
            }
            ClickResult result = engine.tickAutoClick();
            if (result != null) {
                appendLog(formatClickResult(result));
                logNewClaimableAchievements();
                refreshAll();
            }
        });
        autoClickTimer.start();

        hudTimer = new Timer(250, e -> updateCoinsLabel());
        hudTimer.start();
    }

    private void handleManualClick() {
        ClickResult result = engine.click();
        if (result.isHit() && result.getCoinsGained() > 0) {
            recentManualGains.addLast(new long[]{ System.currentTimeMillis(), result.getCoinsGained() });
        }
        appendLog(formatClickResult(result));
        logNewClaimableAchievements();
        refreshAll();
    }

    private void handleBuyCoinPower() {
        int prevLevel = engine.getCoinPowerLevel();
        if (engine.buyCoinPowerUpgrade()) {
            appendLog("[LOJA] Moeda por acerto subiu para nivel " + engine.getCoinPowerLevel()
                    + " (base: " + engine.getCurrentBaseReward() + " moedas)");
            logNewClaimableAchievements();
        } else if (prevLevel < engine.getMaxCoinPowerLevel()) {
            appendLog("[LOJA] Moedas insuficientes para o nivel " + (prevLevel + 1));
        }
        refreshAll();
    }

    private void handleBuyTier(TierDefinition tier) {
        boolean bought = engine.buyTier(tier.getId());
        if (bought) {
            appendLog("[LOJA] Comprado: " + tier.getName());
            if (tier.isUnlocksNextArea()) {
                statusBannerLabel.setText("Area concluida! Nova area liberada.");
            }
            logNewClaimableAchievements();
        } else {
            appendLog("[LOJA] Nao foi possivel comprar: " + tier.getName());
        }
        refreshAll();
    }

    private void handleClaimSelectedAchievement() {
        if (selectedAchievementId == null) {
            return;
        }
        if (engine.claimAchievement(selectedAchievementId)) {
            for (AchievementDefinition a : engine.getAchievements()) {
                if (a.getId().equals(selectedAchievementId)) {
                    appendLog("[CONQUISTA] Resgatada: " + a.getTitle() + " (" + a.getBuffSummary() + ")");
                    break;
                }
            }
            logNewClaimableAchievements();
            refreshAll();
        }
    }

    private void logNewClaimableAchievements() {
        for (AchievementDefinition a : engine.consumeRecentClaimable()) {
            appendLog("[CONQUISTA PRONTA] " + a.getTitle() + " - " + a.getDescription()
                    + " Va em Conquistas para resgatar!");
        }
    }

    private void updateAchievementDetailPanel(AchievementDefinition a) {
        if (a == null) {
            claimAchievementButton.setVisible(false);
            claimAchievementButton.setEnabled(false);
            return;
        }
        boolean claimed = engine.isAchievementClaimed(a.getId());
        boolean claimable = engine.isAchievementClaimable(a.getId());

        if (claimed) {
            detailTitleLabel.setText(a.getTitle());
            detailDescLabel.setText(a.getDescription());
            detailBuffLabel.setText("Buff ativo: " + a.getBuffSummary());
            detailBuffLabel.setForeground(new Color(30, 120, 45));
            claimAchievementButton.setVisible(false);
            claimAchievementButton.setEnabled(false);
            return;
        }

        if (claimable) {
            detailTitleLabel.setText(a.getTitle() + " (Pronta para resgatar)");
            detailDescLabel.setText(a.getDescription());
            detailBuffLabel.setText("Recompensa ao resgatar: " + a.getBuffSummary());
            detailBuffLabel.setForeground(new Color(180, 130, 15));
            claimAchievementButton.setVisible(true);
            claimAchievementButton.setEnabled(true);
            return;
        }

        detailTitleLabel.setText("Nao descoberto");
        detailDescLabel.setText("Continue jogando para revelar esta conquista.");
        detailBuffLabel.setText("Buff: ???");
        detailBuffLabel.setForeground(Color.GRAY);
        claimAchievementButton.setVisible(false);
        claimAchievementButton.setEnabled(false);
    }

    private String formatClickResult(ClickResult result) {
        String origem = result.isAutoClick() ? "[Mao fantasma]" : "[Manual]";
        String linha;
        if (!result.isHit()) {
            linha = origem + " Falhou (+0)";
        } else if (result.isDoubledByPreviousCrit()) {
            linha = origem + " CRITICO 2x! +" + result.getCoinsGained() + " (total: " + result.getTotalCoinsAfter() + ")";
        } else {
            linha = origem + " Acertou! +" + result.getCoinsGained() + " (total: " + result.getTotalCoinsAfter() + ")";
        }

        if (result.isArmedNextClickDouble()) {
            linha += " | Dedo de ouro armou 2x para o proximo!";
            statusBannerLabel.setText("PROXIMO CLIQUE ESTA ARMADO (2x)!");
        } else if (engine.getState().isNextClickDoubleArmed()) {
            statusBannerLabel.setText("PROXIMO CLIQUE ESTA ARMADO (2x)!");
        } else {
            statusBannerLabel.setText(engine.hasAutoClicker() ? "Mao fantasma ativa (a cada 2s)." : "Pronto para clicar.");
        }
        return linha;
    }

    private void appendLog(String text) {
        logArea.append(text + "\n");
        logArea.setCaretPosition(logArea.getDocument().getLength());
    }

    private void refreshAchievementsGrid() {
        List<AchievementDefinition> list = engine.getAchievements();
        int claimedCount = 0;
        int claimableCount = engine.getClaimableAchievementsCount();
        AchievementDefinition selected = null;

        achievementsGridPanel.removeAll();
        for (AchievementDefinition a : list) {
            boolean claimed = engine.isAchievementClaimed(a.getId());
            boolean claimable = engine.isAchievementClaimable(a.getId());
            if (claimed) {
                claimedCount++;
            }
            if (a.getId().equals(selectedAchievementId)) {
                selected = a;
            }

            String label = claimed ? a.getBadge() : "???";
            JButton tile = new JButton(label);
            tile.setPreferredSize(new Dimension(64, 64));
            tile.setMinimumSize(new Dimension(56, 56));
            tile.setFont(new Font("SansSerif", Font.BOLD, 16));
            tile.setFocusPainted(false);

            if (claimed) {
                tile.setBackground(new Color(44, 64, 48));
                tile.setForeground(new Color(175, 245, 190));
                tile.setBorder(BorderFactory.createLineBorder(new Color(85, 195, 115), 2));
            } else if (claimable) {
                tile.setBackground(new Color(86, 66, 18));
                tile.setForeground(new Color(255, 224, 100));
                tile.setBorder(BorderFactory.createLineBorder(new Color(245, 195, 45), 3));
            } else {
                tile.setBackground(new Color(45, 45, 52));
                tile.setForeground(new Color(145, 145, 155));
                tile.setBorder(BorderFactory.createLineBorder(new Color(85, 85, 95), 1));
            }

            tile.addActionListener(e -> {
                selectedAchievementId = a.getId();
                updateAchievementDetailPanel(a);
            });
            achievementsGridPanel.add(tile);
        }

        achievementsCountLabel.setText("Resgatadas: " + claimedCount + " / " + list.size()
                + (claimableCount > 0 ? " (" + claimableCount + " para resgatar)" : ""));
        achievementsGridPanel.revalidate();
        achievementsGridPanel.repaint();

        if (achievementsTabIcon != null) {
            achievementsTabIcon.setShowDot(claimableCount > 0);
            if (tabs != null && tabs.getTabCount() > ACHIEVEMENTS_TAB_INDEX) {
                tabs.repaint();
            }
        }

        if (selected != null) {
            updateAchievementDetailPanel(selected);
        }
    }

    private void refreshAll() {
        GameState s = engine.getState();
        areaLabel.setText("Area: " + engine.getCurrentAreaName());
        updateCoinsLabel();
        luckLabel.setText("Sorte: " + engine.getLuckLabel());

        int lvl = engine.getCoinPowerLevel();
        int maxLvl = engine.getMaxCoinPowerLevel();
        long currentBase = engine.getCurrentBaseReward();
        if (engine.isCoinPowerMaxed()) {
            coinPowerTitleLabel.setText("Peso do Clique (Nv. " + lvl + "/" + maxLvl + " - MAX)");
            coinPowerDescLabel.setText("Ganho base por acerto: " + currentBase + " moedas (limite da Area 1).");
            coinPowerButton.setText("Maximo");
            coinPowerButton.setEnabled(false);
        } else {
            long nextCost = engine.getNextCoinPowerCost();
            long nextReward = currentBase + 1;
            coinPowerTitleLabel.setText("Peso do Clique (Nv. " + lvl + "/" + maxLvl + " - " + nextCost + " moedas)");
            coinPowerDescLabel.setText("Sobe o ganho base por acerto de " + currentBase + " para " + nextReward + " moedas.");
            coinPowerButton.setText("Comprar (" + nextCost + ")");
            coinPowerButton.setEnabled(s.getCoins() >= nextCost);
        }

        List<TierDefinition> catalog = engine.getCatalog();
        for (int i = 0; i < catalog.size(); i++) {
            TierDefinition tier = catalog.get(i);
            JButton btn = shopButtons.get(i);
            if (s.hasTier(tier.getId())) {
                btn.setText("Comprado");
                btn.setEnabled(false);
            } else if (tier.getAreaOrder() > s.getUnlockedAreaOrder()) {
                btn.setText("Bloqueado");
                btn.setEnabled(false);
            } else {
                btn.setText("Comprar (" + tier.getCost() + ")");
                btn.setEnabled(s.getCoins() >= tier.getCost());
            }
        }

        refreshAchievementsGrid();

        double hitRate = s.getTotalClicks() > 0 ? (s.getTotalHits() * 100.0 / s.getTotalClicks()) : 0.0;
        statsArea.setText(String.format(
                "Area maxima liberada : %d%n" +
                "Sorte atual          : %s%n" +
                "Peso do clique       : Nv. %d/%d (base: %d moedas/acerto)%n" +
                "Conquistas resgatadas : %d / %d (+%.0f%% sorte)%n" +
                "Para resgatar        : %d%n" +
                "DPS estimado         : %.2f/s%n" +
                "Moedas atuais        : %d%n" +
                "Total ganho          : %d%n" +
                "Total gasto          : %d%n" +
                "Cliques totais       : %d (manual: %d | auto: %d)%n" +
                "Acertos              : %d (%.1f%%)%n" +
                "Falhas               : %d%n" +
                "Criticos armados     : %d%n" +
                "Maior seq. acertos   : %d%n" +
                "Maior seq. falhas    : %d%n" +
                "Tiers comprados      : %d / %d%n",
                s.getUnlockedAreaOrder(),
                engine.getLuckLabel(),
                lvl,
                maxLvl,
                currentBase,
                s.getClaimedAchievements().size(),
                engine.getAchievements().size(),
                engine.getAchievementHitChanceBonus() * 100.0,
                engine.getClaimableAchievementsCount(),
                getCombinedDps(),
                s.getCoins(),
                s.getLifetimeCoinsEarned(),
                s.getTotalCoinsSpent(),
                s.getTotalClicks(),
                s.getTotalManualClicks(),
                s.getTotalAutoClicks(),
                s.getTotalHits(),
                hitRate,
                s.getTotalMisses(),
                s.getTotalCrits(),
                s.getLongestHitStreak(),
                s.getLongestMissStreak(),
                s.getPurchasedTiers().size(),
                catalog.size()
        ));
    }

    private static final class AchievementTabIcon implements Icon {
        private final String text;
        private boolean showDot;

        AchievementTabIcon(String text) {
            this.text = text;
        }

        void setShowDot(boolean showDot) {
            this.showDot = showDot;
        }

        @Override
        public int getIconWidth() {
            Font font = new Font("SansSerif", Font.PLAIN, 12);
            JLabel probe = new JLabel(text);
            probe.setFont(font);
            FontMetrics fm = probe.getFontMetrics(font);
            return fm.stringWidth(text) + (showDot ? 14 : 2);
        }

        @Override
        public int getIconHeight() {
            return 18;
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setFont(new Font("SansSerif", Font.PLAIN, 12));
            FontMetrics fm = g2.getFontMetrics();
            int textY = y + ((getIconHeight() - fm.getHeight()) / 2) + fm.getAscent();
            g2.setColor(c.getForeground());
            g2.drawString(text, x, textY);

            if (showDot) {
                int dotSize = 9;
                int dotX = x + fm.stringWidth(text) + 4;
                int dotY = y + 1;
                g2.setColor(new Color(225, 45, 45));
                g2.fillOval(dotX, dotY, dotSize, dotSize);
            }
            g2.dispose();
        }
    }
}