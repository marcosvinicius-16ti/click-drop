package desktop.area3;

import core.area3.PetDefinition;
import core.area3.PetEggType;
import core.area3.PetManager;
import core.area3.PetSaveData;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.Dialog;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.LongSupplier;

/**
 * Painel da aba Pets (Area 3) no SwingGame.
 *
 * Responsabilidades principais:
 * - Loja de ovos (PetEggType) com legenda de raridade e mute por ovo.
 * - Colecao (album) somente leitura/inspecao baseada em PetSaveData.inventoryByTier.
 * - 2 slots clicaveis de equipe com bloqueio de especie duplicada e acesso a Mochila/Forja.
 * - Popup modal ao chocar um ovo (com atalhos Enter/Esc) para feedback visual claro.
 */
public class PetsPanel extends JPanel {

    /**
     * Callback de compatibilidade com SwingGame: recebe ovo e resultado como Object
     * para evitar quebras de assinatura caso o tipo concreto mude entre compilacoes.
     */
    @FunctionalInterface
    public interface HatchCallback {
        boolean onHatch(Object egg, Object result);
    }

    // Limite fixo de slots de equipe da Area 3.
    private static final int MAX_EQUIP_SLOTS = 2;
    private static final NumberFormat INT_FMT = NumberFormat.getIntegerInstance(Locale.of("pt", "BR"));

    // Paleta escura com contraste alto para raridades e CTAs.
    private static final Color BG_DARK = new Color(18, 16, 28);
    private static final Color PANEL_BG = new Color(29, 25, 44);
    private static final Color CARD_BG = new Color(40, 35, 60);
    private static final Color BORDER_SUBTLE = new Color(76, 66, 112);
    private static final Color ACCENT_PURPLE = new Color(138, 79, 255);
    private static final Color ACCENT_GOLD = new Color(245, 185, 66);
    private static final Color ACCENT_GREEN = new Color(64, 192, 120);
    private static final Color TEXT_MAIN = new Color(244, 241, 255);
    private static final Color TEXT_MUTED = new Color(176, 168, 206);

    private final PetManager petManager;
    private final LongSupplier coinSupplier;
    private final HatchCallback hatchCallback;
    private final Runnable onStateChanged;

    // Labels e controles atualizados em refreshUI().
    private final JLabel coinsLabel = new JLabel();
    private final JLabel pityLabel = new JLabel();
    private final JLabel buffsSummaryLabel = new JLabel();
    private final JLabel collectionCountLabel = new JLabel();
    private final JLabel detailNameLabel = new JLabel("Selecione um pet no \u00e1lbum");
    private final JLabel detailRarityLabel = new JLabel("-");
    private final JLabel detailDescLabel = new JLabel("A cole\u00e7\u00e3o mostra o progresso do \u00e1lbum. Use os slots para equipar ou a mochila para forjar.");
    private final JLabel detailArtLabel = new JLabel();
    private final JButton openBagBtn = new JButton("Mochila / Forjar");
    private final JButton detailStatusBtn = new JButton("Ver Status");

    private final Map<PetEggType, JCheckBox> muteBoxes = new LinkedHashMap<>();
    private final Map<String, JButton> filterButtons = new LinkedHashMap<>();
    private final JPanel eggsGrid = new JPanel(new GridLayout(1, 3, 10, 0));
    private final JPanel collectionGrid = new JPanel(new GridLayout(0, 4, 8, 8));
    private final JPanel slotsPanel = new JPanel(new GridLayout(1, MAX_EQUIP_SLOTS, 10, 0));
    private final JPanel rarityLegendPanel = new JPanel();
    private final JTextArea logArea = new JTextArea(3, 40);

    // Estado local de filtro/selecao e cache de sprites gerados.
    private String selectedRarityFilter = "ALL";
    private String selectedPetId = null;
    private final Map<String, ImageIcon> iconCache = new LinkedHashMap<>();

    public PetsPanel(
            PetManager petManager,
            LongSupplier coinSupplier,
            HatchCallback hatchCallback,
            Runnable onStateChanged
    ) {
        super(new BorderLayout(10, 10));
        this.petManager = petManager;
        this.coinSupplier = coinSupplier;
        this.hatchCallback = hatchCallback;
        this.onStateChanged = onStateChanged;

        setBackground(BG_DARK);
        setBorder(new EmptyBorder(10, 12, 10, 12));

        // Estrutura em 3 faixas: barra de status/mutes, divisao principal e log inferior.
        add(buildTopBar(), BorderLayout.NORTH);
        add(buildCenterSplit(), BorderLayout.CENTER);
        add(buildBottomLog(), BorderLayout.SOUTH);

        refreshUI();
    }

    /** Barra superior: moedas, pity secreto, buffs ativos e checkboxes de mute por ovo. */
    private JPanel buildTopBar() {
        JPanel bar = new JPanel(new BorderLayout(12, 0));
        bar.setBackground(PANEL_BG);
        bar.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(BORDER_SUBTLE, 1, true),
                new EmptyBorder(8, 12, 8, 12)
        ));

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 14, 0));
        left.setOpaque(false);

        coinsLabel.setFont(new Font("SansSerif", Font.BOLD, 14));
        coinsLabel.setForeground(ACCENT_GOLD);

        pityLabel.setFont(new Font("SansSerif", Font.PLAIN, 12));
        pityLabel.setForeground(TEXT_MUTED);

        buffsSummaryLabel.setFont(new Font("SansSerif", Font.PLAIN, 12));
        buffsSummaryLabel.setForeground(TEXT_MAIN);

        left.add(coinsLabel);
        left.add(pityLabel);
        left.add(buffsSummaryLabel);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setOpaque(false);
        JLabel muteTitle = new JLabel("Silenciar log:");
        muteTitle.setForeground(TEXT_MUTED);
        muteTitle.setFont(new Font("SansSerif", Font.PLAIN, 11));
        right.add(muteTitle);

        for (PetEggType egg : PetEggType.values()) {
            JCheckBox cb = new JCheckBox(shortEggName(eggDisplayName(egg)));
            cb.setOpaque(false);
            cb.setForeground(TEXT_MUTED);
            cb.setFont(new Font("SansSerif", Font.PLAIN, 11));
            cb.setFocusPainted(false);
            cb.setSelected(petManager != null && petManager.isEggNotificationMuted(egg));
            cb.addActionListener(e -> {
                if (petManager != null) {
                    petManager.setEggNotificationMuted(egg, cb.isSelected());
                }
            });
            muteBoxes.put(egg, cb);
            right.add(cb);
        }

        bar.add(left, BorderLayout.WEST);
        bar.add(right, BorderLayout.EAST);
        return bar;
    }

    /** Split vertical: loja de ovos em cima; album e coluna direita (slots + detalhes) embaixo. */
    private Component buildCenterSplit() {
        JPanel lower = new JPanel(new GridLayout(1, 2, 12, 0));
        lower.setOpaque(false);
        lower.add(buildCollectionSection());
        lower.add(buildRightColumn());

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT);
        split.setOpaque(false);
        split.setBorder(null);
        split.setDividerSize(6);
        split.setResizeWeight(0.34);
        split.setTopComponent(buildEggsSection());
        split.setBottomComponent(lower);
        return split;
    }

    /** Secao de compra de ovos com coluna lateral fixa de legenda de raridades. */
    private JPanel buildEggsSection() {
        JPanel section = new JPanel(new BorderLayout(10, 6));
        section.setBackground(PANEL_BG);
        section.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(BORDER_SUBTLE, 1, true),
                new EmptyBorder(10, 12, 10, 12)
        ));

        JLabel title = new JLabel("Comprar Ovos");
        title.setForeground(TEXT_MAIN);
        title.setFont(new Font("SansSerif", Font.BOLD, 15));
        section.add(title, BorderLayout.NORTH);

        eggsGrid.setOpaque(false);
        rebuildEggsGrid();
        section.add(eggsGrid, BorderLayout.CENTER);

        section.add(buildRarityLegendPanel(), BorderLayout.EAST);
        return section;
    }

    /** Legenda compacta das faixas de raridade e aviso de teto de bonus. */
    private JPanel buildRarityLegendPanel() {
        rarityLegendPanel.removeAll();
        rarityLegendPanel.setLayout(new BoxLayout(rarityLegendPanel, BoxLayout.Y_AXIS));
        rarityLegendPanel.setBackground(CARD_BG);
        rarityLegendPanel.setPreferredSize(new Dimension(210, 125));
        rarityLegendPanel.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(BORDER_SUBTLE, 1, true),
                new EmptyBorder(8, 10, 8, 10)
        ));

        JLabel head = new JLabel("Chance de Raridade");
        head.setForeground(TEXT_MAIN);
        head.setFont(new Font("SansSerif", Font.BOLD, 12));
        rarityLegendPanel.add(head);
        rarityLegendPanel.add(Box.createVerticalStrut(6));

        String[][] rows = {
                { "Comum", "Base nos ovos" },
                { "Raro", "Escala com o ovo" },
                { "\u00c9pico", "Mais raro" },
                { "Lend\u00e1rio", "Topo da \u00e1rea" }
        };
        for (String[] r : rows) {
            JPanel row = new JPanel(new BorderLayout(6, 0));
            row.setOpaque(false);
            JLabel dot = new JLabel("* " + r[0]);
            dot.setForeground(rarityColor(r[0]));
            dot.setFont(new Font("SansSerif", Font.BOLD, 11));
            JLabel hint = new JLabel(r[1]);
            hint.setForeground(TEXT_MUTED);
            hint.setFont(new Font("SansSerif", Font.PLAIN, 10));
            row.add(dot, BorderLayout.WEST);
            row.add(hint, BorderLayout.EAST);
            rarityLegendPanel.add(row);
            rarityLegendPanel.add(Box.createVerticalStrut(3));
        }

        JLabel tip = new JLabel("<html><span style='color:#B0A8CE;font-size:10px;'>B\u00f3nus de equipa t\u00eam teto para equilibrar o ritmo.</span></html>");
        rarityLegendPanel.add(Box.createVerticalGlue());
        rarityLegendPanel.add(tip);
        return rarityLegendPanel;
    }

    /** Recria os cards de ovos conforme o saldo atual de moedas. */
    private void rebuildEggsGrid() {
        eggsGrid.removeAll();
        long coins = currentCoins();

        for (PetEggType egg : PetEggType.values()) {
            long cost = eggCost(egg);
            String nameStr = eggDisplayName(egg);

            JPanel card = new JPanel(new BorderLayout(6, 6));
            card.setBackground(CARD_BG);
            card.setBorder(BorderFactory.createCompoundBorder(
                    new LineBorder(BORDER_SUBTLE, 1, true),
                    new EmptyBorder(8, 10, 8, 10)
            ));

            JPanel top = new JPanel(new BorderLayout(6, 0));
            top.setOpaque(false);

            JLabel art = new JLabel(buildIcon("egg_" + egg.name().toLowerCase(Locale.ROOT), "OVO", ACCENT_GOLD, 0, false, 44));
            JPanel info = new JPanel();
            info.setOpaque(false);
            info.setLayout(new BoxLayout(info, BoxLayout.Y_AXIS));

            JLabel name = new JLabel(nameStr);
            name.setForeground(TEXT_MAIN);
            name.setFont(new Font("SansSerif", Font.BOLD, 13));

            JLabel chances = new JLabel("<html><span style='color:#B0A8CE;font-size:10px;'>" + escapeHtml(formatEggRates(egg)) + "</span></html>");
            info.add(name);
            info.add(chances);

            top.add(art, BorderLayout.WEST);
            top.add(info, BorderLayout.CENTER);
            card.add(top, BorderLayout.CENTER);

            JButton openBtn = new JButton("Abrir | " + formatNum(cost));
            openBtn.setBackground(ACCENT_PURPLE);
            openBtn.setForeground(Color.WHITE);
            openBtn.setFocusPainted(false);
            openBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            openBtn.setEnabled(coins >= cost);
            openBtn.addActionListener(e -> handleHatch(egg));
            card.add(openBtn, BorderLayout.SOUTH);

            eggsGrid.add(card);
        }
    }

    /** Album da colecao com filtros de raridade (nao mistura acoes de equipar/forjar). */
    private JPanel buildCollectionSection() {
        JPanel section = new JPanel(new BorderLayout(8, 8));
        section.setBackground(PANEL_BG);
        section.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(BORDER_SUBTLE, 1, true),
                new EmptyBorder(10, 12, 10, 12)
        ));

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        JLabel title = new JLabel("Sua Cole\u00e7\u00e3o (\u00c1lbum)");
        title.setForeground(TEXT_MAIN);
        title.setFont(new Font("SansSerif", Font.BOLD, 15));

        collectionCountLabel.setForeground(TEXT_MUTED);
        collectionCountLabel.setFont(new Font("SansSerif", Font.PLAIN, 12));

        header.add(title, BorderLayout.WEST);
        header.add(collectionCountLabel, BorderLayout.EAST);
        section.add(header, BorderLayout.NORTH);

        collectionGrid.setBackground(PANEL_BG);
        JScrollPane scroll = new JScrollPane(collectionGrid);
        scroll.setBorder(null);
        scroll.getViewport().setBackground(PANEL_BG);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        section.add(scroll, BorderLayout.CENTER);

        JPanel filters = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        filters.setOpaque(false);
        String[][] filterDefs = {
                { "ALL", "Todos" },
                { "COMMON", "Comum" },
                { "RARE", "Raro" },
                { "EPIC", "\u00c9pico" },
                { "LEGENDARY", "Lend\u00e1rio" }
        };
        for (String[] f : filterDefs) {
            JButton btn = new JButton(f[1]);
            btn.setFocusPainted(false);
            btn.setFont(new Font("SansSerif", Font.PLAIN, 11));
            if (f[0].equals(selectedRarityFilter)) {
                btn.setBackground(ACCENT_PURPLE);
                btn.setForeground(Color.WHITE);
            } else {
                btn.setBackground(CARD_BG);
                btn.setForeground(TEXT_MUTED);
            }
                        filterButtons.put(f[0], btn);
            btn.addActionListener(e -> {
                selectedRarityFilter = f[0];
                updateFilterButtonStyles();
                refreshUI();
                java.awt.Container sp = SwingUtilities.getAncestorOfClass(JScrollPane.class, collectionGrid);
                if (sp != null) {
                    sp.revalidate();
                    sp.repaint();
                }
                collectionGrid.revalidate();
                collectionGrid.repaint();
            });
            filters.add(btn);
        }
        section.add(filters, BorderLayout.SOUTH);

        return section;
    }

    /** Coluna direita: 2 slots de equipe clicaveis + ficha de detalhes do album + acesso a mochila. */
    private JPanel buildRightColumn() {
        JPanel col = new JPanel(new BorderLayout(0, 10));
        col.setOpaque(false);

        JPanel equippedSection = new JPanel(new BorderLayout(6, 8));
        equippedSection.setBackground(PANEL_BG);
        equippedSection.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(BORDER_SUBTLE, 1, true),
                new EmptyBorder(10, 12, 10, 12)
        ));

        JPanel eqHeader = new JPanel(new BorderLayout());
        eqHeader.setOpaque(false);
        JLabel eqTitle = new JLabel("Seus Pets Equipados");
        eqTitle.setForeground(TEXT_MAIN);
        eqTitle.setFont(new Font("SansSerif", Font.BOLD, 15));
        JLabel eqRule = new JLabel("Clique num slot | M\u00e1x. 2 slots");
        eqRule.setForeground(TEXT_MUTED);
        eqRule.setFont(new Font("SansSerif", Font.PLAIN, 11));
        eqHeader.add(eqTitle, BorderLayout.WEST);
        eqHeader.add(eqRule, BorderLayout.EAST);

        slotsPanel.setOpaque(false);
        equippedSection.add(eqHeader, BorderLayout.NORTH);
        equippedSection.add(slotsPanel, BorderLayout.CENTER);

        JPanel detailSection = new JPanel(new BorderLayout(10, 8));
        detailSection.setBackground(PANEL_BG);
        detailSection.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(BORDER_SUBTLE, 1, true),
                new EmptyBorder(10, 12, 10, 12)
        ));

        JLabel detTitle = new JLabel("Detalhes do \u00c1lbum");
        detTitle.setForeground(TEXT_MAIN);
        detTitle.setFont(new Font("SansSerif", Font.BOLD, 14));
        detailSection.add(detTitle, BorderLayout.NORTH);

        JPanel detBody = new JPanel(new BorderLayout(10, 0));
        detBody.setOpaque(false);

        detailArtLabel.setPreferredSize(new Dimension(76, 76));
        detailArtLabel.setHorizontalAlignment(SwingConstants.CENTER);
        detBody.add(detailArtLabel, BorderLayout.WEST);

        JPanel meta = new JPanel();
        meta.setOpaque(false);
        meta.setLayout(new BoxLayout(meta, BoxLayout.Y_AXIS));

        detailNameLabel.setForeground(TEXT_MAIN);
        detailNameLabel.setFont(new Font("SansSerif", Font.BOLD, 14));
        detailRarityLabel.setFont(new Font("SansSerif", Font.BOLD, 11));
        detailDescLabel.setForeground(TEXT_MUTED);
        detailDescLabel.setFont(new Font("SansSerif", Font.PLAIN, 12));

        meta.add(detailNameLabel);
        meta.add(detailRarityLabel);
        meta.add(Box.createVerticalStrut(4));
        meta.add(detailDescLabel);
        detBody.add(meta, BorderLayout.CENTER);
        detailSection.add(detBody, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);

        openBagBtn.setBackground(ACCENT_PURPLE);
        openBagBtn.setForeground(Color.WHITE);
        openBagBtn.setFocusPainted(false);
        openBagBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        // -1 indica abertura em modo mochila/forja geral (sem fixar um slot especifico).
                detailStatusBtn.setBackground(ACCENT_PURPLE);
        detailStatusBtn.setForeground(Color.WHITE);
        detailStatusBtn.setFocusPainted(false);
        detailStatusBtn.setEnabled(false);
        detailStatusBtn.addActionListener(e -> {
            if (selectedPetId != null && !selectedPetId.isBlank()) {
                Map<String, int[]> inv = readInventoryByTier();
                int[] tiers = inv.get(selectedPetId);
                int total = sumTiers(tiers);
                if (total > 0) {
                    showPetStatusPopup(selectedPetId, total, highestTier(tiers));
                }
            }
        });
openBagBtn.addActionListener(e -> openBagDialog(-1));

        
        actions.add(detailStatusBtn);
        detailSection.add(actions, BorderLayout.SOUTH);

        col.add(equippedSection, BorderLayout.NORTH);
        col.add(detailSection, BorderLayout.CENTER);
        return col;
    }

    /** Log inferior de eventos de choco e forja. */
    private JPanel buildBottomLog() {
        JPanel bottom = new JPanel(new BorderLayout(6, 4));
        bottom.setBackground(PANEL_BG);
        bottom.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(BORDER_SUBTLE, 1, true),
                new EmptyBorder(6, 10, 6, 10)
        ));

        JLabel title = new JLabel("Registo de choco / forja");
        title.setForeground(TEXT_MUTED);
        title.setFont(new Font("SansSerif", Font.BOLD, 11));
        bottom.add(title, BorderLayout.NORTH);

        logArea.setEditable(false);
        logArea.setBackground(CARD_BG);
        logArea.setForeground(TEXT_MAIN);
        logArea.setFont(new Font("Consolas", Font.PLAIN, 11));
        logArea.setLineWrap(true);
        logArea.setWrapStyleWord(true);

        JScrollPane scroll = new JScrollPane(logArea);
        scroll.setPreferredSize(new Dimension(0, 68));
        scroll.setBorder(null);
        bottom.add(scroll, BorderLayout.CENTER);
        return bottom;
    }

    /** Sincroniza todos os indicadores e grades com o estado atual do PetManager. */
    public void refreshUI() {
        long coins = currentCoins();
        coinsLabel.setText("Moedas: " + formatNum(coins));

        int pity = petManager != null ? petManager.getSecretEggsOpened() : 0;
        pityLabel.setText("Pity Secreto: " + pity + "/" + PetManager.SECRET_PITY_THRESHOLD);

        Map<String, Double> stats = petManager != null ? petManager.computeCappedStatTotals() : Collections.emptyMap();
        double dpsPct = stats.getOrDefault("dps_pct", 0.0);
        double critPct = stats.getOrDefault("crit_pct", 0.0);
        buffsSummaryLabel.setText(String.format(Locale.US, "Buffs: +%.1f%% DPS | +%.1f%% Cr\u00edtico", dpsPct, critPct));

        rebuildEggsGrid();
        rebuildSlotsPanel();
        rebuildCollectionGrid();
        refreshDetailsPanel();
    }

    /** Renderiza os 2 slots de equipe com acoes de selecionar/trocar e remover. */
    private void rebuildSlotsPanel() {
        slotsPanel.removeAll();
        Map<String, int[]> inventory = readInventoryByTier();

        for (int i = 0; i < MAX_EQUIP_SLOTS; i++) {
            final int slotIdx = i;
            JPanel slotCard = new JPanel(new BorderLayout(4, 4));
            slotCard.setBackground(CARD_BG);
            slotCard.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            slotCard.setBorder(BorderFactory.createCompoundBorder(
                    new LineBorder(BORDER_SUBTLE, 1, true),
                    new EmptyBorder(8, 8, 8, 8)
            ));

            JLabel header = new JLabel("Slot " + (slotIdx + 1));
            header.setForeground(TEXT_MUTED);
            header.setFont(new Font("SansSerif", Font.BOLD, 11));
            slotCard.add(header, BorderLayout.NORTH);

            String petId = petManager != null ? petManager.getEquippedPetId(slotIdx) : null;
            int tier = petManager != null ? petManager.getEquippedTier(slotIdx) : 0;

            MouseAdapter openSlotPicker = new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    openBagDialog(slotIdx);
                }
            };
            slotCard.addMouseListener(openSlotPicker);

            if (petId != null && !petId.isBlank()) {
                int totalCopies = sumTiers(inventory.get(petId));
                PetMeta meta = findPetMeta(petId, totalCopies, tier);
                String eqTip = buildEquippedTooltip(petId, tier, totalCopies);
                slotCard.setToolTipText(eqTip);
                JLabel icon = new JLabel(buildIcon(petId, initials(meta.name), rarityColor(meta.rarity), tier, false, 48));
                icon.setHorizontalAlignment(SwingConstants.CENTER);
                icon.setToolTipText(eqTip);
                icon.addMouseListener(openSlotPicker);

                JLabel name = new JLabel(meta.name + (tier > 0 ? " T" + tier : ""), SwingConstants.CENTER);
                name.setForeground(TEXT_MAIN);
                name.setFont(new Font("SansSerif", Font.BOLD, 12));

                JPanel buttons = new JPanel(new GridLayout(1, 2, 4, 0));
                buttons.setOpaque(false);

                JButton swapBtn = new JButton("Trocar");
                swapBtn.setFont(new Font("SansSerif", Font.PLAIN, 10));
                swapBtn.setFocusPainted(false);
                swapBtn.addActionListener(e -> openBagDialog(slotIdx));

                JButton removeBtn = new JButton("Remover");
                removeBtn.setFont(new Font("SansSerif", Font.PLAIN, 10));
                removeBtn.setFocusPainted(false);
                removeBtn.addActionListener(e -> {
                    if (petManager != null) {
                        petManager.unequipSlot(slotIdx);
                    }
                    appendLog("Removeu " + meta.name + " do Slot " + (slotIdx + 1) + ".");
                    notifyStateChanged();
                });

                buttons.add(swapBtn);
                buttons.add(removeBtn);

                JPanel foot = new JPanel(new BorderLayout(0, 4));
                foot.setOpaque(false);
                foot.add(name, BorderLayout.NORTH);
                foot.add(buttons, BorderLayout.SOUTH);

                slotCard.add(icon, BorderLayout.CENTER);
                slotCard.add(foot, BorderLayout.SOUTH);
            } else {
                JButton pickBtn = new JButton("Selecionar pet");
                pickBtn.setBackground(ACCENT_PURPLE);
                pickBtn.setForeground(Color.WHITE);
                pickBtn.setFont(new Font("SansSerif", Font.BOLD, 11));
                pickBtn.setFocusPainted(false);
                pickBtn.addActionListener(e -> openBagDialog(slotIdx));

                JLabel empty = new JLabel(
                        "<html><center><span style='color:#B0A8CE;'>Livre</span><br>"
                                + "<span style='font-size:10px;color:#8E85B3;'>Clique para equipar</span></center></html>",
                        SwingConstants.CENTER
                );
                empty.addMouseListener(openSlotPicker);

                slotCard.add(empty, BorderLayout.CENTER);
                slotCard.add(pickBtn, BorderLayout.SOUTH);
            }

            slotsPanel.add(slotCard);
        }
    }

    /** Grade do album: usa inventoryByTier apenas para saber se o pet foi descoberto. */
    private void rebuildCollectionGrid() {
        collectionGrid.removeAll();
        Map<String, int[]> inventory = readInventoryByTier();
        List<PetMeta> allPets = loadCatalogMeta(inventory);

        int unlocked = 0;
        int shown = 0;

        for (PetMeta pet : allPets) {
            if (pet.ownedCount > 0) {
                unlocked++;
            }
            if (!matchesRarityFilter(pet.rarity)) {
                continue;
            }
            shown++;

            boolean isSelected = pet.id.equals(selectedPetId);
            boolean locked = pet.ownedCount <= 0;

            JPanel tile = new JPanel(new BorderLayout(2, 2));
            tile.setBackground(CARD_BG);
            Color border = isSelected ? ACCENT_GOLD : rarityColor(pet.rarity);
            tile.setBorder(BorderFactory.createCompoundBorder(
                    new LineBorder(border, isSelected ? 2 : 1, true),
                    new EmptyBorder(6, 6, 6, 6)
            ));
            tile.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

            JLabel art = new JLabel(buildIcon(pet.id, initials(pet.name), rarityColor(pet.rarity), pet.highestTier, locked, 46));
            art.setHorizontalAlignment(SwingConstants.CENTER);

            String labelText = locked ? "???" : pet.name + (pet.highestTier > 0 ? " T" + pet.highestTier : "");
            JLabel lbl = new JLabel(labelText, SwingConstants.CENTER);
            lbl.setForeground(locked ? TEXT_MUTED : TEXT_MAIN);
            lbl.setFont(new Font("SansSerif", Font.PLAIN, 10));

            tile.add(art, BorderLayout.CENTER);
            tile.add(lbl, BorderLayout.SOUTH);

            tile.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    selectedPetId = pet.id;
                    refreshDetailsPanel();
                    rebuildCollectionGrid();
                    collectionGrid.revalidate();
                    collectionGrid.repaint();
                }
            });

            collectionGrid.add(tile);
        }

        if (shown == 0) {
            JLabel empty = new JLabel("Nenhum pet nesse filtro.", SwingConstants.CENTER);
            empty.setForeground(TEXT_MUTED);
            collectionGrid.add(empty);
        }

        collectionCountLabel.setText("Descobertos: " + unlocked + " / " + allPets.size());
        updateFilterButtonStyles();
        java.awt.Container sp = SwingUtilities.getAncestorOfClass(JScrollPane.class, collectionGrid);
        if (sp instanceof JScrollPane scroll) {
            scroll.getVerticalScrollBar().setValue(0);
            scroll.revalidate();
            scroll.repaint();
        }
        collectionGrid.revalidate();
        collectionGrid.repaint();
    }

    /** Atualiza a ficha descritiva do pet selecionado no album. */
    private void refreshDetailsPanel() {
        Map<String, int[]> inventory = readInventoryByTier();
        if (selectedPetId == null) {
            detailArtLabel.setIcon(buildIcon("none", "?", BORDER_SUBTLE, 0, true, 64));
            detailNameLabel.setText("Selecione um pet no \u00e1lbum");
            detailRarityLabel.setText("-");
            detailDescLabel.setText("A cole\u00e7\u00e3o mostra o progresso do \u00e1lbum. Use os slots para equipar ou a mochila para forjar.");
            return;
        }

        int total = sumTiers(inventory.get(selectedPetId));
        int tier = highestTier(inventory.get(selectedPetId));
        PetMeta pet = findPetMeta(selectedPetId, total, tier);
        detailStatusBtn.setEnabled(total > 0);
        boolean locked = pet.ownedCount <= 0;

        detailArtLabel.setIcon(buildIcon(pet.id, initials(pet.name), rarityColor(pet.rarity), pet.highestTier, locked, 64));
        detailNameLabel.setText(locked ? "Pet bloqueado" : pet.name + (pet.highestTier > 0 ? " T" + pet.highestTier : ""));
        detailRarityLabel.setText(rarityLabelPt(pet.rarity) + (locked ? " - N\u00e3o descoberto" : " - Descoberto"));
        detailRarityLabel.setForeground(rarityColor(pet.rarity));
        detailDescLabel.setText("<html><span style='color:#B0A8CE;'>" + escapeHtml(pet.description) + "</span></html>");
    }

    /**
     * Modal de Mochila / Forja / Seletor de slot.
     * Exibe apenas pets com copias em inventoryByTier e valida 1 especie por slot.
     */
    private void openBagDialog(int targetSlot) {
        Window owner = SwingUtilities.getWindowAncestor(this);
        final JDialog dialog = new JDialog(owner,
                targetSlot >= 0 ? "Equipar no Slot " + (targetSlot + 1) : "Mochila e Forja de Pets",Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setSize(520, 380);
        dialog.setLocationRelativeTo(this);

        JPanel root = new JPanel(new BorderLayout(8, 8));
        root.setBackground(BG_DARK);
        root.setBorder(new EmptyBorder(10, 10, 10, 10));

        DefaultListModel<BagEntry> model = new DefaultListModel<>();
        JList<BagEntry> list = new JList<>(model);
        list.setBackground(CARD_BG);
        list.setForeground(TEXT_MAIN);
        list.setSelectionBackground(ACCENT_PURPLE);
        list.setSelectionForeground(Color.WHITE);
        list.setCellRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> l, Object value, int index, boolean isSelected, boolean cellHasFocus) {
                super.getListCellRendererComponent(l, value, index, isSelected, cellHasFocus);
                if (value instanceof BagEntry entry) {
                    setText(entry.name + "  [" + rarityLabelPt(entry.rarity) + "]  -  " + entry.tiersSummary);
                    setIcon(buildIcon(entry.petId, initials(entry.name), rarityColor(entry.rarity), entry.highestTier, false, 32));
                }
                return this;
            }
        });

        Runnable reloadBag = () -> {
            model.clear();
            Map<String, int[]> inv = readInventoryByTier();
            List<PetMeta> catalog = loadCatalogMeta(inv);
            for (PetMeta m : catalog) {
                int[] tiers = inv.get(m.id);
                if (sumTiers(tiers) > 0) {
                    model.addElement(new BagEntry(m.id, m.name, m.rarity, tiers, highestTier(tiers), formatTiers(tiers)));
                }
            }
            if (!model.isEmpty()) {
                list.setSelectedIndex(0);
            }
        };
        reloadBag.run();

        JScrollPane scroll = new JScrollPane(list);
        scroll.setBorder(new LineBorder(BORDER_SUBTLE, 1, true));
        root.add(scroll, BorderLayout.CENTER);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        footer.setOpaque(false);

        JButton equipBtn = new JButton(targetSlot >= 0 ? "Equipar neste Slot" : "Equipar no Slot 1");
        equipBtn.setBackground(ACCENT_PURPLE);
        equipBtn.setForeground(Color.WHITE);
        equipBtn.setFocusPainted(false);

        JButton forgeBtn = new JButton("Forjar Tier");
        forgeBtn.setBackground(CARD_BG);
        forgeBtn.setForeground(ACCENT_GOLD);
        forgeBtn.setFocusPainted(false);

        JButton closeBtn = new JButton("Fechar");
        closeBtn.addActionListener(e -> dialog.dispose());

        equipBtn.addActionListener(e -> {
            BagEntry sel = list.getSelectedValue();
            if (sel == null || petManager == null) return;
            int slot = targetSlot >= 0 ? targetSlot : 0;
            if (isSpeciesEquippedInOtherSlot(sel.petId, slot)) {
                appendLog("Essa esp\u00e9cie j\u00e1 est\u00e1 equipada no outro slot.");
                return;
            }
            int tier = sel.highestTier;
            if (!petManager.equipPet(slot, sel.petId, tier)) {
                appendLog("N\u00e3o foi poss\u00edvel equipar " + sel.name + ".");
                return;
            }
            appendLog("Equipou " + sel.name + " (T" + tier + ") no Slot " + (slot + 1) + ".");
            notifyStateChanged();
            dialog.dispose();
        });

        forgeBtn.addActionListener(e -> {
            BagEntry sel = list.getSelectedValue();
            if (sel == null || petManager == null) return;
            int forgedTier = -1;
            // Tenta promover o menor tier elegivel primeiro para respeitar receitas em cadeia.
            for (int t = 0; t < sel.tiers.length; t++) {
                if (petManager.canForge(sel.petId, t) && petManager.forgeNextTier(sel.petId, t)) {
                    forgedTier = t + 1;
                    break;
                }
            }
            if (forgedTier < 0) {
                appendLog("Sem c\u00f3pias suficientes para forjar " + sel.name + ".");
                return;
            }
            appendLog("Forjou " + sel.name + " para T" + forgedTier + "!");
            reloadBag.run();
            notifyStateChanged();
        });

        footer.add(forgeBtn);
        footer.add(equipBtn);
        footer.add(closeBtn);
        root.add(footer, BorderLayout.SOUTH);

        bindEscapeClose(dialog);
        dialog.setContentPane(root);
        dialog.setVisible(true);
    }

    /** Impede equipar a mesma especie simultaneamente nos 2 slots. */
    private boolean isSpeciesEquippedInOtherSlot(String petId, int slot) {
        if (petManager == null || petId == null) return false;
        for (int i = 0; i < MAX_EQUIP_SLOTS; i++) {
            if (i == slot) continue;
            String eq = petManager.getEquippedPetId(i);
            if (petId.equals(eq)) return true;
        }
        return false;
    }

    /**
     * Fluxo de abertura de ovo: snapshot antes/depois do inventario para detectar se e NOVO,
     * delega cobranca/efeito ao SwingGame via hatchCallback e sempre exibe o popup de recompensa.
     */
    private void handleHatch(PetEggType egg) {
        if (petManager == null || hatchCallback == null) {
            return;
        }

        Map<String, int[]> beforeInv = readInventoryByTier();
        Object result = petManager.hatchEgg(egg);
        if (!hatchCallback.onHatch(egg, result)) {
            appendLog("Moedas insuficientes para " + eggDisplayName(egg) + ".");
            return;
        }

        if (result == null) {
            appendLog("Falha ao abrir " + eggDisplayName(egg) + " (resultado vazio).");
            notifyStateChanged();
            return;
        }

        Object petObj = firstInvoke(result, "pet", "getPet", "definition", "getDefinition");
        Object tierObj = firstInvoke(result, "forgeTier", "getForgeTier", "tier", "getTier");
        int tier = (tierObj instanceof Number) ? Math.max(0, ((Number) tierObj).intValue()) : 0;

        String petId = petObj != null ? str(firstInvoke(petObj, "id", "getId"), null) : null;
        String petName = petObj != null ? str(firstInvoke(petObj, "name", "getName", "displayName"), null) : null;
        Object rarityObj = petObj != null ? firstInvoke(petObj, "rarity", "getRarity") : null;
        String rarityName = rarityObj != null
                ? str(firstInvoke(rarityObj, "name", "getName"), rarityObj.toString())
                : "COMMON";

        if (petId != null && !petId.isBlank()) {
            selectedPetId = petId;
        }

        int prevTotal = sumTiers(beforeInv.get(petId));
        boolean isNew = prevTotal == 0;

        Map<String, int[]> afterInv = readInventoryByTier();
        int newTotal = sumTiers(afterInv.get(petId));

        String buffsLine = formatPetBuffsFromObject(petObj, tier);
        PetMeta meta = (petObj != null && petId != null)
                ? new PetMeta(
                        petId,
                        petName != null ? petName : petId,
                        rarityName,
                        buffsLine.isEmpty() ? "Pet da Área 3." : buffsLine,
                        Math.max(1, newTotal),
                        tier)
                : findPetMeta(petId != null ? petId : "pet", newTotal, tier);

        boolean pityTriggered = Boolean.TRUE.equals(invokeBool(result, "pityTriggered", "isPityTriggered"));
        String statusBadge = isNew ? "NOVO PET!" : "+1 cópia (Total: " + Math.max(1, newTotal) + ")";
        if (pityTriggered) {
            statusBadge += " | PITY!";
        }

        JCheckBox mute = muteBoxes.get(egg);
        if (mute == null || !mute.isSelected()) {
            String logBuffs = buffsLine.isEmpty() ? "" : " [" + buffsLine + "]";
            appendLog("Abriu " + eggDisplayName(egg) + " -> " + meta.name + " (T" + tier + ", " + statusBadge + ")"
                    + logBuffs);
        }

        notifyStateChanged();
        showHatchPopup(eggDisplayName(egg), meta, statusBadge, isNew, buffsLine, tier);
    }

    private void showHatchPopup(
            String eggName,
            PetMeta pet,
            String badgeText,
            boolean isNew,
            String buffsText,
            int tier) {
        Window owner = SwingUtilities.getWindowAncestor(this);
        final JDialog dialog = new JDialog(owner, "Novo Pet Chocado!", Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setSize(360, 360);
        dialog.setLocationRelativeTo(this);

        JPanel root = new JPanel(new BorderLayout(10, 10));
        root.setBackground(PANEL_BG);
        root.setBorder(new EmptyBorder(16, 16, 14, 16));

        JLabel topLbl = new JLabel(eggName + (tier > 0 ? "  •  Tier T" + tier : ""), SwingConstants.CENTER);
        topLbl.setForeground(TEXT_MUTED);
        topLbl.setFont(new Font("SansSerif", Font.PLAIN, 12));
        root.add(topLbl, BorderLayout.NORTH);

        JPanel center = new JPanel();
        center.setOpaque(false);
        center.setLayout(new BoxLayout(center, BoxLayout.Y_AXIS));

        JLabel art = new JLabel(buildIcon(pet.id, initials(pet.name), rarityColor(pet.rarity), tier, false, 104));
        art.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel nameLbl = new JLabel(pet.name);
        nameLbl.setAlignmentX(Component.CENTER_ALIGNMENT);
        nameLbl.setForeground(TEXT_MAIN);
        nameLbl.setFont(new Font("SansSerif", Font.BOLD, 18));

        JLabel rarLbl = new JLabel(rarityLabelPt(pet.rarity) + "  |  " + badgeText);
        rarLbl.setAlignmentX(Component.CENTER_ALIGNMENT);
        rarLbl.setForeground(isNew ? ACCENT_GREEN : rarityColor(pet.rarity));
        rarLbl.setFont(new Font("SansSerif", Font.BOLD, 12));

        String resolvedBuffs = (buffsText != null && !buffsText.isBlank()) ? buffsText : pet.description;
        JLabel buffLbl = new JLabel("<html><center>" + escapeHtml(resolvedBuffs) + "</center></html>");
        buffLbl.setAlignmentX(Component.CENTER_ALIGNMENT);
        buffLbl.setForeground(ACCENT_GOLD);
        buffLbl.setFont(new Font("SansSerif", Font.BOLD, 12));

        center.add(art);
        center.add(Box.createVerticalStrut(10));
        center.add(nameLbl);
        center.add(Box.createVerticalStrut(4));
        center.add(rarLbl);
        center.add(Box.createVerticalStrut(8));
        center.add(buffLbl);
        root.add(center, BorderLayout.CENTER);

        JButton okBtn = new JButton("OK");
        okBtn.setBackground(ACCENT_PURPLE);
        okBtn.setForeground(Color.WHITE);
        okBtn.setFocusPainted(false);
        okBtn.addActionListener(e -> dialog.dispose());

        JPanel foot = new JPanel(new FlowLayout(FlowLayout.CENTER));
        foot.setOpaque(false);
        foot.add(okBtn);
        root.add(foot, BorderLayout.SOUTH);

        dialog.getRootPane().setDefaultButton(okBtn);
        bindEscapeClose(dialog);
        dialog.setContentPane(root);
        dialog.setVisible(true);
    }

    /** Registra ESC para fechar dialogs modais sem depender de foco no botao. */
        private static String formatPetBuffsFromObject(Object petObj, int tier) {
        if (petObj == null) return "";
        List<String> parts = new ArrayList<>();

        String pStat = str(firstInvoke(petObj, "primaryStat", "getPrimaryStat"), null);
        if (pStat != null && !pStat.isBlank()) {
            Object v = invokeWithInt(petObj, "valueForTier", true, tier);
            double val = (v instanceof Number) ? ((Number) v).doubleValue() : 0.0;
            parts.add(formatStatValue(pStat, val));
        }

        String sStat = str(firstInvoke(petObj, "secondaryStat", "getSecondaryStat"), null);
        if (sStat != null && !sStat.isBlank()) {
            Object v = invokeWithInt(petObj, "valueForTier", false, tier);
            double val = (v instanceof Number) ? ((Number) v).doubleValue() : 0.0;
            Object baseSec = firstInvoke(petObj, "baseSecondaryValue", "getBaseSecondaryValue");
            double baseVal = (baseSec instanceof Number) ? ((Number) baseSec).doubleValue() : 0.0;
            if (Math.abs(val) > 0.0001 || Math.abs(baseVal) > 0.0001) {
                parts.add(formatStatValue(sStat, val));
            }
        }
        return parts.isEmpty() ? "" : "Buffs: " + String.join(" | ", parts);
    }

    private static Object invokeWithInt(Object target, String methodName, boolean flag, int value) {
        if (target == null) return null;
        try {
            java.lang.reflect.Method m = target.getClass().getMethod(methodName, boolean.class, int.class);
            return m.invoke(target, flag, value);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static Boolean invokeBool(Object target, String... names) {
        Object v = firstInvoke(target, names);
        return (v instanceof Boolean) ? (Boolean) v : null;
    }

    private static String formatStatValue(String statKey, double val) {
        String key = statKey == null ? "" : statKey.trim().toLowerCase(Locale.ROOT);
        String label;
        boolean forcePercent = key.contains("pct") || key.contains("chance") || key.contains("retention");

        if (key.contains("streak")) {
            label = "Sequ\u00eancia";
            forcePercent = true;
        } else if (key.contains("combo") && key.contains("retention")) {
            label = "Reten\u00e7\u00e3o de combo";
            forcePercent = true;
        } else if (key.contains("combo")) {
            label = "Combo";
        } else if (key.contains("crit") && (key.contains("dmg") || key.contains("mult") || key.contains("dano"))) {
            label = "Dano Cr\u00edtico";
            forcePercent = true;
        } else if (key.contains("crit")) {
            label = "Cr\u00edtico";
            forcePercent = true;
        } else if (key.contains("dps")) {
            label = "DPS";
        } else if (key.contains("click") || key.contains("cpc") || key.contains("clique")) {
            label = "Clique";
        } else if (key.contains("coin") || key.contains("gold") || key.contains("moeda")) {
            label = "Moedas";
        } else if (key.contains("luck") || key.contains("sorte")) {
            label = "Sorte";
            forcePercent = true;
        } else if (key.contains("boss")) {
            label = "Dano em Boss";
        } else {
            String cleaned = key.replaceAll("_(pct|percent|mult|val|value)$", "").replace('_', ' ').trim();
            if (cleaned.isEmpty()) {
                label = statKey;
            } else {
                String[] words = cleaned.split("\\s+");
                StringBuilder sb = new StringBuilder();
                for (String w : words) {
                    if (w.isEmpty()) continue;
                    if (sb.length() > 0) sb.append(' ');
                    sb.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
                }
                label = sb.toString();
            }
        }

        String sign = val >= 0 ? "+" : "";
        if (forcePercent || key.contains("mult") || Math.abs(val) <= 100.0) {
            return String.format(Locale.US, "%s%.1f%% %s", sign, val, label);
        }
        return String.format(Locale.US, "%s%.0f %s", sign, val, label);
    }

    private static void bindEscapeClose(JDialog dialog) {
        dialog.getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "closeDialog");
        dialog.getRootPane().getActionMap().put("closeDialog", new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                dialog.dispose();
            }
        });
    }

    private void notifyStateChanged() {
        refreshUI();
        if (onStateChanged != null) {
            onStateChanged.run();
        }
    }

    public void appendLog(String msg) {
        if (logArea.getText().isEmpty()) {
            logArea.setText(msg);
        } else {
            logArea.append("\n" + msg);
        }
        logArea.setCaretPosition(logArea.getDocument().getLength());
    }

    /**
     * Carrega PNG de assets/pets/<id>.png quando existir; caso contrario, gera card
     * vetorial em Graphics2D com cadeado geometrico (evita mojibake de emoji em fontes).
     */
    private ImageIcon buildIcon(String id, String tag, Color accent, int tier, boolean locked, int size) {
        String key = id + "|" + tag + "|" + accent.getRGB() + "|" + tier + "|" + locked + "|" + size;
        ImageIcon cached = iconCache.get(key);
        if (cached != null) {
            return cached;
        }

        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = img.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        Path pngPath = Paths.get("assets", "pets", id + ".png");
        boolean drewPng = false;
        if (Files.isRegularFile(pngPath)) {
            try {
                BufferedImage raw = ImageIO.read(pngPath.toFile());
                if (raw != null) {
                    g2.drawImage(raw, 2, 2, size - 4, size - 4, null);
                    drewPng = true;
                }
            } catch (Exception ignored) {
            }
        }

        if (!drewPng) {
            g2.setPaint(new GradientPaint(0, 0, new Color(52, 45, 78), size, size, new Color(26, 22, 40)));
            g2.fillRoundRect(1, 1, size - 2, size - 2, 12, 12);

            g2.setColor(accent);
            g2.setStroke(new BasicStroke(2f));
            g2.drawRoundRect(2, 2, size - 4, size - 4, 12, 12);

            if (locked) {
                drawLockGlyph(g2, size);
            } else {
                g2.setFont(new Font("SansSerif", Font.BOLD, Math.max(11, size / 3)));
                FontMetrics fm = g2.getFontMetrics();
                int tx = (size - fm.stringWidth(tag)) / 2;
                int ty = (size + fm.getAscent() - fm.getDescent()) / 2;
                g2.setColor(TEXT_MAIN);
                g2.drawString(tag, tx, ty);
            }
        } else if (locked) {
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.65f));
            g2.setColor(Color.BLACK);
            g2.fillRoundRect(1, 1, size - 2, size - 2, 12, 12);
            g2.setComposite(AlphaComposite.SrcOver);
            drawLockGlyph(g2, size);
        }

        if (tier > 0 && !locked) {
            String badge = "T" + tier;
            g2.setFont(new Font("SansSerif", Font.BOLD, 9));
            FontMetrics fm = g2.getFontMetrics();
            int bw = fm.stringWidth(badge) + 8;
            int bh = fm.getAscent() + 3;
            g2.setColor(ACCENT_GOLD);
            g2.fillRoundRect(size - bw - 3, 3, bw, bh, 6, 6);
            g2.setColor(Color.BLACK);
            g2.drawString(badge, size - bw + 1, 3 + fm.getAscent());
        }

        g2.dispose();
        ImageIcon icon = new ImageIcon(img);
        iconCache.put(key, icon);
        return icon;
    }

    private static void drawLockGlyph(Graphics2D g2, int size) {
        int w = Math.max(14, size / 3);
        int h = Math.max(11, size / 4);
        int x = (size - w) / 2;
        int y = (size - h) / 2 + 3;
        g2.setColor(TEXT_MUTED);
        g2.setStroke(new BasicStroke(2f));
        g2.drawArc(x + 3, y - h / 2 - 2, w - 6, h, 0, 180);
        g2.fillRoundRect(x, y, w, h, 4, 4);
    }

    /** Cruza PetManager.CATALOG com os arrays de copias por tier do save. */
    private List<PetMeta> loadCatalogMeta(Map<String, int[]> inventory) {
        List<PetMeta> list = new ArrayList<>();
        if (PetManager.CATALOG == null) {
            return list;
        }
        for (PetDefinition def : PetManager.CATALOG) {
            String id = str(firstInvoke(def, "id", "getId"), "pet");
            String name = str(firstInvoke(def, "displayName", "getDisplayName", "name", "getName"), id);
            String rarity = str(firstInvoke(def, "rarity", "getRarity"), "COMMON");
            String desc = str(firstInvoke(def, "description", "getDescription"), "Pet da \u00c1rea 3.");
            int[] tiers = inventory.get(id);
            list.add(new PetMeta(id, name, rarity, desc, sumTiers(tiers), highestTier(tiers)));
        }
        return list;
    }

    private PetMeta findPetMeta(String id, int owned, int tier) {
        for (PetMeta m : loadCatalogMeta(Collections.singletonMap(id, new int[]{ owned }))) {
            if (m.id.equals(id)) {
                return new PetMeta(m.id, m.name, m.rarity, m.description, owned, tier);
            }
        }
        return new PetMeta(id, id, "COMMON", "", owned, tier);
    }

    /** Clona os arrays de inventoryByTier para evitar mutacao acidental do estado salvo. */
    private Map<String, int[]> readInventoryByTier() {
        Map<String, int[]> out = new LinkedHashMap<>();
        if (petManager == null) return out;
        PetSaveData save = petManager.exportSaveData();
        if (save == null || save.inventoryByTier == null) return out;
        for (Map.Entry<String, int[]> e : save.inventoryByTier.entrySet()) {
            if (e.getKey() != null && e.getValue() != null) {
                out.put(e.getKey(), e.getValue().clone());
            }
        }
        return out;
    }

    private static int sumTiers(int[] tiers) {
        if (tiers == null) return 0;
        int sum = 0;
        for (int c : tiers) sum += Math.max(0, c);
        return sum;
    }

    private static int highestTier(int[] tiers) {
        if (tiers == null) return 0;
        int best = 0;
        for (int t = 0; t < tiers.length; t++) {
            if (tiers[t] > 0) best = t;
        }
        return best;
    }

    private static String formatTiers(int[] tiers) {
        if (tiers == null) return "0x";
        List<String> parts = new ArrayList<>();
        for (int t = 0; t < tiers.length; t++) {
            if (tiers[t] > 0) parts.add("T" + t + ": " + tiers[t] + "x");
        }
        return parts.isEmpty() ? "0x" : String.join(", ", parts);
    }

    private long currentCoins() {
        return coinSupplier != null ? coinSupplier.getAsLong() : 0L;
    }

    private static long eggCost(PetEggType egg) {
        Object v = firstInvoke(egg, "cost", "getCost");
        return v instanceof Number ? ((Number) v).longValue() : 0L;
    }

    private static String eggDisplayName(PetEggType egg) {
        Object v = firstInvoke(egg, "displayName", "getDisplayName", "name", "getName");
        return v != null ? String.valueOf(v) : egg.name();
    }

    private static String formatEggRates(PetEggType egg) {
        Object rates = firstInvoke(egg, "rarityRates", "getRarityRates");
        if (rates instanceof Map<?, ?>) {
            List<String> parts = new ArrayList<>();
            for (Map.Entry<?, ?> e : ((Map<?, ?>) rates).entrySet()) {
                if (e.getValue() instanceof Number) {
                    double pct = ((Number) e.getValue()).doubleValue() * 100.0;
                    parts.add(String.format(Locale.US, "%s %.0f%%", rarityLabelPt(String.valueOf(e.getKey())), pct));
                }
            }
            if (!parts.isEmpty()) return String.join(" | ", parts);
        }
        return "Comum | Raro | \u00c9pico | Lend\u00e1rio";
    }

    private boolean matchesRarityFilter(String rarity) {
        if ("ALL".equals(selectedRarityFilter)) return true;
        return rarity != null && rarity.toUpperCase(Locale.ROOT).contains(selectedRarityFilter);
    }

    private static String rarityLabelPt(String r) {
        if (r == null) return "Comum";
        String u = r.toUpperCase(Locale.ROOT);
        if (u.contains("LEGEND")) return "Lend\u00e1rio";
        if (u.contains("EPIC")) return "\u00c9pico";
        if (u.contains("RARE")) return "Raro";
        return "Comum";
    }

    private static Color rarityColor(String r) {
        if (r == null) return BORDER_SUBTLE;
        String u = r.toUpperCase(Locale.ROOT);
        if (u.contains("LEGEND")) return ACCENT_GOLD;
        if (u.contains("EPIC")) return new Color(193, 99, 255);
        if (u.contains("RARE")) return new Color(77, 171, 247);
        return new Color(165, 177, 194);
    }

    private static String shortEggName(String name) {
        return name == null ? "Ovo" : name.replace("Ovo ", "");
    }

    private static String initials(String name) {
        if (name == null || name.isBlank()) return "P";
        String[] parts = name.trim().split("\\s+");
        if (parts.length == 1) return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase(Locale.ROOT);
        return (parts[0].substring(0, 1) + parts[1].substring(0, 1)).toUpperCase(Locale.ROOT);
    }

    private static String formatNum(long n) {
        return INT_FMT.format(n);
    }

    private static String escapeHtml(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static String str(Object o, String fallback) {
        return o != null ? String.valueOf(o) : fallback;
    }

    /** Tenta metodos sem argumentos por reflexao, ignorando falhas para manter resiliencia. */
    private static Object firstInvoke(Object target, String... names) {
        if (target == null) return null;
        for (String n : names) {
            try {
                Method m = target.getClass().getMethod(n);
                return m.invoke(target);
            } catch (Exception ignored) {
            }
        }
        return null;
    }

    private Object findPetDefObject(String petId) {
        if (petId == null || petId.isBlank() || petManager == null) return null;
        try {
            Object catalog = null;
            try {
                java.lang.reflect.Field f = petManager.getClass().getField("CATALOG");
                catalog = f.get(null);
            } catch (NoSuchFieldException ignored) {
                catalog = firstInvoke(petManager, "getCatalog", "catalog");
            }
            if (catalog instanceof java.util.Collection<?>) {
                for (Object item : (java.util.Collection<?>) catalog) {
                    String id = str(firstInvoke(item, "id", "getId"), null);
                    if (petId.equals(id)) return item;
                }
            } else if (catalog instanceof Map<?, ?>) {
                Object item = ((Map<?, ?>) catalog).get(petId);
                if (item != null) return item;
            }
        } catch (Exception ignored) {
            return null;
        }
        return null;
    }

    private String buildEquippedTooltip(String petId, int tier, int ownedCount) {
        Object petObj = findPetDefObject(petId);
        if (petObj == null) {
            return "<html><b>" + escapeHtml(petId) + "</b><br>Tier T" + tier + "</html>";
        }
        String name = str(firstInvoke(petObj, "name", "getName", "displayName"), petId);
        Object rarObj = firstInvoke(petObj, "rarity", "getRarity");
        String rarLabel = rarityLabelPt(rarObj != null ? str(firstInvoke(rarObj, "name", "getName"), rarObj.toString()) : "COMMON");

        String pStat = str(firstInvoke(petObj, "primaryStat", "getPrimaryStat"), null);
        String pText = "\u2014";
        if (pStat != null && !pStat.isBlank()) {
            Object v = invokeWithInt(petObj, "valueForTier", true, tier);
            double val = (v instanceof Number) ? ((Number) v).doubleValue() : 0.0;
            pText = formatStatValue(pStat, val);
        }

        String sStat = str(firstInvoke(petObj, "secondaryStat", "getSecondaryStat"), null);
        String sText = "";
        if (sStat != null && !sStat.isBlank()) {
            Object v = invokeWithInt(petObj, "valueForTier", false, tier);
            double val = (v instanceof Number) ? ((Number) v).doubleValue() : 0.0;
            if (Math.abs(val) > 0.0001) {
                sText = "<br>\u2022 " + escapeHtml(formatStatValue(sStat, val));
            }
        }

        return "<html><div style='padding:4px;font-family:SansSerif;'>"
                + "<b style='font-size:11px;'>" + escapeHtml(name) + "</b> (T" + tier + ")<br>"
                + "<span style='color:#94a3b8;'>" + escapeHtml(rarLabel) + " \u2022 " + Math.max(1, ownedCount) + "x c\u00f3pia(s)</span><br><br>"
                + "\u2022 " + escapeHtml(pText) + sText
                + "</div></html>";
    }

    private void showPetStatusPopup(String petId, int ownedCount, int highestTier) {
        Object petObj = findPetDefObject(petId);
        if (petObj == null) return;

        String name = str(firstInvoke(petObj, "name", "getName", "displayName"), petId);
        Object rarObj = firstInvoke(petObj, "rarity", "getRarity");
        String rarity = rarObj != null ? str(firstInvoke(rarObj, "name", "getName"), rarObj.toString()) : "COMMON";
        String pStat = str(firstInvoke(petObj, "primaryStat", "getPrimaryStat"), null);
        String sStat = str(firstInvoke(petObj, "secondaryStat", "getSecondaryStat"), null);

        Window owner = SwingUtilities.getWindowAncestor(this);
        final JDialog dialog = new JDialog(owner, "Status do Pet \u2014 " + name, Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setSize(430, 360);
        dialog.setLocationRelativeTo(this);

        JPanel root = new JPanel(new BorderLayout(10, 12));
        root.setBackground(PANEL_BG);
        root.setBorder(new EmptyBorder(16, 18, 14, 18));

        JPanel header = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        header.setOpaque(false);
        header.add(new JLabel(buildIcon(petId, initials(name), rarityColor(rarity), highestTier, ownedCount <= 0, 56)));

        JPanel info = new JPanel();
        info.setOpaque(false);
        info.setLayout(new BoxLayout(info, BoxLayout.Y_AXIS));

        JLabel titleLbl = new JLabel(name);
        titleLbl.setForeground(TEXT_MAIN);
        titleLbl.setFont(new Font("SansSerif", Font.BOLD, 16));

        JLabel subLbl = new JLabel(rarityLabelPt(rarity) + "  \u2022  "
                + (ownedCount > 0 ? "C\u00f3pias: " + ownedCount + " (Maior: T" + highestTier + ")" : "N\u00e3o descoberto"));
        subLbl.setForeground(rarityColor(rarity));
        subLbl.setFont(new Font("SansSerif", Font.BOLD, 12));

        info.add(titleLbl);
        info.add(Box.createVerticalStrut(3));
        info.add(subLbl);
        header.add(info);
        root.add(header, BorderLayout.NORTH);

        JPanel grid = new JPanel(new GridLayout(5, 3, 8, 6));
        grid.setOpaque(false);
        grid.setBorder(new EmptyBorder(8, 0, 8, 0));

        String[] headers = {"Tier", "Buff Principal", "Buff Secund\u00e1rio"};
        for (String h : headers) {
            JLabel hLbl = new JLabel(h, SwingConstants.CENTER);
            hLbl.setForeground(TEXT_MUTED);
            hLbl.setFont(new Font("SansSerif", Font.BOLD, 11));
            grid.add(hLbl);
        }

        String[] tierLabels = {"Base (T0)", "+1 (T1)", "+2 (T2)", "+3 (T3)"};
        for (int t = 0; t <= 3; t++) {
            boolean isCurrent = ownedCount > 0 && t == highestTier;
            Color rowColor = isCurrent ? ACCENT_GREEN : TEXT_MAIN;

            JLabel tLbl = new JLabel(isCurrent ? "\u25b8 " + tierLabels[t] : tierLabels[t], SwingConstants.CENTER);
            tLbl.setForeground(rowColor);
            tLbl.setFont(new Font("SansSerif", isCurrent ? Font.BOLD : Font.PLAIN, 12));

            String pValStr = "\u2014";
            if (pStat != null && !pStat.isBlank()) {
                Object v = invokeWithInt(petObj, "valueForTier", true, t);
                double val = (v instanceof Number) ? ((Number) v).doubleValue() : 0.0;
                pValStr = formatStatValue(pStat, val);
            }
            JLabel pLbl = new JLabel(pValStr, SwingConstants.CENTER);
            pLbl.setForeground(isCurrent ? ACCENT_GREEN : ACCENT_GOLD);
            pLbl.setFont(new Font("SansSerif", Font.BOLD, 12));

            String sValStr = "\u2014";
            if (sStat != null && !sStat.isBlank()) {
                Object v = invokeWithInt(petObj, "valueForTier", false, t);
                double val = (v instanceof Number) ? ((Number) v).doubleValue() : 0.0;
                if (Math.abs(val) > 0.0001) {
                    sValStr = formatStatValue(sStat, val);
                }
            }
            JLabel sLbl = new JLabel(sValStr, SwingConstants.CENTER);
            sLbl.setForeground(isCurrent ? ACCENT_GREEN : TEXT_MAIN);
            sLbl.setFont(new Font("SansSerif", Font.PLAIN, 12));

            grid.add(tLbl);
            grid.add(pLbl);
            grid.add(sLbl);
        }

        root.add(grid, BorderLayout.CENTER);

        JButton closeBtn = new JButton("Fechar");
        closeBtn.setBackground(ACCENT_PURPLE);
        closeBtn.setForeground(Color.WHITE);
        closeBtn.setFocusPainted(false);
        closeBtn.addActionListener(e -> dialog.dispose());

        JPanel foot = new JPanel(new FlowLayout(FlowLayout.CENTER));
        foot.setOpaque(false);
        foot.add(closeBtn);
        root.add(foot, BorderLayout.SOUTH);

        dialog.getRootPane().setDefaultButton(closeBtn);
        bindEscapeClose(dialog);
        dialog.setContentPane(root);
        dialog.setVisible(true);
    }

    private void updateFilterButtonStyles() {
        for (Map.Entry<String, JButton> entry : filterButtons.entrySet()) {
            JButton b = entry.getValue();
            boolean active = entry.getKey().equals(selectedRarityFilter);
            b.setBackground(active ? ACCENT_PURPLE : CARD_BG);
            b.setForeground(active ? Color.WHITE : TEXT_MUTED);
            b.repaint();
        }
    }

    private static final class PetMeta {
        final String id;
        final String name;
        final String rarity;
        final String description;
        final int ownedCount;
        final int highestTier;

        PetMeta(String id, String name, String rarity, String description, int ownedCount, int highestTier) {
            this.id = id;
            this.name = name;
            this.rarity = rarity;
            this.description = description;
            this.ownedCount = ownedCount;
            this.highestTier = highestTier;
        }
    }

    private static final class BagEntry {
        final String petId;
        final String name;
        final String rarity;
        final int[] tiers;
        final int highestTier;
        final String tiersSummary;

        BagEntry(String petId, String name, String rarity, int[] tiers, int highestTier, String tiersSummary) {
            this.petId = petId;
            this.name = name;
            this.rarity = rarity;
            this.tiers = tiers;
            this.highestTier = highestTier;
            this.tiersSummary = tiersSummary;
        }
    }
}
