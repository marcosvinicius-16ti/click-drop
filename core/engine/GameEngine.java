package core.engine;

import core.model.AchievementDefinition;
import core.model.ClickResult;
import core.model.GameState;
import core.area3.PetManager;
import core.model.TierDefinition;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public class GameEngine {
    private static final double INITIAL_HIT_CHANCE = 0.15;
    private static final double MAX_HIT_CHANCE = 0.95;
    private static final long INITIAL_BASE_REWARD = 1;
    private static final int MAX_COIN_POWER_LEVEL = 6;
    private static final long[] COIN_POWER_COSTS = { 35L, 80L, 150L, 510L, 1200L, 2100L };
    private static final long[] AUTO_CLICK_UPGRADE_COSTS = { 650L, 2500L };
    private static final String AREA_1_ID = "area_1";

    private final GameState state;
    private final Random random;
    private final AreaCatalog areaCatalog = new AreaCatalog();
    private final List<TierDefinition> catalog;
    private final Map<Integer, String> areaNames = new HashMap<>();
    private final Map<Integer, Double> areaHitChanceCaps = new HashMap<>();

    private final AchievementCatalog achievementCatalog = new AchievementCatalog();
    private final List<AchievementDefinition> recentClaimable = new ArrayList<>();
    private PetManager petManager = new PetManager();

    public GameEngine() {
        this(new GameState(), new Random());
    }

    public GameEngine(GameState state, Random random) {
        this.state = state;
        this.random = random;
        for (core.model.AreaDefinition area : areaCatalog.getAllAreas()) {
            areaNames.put(area.getOrder(), area.getName());
            areaHitChanceCaps.put(area.getOrder(), area.getHitChanceCap());
        }
        this.catalog = areaCatalog.getAllTiers();
        buildInitialAchievements();
        evaluateAchievements();
    }

    private List<TierDefinition> buildInitialCatalog() {
        List<TierDefinition> tiers = new ArrayList<>();
        tiers.add(new TierDefinition(
                "one_leaf_clover", AREA_1_ID, 1,
                "Trevo de uma folha",
                "Aumenta 10% da sua sorte atual.",
                20, 0.10, 0, false, 0.0, false, 0, 0.0, false));
        tiers.add(new TierDefinition(
                "lucky_click", AREA_1_ID, 1,
                "Clique da sorte",
                "Aumenta 15% da sua sorte atual.",
                60, 0.15, 0, false, 0.0, false, 0, 0.0, false));
        tiers.add(new TierDefinition(
                "golden_finger", AREA_1_ID, 1,
                "Dedo de ouro",
                "Aumenta 15% da sorte atual e desbloqueia critico: 20% de chance de dobrar o proximo clique.",
                100, 0.15, 0, true, 0.20, false, 0, 0.0, false));
        tiers.add(new TierDefinition(
                "ghost_hand", AREA_1_ID, 1,
                "Mao fantasma",
                "Clica automaticamente a cada 2 segundos com 65% de chance de acerto, podendo sofrer efeito do critico.",
                130, 0.0, 0, false, 0.0, true, 2, 0.65, false));
        tiers.add(new TierDefinition(
                "step_ahead", AREA_1_ID, 1,
                "Um passo a frente",
                "Aumenta 25% da sorte atual e desbloqueia a proxima area.",
                280, 0.25, 0, false, 0.0, false, 0, 0.0, true));
        return Collections.unmodifiableList(tiers);
    }

    private void buildInitialAchievements() {
        // Cliques totais (100 - 500 - 1000)
        achievementCatalog.register(
                new AchievementDefinition(
                        "clicks_100", AchievementDefinition.Type.FIXED, 1, "100",
                        "Primeiro centena",
                        "Alcance 100 cliques totais.",
                        0.01, 0),
                s -> s.getTotalClicks() >= 100);

        achievementCatalog.register(
                new AchievementDefinition(
                        "clicks_500", AchievementDefinition.Type.FIXED, 1, "500",
                        "Engrenagem girando",
                        "Alcance 500 cliques totais.",
                        0.02, 0),
                s -> s.getTotalClicks() >= 500);

        achievementCatalog.register(
                new AchievementDefinition(
                        "clicks_1000", AchievementDefinition.Type.FIXED, 1, "1K",
                        "Milhar de cliques",
                        "Alcance 1.000 cliques totais.",
                        0.00, 1),
                s -> s.getTotalClicks() >= 1000);

        // Moedas acumuladas
        achievementCatalog.register(
                new AchievementDefinition(
                        "coins_life_50", AchievementDefinition.Type.FIXED, 1, "50$",
                        "Bolso aquecido",
                        "Acumule 50 moedas no total.",
                        0.01, 0),
                s -> s.getLifetimeCoinsEarned() >= 50);

        achievementCatalog.register(
                new AchievementDefinition(
                        "coins_life_250", AchievementDefinition.Type.FIXED, 1, "250",
                        "Cofre cheio",
                        "Acumule 250 moedas no total.",
                        0.02, 0),
                s -> s.getLifetimeCoinsEarned() >= 250);

        achievementCatalog.register(
                new AchievementDefinition(
                        "coins_life_600", AchievementDefinition.Type.FIXED, 1, "600",
                        "Fortuna da area",
                        "Acumule 600 moedas no total.",
                        0.00, 1),
                s -> s.getLifetimeCoinsEarned() >= 600);

        // Sequencias de acertos e falhas
        achievementCatalog.register(
                new AchievementDefinition(
                        "streak_hit_3", AchievementDefinition.Type.FIXED, 1, "3x",
                        "Aquecendo o motor",
                        "Acerte 3 cliques seguidos.",
                        0.01, 0),
                s -> s.getLongestHitStreak() >= 3);

        achievementCatalog.register(
                new AchievementDefinition(
                        "streak_hit_5", AchievementDefinition.Type.FIXED, 1, "5x",
                        "Mao quente",
                        "Acerte 5 cliques seguidos.",
                        0.05, 0),
                s -> s.getLongestHitStreak() >= 5);

        achievementCatalog.register(
                new AchievementDefinition(
                        "streak_hit_8", AchievementDefinition.Type.FIXED, 1, "8x",
                        "Imparavel",
                        "Acerte 8 cliques seguidos.",
                        0.03, 0),
                s -> s.getLongestHitStreak() >= 8);

        achievementCatalog.register(
                new AchievementDefinition(
                        "streak_miss_5", AchievementDefinition.Type.FIXED, 1, "5!",
                        "Dia nublado",
                        "Erre 5 cliques seguidos.",
                        0.01, 0),
                s -> s.getLongestMissStreak() >= 5);

        achievementCatalog.register(
                new AchievementDefinition(
                        "streak_miss_10", AchievementDefinition.Type.FIXED, 1, "10!",
                        "Paciencia de ferro",
                        "Erre 10 cliques seguidos sem desistir.",
                        0.02, 0),
                s -> s.getLongestMissStreak() >= 10);

        achievementCatalog.register(
                new AchievementDefinition(
                        "streak_miss_20", AchievementDefinition.Type.FIXED, 1, "20!",
                        "Cego de sorte",
                        "Erre 20 cliques seguidos.",
                        0.03, 0),
                s -> s.getLongestMissStreak() >= 20);

        // Criticos e Mao fantasma
        achievementCatalog.register(
                new AchievementDefinition(
                        "first_crit", AchievementDefinition.Type.FIXED, 1, "2x",
                        "Toque dourado",
                        "Arme o seu primeiro critico com o Dedo de ouro.",
                        0.02, 0),
                s -> s.getTotalCrits() >= 1);

        achievementCatalog.register(
                new AchievementDefinition(
                        "crits_5", AchievementDefinition.Type.FIXED, 1, "5C",
                        "Colecionador de 2x",
                        "Arme 5 criticos no total.",
                        0.02, 0),
                s -> s.getTotalCrits() >= 5);

        achievementCatalog.register(
                new AchievementDefinition(
                        "buy_ghost_hand", AchievementDefinition.Type.FIXED, 1, "MF",
                        "Parceria sobrenatural",
                        "Desbloqueie a Mao fantasma.",
                        0.02, 0),
                s -> s.hasTier("ghost_hand"));

        achievementCatalog.register(
                new AchievementDefinition(
                        "auto_25", AchievementDefinition.Type.FIXED, 1, "25A",
                        "Sombra ativa",
                        "Some 25 cliques da Mao fantasma.",
                        0.02, 0),
                s -> s.getTotalAutoClicks() >= 25);

        achievementCatalog.register(
                new AchievementDefinition(
                        "auto_100", AchievementDefinition.Type.FIXED, 1, "100A",
                        "Legiao fantasma",
                        "Some 100 cliques da Mao fantasma.",
                        0.00, 1),
                s -> s.getTotalAutoClicks() >= 100);

        // Loja e Peso do clique
        achievementCatalog.register(
                new AchievementDefinition(
                        "first_tier", AchievementDefinition.Type.FIXED, 1, "T1",
                        "Primeira aposta",
                        "Compre 1 tier na loja.",
                        0.01, 0),
                s -> !s.getPurchasedTiers().isEmpty());

        achievementCatalog.register(
                new AchievementDefinition(
                        "area1_full_tiers", AchievementDefinition.Type.FIXED, 1, "ALL1",
                        "Mestre da area 1",
                        "Compre todos os tiers da Area 1.",
                        0.03, 0),
                s -> {
                    for (TierDefinition tier : catalog) {
                        if (tier.getAreaOrder() == 1 && !s.hasTier(tier.getId())) {
                            return false;
                        }
                    }
                    return true;
                });

        achievementCatalog.register(
                new AchievementDefinition(
                        "coin_power_1", AchievementDefinition.Type.FIXED, 1, "P1",
                        "Mao pesada",
                        "Suba o Peso do clique para o nivel 1.",
                        0.01, 0),
                s -> s.getCoinPowerLevel() >= 1);

        achievementCatalog.register(
                new AchievementDefinition(
                        "coin_power_max_area1", AchievementDefinition.Type.FIXED, 1, "P3",
                        "Braco forte",
                        "Leve o Peso do clique ao nivel 3.",
                        0.00, 1),
                s -> s.getCoinPowerLevel() >= MAX_COIN_POWER_LEVEL);

        ensureAreaAchievementsUpTo(state.getUnlockedAreaOrder());
    }

    public void registerAreaName(int areaOrder, String name) {
        if (areaOrder < 1 || name == null || name.isBlank()) {
            return;
        }
        areaNames.put(areaOrder, name.trim());
    }

    private void ensureAreaAchievementsUpTo(int maxAreaOrder) {
        for (int area = 2; area <= maxAreaOrder; area++) {
            String id = "area_reached_" + area;
            if (achievementCatalog.containsId(id)) {
                continue;
            }
            final int targetArea = area;
            String areaName = getAreaName(targetArea);
            achievementCatalog.register(
                    new AchievementDefinition(
                            id,
                            AchievementDefinition.Type.AREA_REACHED,
                            targetArea,
                            "A" + targetArea,
                            "Chegou na area " + areaName,
                            "Alcance a " + areaName + ".",
                            0.03,
                            0),
                    s -> s.getUnlockedAreaOrder() >= targetArea);
        }
    }

    public ClickResult click() {
        double hitChance = Math.min(MAX_HIT_CHANCE, getCurrentHitChance());
        ClickResult result = executeClick(false, hitChance);
        evaluateAchievements();
        return result;
    }

    public ClickResult tickAutoClick() {
        if (!hasAutoClicker()) {
            return null;
        }
        double hitChance = Math.min(MAX_HIT_CHANCE, getAutoClickHitChance());
        ClickResult result = executeClick(true, hitChance);
        evaluateAchievements();
        return result;
    }

    private ClickResult executeClick(boolean isAutoClick, double hitChance) {
        boolean doubledFromPrevious = state.isNextClickDoubleArmed();
        state.setNextClickDoubleArmed(false);

        boolean isHit = random.nextDouble() < hitChance;
        if (!isHit) {
            state.recordMiss(isAutoClick);
            return new ClickResult(false, isAutoClick, doubledFromPrevious, false, 0, state.getCoins());
        }

        long baseReward = getCurrentBaseReward();
        long gained = doubledFromPrevious ? baseReward * 2L : baseReward;
        if (isAutoClick && state.isAutoClick5xArmed()) {
            gained *= 5L;
            state.setAutoClick5xArmed(false);
        }
        if (isAutoClick && hasGhostPrince2() && random.nextDouble() < 0.25) {
            state.setAutoClick5xArmed(true);
        }

        boolean armedNext = false;
        double critChance = getActiveCritChance();
        if (critChance > 0.0 && random.nextDouble() < critChance) {
            state.setNextClickDoubleArmed(true);
            armedNext = true;
        }

        state.recordHit(gained, armedNext, isAutoClick);
        return new ClickResult(true, isAutoClick, doubledFromPrevious, armedNext, gained, state.getCoins());
    }

    private void evaluateAchievements() {
        ensureAreaAchievementsUpTo(state.getUnlockedAreaOrder());
        for (AchievementCatalog.Entry entry : achievementCatalog.getEntries()) {
            AchievementDefinition def = entry.getDefinition();
            String id = def.getId();
            if (!state.isAchievementClaimed(id)
                    && !state.isAchievementClaimable(id)
                    && entry.getCondition().isMet(state)) {
                if (state.markAchievementClaimable(id)) {
                    recentClaimable.add(def);
                }
            }
        }
    }

    public boolean claimAchievement(String achievementId) {
        if (achievementId == null) {
            return false;
        }
        boolean claimed = state.claimAchievement(achievementId);
        if (claimed) {
            evaluateAchievements();
        }
        return claimed;
    }

    public boolean isAchievementClaimable(String achievementId) {
        return state.isAchievementClaimable(achievementId);
    }

    public boolean isAchievementClaimed(String achievementId) {
        return state.isAchievementClaimed(achievementId);
    }

    public int getClaimableAchievementsCount() {
        return state.getClaimableAchievements().size();
    }

    public List<AchievementDefinition> consumeRecentClaimable() {
        if (recentClaimable.isEmpty()) {
            return Collections.emptyList();
        }
        List<AchievementDefinition> copy = new ArrayList<>(recentClaimable);
        recentClaimable.clear();
        return copy;
    }

    

    public List<AchievementDefinition> getAchievements() {
        return achievementCatalog.getDefinitions();
    }

    public boolean isAchievementUnlocked(String achievementId) {
        return state.hasAchievement(achievementId);
    }

    public double getAchievementHitChanceBonus() {
        double total = 0.0;
        for (AchievementDefinition a : achievementCatalog.getDefinitions()) {
            if (state.isAchievementClaimed(a.getId())) {
                total += a.getHitChanceBonus();
            }
        }
        return total;
    }

    public long getAchievementBaseRewardBonus() {
        long total = 0L;
        for (AchievementDefinition a : achievementCatalog.getDefinitions()) {
            if (state.isAchievementClaimed(a.getId())) {
                total += a.getBaseRewardBonus();
            }
        }
        return total;
    }

    public boolean hasAutoClicker() {
        for (TierDefinition tier : catalog) {
            if (state.hasTier(tier.getId()) && tier.isUnlocksAutoClicker()) {
                return true;
            }
        }
        return false;
    }

        public int getAutoClickIntervalMs() {
        int lvl = getAutoClickUpgradeLevel();
        if (lvl >= 2) return 550;
        if (lvl >= 1) return 900;
        if (state.hasTier("ghost_hand")) return 2000;
        return 0;
    }

    public int getAutoClickIntervalSeconds() {
        int ms = getAutoClickIntervalMs();
        return ms <= 0 ? 0 : Math.max(1, ms / 1000);
    }

    public double getAutoClickHitChance() {
        int lvl = getAutoClickUpgradeLevel();
        if (lvl >= 2) return 0.75;
        if (lvl >= 1) return 0.68;
        if (state.hasTier("ghost_hand")) return 0.65;
        return 0.0;
    }

    public int getAutoClickUpgradeLevel() {
        int lvl = state.getAutoClickUpgradeLevel();
        if (lvl < 2 && state.hasTier("ghost_prince_2")) lvl = 2;
        else if (lvl < 1 && state.hasTier("ghost_prince_1")) lvl = 1;
        return lvl;
    }

    public int getMaxAutoClickUpgradeLevel() {
        return 2;
    }

    public long getNextAutoClickUpgradeCost() {
        int lvl = getAutoClickUpgradeLevel();
        if (lvl < 0 || lvl >= AUTO_CLICK_UPGRADE_COSTS.length) return -1L;
        return AUTO_CLICK_UPGRADE_COSTS[lvl];
    }

    public boolean canUpgradeAutoClick() {
        return state.hasTier("ghost_hand") && getAutoClickUpgradeLevel() < getMaxAutoClickUpgradeLevel();
    }

    public boolean buyAutoClickUpgrade() {
        if (!canUpgradeAutoClick()) return false;
        long cost = getNextAutoClickUpgradeCost();
        if (cost < 0 || state.getCoins() < cost) return false;
        state.spendCoins(cost);
        int nextLvl = getAutoClickUpgradeLevel() + 1;
        state.setAutoClickUpgradeLevel(nextLvl);
        if (nextLvl >= 1) state.addTier("ghost_prince_1");
        if (nextLvl >= 2) state.addTier("ghost_prince_2");
        evaluateAchievements();
        return true;
    }

    public String getActiveAutoClickName() {
        int lvl = getAutoClickUpgradeLevel();
        if (lvl >= 2) return "Principe fantasma (Nv. 2)";
        if (lvl >= 1) return "Principe fantasma (Nv. 1)";
        if (state.hasTier("ghost_hand")) return "Mao fantasma";
        return "Nenhum";
    }

    public double getAutoClickIntervalSecondsPrecise() {
        return getAutoClickIntervalMs() / 1000.0;
    }
    public boolean hasGhostPrince2() {
        return getAutoClickUpgradeLevel() >= 2;
    }

    public int getCoinPowerLevel() { return state.getCoinPowerLevel(); }
    public int getMaxCoinPowerLevel() { return MAX_COIN_POWER_LEVEL; }
    public boolean isCoinPowerMaxed() { return state.getCoinPowerLevel() >= MAX_COIN_POWER_LEVEL; }
    public int getMaxCoinPowerLevelForUnlockedArea() {
        return state.getUnlockedAreaOrder() <= 1 ? Math.min(MAX_COIN_POWER_LEVEL, 3) : MAX_COIN_POWER_LEVEL;
    }

    public boolean isCoinPowerMaxedForArea() {
        return state.getCoinPowerLevel() >= getMaxCoinPowerLevelForUnlockedArea();
    }


    public long getNextCoinPowerCost() {
        int lvl = state.getCoinPowerLevel();
        if (lvl < 0 || lvl >= COIN_POWER_COSTS.length) {
            return -1L;
        }
        return COIN_POWER_COSTS[lvl];
    }

    public boolean buyCoinPowerUpgrade() {
        if (isCoinPowerMaxedForArea()) return false;
        long cost = getNextCoinPowerCost();
        if (cost < 0 || state.getCoins() < cost) return false;

        state.spendCoins(cost);
        state.incrementCoinPowerLevel();
        evaluateAchievements();
        return true;
    }

    public boolean buyTier(String tierId) {
        TierDefinition tier = findTierById(tierId);
        if (tier == null || state.hasTier(tierId)) return false;
        if (tier.getAreaOrder() > state.getUnlockedAreaOrder()) return false;
        if ("ghost_prince_1".equals(tierId)) return false;
        if ("ghost_prince_2".equals(tierId)) return false;
        if (state.getCoins() < tier.getCost()) return false;

        state.spendCoins(tier.getCost());
        state.addTier(tierId);

        if (tier.isUnlocksNextArea()) {
            state.unlockNextArea();
            ensureAreaAchievementsUpTo(state.getUnlockedAreaOrder());
        }
        evaluateAchievements();
        return true;
    }
    private double getAreaHitChanceCap() {
        return Math.min(MAX_HIT_CHANCE, areaHitChanceCaps.getOrDefault(state.getUnlockedAreaOrder(), MAX_HIT_CHANCE));
    }


    public double getCurrentHitChance() {
        double chance = INITIAL_HIT_CHANCE;
        for (TierDefinition tier : catalog) {
            if (state.hasTier(tier.getId()) && tier.getRelativeLuckBonus() > 0.0) {
                double percentPoints = chance * 100.0;
                double bonusPoints = Math.ceil(percentPoints * tier.getRelativeLuckBonus());
                chance = (percentPoints + bonusPoints) / 100.0;
            }
        }
        chance += getAchievementHitChanceBonus();
        return Math.min(getAreaHitChanceCap(), chance);
    }

    public String getLuckLabel() {
        double chance = getCurrentHitChance();
        if (chance < 0.30) return "Baixa";
        if (chance < 0.50) return "Razoavel";
        if (chance < 0.65) return "Normal";
        if (chance <= 0.80) return "Alta";
        return "Muito alta";
    }

    public long getCurrentBaseReward() {
        long total = INITIAL_BASE_REWARD + state.getCoinPowerLevel() + getAchievementBaseRewardBonus();
        for (TierDefinition tier : catalog) {
            if (state.hasTier(tier.getId())) {
                total += tier.getBaseRewardBonus();
            }
        }
        return total;
    }

    public double getActiveCritChance() {
        double highest = 0.0;
        for (TierDefinition tier : catalog) {
            if (state.hasTier(tier.getId()) && tier.isUnlocksCrit()) {
                highest = Math.max(highest, tier.getCritChance());
            }
        }
        if (state.hasTier("golden_rain")) {
            highest = Math.max(highest, 0.35);
        }
        return highest;
    }

    public PetManager getPetManager() {
        return petManager;
    }

    public void setPetManager(PetManager petManager) {
        this.petManager = (petManager != null) ? petManager : new PetManager();
    }

    public String getAreaName(int areaOrder) {
        return areaNames.getOrDefault(areaOrder, "Area " + areaOrder);
    }

    public String getCurrentAreaName() {
        return getAreaName(state.getUnlockedAreaOrder());
    }

    public double getEstimatedDps() {
        if (!hasAutoClicker()) return 0.0;
        int interval = getAutoClickIntervalSeconds();
        if (interval <= 0) return 0.0;
        double autoChance = Math.min(MAX_HIT_CHANCE, getAutoClickHitChance());
        double expectedReward = getCurrentBaseReward() * (1.0 + getActiveCritChance());
        double intervalSec = getAutoClickIntervalMs() / 1000.0;
        return intervalSec <= 0 ? 0.0 : (autoChance * expectedReward) / intervalSec;
    }

    public List<TierDefinition> getCatalog() { return catalog; }
    public GameState getState() { return state; }

    private TierDefinition findTierById(String tierId) {
        for (TierDefinition tier : catalog) {
            if (tier.getId().equals(tierId)) {
                return tier;
            }
        }
        return null;
    }
}