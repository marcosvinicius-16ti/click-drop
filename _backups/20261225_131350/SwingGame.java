package desktop;

import java.awt.event.MouseEvent;
import java.awt.event.MouseAdapter;
import java.awt.Cursor;
import java.awt.FlowLayout;
import java.awt.Container;
import desktop.ui.DarkSlateTheme;
import desktop.area3.Area3IntegrationHelper;
import desktop.area3.PetsPanel;
import desktop.ui.StatsPanel;
import core.area3.PetManager;
import core.engine.GameEngine;
import core.model.AchievementDefinition;
import core.model.ClickResult;
import core.model.GameState;
import core.model.TierDefinition;

import javax.swing.BorderFactory;
import javax.swing.border.TitledBorder;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import javax.swing.UIManager;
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
import java.util.Map;
import java.util.TreeMap;
import javax.swing.JTextPane;
import javax.swing.text.BadLocationException;
import javax.swing.text.Element;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import javax.swing.JScrollBar;
import javax.swing.JViewport;
import javax.swing.JProgressBar;
import javax.swing.plaf.basic.BasicProgressBarUI;

public class SwingGame {
    private static final long MANUAL_DPS_WINDOW_MS = 5000L;
    private static final int ACHIEVEMENTS_TAB_INDEX = 2;
    private static final int PETS_TAB_INDEX = 4;

    private final GameEngine engine;
    private JFrame frame;
    private JTabbedPane tabs;
    private AchievementTabIcon achievementsTabIcon;
    private PetsPanel petsPanel;
    private final int[] lastValidTabIndex = { 0 };

    private JLabel areaLabel;
    private JLabel coinsLabel;
    private JLabel shopCoinsLabel;
    private JLabel luckLabel;
    private JLabel statusBannerLabel;
    private JButton clickButton;
    private JTextPane logArea;
    private static final int MAX_LOG_LINES = 150;
    private JLabel autoPulseLabel;
    private JButton jumpToLatestLogButton;
    private final java.util.ArrayDeque<String> pendingLogQueue = new java.util.ArrayDeque<>();
    private javax.swing.Timer logFlushTimer;
    private String lastAutoPulseText = "AUTO: inativo";
    private JLabel nextBuffLabel;
    private JProgressBar nextBuffBar;
    private JButton goToShopButton;
    
    private StatsPanel statsPanel;
    private final java.util.List<Double> coinsSeries = new java.util.ArrayList<>();
    private final java.util.List<Double> dpsSeries = new java.util.ArrayList<>();
    private final java.util.List<Double> streakSeries = new java.util.ArrayList<>();
    private final java.util.List<desktop.ui.SparklineChartPanel.BucketPoint> coinsBucketHistory = new java.util.ArrayList<>();
    private final java.util.List<desktop.ui.SparklineChartPanel.BucketPoint> dpsBucketHistory = new java.util.ArrayList<>();
    private final java.util.List<desktop.ui.SparklineChartPanel.BucketPoint> streakBucketHistory = new java.util.ArrayList<>();
    private long lastHistorySampleMs = 0L;
    private final long statsSessionStartMs = System.currentTimeMillis();
    private final long sessionStartMs = System.currentTimeMillis();
    private double peakCoinsHeldStat = 0.0;
    private double peakDpsStat = 0.0;
    private double bestSingleClickStat = 0.0;
    private int bestHitStreakStat = 0;
    private int bestMissStreakStat = 0;
    private final java.util.List<String> timelineEvents = new java.util.ArrayList<>();
    private final java.util.Set<String> seenPurchasedTiers = new java.util.HashSet<>();
    private final java.util.Set<String> seenUnlockedAchievements = new java.util.HashSet<>();
    private final java.util.Set<String> seenClaimedAchievements = new java.util.HashSet<>();
    private String lastTimelineAreaName = null;
    private int lastLoggedHitMilestone = 0;private boolean manualLogSkipToggle = false;
    private JTextArea statsArea;

    private JLabel coinPowerTitleLabel;
    private JLabel coinPowerDescLabel;
    private JLabel coinPowerCardDescLabel;
    private JButton coinPowerButton;
    private JPanel princeCard;
    private JLabel princeTitleLabel;
    private JLabel princeDescLabel;
    private JLabel princeCardDescLabel;
    private JButton princeUpgradeButton;

    private JLabel achievementsCountLabel;
    private JPanel achievementsGridPanel;
    private JLabel detailTitleLabel;
    private JLabel detailDescLabel;
    private JLabel detailBuffLabel;
    private JButton claimAchievementButton;
    private String selectedAchievementId;

    private final List<JButton> shopButtons = new ArrayList<>();
    private final Map<Integer, JPanel> areaPanelsByOrder = new TreeMap<>();
    private final Map<Integer, JPanel> areaContentPanelsByOrder = new TreeMap<>();
    private final Map<Integer, JPanel> areaLockedPanelsByOrder = new TreeMap<>();
    private final Map<Integer, JPanel> areaGridsByOrder = new TreeMap<>();
    private JPanel coinPowerCard;
    private JScrollPane shopScroll;
    private int coinPowerCardAreaOrder = -1;
    private boolean showPreviousAreas = false;
    private JButton togglePreviousAreasButton;
    private final Map<String, JButton> shopButtonByTierId = new java.util.HashMap<>();
    private final Deque<long[]> recentManualGains = new ArrayDeque<>();
    private Timer autoClickTimer;
    
    private Timer statsUiTimer;private Timer hudTimer;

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

        PetManager petManager = engine.getPetManager();
        petsPanel = new PetsPanel(
                petManager,
                () -> engine.getState().getCoins(),
                (egg, result) -> {
                    long cost; try { cost = ((Number)egg.getClass().getMethod("getCost").invoke(egg)).longValue(); } catch (ReflectiveOperationException ex) { return false; }
                    if (engine.getState().getCoins() < cost) {
                        return false;
                    }
                    engine.getState().spendCoins(cost);
                    if (Boolean.TRUE.equals(invokeBool(result,"secretPityAchievementUnlocked","isSecretPityAchievementUnlocked"))) {
                        // Conquista do pity de 250: avaliada no proximo tick/acao do GameEngine
                        logNewClaimableAchievements();
                    }
                    return true;
                },
                () -> {
                    syncAutoClickTimerDelay();
                    refreshAll();
                    startStatsUiTimer();
                }
        );
        tabs.addTab("Pets", petsPanel);
        Area3IntegrationHelper.installPetsTabGuard(
                tabs,
                PETS_TAB_INDEX,
                () -> engine.getState().getUnlockedAreaOrder() >= 3,
                lastValidTabIndex
        );

        frame.setContentPane(tabs);
        syncAutoClickTimerDelay();
        refreshAll();
        startStatsUiTimer();
        setupTimers();

        frame.setVisible(true);
    }

    private JPanel buildPlayTab() {
        JPanel panel = new JPanel(new BorderLayout(12, 12));
        panel.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));

        JPanel topBar = new JPanel(new BorderLayout(12, 0)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setColor(new Color(24, 24, 32));
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.setColor(new Color(90, 90, 112));
                g2.drawLine(0, getHeight() - 1, getWidth(), getHeight() - 1);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        topBar.setOpaque(false);
        topBar.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
        areaLabel = new JLabel("", SwingConstants.LEFT);
        coinsLabel = new JLabel("", SwingConstants.CENTER);
        luckLabel = new JLabel("", SwingConstants.RIGHT);

        Font hudFont = new Font("SansSerif", Font.BOLD, 14);
        areaLabel.setFont(hudFont);
        coinsLabel.setFont(hudFont);
        luckLabel.setFont(hudFont);

        areaLabel.setForeground(new Color(230, 232, 242));
        coinsLabel.setForeground(new Color(245, 200, 76));
        luckLabel.setForeground(new Color(230, 232, 242));

        JPanel leftTop = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 0, 2));
        leftTop.setOpaque(false);
        leftTop.add(areaLabel);

        JPanel centerTop = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.CENTER, 0, 2));
        centerTop.setOpaque(false);
        centerTop.add(coinsLabel);

        JPanel luckColumn = new JPanel();
        luckColumn.setLayout(new javax.swing.BoxLayout(luckColumn, javax.swing.BoxLayout.Y_AXIS));
        luckColumn.setOpaque(false);
        luckLabel.setAlignmentX(java.awt.Component.RIGHT_ALIGNMENT);
        luckColumn.add(luckLabel);

        topBar.add(leftTop, BorderLayout.WEST);
        topBar.add(centerTop, BorderLayout.CENTER);
        topBar.add(luckColumn, BorderLayout.EAST);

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

        logArea = new JTextPane();
        logArea.setEditable(false);
        logArea.setBackground(new Color(18, 18, 22));
        logArea.setForeground(new Color(230, 230, 240));
        logArea.setCaretColor(new Color(230, 230, 240));
        logArea.setFont(new Font("Monospaced", Font.PLAIN, 14));
        logArea.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));

        JScrollPane logScroll = new JScrollPane(logArea);
        logScroll.getViewport().setBackground(new Color(18, 18, 22));
        logScroll.setBorder(BorderFactory.createLineBorder(new Color(75, 75, 90), 1));
        logScroll.setPreferredSize(new Dimension(520, 210));
        logScroll.getVerticalScrollBar().setUnitIncrement(16);
        logScroll.getVerticalScrollBar().addAdjustmentListener(e -> {
            JScrollBar bar = logScroll.getVerticalScrollBar();
            boolean atBottom = (bar.getMaximum() - (bar.getValue() + bar.getVisibleAmount())) <= 28;
            if (atBottom && jumpToLatestLogButton != null) {
                jumpToLatestLogButton.setVisible(false);
            }
        });

        JButton clearLogBtn = new JButton("Limpar log");
        styleGhostButton(clearLogBtn, new Color(95, 95, 115), new Color(230, 232, 242));
        clearLogBtn.addActionListener(e -> logArea.setText(""));

        JLabel logTitle = new JLabel("Registro de cliques");
        logTitle.setFont(new Font("SansSerif", Font.BOLD, 12));
        logTitle.setForeground(new Color(245, 200, 76));

        autoPulseLabel = new JLabel(lastAutoPulseText);
        autoPulseLabel.setFont(new Font("Monospaced", Font.BOLD, 11));
        autoPulseLabel.setForeground(new Color(116, 185, 255));

        jumpToLatestLogButton = new JButton("Novos eventos ↓");
        jumpToLatestLogButton.setFocusPainted(false);
        jumpToLatestLogButton.setContentAreaFilled(false);
        jumpToLatestLogButton.setOpaque(true);
        jumpToLatestLogButton.setBackground(new Color(180, 138, 28));
        jumpToLatestLogButton.setForeground(new Color(20, 18, 12));
        jumpToLatestLogButton.setFont(new Font("SansSerif", Font.BOLD, 11));
        jumpToLatestLogButton.setVisible(false);
        jumpToLatestLogButton.addActionListener(e -> {
            if (logArea != null) {
                logArea.setCaretPosition(logArea.getStyledDocument().getLength());
            }
            jumpToLatestLogButton.setVisible(false);
        });

        JPanel logActions = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 6, 0));
        logActions.setOpaque(false);
        logActions.add(jumpToLatestLogButton);
        logActions.add(clearLogBtn);

        JPanel logLeft = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 8, 0));
        logLeft.setOpaque(false);
        logLeft.add(logTitle);
        logLeft.add(autoPulseLabel);

        JPanel logHeader = new JPanel(new BorderLayout());
        logHeader.setOpaque(false);
        logHeader.setBorder(BorderFactory.createEmptyBorder(0, 2, 4, 2));
        logHeader.add(logLeft, BorderLayout.WEST);
        logHeader.add(logActions, BorderLayout.EAST);

        nextBuffLabel = new JLabel("<html>Sugestao:<br>calculando...</html>");
        nextBuffLabel.setFont(new Font("SansSerif", Font.PLAIN, 11));
        nextBuffLabel.setForeground(new Color(230, 232, 242));

        nextBuffBar = new JProgressBar(0, 100);
        nextBuffBar.setValue(0);
        nextBuffBar.setStringPainted(false);
        nextBuffBar.setBackground(new Color(24, 24, 32));
        nextBuffBar.setForeground(new Color(212, 165, 40));
        nextBuffBar.setBorder(BorderFactory.createLineBorder(new Color(90, 90, 112), 1));
        nextBuffBar.setPreferredSize(new Dimension(105, 8));
        nextBuffBar.setMaximumSize(new Dimension(115, 8));
        nextBuffBar.setUI(new BasicProgressBarUI() {
            @Override
            protected Color getSelectionBackground() { return new Color(24, 24, 32); }
            @Override
            protected Color getSelectionForeground() { return new Color(245, 200, 76); }
        });

        if (nextBuffLabel == null) {
            nextBuffLabel = new JLabel("<html>Sugestao:<br>calculando...</html>");
            nextBuffLabel.setFont(new Font("SansSerif", Font.PLAIN, 11));
            nextBuffLabel.setForeground(new Color(230, 232, 242));
        }
        if (nextBuffBar == null) {
            nextBuffBar = new JProgressBar(0, 100);
            nextBuffBar.setPreferredSize(new Dimension(105, 8));
            nextBuffBar.setMaximumSize(new Dimension(115, 8));
            nextBuffBar.setBorder(BorderFactory.createLineBorder(new Color(90, 90, 112), 1));
        }
        if (goToShopButton == null) {
            goToShopButton = new JButton("Ir pra loja");
            styleGhostButton(goToShopButton, new Color(95, 95, 115), new Color(230, 232, 242));
            goToShopButton.setPreferredSize(new Dimension(92, 24));
        goToShopButton.addActionListener(e -> openShopTabFromGoal());
        }
        JPanel nextBuffBottom = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 6, 0));
        nextBuffBottom.setOpaque(false);
        if (nextBuffBar != null) nextBuffBottom.add(nextBuffBar);
        if (goToShopButton != null) nextBuffBottom.add(goToShopButton);

        JPanel nextBuffPanel = new JPanel(new BorderLayout(0, 3));
        nextBuffPanel.setOpaque(false); nextBuffPanel.setBackground(new Color(24, 24, 32));
        nextBuffPanel.setBorder(BorderFactory.createEmptyBorder(2, 4, 2, 4));
        if (nextBuffLabel != null) nextBuffPanel.add(nextBuffLabel, BorderLayout.NORTH);
        nextBuffPanel.add(nextBuffBottom, BorderLayout.SOUTH);
        if (nextBuffPanel != null) {
            nextBuffPanel.setAlignmentX(java.awt.Component.RIGHT_ALIGNMENT);
            luckColumn.add(javax.swing.Box.createVerticalStrut(3));
            luckColumn.add(nextBuffPanel);
        }
        JPanel logContainer = new JPanel(new BorderLayout());
        logContainer.setOpaque(false);
        logContainer.add(logHeader, BorderLayout.NORTH);
        logContainer.add(logScroll, BorderLayout.CENTER);
        center.add(logContainer);

        panel.add(center, BorderLayout.CENTER);
                if (Boolean.getBoolean("clickdrop.dev")) {
            JButton devAdd10kBtn = new JButton("DEV +10k");
            devAdd10kBtn.addActionListener(e -> {
                engine.getState().recordHit(10_000L, false, false);
                appendLog("[DEV] +10.000 moedas adicionadas.");
                syncAutoClickTimerDelay();
                refreshAll();
                startStatsUiTimer();
            });
            JPanel devBar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 4));
            devBar.add(devAdd10kBtn);
            panel.add(devBar, BorderLayout.SOUTH);
        }
return panel;
    }

                private JPanel buildShopTab() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBackground(new Color(18, 18, 22));
        panel.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));

        JPanel shopTopBar = new JPanel(new BorderLayout(8, 0));
        shopTopBar.setOpaque(false);
        shopTopBar.setBorder(BorderFactory.createEmptyBorder(2, 4, 8, 4));

        shopCoinsLabel = new JLabel("", SwingConstants.LEFT);
        shopCoinsLabel.setFont(new Font("SansSerif", Font.BOLD, 14));
        shopCoinsLabel.setForeground(new Color(245, 200, 76));

        togglePreviousAreasButton = new JButton("Mostrar lojas anteriores");
        togglePreviousAreasButton.setFocusPainted(false);
        togglePreviousAreasButton.setFont(new Font("SansSerif", Font.BOLD, 12));
        togglePreviousAreasButton.setBackground(new Color(45, 45, 56));
        togglePreviousAreasButton.setForeground(new Color(230, 230, 240));
        togglePreviousAreasButton.setVisible(false);
        togglePreviousAreasButton.addActionListener(e -> {
            showPreviousAreas = !showPreviousAreas;
            refreshAll();
        });

        shopTopBar.add(shopCoinsLabel, BorderLayout.WEST);
        shopTopBar.add(togglePreviousAreasButton, BorderLayout.EAST);
        panel.add(shopTopBar, BorderLayout.NORTH);

        JPanel rootList = new JPanel();
        rootList.setLayout(new BoxLayout(rootList, BoxLayout.Y_AXIS));
        rootList.setBackground(new Color(18, 18, 22));

        Map<Integer, List<TierDefinition>> byArea = new TreeMap<>();
        for (TierDefinition tier : engine.getCatalog()) {
            byArea.computeIfAbsent(tier.getAreaOrder(), k -> new ArrayList<>()).add(tier);
        }

        shopButtons.clear();
        shopButtonByTierId.clear();
        areaPanelsByOrder.clear();
        areaContentPanelsByOrder.clear();
        areaLockedPanelsByOrder.clear();
        areaGridsByOrder.clear();

        for (Map.Entry<Integer, List<TierDefinition>> entry : byArea.entrySet()) {
            int areaOrder = entry.getKey();
            String areaTitle = "Area " + areaOrder + " - " + engine.getAreaName(areaOrder);

            JPanel areaContainer = new JPanel(new BorderLayout(10, 10));
            areaContainer.setBackground(new Color(24, 24, 29));
            areaContainer.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createTitledBorder(
                            BorderFactory.createLineBorder(new Color(110, 110, 128), 2),
                            areaTitle,
                            TitledBorder.LEFT,
                            TitledBorder.TOP,
                            new Font("SansSerif", Font.BOLD, 13),
                            new Color(245, 200, 76)),
                    BorderFactory.createEmptyBorder(10, 10, 12, 10)));

            TierDefinition unlockTier = null;
            List<TierDefinition> normalTiers = new ArrayList<>();
            for (TierDefinition tier : entry.getValue()) {
                if (tier.isUnlocksNextArea() && unlockTier == null) {
                    unlockTier = tier;
                } else {
                    normalTiers.add(tier);
                }
            }

            JPanel areaContent = new JPanel();
            areaContent.setLayout(new BoxLayout(areaContent, BoxLayout.Y_AXIS));
            areaContent.setOpaque(false);

            // Destaque principal da area: apenas o desbloqueador da proxima area
            if (unlockTier != null) {
                JPanel heroBox = new JPanel(new BorderLayout(12, 6));
                heroBox.setBackground(new Color(38, 33, 20));
                heroBox.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(new Color(225, 180, 55), 2),
                        BorderFactory.createEmptyBorder(10, 12, 10, 12)));
                heroBox.setToolTipText(unlockTier.getDescription());

                JLabel heroTag = new JLabel("OBJETIVO DA AREA - " + unlockTier.getName() + " (" + unlockTier.getCost() + " moedas)");
                heroTag.setFont(new Font("SansSerif", Font.BOLD, 14));
                heroTag.setForeground(new Color(255, 224, 115));

                JLabel heroDesc = new JLabel("<html><body style='width:460px'>" + escapeHtml(unlockTier.getDescription()) + "</body></html>");
                heroDesc.setFont(new Font("SansSerif", Font.PLAIN, 12));
                heroDesc.setForeground(new Color(215, 215, 225));

                JPanel heroInfo = new JPanel(new BorderLayout(0, 4));
                heroInfo.setOpaque(false);
                heroInfo.add(heroTag, BorderLayout.NORTH);
                heroInfo.add(heroDesc, BorderLayout.CENTER);

                JButton heroBtn = createShopButton(unlockTier);
                heroBtn.setPreferredSize(new Dimension(175, 42));

                heroBox.add(heroInfo, BorderLayout.CENTER);
                heroBox.add(heroBtn, BorderLayout.EAST);
                areaContent.add(heroBox);
                areaContent.add(Box.createVerticalStrut(10));
            }

            JPanel grid = new JPanel(new GridLayout(0, 3, 10, 10));
            grid.setOpaque(false);

            // Peso do clique no mesmo formato de cartao dos outros itens (Area 1)
            if (areaOrder == 1) {
                JPanel powerCard = new JPanel(new BorderLayout(6, 6));
                this.coinPowerCard = powerCard;
                this.coinPowerCardAreaOrder = 1;
                powerCard.setPreferredSize(new Dimension(220, 165));
                powerCard.setBackground(new Color(38, 38, 46));
                powerCard.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(new Color(95, 95, 112), 1),
                        BorderFactory.createEmptyBorder(9, 9, 9, 9)));

                coinPowerTitleLabel = new JLabel("Peso do Clique");
                coinPowerTitleLabel.setForeground(Color.WHITE);
                coinPowerTitleLabel.setFont(new Font("SansSerif", Font.BOLD, 13));

                coinPowerDescLabel = new JLabel("0 moedas");
                coinPowerDescLabel.setForeground(new Color(240, 200, 85));
                coinPowerDescLabel.setFont(new Font("SansSerif", Font.BOLD, 12));

                coinPowerCardDescLabel = new JLabel("");
                coinPowerCardDescLabel.setForeground(new Color(195, 195, 208));
                coinPowerCardDescLabel.setFont(new Font("SansSerif", Font.PLAIN, 11));
                coinPowerCardDescLabel.setVerticalAlignment(SwingConstants.TOP);

                coinPowerButton = new JButton("Comprar");
                coinPowerButton.setFocusPainted(false);
                coinPowerButton.setFont(new Font("SansSerif", Font.BOLD, 12));
                coinPowerButton.addActionListener(e -> handleBuyCoinPower());

                JPanel topCard = new JPanel(new GridLayout(2, 1, 2, 2));
                topCard.setOpaque(false);
                topCard.add(coinPowerTitleLabel);
                topCard.add(coinPowerDescLabel);

                powerCard.add(topCard, BorderLayout.NORTH);
                powerCard.add(coinPowerCardDescLabel, BorderLayout.CENTER);
                powerCard.add(coinPowerButton, BorderLayout.SOUTH);
                grid.add(powerCard);
            }

            for (TierDefinition tier : normalTiers) {
                JPanel card = new JPanel(new BorderLayout(6, 6));
                card.setPreferredSize(new Dimension(220, 165));
                card.setBackground(new Color(38, 38, 46));
                card.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(new Color(75, 75, 90), 1),
                        BorderFactory.createEmptyBorder(9, 9, 9, 9)));
                card.setToolTipText(tier.getDescription());

                JLabel nameLbl = new JLabel(tier.getName());
                nameLbl.setForeground(Color.WHITE);
                nameLbl.setFont(new Font("SansSerif", Font.BOLD, 13));

                JLabel costLbl = new JLabel(tier.getCost() + " moedas");
                costLbl.setForeground(new Color(240, 200, 85));
                costLbl.setFont(new Font("SansSerif", Font.BOLD, 12));

                JLabel descLbl = new JLabel("<html><body style='width:185px'>" + escapeHtml(tier.getDescription()) + "</body></html>");
                descLbl.setForeground(new Color(195, 195, 208));
                descLbl.setFont(new Font("SansSerif", Font.PLAIN, 11));
                descLbl.setVerticalAlignment(SwingConstants.TOP);

                JButton buyBtn = createShopButton(tier);

                JPanel topCard = new JPanel(new GridLayout(2, 1, 2, 2));
                topCard.setOpaque(false);
                topCard.add(nameLbl);
                topCard.add(costLbl);

                card.add(topCard, BorderLayout.NORTH);
                card.add(descLbl, BorderLayout.CENTER);
                card.add(buyBtn, BorderLayout.SOUTH);
                grid.add(card);
            }

            if (areaOrder == 2) {
                JPanel pCard = new JPanel(new BorderLayout(6, 6));
                this.princeCard = pCard;
                pCard.setPreferredSize(new Dimension(220, 165));
                pCard.setBackground(new Color(38, 38, 46));
                pCard.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(new Color(95, 95, 112), 1),
                        BorderFactory.createEmptyBorder(9, 9, 9, 9)));

                princeTitleLabel = new JLabel("Principe fantasma");
                princeTitleLabel.setForeground(Color.WHITE);
                princeTitleLabel.setFont(new Font("SansSerif", Font.BOLD, 13));

                princeDescLabel = new JLabel("Nv. 0/2");
                princeDescLabel.setForeground(new Color(240, 200, 85));
                princeDescLabel.setFont(new Font("SansSerif", Font.BOLD, 12));

                princeCardDescLabel = new JLabel("");
                princeCardDescLabel.setForeground(new Color(195, 195, 208));
                princeCardDescLabel.setFont(new Font("SansSerif", Font.PLAIN, 11));
                princeCardDescLabel.setVerticalAlignment(SwingConstants.TOP);

                princeUpgradeButton = new JButton("Evoluir") {
                    @Override
                    protected void paintComponent(Graphics g) {
                        Object prop = getClientProperty("bgColor");
                        Color fill = (prop instanceof Color) ? (Color) prop : new Color(54, 54, 66);
                        Graphics2D g2 = (Graphics2D) g.create();
                        g2.setColor(fill);
                        g2.fillRect(0, 0, getWidth(), getHeight());
                        g2.dispose();
                        super.paintComponent(g);
                    }
                };
                princeUpgradeButton.setFocusPainted(false);
                princeUpgradeButton.setFont(new Font("SansSerif", Font.BOLD, 12));
                princeUpgradeButton.addActionListener(e -> handleBuyPrinceUpgrade());

                JPanel pTop = new JPanel(new GridLayout(2, 1, 2, 2));
                pTop.setOpaque(false);
                pTop.add(princeTitleLabel);
                pTop.add(princeDescLabel);

                pCard.add(pTop, BorderLayout.NORTH);
                pCard.add(princeCardDescLabel, BorderLayout.CENTER);
                pCard.add(princeUpgradeButton, BorderLayout.SOUTH);
                grid.add(pCard);
            }
            areaGridsByOrder.put(areaOrder, grid);
            areaContent.add(grid);

            String unlockerName = findAreaUnlockerName(areaOrder - 1);
            JPanel lockedBox = new JPanel(new BorderLayout(8, 8));
            lockedBox.setBackground(new Color(30, 30, 37));
            lockedBox.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(new Color(85, 85, 102), 1),
                    BorderFactory.createEmptyBorder(18, 16, 18, 16)));

            JLabel lockedMsg = new JLabel(
                    "Area " + areaOrder + " bloqueada, desbloqueie comprando \"" + unlockerName + "\".",
                    SwingConstants.CENTER);
            lockedMsg.setFont(new Font("SansSerif", Font.BOLD, 14));
            lockedMsg.setForeground(new Color(220, 224, 236));
            lockedBox.add(lockedMsg, BorderLayout.CENTER);

            JPanel areaBody = new JPanel(new BorderLayout());
            areaBody.setOpaque(false);
            areaBody.add(areaContent, BorderLayout.CENTER);
            areaBody.add(lockedBox, BorderLayout.SOUTH);

            areaContainer.add(areaBody, BorderLayout.CENTER);
            areaPanelsByOrder.put(areaOrder, areaContainer);
            areaContentPanelsByOrder.put(areaOrder, areaContent);
            areaLockedPanelsByOrder.put(areaOrder, lockedBox);
            rootList.add(areaContainer);
            rootList.add(Box.createVerticalStrut(14));
        }

        JScrollPane scroll = new JScrollPane(rootList);
        this.shopScroll = scroll;
        scroll.getViewport().setBackground(new Color(18, 18, 22));
        scroll.setBorder(null);
        panel.add(scroll, BorderLayout.CENTER);
        return panel;
    }

    private String escapeHtml(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;")
                   .replace("<", "&lt;")
                   .replace(">", "&gt;");
    }

    private JButton createShopButton(TierDefinition tier) {
        JButton buyBtn = new JButton("Comprar");
        buyBtn.setFocusPainted(false);
        buyBtn.setFont(new Font("SansSerif", Font.BOLD, 12));
        buyBtn.addActionListener(e -> handleBuyTier(tier));
        shopButtons.add(buyBtn);
        shopButtonByTierId.put(tier.getId(), buyBtn);
        return buyBtn;
    }
        private void syncCoinPowerCardPlacement(int unlockedArea) {
        if (coinPowerCard == null) {
            return;
        }
        int targetArea = Math.max(1, unlockedArea);
        JPanel targetGrid = areaGridsByOrder.get(targetArea);
        if (targetGrid == null) {
            // Fallback para a ultima grelha disponivel (caso ainda nao exista Area N)
            for (Map.Entry<Integer, JPanel> e : areaGridsByOrder.entrySet()) {
                if (e.getKey() <= unlockedArea) {
                    targetGrid = e.getValue();
                    targetArea = e.getKey();
                }
            }
        }
        if (targetGrid == null) {
            return;
        }
        java.awt.Container oldParent = coinPowerCard.getParent();
        if (oldParent != targetGrid || coinPowerCardAreaOrder != targetArea) {
            if (oldParent != null) {
                oldParent.remove(coinPowerCard);
                oldParent.revalidate();
                oldParent.repaint();
            }
            targetGrid.add(coinPowerCard, 0);
            coinPowerCardAreaOrder = targetArea;
            targetGrid.revalidate();
            targetGrid.repaint();
            if (shopScroll != null) {
                shopScroll.revalidate();
                shopScroll.repaint();
            }
        }
    }

    private void styleActionButton(JButton btn, String text, boolean enabled, boolean owned, boolean blocked) {
        btn.setText(text);
        btn.setEnabled(enabled);
        UIManager.put("Button.disabledText", new Color(210, 210, 222));
        if (owned) {
            btn.setBackground(new Color(34, 72, 46));
            btn.setForeground(new Color(185, 245, 200));
            btn.setBorder(BorderFactory.createLineBorder(new Color(75, 165, 105), 1));
        } else if (blocked) {
            btn.setBackground(new Color(44, 44, 52));
            btn.setForeground(new Color(165, 165, 180));
            btn.setBorder(BorderFactory.createLineBorder(new Color(72, 72, 86), 1));
        } else if (enabled) {
            btn.setBackground(new Color(180, 138, 28));
            btn.setForeground(new Color(20, 18, 12));
            btn.setBorder(BorderFactory.createLineBorder(new Color(250, 215, 95), 1));
        } else {
            // Sem dinheiro suficiente: alto contraste para ler o preco
            btn.setBackground(new Color(54, 54, 66));
            btn.setForeground(new Color(228, 228, 238));
            btn.setBorder(BorderFactory.createLineBorder(new Color(110, 110, 130), 1));
        }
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
        if (statsPanel == null) {
            statsPanel = new StatsPanel();
        }
        return statsPanel;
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

    private void attachNextBuffUnderLuck(java.awt.Component anchor) {
        // Mantido seguro: nao remove luckLabel para evitar que o bloco suma em layouts mistos
        if (nextBuffLabel != null && nextBuffBar != null && goToShopButton != null) {
            nextBuffLabel.setVisible(true);
            nextBuffBar.setVisible(true);
            goToShopButton.setVisible(true);
        }
    }

    private JLabel findLuckLabel(java.awt.Component comp) {
        if (comp instanceof JLabel) {
            String t = ((JLabel) comp).getText();
            if (t != null && t.toLowerCase(java.util.Locale.ROOT).contains("sorte")) {
                return (JLabel) comp;
            }
        }
        if (comp instanceof java.awt.Container) {
            for (java.awt.Component child : ((java.awt.Container) comp).getComponents()) {
                JLabel found = findLuckLabel(child);
                if (found != null) return found;
            }
        }
        return null;
    }
    private void applyDarkSlateToGameTab(java.awt.Component anchor) {
        Color slateBg = new Color(24, 24, 32);
        Color textLight = new Color(220, 224, 236);
        java.awt.Container cur = anchor.getParent();
        int depth = 0;
        while (cur != null && depth < 5) {
            if (cur instanceof JPanel) {
                JPanel p = (JPanel) cur;
                p.setOpaque(true);
                p.setBackground(slateBg);
            }
            cur = cur.getParent();
            depth++;
        }
        if (anchor.getParent() != null) {
            tintLabelsDarkSlate(anchor.getParent().getParent(), slateBg, textLight);
        }
    }

    private void tintLabelsDarkSlate(java.awt.Component comp, Color bg, Color fg) {
        if (comp == null || comp == logArea) return;
        if (comp instanceof JLabel) {
            JLabel lbl = (JLabel) comp;
            if (lbl != nextBuffLabel && lbl != autoPulseLabel) {
                lbl.setForeground(fg);
            }
        }
        if (comp instanceof java.awt.Container) {
            for (java.awt.Component child : ((java.awt.Container) comp).getComponents()) {
                if (child instanceof JPanel && child != logArea.getParent()) {
                    ((JPanel) child).setOpaque(true);
                    child.setBackground(bg);
                }
                tintLabelsDarkSlate(child, bg, fg);
            }
        }
    }
    private void styleGhostButton(JButton btn, Color borderColor, Color textColor) {
        DarkSlateTheme.styleGhostButton(btn, borderColor, textColor);
    }
    private void openShopTabFromGoal() {
        java.awt.Window win = javax.swing.SwingUtilities.getWindowAncestor(logArea != null ? logArea : goToShopButton);
        if (win != null) {
            selectTabbedPaneByTitle(win, "loja");
        }
        refreshAll();
    }

    private boolean selectTabbedPaneByTitle(java.awt.Component comp, String keyword) {
        if (comp instanceof JTabbedPane) {
            JTabbedPane tabs = (JTabbedPane) comp;
            for (int i = 0; i < tabs.getTabCount(); i++) {
                String title = tabs.getTitleAt(i);
                if (title != null && title.toLowerCase(java.util.Locale.ROOT).contains(keyword)) {
                    tabs.setSelectedIndex(i);
                    return true;
                }
            }
        }
        if (comp instanceof java.awt.Container) {
            for (java.awt.Component child : ((java.awt.Container) comp).getComponents()) {
                if (selectTabbedPaneByTitle(child, keyword)) {
                    return true;
                }
            }
        }
        return false;
    }
    private void updateNextBuffGoal() {
        if (nextBuffLabel == null || nextBuffBar == null) {
            return;
        }
        GameState s = engine.getState();
        int unlockedArea = s.getUnlockedAreaOrder();
        long coins = s.getCoins();

        String bestName = null;
        long bestCost = Long.MAX_VALUE;

        for (TierDefinition tier : engine.getCatalog()) {
            if (s.hasTier(tier.getId())) continue;
            if (tier.getAreaOrder() > unlockedArea) continue;
            if ("ghost_prince_1".equals(tier.getId()) || "ghost_prince_2".equals(tier.getId())) continue;
            long cost = tier.getCost();
            if (cost > 0 && cost < bestCost) {
                bestCost = cost;
                bestName = tier.getName();
            }
        }

        if (!engine.isCoinPowerMaxed() && !engine.isCoinPowerMaxedForArea()) {
            long cpCost = engine.getNextCoinPowerCost();
            if (cpCost > 0 && cpCost < bestCost) {
                bestCost = cpCost;
                bestName = "Peso do Clique (Nv. " + (engine.getCoinPowerLevel() + 1) + ")";
            }
        }

        if (unlockedArea >= 2 && s.hasTier("ghost_hand")
                && engine.getAutoClickUpgradeLevel() < engine.getMaxAutoClickUpgradeLevel()) {
            long pCost = engine.getNextAutoClickUpgradeCost();
            if (pCost > 0 && pCost < bestCost) {
                bestCost = pCost;
                bestName = "Principe fantasma (Nv. " + (engine.getAutoClickUpgradeLevel() + 1) + ")";
            }
        }

        if (bestName == null) {
            nextBuffLabel.setText("Buffs da area completos");
            nextBuffLabel.setForeground(new Color(123, 237, 159));
            nextBuffBar.setValue(100);
            nextBuffBar.setForeground(new Color(65, 175, 100));
            if (goToShopButton != null) {
                goToShopButton.putClientProperty("bgColor", new Color(34, 72, 46));
                goToShopButton.setForeground(new Color(185, 245, 200));
                goToShopButton.repaint();
            }
            return;
        }

        int pct = (int) Math.min(100L, Math.round((coins * 100.0) / bestCost));
        boolean ready = coins >= bestCost;
        nextBuffLabel.setText(ready ? "<html>Sugestao: " + bestName + "<br>ja cabe no bolso (" + bestCost + ")</html>" : "<html>Sugestao: " + bestName + "<br>~ " + bestCost + " moedas (" + coins + "/" + bestCost + ")</html>");
        nextBuffLabel.setForeground(ready ? new Color(123, 237, 159) : new Color(220, 224, 236));
        nextBuffBar.setValue(pct);
        nextBuffBar.setForeground(ready ? new Color(65, 175, 100) : new Color(212, 165, 40));
        nextBuffBar.setToolTipText(coins + " / " + bestCost + " moedas (" + pct + "%)");

        if (goToShopButton != null) {
            if (ready) {
                goToShopButton.putClientProperty("ghostBorder", new Color(95, 95, 115));
                goToShopButton.putClientProperty("ghostText", new Color(230, 232, 242));
                goToShopButton.setForeground(new Color(20, 18, 12));
            } else {
                goToShopButton.putClientProperty("ghostBorder", new Color(95, 95, 115));
                goToShopButton.putClientProperty("ghostText", new Color(230, 232, 242));
                goToShopButton.setForeground(new Color(235, 220, 165));
            }
            goToShopButton.repaint();
        }
    }
    private void updateCoinsLabel() {
        coinsLabel.setText(String.format("Moedas: %d | DPS: %.2f/s", engine.getState().getCoins(), getCombinedDps()));
        if (shopCoinsLabel != null) { shopCoinsLabel.setText(String.format("Moedas disponiveis: %d | DPS: %.2f/s", engine.getState().getCoins(), getCombinedDps())); }
        updateNextBuffGoal();
    }

    private void setupTimers() {
        int intervalMs = Math.max(1300, engine.getAutoClickIntervalMs());
        autoClickTimer = new Timer(intervalMs, e -> {
            if (!engine.hasAutoClicker()) {
                return;
            }
            ClickResult result = engine.tickAutoClick();
            if (result != null) {
                                String manualLine = formatClickResult(result);
                String manualUpper = manualLine.toUpperCase(java.util.Locale.ROOT);
                boolean isSpecialManual = manualUpper.contains("5X")
                        || manualUpper.contains("CRITIC")
                        || manualUpper.contains("CRÍTIC")
                        || manualUpper.contains("DOBR")
                        || manualUpper.contains("FALH")
                        || manualUpper.contains("ERROU")
                        || manualUpper.contains("MISS");
                boolean throttleManualVisual = engine.hasGhostPrince2() && !isSpecialManual;
                if (throttleManualVisual) {
                    manualLogSkipToggle = !manualLogSkipToggle;
                    if (manualLogSkipToggle) {
                        appendLog(manualLine);
                    }
                } else {
                    appendLog(manualLine);
                }
                if (engine.getState().isAutoClick5xArmed()) {
                    appendLog("[5X ARMADO] Proximo auto-click dara 5x!");
                }
                logNewClaimableAchievements();
                syncAutoClickTimerDelay();
        refreshAll();
        startStatsUiTimer();
            }
        });
        autoClickTimer.start();

        hudTimer = new Timer(250, e -> updateCoinsLabel());
        logFlushTimer = new javax.swing.Timer(100, e -> flushPendingLogs());
        logFlushTimer.start();
        if (nextBuffLabel != null) {
            javax.swing.SwingUtilities.invokeLater(() -> attachNextBuffUnderLuck(nextBuffLabel));
        }
        if (logArea != null) {
            javax.swing.SwingUtilities.invokeLater(() -> applyDarkSlateToGameTab(logArea));
        }
        hudTimer.start();
    }
    private void startStatsUiTimer() {
        if (statsUiTimer != null) return;
        statsUiTimer = new Timer(1000, e -> {
            if (statsPanel != null && statsPanel.isShowing()) {
                refreshAll();
            }
        });
        statsUiTimer.start();
    }

    private void syncAutoClickTimerDelay() {
        if (autoClickTimer == null || !engine.hasAutoClicker()) {
            return;
        }
        int targetMs = engine.getAutoClickIntervalMs();
        if (autoClickTimer.getDelay() != targetMs) {
            autoClickTimer.setDelay(targetMs);
            autoClickTimer.restart();
        }
    }

    private void handleManualClick() {
        ClickResult result = engine.click();
        if (result.isHit() && result.getCoinsGained() > 0) {
            recentManualGains.addLast(new long[]{ System.currentTimeMillis(), result.getCoinsGained() });
        }
                        String manualLine = formatClickResult(result);
                String manualUpper = manualLine.toUpperCase(java.util.Locale.ROOT);
                boolean isSpecialManual = manualUpper.contains("5X")
                        || manualUpper.contains("CRITIC")
                        || manualUpper.contains("CRÍTIC")
                        || manualUpper.contains("DOBR")
                        || manualUpper.contains("FALH")
                        || manualUpper.contains("ERROU")
                        || manualUpper.contains("MISS");
                boolean throttleManualVisual = engine.hasGhostPrince2() && !isSpecialManual;
                if (throttleManualVisual) {
                    manualLogSkipToggle = !manualLogSkipToggle;
                    if (manualLogSkipToggle) {
                        appendLog(manualLine);
                    }
                } else {
                    appendLog(manualLine);
                }
                if (engine.getState().isAutoClick5xArmed()) {
                    appendLog("[5X ARMADO] Proximo auto-click dara 5x!");
                }
        logNewClaimableAchievements();
        syncAutoClickTimerDelay();
        refreshAll();
        startStatsUiTimer();
    }

    private void handleBuyPrinceUpgrade() {
        int prev = engine.getAutoClickUpgradeLevel();
        if (engine.buyAutoClickUpgrade()) {
            appendLog("[LOJA] " + engine.getActiveAutoClickName() + " ativo ("
                    + String.format(java.util.Locale.US, "%.1fs", engine.getAutoClickIntervalSecondsPrecise()) + ")");
            logNewClaimableAchievements();
        } else if (!sHasGhostHand()) {
            appendLog("[LOJA] Compre Mao fantasma na Area 1 primeiro.");
        } else if (prev < engine.getMaxAutoClickUpgradeLevel()) {
            appendLog("[LOJA] Moedas insuficientes para evoluir o Principe fantasma.");
        }
        syncAutoClickTimerDelay();
        refreshAll();
        startStatsUiTimer();
    }

    private boolean sHasGhostHand() {
        return engine.getState().hasTier("ghost_hand");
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
        syncAutoClickTimerDelay();
        refreshAll();
        startStatsUiTimer();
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
        syncAutoClickTimerDelay();
        refreshAll();
        startStatsUiTimer();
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
            syncAutoClickTimerDelay();
        refreshAll();
        startStatsUiTimer();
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

        private void appendLog(String line) {
        if (line == null) {
            return;
        }
        synchronized (pendingLogQueue) {
            pendingLogQueue.addLast(line);
            while (pendingLogQueue.size() > 400) {
                pendingLogQueue.removeFirst();
            }
        }
    }

    private void flushPendingLogs() {
        if (logArea == null) {
            return;
        }
        java.util.List<String> batch = new java.util.ArrayList<>();
        synchronized (pendingLogQueue) {
            if (pendingLogQueue.isEmpty()) {
                return;
            }
            int limit = 200;
            while (!pendingLogQueue.isEmpty() && limit-- > 0) {
                batch.add(pendingLogQueue.removeFirst());
            }
        }

        java.awt.Container parent = logArea.getParent();
        JScrollPane scroll = (parent instanceof JViewport) && (parent.getParent() instanceof JScrollPane)
                ? (JScrollPane) parent.getParent()
                : null;
        JScrollBar bar = scroll != null ? scroll.getVerticalScrollBar() : null;
        boolean stickToBottom = true;
        if (bar != null && bar.getMaximum() > bar.getVisibleAmount()) {
            stickToBottom = (bar.getMaximum() - (bar.getValue() + bar.getVisibleAmount())) <= 28;
        }

        StyledDocument doc = logArea.getStyledDocument();
        try {
            for (String line : batch) {
                String upper = line.toUpperCase(java.util.Locale.ROOT);
                Color color = new Color(230, 230, 240);
                boolean bold = false;

                if (upper.contains("[LOJA]") || upper.contains("[CONQUISTA")) {
                    color = new Color(123, 237, 159);
                } else if (upper.contains("5X") || upper.contains("CRITIC") || upper.contains("CRÍTIC") || upper.contains("DOBR")) {
                    color = new Color(255, 208, 70);
                    bold = true;
                } else if (upper.contains("FALH") || upper.contains("ERROU") || upper.contains("MISS")) {
                    color = new Color(255, 107, 107);
                } else if (upper.contains("AUTO") || upper.contains("FANTASMA") || upper.contains("PRÍNCIPE") || upper.contains("PRINCIPE") || upper.contains("MÃO") || upper.contains("MAO")) {
                    color = new Color(116, 185, 255);
                }

                SimpleAttributeSet attrs = new SimpleAttributeSet();
                StyleConstants.setForeground(attrs, color);
                StyleConstants.setBold(attrs, bold);
                StyleConstants.setFontFamily(attrs, "Monospaced");
                StyleConstants.setFontSize(attrs, 14);
                doc.insertString(doc.getLength(), line + "\n", attrs);
            }

            Element root = doc.getDefaultRootElement();
            int excess = root.getElementCount() - MAX_LOG_LINES;
            if (excess > 0) {
                Element removeEnd = root.getElement(excess - 1);
                doc.remove(0, removeEnd.getEndOffset());
            }

            if (stickToBottom) {
                logArea.setCaretPosition(doc.getLength());
                if (jumpToLatestLogButton != null) {
                    jumpToLatestLogButton.setVisible(false);
                }
            } else if (jumpToLatestLogButton != null) {
                jumpToLatestLogButton.setVisible(true);
            }
        } catch (BadLocationException ignored) {
        }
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
            syncAchievementDoubleClick(tile, a.getId());
            achievementsGridPanel.add(tile);
        }

        achievementsCountLabel.setText("Resgatadas: " + claimedCount + " / " + list.size()
                + (claimableCount > 0 ? " (" + claimableCount + " para resgatar)" : ""));
        achievementsGridPanel.revalidate();
        achievementsGridPanel.repaint();

        if (petsPanel != null) {
            petsPanel.refreshUI();
        }
        if (tabs != null && tabs.getTabCount() > PETS_TAB_INDEX) {
            Area3IntegrationHelper.refreshPetsTabBadge(
                    tabs,
                    PETS_TAB_INDEX,
                    engine.getPetManager(),
                    engine.getState().getUnlockedAreaOrder() >= 3,
                    () -> engine.getState().getCoins()
            );
        }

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
        int unlockedArea = s.getUnlockedAreaOrder();
        int areaCapLvl = engine.getMaxCoinPowerLevelForUnlockedArea();
        int globalMaxLvl = engine.getMaxCoinPowerLevel();
        long currentBase = engine.getCurrentBaseReward();

        if (lvl >= globalMaxLvl) {
            coinPowerTitleLabel.setText("Peso do Clique (Nv. " + lvl + "/" + globalMaxLvl + " - MAX)");
            coinPowerDescLabel.setText("Maximo atingido");
            if (coinPowerCardDescLabel != null) {
                coinPowerCardDescLabel.setText("<html><body style='width:185px'>Ganho base por acerto: " + currentBase + " moedas (limite maximo).</body></html>");
            }
            styleActionButton(coinPowerButton, "Maximo", false, true, false);
        } else if (engine.isCoinPowerMaxedForArea()) {
            coinPowerTitleLabel.setText("Peso do Clique (Nv. " + lvl + "/" + areaCapLvl + " - Area)");
            coinPowerDescLabel.setText("Desbloqueie a Area " + (unlockedArea + 1));
            if (coinPowerCardDescLabel != null) {
                coinPowerCardDescLabel.setText("<html><body style='width:185px'>Limite da Area " + unlockedArea + " atingido. Avance para liberar ate o Nv. " + globalMaxLvl + ".</body></html>");
            }
            styleActionButton(coinPowerButton, "Bloqueado", false, false, true);
        } else {
            long nextCost = engine.getNextCoinPowerCost();
            long nextReward = currentBase + 1;
            coinPowerTitleLabel.setText("Peso do Clique (Nv. " + lvl + "/" + areaCapLvl + ")");
            coinPowerDescLabel.setText(nextCost + " moedas");
            if (coinPowerCardDescLabel != null) {
                coinPowerCardDescLabel.setText("<html><body style='width:185px'>Sobe o ganho base por acerto de " + currentBase + " para " + nextReward + " moedas.</body></html>");
            }
            boolean canAfford = nextCost >= 0 && s.getCoins() >= nextCost;
            styleActionButton(coinPowerButton, "Comprar (" + nextCost + ")", canAfford, false, false);
        }

        List<TierDefinition> catalog = engine.getCatalog();
        for (TierDefinition tier : catalog) {
            JButton btn = shopButtonByTierId.get(tier.getId());
            if (btn == null) continue;
            if (s.hasTier(tier.getId())) {
                styleActionButton(btn, "Comprado", false, true, false);
            } else if (tier.getAreaOrder() > s.getUnlockedAreaOrder()) {
                styleActionButton(btn, "Bloqueado", false, false, true);
            } else {
                boolean canAfford = s.getCoins() >= tier.getCost();
                styleActionButton(btn, "Comprar (" + tier.getCost() + ")", canAfford, false, false);
            }
        }

        if (princeUpgradeButton != null) {
            int pLvl = engine.getAutoClickUpgradeLevel();
            int pMax = engine.getMaxAutoClickUpgradeLevel();
            boolean hasHand = s.hasTier("ghost_hand");
            if (pLvl >= pMax) {
                princeTitleLabel.setText("Principe fantasma (Nv. " + pLvl + "/" + pMax + " - MAX)");
                princeDescLabel.setText("0.55s | 75% acerto | 5x (25%)");
                princeCardDescLabel.setText("<html><body style='width:185px'>Auto-click no maximo (0.55s, 75% acerto e chance de 5x).</body></html>");
                styleActionButton(princeUpgradeButton, "Maximo", false, true, false);
            } else if (!hasHand) {
                princeTitleLabel.setText("Principe fantasma (Nv. " + pLvl + "/" + pMax + ")");
                princeDescLabel.setText("Requer Mao fantasma");
                princeCardDescLabel.setText("<html><body style='width:185px'>Compre Mao fantasma na Area 1 para liberar a evolucao.</body></html>");
                styleActionButton(princeUpgradeButton, "Bloqueado", false, false, true);
            } else {
                long pCost = engine.getNextAutoClickUpgradeCost();
                String nextInfo = (pLvl == 0)
                        ? "Evolui para 0.9s e 68% de acerto."
                        : "Evolui para 0.55s, 75% acerto e 25% de 5x.";
                princeTitleLabel.setText("Principe fantasma (Nv. " + pLvl + "/" + pMax + ")");
                princeDescLabel.setText(pCost + " moedas");
                princeCardDescLabel.setText("<html><body style='width:185px'>" + nextInfo + "</body></html>");
                boolean canBuyPrince = pCost >= 0 && s.getCoins() >= pCost && unlockedArea >= 2;
                styleActionButton(princeUpgradeButton, "Evoluir (" + pCost + ")", canBuyPrince, false, unlockedArea < 2);
            }
        }
        if (statusBannerLabel != null && engine.hasAutoClicker()) {
            String intervalStr = String.format(java.util.Locale.US, "%.1fs", engine.getAutoClickIntervalSecondsPrecise());
            statusBannerLabel.setText(engine.getActiveAutoClickName() + " ativa (a cada " + intervalStr + ")");
        }
        syncCoinPowerCardPlacement(unlockedArea);
        if (togglePreviousAreasButton != null) {
            boolean hasPrevious = unlockedArea > 1;
            togglePreviousAreasButton.setVisible(hasPrevious);
            togglePreviousAreasButton.setText(showPreviousAreas ? "Ocultar lojas anteriores" : "Mostrar lojas anteriores");
        }

        for (Map.Entry<Integer, JPanel> entry : areaPanelsByOrder.entrySet()) {
            int order = entry.getKey();
            JPanel areaBox = entry.getValue();
            JPanel contentPanel = areaContentPanelsByOrder.get(order);
            JPanel lockedPanel = areaLockedPanelsByOrder.get(order);

            boolean isPastArea = order < unlockedArea;
            boolean isLockedArea = order > unlockedArea;

            boolean showBox = !isPastArea || showPreviousAreas;
            areaBox.setVisible(showBox);

            if (contentPanel != null) {
                contentPanel.setVisible(!isLockedArea);
            }
            if (lockedPanel != null) {
                lockedPanel.setVisible(isLockedArea);
            }

            Color borderColor = isLockedArea ? new Color(65, 65, 78) : new Color(215, 175, 65);
            Color titleColor = isLockedArea ? new Color(130, 130, 145) : new Color(250, 220, 120);
            String suffix = isLockedArea ? " (Bloqueada)" : (isPastArea ? " (Anterior)" : "");
            String title = "Area " + order + " - " + engine.getAreaName(order) + suffix;
            areaBox.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createTitledBorder(
                            BorderFactory.createLineBorder(borderColor, isLockedArea ? 1 : 2),
                            title,
                            TitledBorder.LEFT,
                            TitledBorder.TOP,
                            new Font("SansSerif", Font.BOLD, 13),
                            titleColor),
                    BorderFactory.createEmptyBorder(10, 10, 12, 10)));
        }

        refreshAchievementsGrid();

        double hitRate = s.getTotalClicks() > 0 ? (s.getTotalHits() * 100.0 / s.getTotalClicks()) : 0.0;
        // statsArea substituido por statsPanel
    
        GameState statsState = engine.getState();
        java.util.List<TierDefinition> statsCatalog = engine.getCatalog();
        int buffsBoughtCount = (statsState != null && statsState.getPurchasedTiers() != null)
                ? statsState.getPurchasedTiers().size() : 0;
        int buffsTotalCount = statsCatalog != null ? statsCatalog.size() : 0;
        int achUnlockedCount = (statsState != null && statsState.getUnlockedAchievements() != null)
                ? statsState.getUnlockedAchievements().size() : 0;
        int achTotalCount = engine.getAchievements() != null ? engine.getAchievements().size() : 0;
        double totalEarnedVal = statsState != null ? (double) statsState.getLifetimeCoinsEarned() : 0.0;
        double currentCoinsVal = statsState != null ? (double) statsState.getCoins() : 0.0;
        double currentClickVal = (double) engine.getCurrentBaseReward();
        double dpsVal = engine.getEstimatedDps() + getManualDps();
        String areaNameVal = engine.getCurrentAreaName();
        String formattedTimeline = buildFormattedTimeline(statsState, areaNameVal);

        refreshStatsPanelSafe(
                areaNameVal,
                totalEarnedVal,
                currentCoinsVal,
                currentClickVal,
                dpsVal,
                statsState != null ? statsState.getTotalClicks() : 0L,
                statsState != null ? statsState.getCurrentHitStreak() : 0,
                statsState != null ? statsState.getCurrentMissStreak() : 0,
                currentClickVal,
                achUnlockedCount,
                achTotalCount,
                buffsBoughtCount,
                buffsTotalCount,
                formattedTimeline
        );}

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

    private String findAreaUnlockerName(int sourceAreaOrder) {
        if (sourceAreaOrder >= 1) {
            for (TierDefinition tier : engine.getCatalog()) {
                if (tier.getAreaOrder() == sourceAreaOrder && tier.isUnlocksNextArea()) {
                    return tier.getName();
                }
            }
        }
        return "Um passo a frente";
    }

    private void pushStatsHistorySample(double currentCoins, double currentDps, int currentHitStreak) {
        long now = System.currentTimeMillis();
        if (coinsBucketHistory.isEmpty() || now - lastHistorySampleMs >= 1000L) {
            lastHistorySampleMs = now;
            long elapsedSec = Math.max(0L, (now - statsSessionStartMs) / 1000L);
            appendBucketPermanent(coinsBucketHistory, currentCoins, elapsedSec, 1800);
            appendBucketPermanent(dpsBucketHistory, currentDps, elapsedSec, 1800);
            appendBucketPermanent(streakBucketHistory, (double) currentHitStreak, elapsedSec, 1800);
        }
    }

    private void appendBucketPermanent(
            java.util.List<desktop.ui.SparklineChartPanel.BucketPoint> list,
            double value,
            long elapsedSec,
            int softCap) {
        list.add(desktop.ui.SparklineChartPanel.BucketPoint.ofSingleAt(value, elapsedSec));
        if (list.size() > softCap) {
            compactBucketsPreservingPeaks(list);
        }
    }

    private void compactBucketsPreservingPeaks(
            java.util.List<desktop.ui.SparklineChartPanel.BucketPoint> list) {
        java.util.List<desktop.ui.SparklineChartPanel.BucketPoint> compacted = new java.util.ArrayList<>(list.size() / 2 + 1);
        for (int i = 0; i < list.size(); i += 2) {
            desktop.ui.SparklineChartPanel.BucketPoint a = list.get(i);
            if (i + 1 < list.size()) {
                desktop.ui.SparklineChartPanel.BucketPoint b = list.get(i + 1);
                compacted.add(new desktop.ui.SparklineChartPanel.BucketPoint(
                        Math.min(a.min, b.min),
                        Math.max(a.max, b.max),
                        b.last,
                        a.startSec >= 0 ? a.startSec : b.startSec,
                        b.endSec >= 0 ? b.endSec : a.endSec
                ));
            } else {
                compacted.add(a);
            }
        }
        list.clear();
        list.addAll(compacted);
    }

    private void appendCapped(java.util.List<Double> list, double value, int maxSize) {
        list.add(value);
        while (list.size() > maxSize) {
            list.remove(0);
        }
    }

    private String formatSessionPlayTime() {
        long sec = Math.max(0L, (System.currentTimeMillis() - sessionStartMs) / 1000L);
        long h = sec / 3600L;
        long m = (sec % 3600L) / 60L;
        long s = sec % 60L;
        return h > 0 ? String.format("%dh %02dm", h, m) : String.format("%02d:%02d", m, s);
    }
    private void recordTimelineEvent(String message) {
        if (message == null || message.isBlank()) return;
        String stamp = formatSessionPlayTime();
        String entry = "[" + stamp + "] " + message;
        if (!timelineEvents.isEmpty() && timelineEvents.get(0).endsWith("] " + message)) {
            return;
        }
        timelineEvents.add(0, entry);
        while (timelineEvents.size() > 40) {
            timelineEvents.remove(timelineEvents.size() - 1);
        }
    }

    private String buildFormattedTimeline(GameState s, String areaName) {
        if (s != null) {
            if (lastTimelineAreaName == null) {
                lastTimelineAreaName = areaName;
                recordTimelineEvent("Inicio na area: " + areaName);
            } else if (areaName != null && !areaName.equals(lastTimelineAreaName)) {
                lastTimelineAreaName = areaName;
                recordTimelineEvent("Desbloqueou/entrou na area: " + areaName);
            }

            if (s.getPurchasedTiers() != null) {
                for (String tierId : s.getPurchasedTiers()) {
                    if (seenPurchasedTiers.add(tierId)) {
                        recordTimelineEvent("Comprou buff/tier: " + tierId);
                    }
                }
            }

            if (s.getUnlockedAchievements() != null) {
                for (String achId : s.getUnlockedAchievements()) {
                    if (seenUnlockedAchievements.add(achId)) {
                        recordTimelineEvent("Conquista desbloqueada: " + achId);
                    }
                }
            }

            if (s.getClaimedAchievements() != null) {
                for (String achId : s.getClaimedAchievements()) {
                    if (seenClaimedAchievements.add(achId)) {
                        recordTimelineEvent("Recompensa resgatada: " + achId);
                    }
                }
            }

            int longestHit = s.getLongestHitStreak();
            int milestone = (longestHit / 10) * 10;
            if (milestone >= 10 && milestone > lastLoggedHitMilestone) {
                lastLoggedHitMilestone = milestone;
                recordTimelineEvent("Recorde de sequencia de acertos: " + milestone + "+");
            }
        }

        if (timelineEvents.isEmpty()) {
            return "Nenhum marco registrado ainda.\nCompras, areas e conquistas aparecerao aqui.";
        }
        return String.join("\n", timelineEvents);
    }


    private void refreshStatsPanelSafe(
            String areaName,
            double totalCoinsEarned,
            double currentCoinsHeld,
            double clickValue,
            double dps,
            long totalClicks,
            int hitStreak,
            int missStreak,
            double lastClickGain,
            int achUnlocked,
            int achTotal,
            int buffsBought,
            int buffsTotal,
            String timelineText) {
        if (statsPanel == null) return;
        peakCoinsHeldStat = Math.max(peakCoinsHeldStat, currentCoinsHeld);
        peakDpsStat = Math.max(peakDpsStat, dps);
        bestSingleClickStat = Math.max(bestSingleClickStat, lastClickGain);
        bestHitStreakStat = Math.max(bestHitStreakStat, Math.max(hitStreak, engine.getState().getLongestHitStreak()));
        bestMissStreakStat = Math.max(bestMissStreakStat, Math.max(missStreak, engine.getState().getLongestMissStreak()));

        pushStatsHistorySample(currentCoinsHeld, dps, hitStreak);

        statsPanel.update(new StatsPanel.Snapshot(
                areaName,
                totalCoinsEarned,
                clickValue,
                dps,
                formatSessionPlayTime(),
                totalClicks,
                achUnlocked,
                achTotal,
                buffsBought,
                buffsTotal,
                bestHitStreakStat,
                bestMissStreakStat,
                bestSingleClickStat,
                peakCoinsHeldStat,
                peakDpsStat,
                timelineText,
                coinsSeries,
                dpsSeries,
                streakSeries,
                coinsBucketHistory,
                dpsBucketHistory,
                streakBucketHistory
        ));
    }    private void attachAchievementDoubleClick(Component comp, String achievementId, JButton claimButton) {
        if (comp == null || achievementId == null) return;
        if (comp == claimButton || comp instanceof JButton) return;

        comp.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e) && e.getClickCount() == 2) {
                    tryClaimAchievementByDoubleClick(achievementId);
                }
            }
        });

        if (comp instanceof Container) {
            Container container = (Container) comp;
            for (Component child : container.getComponents()) {
                attachAchievementDoubleClick(child, achievementId, claimButton);
            }
        }
    }

    private void tryClaimAchievementByDoubleClick(String achievementId) {
        if (achievementId == null || engine == null) return;
        if (!engine.isAchievementClaimable(achievementId)) return;
        selectedAchievementId = achievementId;
        handleClaimSelectedAchievement();
    }

    private void syncAchievementDoubleClick(Component tileComp, String achievementId) {
        if (tileComp == null || achievementId == null || engine == null) return;
        boolean canClaim = engine.isAchievementClaimable(achievementId);
        Cursor targetCursor = canClaim
                ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
                : Cursor.getDefaultCursor();
        tileComp.setCursor(targetCursor);

        if (tileComp instanceof javax.swing.JComponent) {
            javax.swing.JComponent jComp = (javax.swing.JComponent) tileComp;
            if (jComp.getClientProperty("dblClickBound") == null) {
                jComp.putClientProperty("dblClickBound", Boolean.TRUE);
                tileComp.addMouseListener(new MouseAdapter() {
                    @Override
                    public void mouseClicked(MouseEvent e) {
                        if (SwingUtilities.isLeftMouseButton(e) && e.getClickCount() == 2) {
                            tryClaimAchievementByDoubleClick(achievementId);
                        }
                    }
                });
            }
        }
    }

    private void setCursorRecursive(Component comp, JButton claimButton, Cursor cursor) {
        if (comp == null) return;
        if (comp != claimButton) {
            comp.setCursor(cursor);
        }
        if (comp instanceof Container) {
            Container container = (Container) comp;
            for (Component child : container.getComponents()) {
                setCursorRecursive(child, claimButton, cursor);
            }
        }
    }
    private static boolean invokeBool(Object o,String... n){if(o==null)return false;for(String k:n){try{Object v=o.getClass().getMethod(k).invoke(o);if(v instanceof Boolean)return (Boolean)v;}catch(Exception ignored){}}return false;}
}
