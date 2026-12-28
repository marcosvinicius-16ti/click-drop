$root = "D:\click-drop"
$target = Join-Path $root "desktop\area3\PetsPanel.java"
$utf8NoBom = New-Object System.Text.UTF8Encoding($false)

if (Test-Path $target) {
    Copy-Item $target "$target.before_ui_v2.bak" -Force
}

$javaCode = @'
package desktop.area3;

import core.area3.PetManager;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.SwingConstants;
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
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.LongSupplier;
import javax.imageio.ImageIO;

public class PetsPanel extends JPanel {

    @FunctionalInterface
    public interface HatchCallback {
        boolean onHatch(PetManager.EggSpec egg, PetManager.HatchResult result);
    }

    private static final int MAX_EQUIP_SLOTS = 2;
    private static final NumberFormat INT_FMT = NumberFormat.getIntegerInstance(new Locale("pt", "BR"));

    private static final Color BG_DARK = new Color(18, 16, 28);
    private static final Color PANEL_BG = new Color(29, 25, 44);
    private static final Color CARD_BG = new Color(40, 35, 60);
    private static final Color BORDER_SUBTLE = new Color(76, 66, 112);
    private static final Color ACCENT_PURPLE = new Color(138, 79, 255);
    private static final Color ACCENT_GOLD = new Color(245, 185, 66);
    private static final Color TEXT_MAIN = new Color(244, 241, 255);
    private static final Color TEXT_MUTED = new Color(176, 168, 206);

    private final PetManager petManager;
    private final LongSupplier coinSupplier;
    private final HatchCallback hatchCallback;
    private final Runnable onStateChanged;

    private final JLabel coinsLabel = new JLabel();
    private final JLabel pityLabel = new JLabel();
    private final JLabel buffsSummaryLabel = new JLabel();
    private final JLabel collectionCountLabel = new JLabel();
    private final JLabel detailNameLabel = new JLabel("Selecione um pet");
    private final JLabel detailRarityLabel = new JLabel("-");
    private final JLabel detailDescLabel = new JLabel("Clique em um pet da coleção para ver detalhes e forjar.");
    private final JLabel detailArtLabel = new JLabel();
    private final JButton equipSelectedBtn = new JButton("Equipar");
    private final JButton forgeSelectedBtn = new JButton("Forjar");

    private final Map<String, JCheckBox> muteBoxes = new LinkedHashMap<>();
    private final JPanel eggsGrid = new JPanel(new GridLayout(1, 3, 10, 0));
    private final JPanel collectionGrid = new JPanel(new GridLayout(0, 4, 8, 8));
    private final JPanel slotsPanel = new JPanel(new GridLayout(1, MAX_EQUIP_SLOTS, 10, 0));
    private final JPanel rarityLegendPanel = new JPanel();
    private final JTextArea logArea = new JTextArea(4, 40);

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

        add(buildTopBar(), BorderLayout.NORTH);
        add(buildCenterSplit(), BorderLayout.CENTER);
        add(buildBottomLog(), BorderLayout.SOUTH);

        refreshUI();
    }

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
        JLabel muteTitle = new JLabel("Silenciar avisos:");
        muteTitle.setForeground(TEXT_MUTED);
        muteTitle.setFont(new Font("SansSerif", Font.PLAIN, 11));
        right.add(muteTitle);

        for (PetManager.EggSpec egg : safeEggSpecs()) {
            JCheckBox cb = new JCheckBox(shortEggName(egg.getDisplayName()));
            cb.setOpaque(false);
            cb.setForeground(TEXT_MUTED);
            cb.setFont(new Font("SansSerif", Font.PLAIN, 11));
            cb.setFocusPainted(false);
            muteBoxes.put(egg.getId(), cb);
            right.add(cb);
        }

        bar.add(left, BorderLayout.WEST);
        bar.add(right, BorderLayout.EAST);
        return bar;
    }

    private Component buildCenterSplit() {
        JPanel main = new JPanel(new BorderLayout(10, 10));
        main.setOpaque(false);
        main.add(buildEggsSection(), BorderLayout.NORTH);

        JPanel lower = new JPanel(new GridLayout(1, 2, 12, 0));
        lower.setOpaque(false);
        lower.add(buildCollectionSection());
        lower.add(buildRightColumn());

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT);
        split.setOpaque(false);
        split.setBorder(null);
        split.setDividerSize(6);
        split.setResizeWeight(0.36);
        split.setTopComponent(buildEggsSection());
        split.setBottomComponent(lower);
        return split;
    }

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

    private JPanel buildRarityLegendPanel() {
        rarityLegendPanel.removeAll();
        rarityLegendPanel.setLayout(new BoxLayout(rarityLegendPanel, BoxLayout.Y_AXIS));
        rarityLegendPanel.setBackground(CARD_BG);
        rarityLegendPanel.setPreferredSize(new Dimension(205, 130));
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
                { "Épico", "Mais raro" },
                { "Lendário", "Topo da área" }
        };
        for (String[] r : rows) {
            JPanel row = new JPanel(new BorderLayout(6, 0));
            row.setOpaque(false);
            JLabel dot = new JLabel("● " + r[0]);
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

        JLabel tip = new JLabel("<html><span style='color:#B0A8CE;font-size:10px;'>Bônus de equipe têm limite para manter o ritmo do jogo.</span></html>");
        rarityLegendPanel.add(Box.createVerticalGlue());
        rarityLegendPanel.add(tip);
        return rarityLegendPanel;
    }

    private void rebuildEggsGrid() {
        eggsGrid.removeAll();
        List<PetManager.EggSpec> eggs = safeEggSpecs();
        if (eggs.isEmpty()) {
            JLabel empty = new JLabel("Nenhum ovo disponível.", SwingConstants.CENTER);
            empty.setForeground(TEXT_MUTED);
            eggsGrid.add(empty);
            return;
        }

        long coins = currentCoins();
        for (PetManager.EggSpec egg : eggs) {
            JPanel card = new JPanel(new BorderLayout(6, 6));
            card.setBackground(CARD_BG);
            card.setBorder(BorderFactory.createCompoundBorder(
                    new LineBorder(BORDER_SUBTLE, 1, true),
                    new EmptyBorder(8, 10, 8, 10)
            ));

            JPanel top = new JPanel(new BorderLayout(6, 0));
            top.setOpaque(false);

            JLabel art = new JLabel(buildPlaceholderIcon("egg_" + egg.getId(), "OVO", ACCENT_GOLD, 0, false, 44));
            JPanel info = new JPanel();
            info.setOpaque(false);
            info.setLayout(new BoxLayout(info, BoxLayout.Y_AXIS));

            JLabel name = new JLabel(egg.getDisplayName());
            name.setForeground(TEXT_MAIN);
            name.setFont(new Font("SansSerif", Font.BOLD, 13));

            JLabel chances = new JLabel("<html><span style='color:#B0A8CE;font-size:10px;'>" + formatEggRates(egg) + "</span></html>");
            info.add(name);
            info.add(chances);

            top.add(art, BorderLayout.WEST);
            top.add(info, BorderLayout.CENTER);
            card.add(top, BorderLayout.CENTER);

            JButton openBtn = new JButton("Abrir · " + formatNum(egg.getCost()));
            openBtn.setBackground(ACCENT_PURPLE);
            openBtn.setForeground(Color.WHITE);
            openBtn.setFocusPainted(false);
            openBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            openBtn.setEnabled(coins >= egg.getCost());
            openBtn.addActionListener(e -> handleHatch(egg));
            card.add(openBtn, BorderLayout.SOUTH);

            eggsGrid.add(card);
        }
    }

    private JPanel buildCollectionSection() {
        JPanel section = new JPanel(new BorderLayout(8, 8));
        section.setBackground(PANEL_BG);
        section.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(BORDER_SUBTLE, 1, true),
                new EmptyBorder(10, 12, 10, 12)
        ));

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        JLabel title = new JLabel("Sua Coleção");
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
                { "EPIC", "Épico" },
                { "LEGENDARY", "Lendário" }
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
            btn.addActionListener(e -> {
                selectedRarityFilter = f[0];
                refreshUI();
            });
            filters.add(btn);
        }
        section.add(filters, BorderLayout.SOUTH);

        return section;
    }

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
        JLabel eqRule = new JLabel("Máx. 2 slots · 1 por espécie");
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

        JLabel detTitle = new JLabel("Detalhes do Pet");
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

        equipSelectedBtn.setBackground(ACCENT_PURPLE);
        equipSelectedBtn.setForeground(Color.WHITE);
        equipSelectedBtn.setFocusPainted(false);
        equipSelectedBtn.addActionListener(e -> handleEquipSelected());

        forgeSelectedBtn.setBackground(CARD_BG);
        forgeSelectedBtn.setForeground(ACCENT_GOLD);
        forgeSelectedBtn.setFocusPainted(false);
        forgeSelectedBtn.addActionListener(e -> handleForge());

        actions.add(forgeSelectedBtn);
        actions.add(equipSelectedBtn);
        detailSection.add(actions, BorderLayout.SOUTH);

        col.add(equippedSection, BorderLayout.NORTH);
        col.add(detailSection, BorderLayout.CENTER);
        return col;
    }

    private JPanel buildBottomLog() {
        JPanel bottom = new JPanel(new BorderLayout(6, 4));
        bottom.setBackground(PANEL_BG);
        bottom.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(BORDER_SUBTLE, 1, true),
                new EmptyBorder(6, 10, 6, 10)
        ));

        JLabel title = new JLabel("Registro de choco / forja");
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
        scroll.setPreferredSize(new Dimension(0, 74));
        scroll.setBorder(null);
        bottom.add(scroll, BorderLayout.CENTER);
        return bottom;
    }

    public void refreshUI() {
        long coins = currentCoins();
        coinsLabel.setText("Moedas: " + formatNum(coins));

        int pity = safeIntCall(petManager, "getSecretPityCount", 0);
        pityLabel.setText("Pity Secreto: " + pity + "/250");

        Map<String, Double> stats = safeStatsMap();
        double dpsPct = stats.getOrDefault("dps_pct", 0.0);
        double critPct = stats.getOrDefault("crit_pct", 0.0);
        buffsSummaryLabel.setText(String.format(Locale.US, "Buffs: +%.1f%% DPS · +%.1f%% Crítico", dpsPct, critPct));

        rebuildEggsGrid();
        rebuildSlotsPanel();
        rebuildCollectionGrid();
        refreshDetailsPanel();
    }

    private void rebuildSlotsPanel() {
        slotsPanel.removeAll();
        List<String> equippedIds = safeEquippedIds();

        for (int i = 0; i < MAX_EQUIP_SLOTS; i++) {
            JPanel slotCard = new JPanel(new BorderLayout(4, 4));
            slotCard.setBackground(CARD_BG);
            slotCard.setBorder(BorderFactory.createCompoundBorder(
                    new LineBorder(BORDER_SUBTLE, 1, true),
                    new EmptyBorder(8, 8, 8, 8)
            ));

            JLabel header = new JLabel("Slot " + (i + 1));
            header.setForeground(TEXT_MUTED);
            header.setFont(new Font("SansSerif", Font.BOLD, 11));
            slotCard.add(header, BorderLayout.NORTH);

            if (i < equippedIds.size()) {
                String petId = equippedIds.get(i);
                PetMeta meta = findPetMeta(petId);
                JLabel icon = new JLabel(buildPlaceholderIcon(petId, initials(meta.name), rarityColor(meta.rarity), meta.forgeLevel, false, 52));
                icon.setHorizontalAlignment(SwingConstants.CENTER);

                JLabel name = new JLabel(meta.name + (meta.forgeLevel > 0 ? " +" + meta.forgeLevel : ""), SwingConstants.CENTER);
                name.setForeground(TEXT_MAIN);
                name.setFont(new Font("SansSerif", Font.BOLD, 12));

                JButton removeBtn = new JButton("Remover");
                removeBtn.setFont(new Font("SansSerif", Font.PLAIN, 11));
                removeBtn.setFocusPainted(false);
                removeBtn.addActionListener(e -> {
                    invokeVoid(petManager, "unequipPet", petId);
                    appendLog("Removeu " + meta.name + " da equipe.");
                    notifyStateChanged();
                });

                slotCard.add(icon, BorderLayout.CENTER);
                JPanel foot = new JPanel(new BorderLayout(0, 4));
                foot.setOpaque(false);
                foot.add(name, BorderLayout.NORTH);
                foot.add(removeBtn, BorderLayout.SOUTH);
                slotCard.add(foot, BorderLayout.SOUTH);
            } else {
                JLabel empty = new JLabel("<html><center><span style='color:#B0A8CE;'>Livre</span><br><span style='font-size:10px;color:#8E85B3;'>Selecione um pet</span></center></html>", SwingConstants.CENTER);
                slotCard.add(empty, BorderLayout.CENTER);
            }

            slotsPanel.add(slotCard);
        }
    }

    private void rebuildCollectionGrid() {
        collectionGrid.removeAll();
        List<PetMeta> allPets = loadAllPetMeta();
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

            JLabel art = new JLabel(buildPlaceholderIcon(pet.id, initials(pet.name), rarityColor(pet.rarity), pet.forgeLevel, locked, 48));
            art.setHorizontalAlignment(SwingConstants.CENTER);

            String labelText = locked ? "???" : pet.name + (pet.forgeLevel > 0 ? " +" + pet.forgeLevel : "");
            JLabel lbl = new JLabel(labelText, SwingConstants.CENTER);
            lbl.setForeground(locked ? TEXT_MUTED : TEXT_MAIN);
            lbl.setFont(new Font("SansSerif", Font.PLAIN, 10));

            tile.add(art, BorderLayout.CENTER);
            tile.add(lbl, BorderLayout.SOUTH);

            tile.addMouseListener(new java.awt.event.MouseAdapter() {
                @Override
                public void mouseClicked(java.awt.event.MouseEvent e) {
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

        collectionCountLabel.setText("Total: " + unlocked + " / " + allPets.size());
    }

    private void refreshDetailsPanel() {
        PetMeta pet = selectedPetId != null ? findPetMeta(selectedPetId) : null;
        if (pet == null) {
            detailArtLabel.setIcon(buildPlaceholderIcon("none", "?", BORDER_SUBTLE, 0, true, 64));
            detailNameLabel.setText("Selecione um pet");
            detailRarityLabel.setText("-");
            detailDescLabel.setText("Clique em um pet da coleção para equipar ou forjar.");
            equipSelectedBtn.setEnabled(false);
            forgeSelectedBtn.setEnabled(false);
            return;
        }

        boolean locked = pet.ownedCount <= 0;
        detailArtLabel.setIcon(buildPlaceholderIcon(pet.id, initials(pet.name), rarityColor(pet.rarity), pet.forgeLevel, locked, 64));
        detailNameLabel.setText(pet.name + (pet.forgeLevel > 0 ? " +" + pet.forgeLevel : "") + " (x" + pet.ownedCount + ")");
        detailRarityLabel.setText(rarityLabelPt(pet.rarity));
        detailRarityLabel.setForeground(rarityColor(pet.rarity));
        detailDescLabel.setText("<html><span style='color:#B0A8CE;'>" + escapeHtml(pet.description) + "</span></html>");

        equipSelectedBtn.setEnabled(!locked);
        forgeSelectedBtn.setEnabled(pet.ownedCount >= 3);
        forgeSelectedBtn.setText("Forjar (3x)");
    }

    private void handleHatch(PetManager.EggSpec egg) {
        if (hatchCallback == null) {
            return;
        }
        PetManager.HatchResult result = invokeHatch(egg);
        if (result == null) {
            return;
        }
        if (!hatchCallback.onHatch(egg, result)) {
            appendLog("Moedas insuficientes para " + egg.getDisplayName() + ".");
            return;
        }
        selectedPetId = extractHatchedPetId(result);
        JCheckBox mute = muteBoxes.get(egg.getId());
        if (mute == null || !mute.isSelected()) {
            appendLog("Abriu " + egg.getDisplayName() + " -> " + formatHatchResult(result));
        }
        notifyStateChanged();
    }

    private void handleEquipSelected() {
        if (selectedPetId == null) {
            return;
        }
        boolean ok = safeBoolCall(petManager, "equipPet", selectedPetId);
        if (!ok) {
            appendLog("Não foi possível equipar (limite de 2 slots ou espécie já equipada).");
            return;
        }
        appendLog("Equipou " + findPetMeta(selectedPetId).name + ".");
        notifyStateChanged();
    }

    private void handleForge() {
        Object forgeRes = invokeForge();
        if (forgeRes != null) {
            appendLog("Forja concluída: " + forgeRes);
        } else {
            appendLog("Forja executada.");
        }
        notifyStateChanged();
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

    // Gancho futuro para PNGs de pixel art em assets/pets/<id>.png (fallback em Graphics2D)
    private ImageIcon buildPlaceholderIcon(String id, String tag, Color accent, int forgeLevel, boolean locked, int size) {
        String key = id + "|" + tag + "|" + accent.getRGB() + "|" + forgeLevel + "|" + locked + "|" + size;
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

            g2.setFont(new Font("SansSerif", Font.BOLD, Math.max(11, size / 3)));
            FontMetrics fm = g2.getFontMetrics();
            String text = locked ? "🔒" : tag;
            int tx = (size - fm.stringWidth(text)) / 2;
            int ty = (size + fm.getAscent() - fm.getDescent()) / 2;
            g2.setColor(TEXT_MAIN);
            g2.drawString(text, tx, ty);
        }

        if (locked && drewPng) {
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.65f));
            g2.setColor(Color.BLACK);
            g2.fillRoundRect(1, 1, size - 2, size - 2, 12, 12);
            g2.setComposite(AlphaComposite.SrcOver);
        }

        if (forgeLevel > 0) {
            String badge = "+" + forgeLevel;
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

    private long currentCoins() {
        return coinSupplier != null ? coinSupplier.getAsLong() : 0L;
    }

    private List<PetManager.EggSpec> safeEggSpecs() {
        Object res = invoke(petManager, "getEggSpecs");
        if (res instanceof List<?>) {
            List<PetManager.EggSpec> out = new ArrayList<>();
            for (Object o : (List<?>) res) {
                if (o instanceof PetManager.EggSpec) {
                    out.add((PetManager.EggSpec) o);
                }
            }
            return out;
        }
        return Collections.emptyList();
    }

    @SuppressWarnings("unchecked")
    private Map<String, Double> safeStatsMap() {
        Object res = invoke(petManager, "computeCappedStatTotals");
        if (res instanceof Map<?, ?>) {
            Map<String, Double> out = new LinkedHashMap<>();
            for (Map.Entry<?, ?> e : ((Map<?, ?>) res).entrySet()) {
                if (e.getKey() != null && e.getValue() instanceof Number) {
                    out.put(String.valueOf(e.getKey()), ((Number) e.getValue()).doubleValue());
                }
            }
            return out;
        }
        return Collections.emptyMap();
    }

    private List<String> safeEquippedIds() {
        Object res = invoke(petManager, "getEquippedPetIds");
        if (res instanceof Collection<?>) {
            List<String> out = new ArrayList<>();
            for (Object o : (Collection<?>) res) {
                if (o != null) {
                    out.add(String.valueOf(o));
                }
            }
            return out;
        }
        return Collections.emptyList();
    }

    private PetManager.HatchResult invokeHatch(PetManager.EggSpec egg) {
        Object res = invoke(petManager, "openEgg", egg.getId());
        return res instanceof PetManager.HatchResult ? (PetManager.HatchResult) res : null;
    }

    private Object invokeForge() {
        Object res = invoke(petManager, "forgePets");
        if (res == null) {
            res = invoke(petManager, "forgeEquippedOrOwned");
        }
        return res;
    }

    private String extractHatchedPetId(PetManager.HatchResult result) {
        for (String name : new String[] { "petId", "getPetId" }) {
            Object v = invoke(result, name);
            if (v != null) {
                return String.valueOf(v);
            }
        }
        return selectedPetId;
    }

    private String formatHatchResult(PetManager.HatchResult result) {
        Object petName = invoke(result, "petName");
        if (petName == null) {
            petName = invoke(result, "getPetName");
        }
        return petName != null ? String.valueOf(petName) : String.valueOf(result);
    }

    private String formatEggRates(PetManager.EggSpec egg) {
        Object rates = invoke(egg, "rarityRates");
        if (rates == null) {
            rates = invoke(egg, "getRarityRates");
        }
        if (rates instanceof Map<?, ?>) {
            List<String> parts = new ArrayList<>();
            for (Map.Entry<?, ?> e : ((Map<?, ?>) rates).entrySet()) {
                if (e.getValue() instanceof Number) {
                    double pct = ((Number) e.getValue()).doubleValue() * 100.0;
                    parts.add(String.format(Locale.US, "%s %.1f%%", rarityLabelPt(String.valueOf(e.getKey())), pct));
                }
            }
            if (!parts.isEmpty()) {
                return String.join(" · ", parts);
            }
        }
        return "Comum · Raro · Épico · Lendário";
    }

    private List<PetMeta> loadAllPetMeta() {
        Object defs = invoke(petManager, "getCatalog");
        if (defs == null) {
            defs = invoke(petManager, "getAllPets");
        }
        List<PetMeta> list = new ArrayList<>();
        if (defs instanceof Collection<?>) {
            for (Object d : (Collection<?>) defs) {
                String id = str(firstInvoke(d, "id", "getId"), "pet");
                String name = str(firstInvoke(d, "displayName", "getDisplayName", "name", "getName"), id);
                String rarity = str(firstInvoke(d, "rarity", "getRarity"), "COMMON");
                String desc = str(firstInvoke(d, "description", "getDescription"), "Pet da Área 3.");
                int owned = safeIntCall(petManager, "getPetCount", 0, id);
                int forge = safeIntCall(petManager, "getForgeLevel", 0, id);
                list.add(new PetMeta(id, name, rarity, desc, owned, forge));
            }
        }
        return list;
    }

    private PetMeta findPetMeta(String id) {
        for (PetMeta m : loadAllPetMeta()) {
            if (m.id.equals(id)) {
                return m;
            }
        }
        return new PetMeta(id, id, "COMMON", "", 0, 0);
    }

    private boolean matchesRarityFilter(String rarity) {
        if ("ALL".equals(selectedRarityFilter)) {
            return true;
        }
        return rarity != null && rarity.toUpperCase(Locale.ROOT).contains(selectedRarityFilter);
    }

    private static String rarityLabelPt(String r) {
        if (r == null) return "Comum";
        String u = r.toUpperCase(Locale.ROOT);
        if (u.contains("LEGEND")) return "Lendário";
        if (u.contains("EPIC")) return "Épico";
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
        if (name == null) return "Ovo";
        return name.replace("Ovo ", "");
    }

    private static String initials(String name) {
        if (name == null || name.isBlank()) return "P";
        String[] parts = name.trim().split("\\s+");
        if (parts.length == 1) {
            return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase(Locale.ROOT);
        }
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

    private static Object firstInvoke(Object target, String... names) {
        for (String n : names) {
            Object v = invoke(target, n);
            if (v != null) return v;
        }
        return null;
    }

    private static Object invoke(Object target, String name, Object... args) {
        if (target == null) return null;
        try {
            for (Method m : target.getClass().getMethods()) {
                if (m.getName().equals(name) && m.getParameterCount() == args.length) {
                    return m.invoke(target, args);
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private static void invokeVoid(Object target, String name, Object... args) {
        invoke(target, name, args);
    }

    private static boolean safeBoolCall(Object target, String name, Object... args) {
        Object res = invoke(target, name, args);
        return res instanceof Boolean && (Boolean) res;
    }

    private static int safeIntCall(Object target, String name, int fallback, Object... args) {
        Object res = invoke(target, name, args);
        return res instanceof Number ? ((Number) res).intValue() : fallback;
    }

    private static final class PetMeta {
        final String id;
        final String name;
        final String rarity;
        final String description;
        final int ownedCount;
        final int forgeLevel;

        PetMeta(String id, String name, String rarity, String description, int ownedCount, int forgeLevel) {
            this.id = id;
            this.name = name;
            this.rarity = rarity;
            this.description = description;
            this.ownedCount = ownedCount;
            this.forgeLevel = forgeLevel;
        }
    }
}
'@

[System.IO.File]::WriteAllBytes($target, $utf8NoBom.GetBytes(($javaCode -replace "`r`n", "`n" -replace "`n", "`r`n")))
Write-Host "PetsPanel.java atualizado com o novo layout (2 slots + placeholders Graphics2D)." -ForegroundColor Green