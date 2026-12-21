package core.engine;

import core.model.AchievementDefinition;
import core.model.ClickResult;
import core.model.GameState;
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
    private static final int MAX_COIN_POWER_LEVEL = 3;
    private static final long[] COIN_POWER_COSTS = { 35L, 80L, 150L };
    private static final String AREA_1_ID = "area_1";

    private final GameState state;
    private final Random random;
    private final List<TierDefinition> catalog;
    private final Map<Integer, String> areaNames = new HashMap<>();
    private final List<AchievementDefinition> achievements = new ArrayList<>();
    private final List<AchievementDefinition> recentUnlocks = new ArrayList<>();

    public GameEngine() {
        this(new GameState(), new Random());
    }

    public GameEngine(GameState state, Random random) {
        this.state = state;
        this.random = random;
        areaNames.put(1, "Sorte de principiante");
        this.catalog = buildInitialCatalog();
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
        achievements.add(new AchievementDefinition(
                "streak_hit_5", AchievementDefinition.Type.FIXED, 1, "5x",
                "Mao quente",
                "Acerte 5 cliques seguidos.",
                0.05, 0));
        achievements.add(new AchievementDefinition(
                "streak_miss_10", AchievementDefinition.Type.FIXED, 1, "10!",
                "Paciencia de ferro",
                "Erre 10 cliques seguidos sem desistir.",
                0.02, 0));
        achievements.add(new AchievementDefinition(
                "first_crit", AchievementDefinition.Type.FIXED, 1, "2x",
                "Toque dourado",
                "Arme o seu primeiro critico com o Dedo de ouro.",
                0.02, 0));
        achievements.add(new AchievementDefinition(
                "buy_ghost_hand", AchievementDefinition.Type.FIXED, 1, "MF",
                "Parceria sobrenatural",
                "Desbloqueie a Mao fantasma.",
                0.02, 0));
        achievements.add(new AchievementDefinition(
                "coin_power_max_area1", AchievementDefinition.Type.FIXED, 1, "P3",
                "Braco forte",
                "Leve o Peso do clique ao nivel 3.",
                0.00, 1));
        ensureAreaAchievementExists(state.getUnlockedAreaOrder());
    }

    private void ensureAreaAchievementExists(int areaOrder) {
        if (areaOrder <= 1) {
            return;
        }
        String id = "area_reached_" + areaOrder;
        for (AchievementDefinition a : achievements) {
            if (a.getId().equals(id)) {
                return;
            }
        }
        String areaName = getAreaName(areaOrder);
        achievements.add(new AchievementDefinition(
                id,
                AchievementDefinition.Type.AREA_REACHED,
                areaOrder,
                "A" + areaOrder,
                "Chegou na area " + areaName,
                "Alcance a " + areaName + ".",
                0.03,
                0));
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
        if (state.getLongestHitStreak() >= 5) {
            unlockIfNeeded("streak_hit_5");
        }
        if (state.getLongestMissStreak() >= 10) {
            unlockIfNeeded("streak_miss_10");
        }
        if (state.getTotalCrits() >= 1) {
            unlockIfNeeded("first_crit");
        }
        if (state.hasTier("ghost_hand")) {
            unlockIfNeeded("buy_ghost_hand");
        }
        if (state.getCoinPowerLevel() >= MAX_COIN_POWER_LEVEL) {
            unlockIfNeeded("coin_power_max_area1");
        }
        for (int area = 2; area <= state.getUnlockedAreaOrder(); area++) {
            ensureAreaAchievementExists(area);
            unlockIfNeeded("area_reached_" + area);
        }
    }

    private void unlockIfNeeded(String achievementId) {
        if (state.unlockAchievement(achievementId)) {
            for (AchievementDefinition a : achievements) {
                if (a.getId().equals(achievementId)) {
                    recentUnlocks.add(a);
                    break;
                }
            }
        }
    }

    public List<AchievementDefinition> consumeRecentUnlocks() {
        if (recentUnlocks.isEmpty()) {
            return Collections.emptyList();
        }
        List<AchievementDefinition> copy = new ArrayList<>(recentUnlocks);
        recentUnlocks.clear();
        return copy;
    }

    public List<AchievementDefinition> getAchievements() {
        return Collections.unmodifiableList(achievements);
    }

    public boolean isAchievementUnlocked(String achievementId) {
        return state.hasAchievement(achievementId);
    }

    public double getAchievementHitChanceBonus() {
        double total = 0.0;
        for (AchievementDefinition a : achievements) {
            if (state.hasAchievement(a.getId())) {
                total += a.getHitChanceBonus();
            }
        }
        return total;
    }

    public long getAchievementBaseRewardBonus() {
        long total = 0L;
        for (AchievementDefinition a : achievements) {
            if (state.hasAchievement(a.getId())) {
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

    public int getAutoClickIntervalSeconds() {
        for (TierDefinition tier : catalog) {
            if (state.hasTier(tier.getId()) && tier.isUnlocksAutoClicker()) {
                return tier.getAutoClickIntervalSeconds();
            }
        }
        return 0;
    }

    public double getAutoClickHitChance() {
        for (TierDefinition tier : catalog) {
            if (state.hasTier(tier.getId()) && tier.isUnlocksAutoClicker()) {
                return tier.getAutoClickHitChance();
            }
        }
        return 0.0;
    }

    public int getCoinPowerLevel() { return state.getCoinPowerLevel(); }
    public int getMaxCoinPowerLevel() { return MAX_COIN_POWER_LEVEL; }
    public boolean isCoinPowerMaxed() { return state.getCoinPowerLevel() >= MAX_COIN_POWER_LEVEL; }

    public long getNextCoinPowerCost() {
        int lvl = state.getCoinPowerLevel();
        if (lvl < 0 || lvl >= COIN_POWER_COSTS.length) {
            return -1L;
        }
        return COIN_POWER_COSTS[lvl];
    }

    public boolean buyCoinPowerUpgrade() {
        if (isCoinPowerMaxed()) return false;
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
        if (state.getCoins() < tier.getCost()) return false;

        state.spendCoins(tier.getCost());
        state.addTier(tierId);

        if (tier.isUnlocksNextArea()) {
            state.unlockNextArea();
            ensureAreaAchievementExists(state.getUnlockedAreaOrder());
        }
        evaluateAchievements();
        return true;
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
        return Math.min(MAX_HIT_CHANCE, chance);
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
        return highest;
    }

    public String getAreaName(int areaOrder) {
        return areaNames.getOrDefault(areaOrder, "Area " + areaOrder);
    }

    public String getCurrentAreaName() {
        return getAreaName(state.getUnlockedAreaOrder());
    }
    public double getEstimatedDps() {
        if (!hasAutoClicker()) {
            return 0.0;
        }
        int interval = getAutoClickIntervalSeconds();
        if (interval <= 0) {
            return 0.0;
        }
        double autoChance = Math.min(MAX_HIT_CHANCE, getAutoClickHitChance());
        double expectedReward = getCurrentBaseReward() * (1.0 + getActiveCritChance());
        return (autoChance * expectedReward) / interval;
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