package core.engine;

import core.model.ClickResult;
import core.model.GameState;
import core.model.TierDefinition;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public class GameEngine {
    private static final double INITIAL_HIT_CHANCE = 0.15;
    private static final long INITIAL_BASE_REWARD = 1;
    private static final int MAX_COIN_POWER_LEVEL = 3;
    private static final long[] COIN_POWER_COSTS = { 35L, 80L, 150L };
    private static final String AREA_1_ID = "area_1";
    private static final String AREA_1_NAME = "Sorte de principiante";

    private final GameState state;
    private final Random random;
    private final List<TierDefinition> catalog;

    public GameEngine() {
        this(new GameState(), new Random());
    }

    public GameEngine(GameState state, Random random) {
        this.state = state;
        this.random = random;
        this.catalog = buildInitialCatalog();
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

    public ClickResult click() {
        double hitChance = Math.min(1.0, getCurrentHitChance());
        return executeClick(false, hitChance);
    }

    public ClickResult tickAutoClick() {
        if (!hasAutoClicker()) {
            return null;
        }
        double hitChance = Math.min(1.0, getAutoClickHitChance());
        return executeClick(true, hitChance);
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
        }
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
        return chance;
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
        long total = INITIAL_BASE_REWARD + state.getCoinPowerLevel();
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

    public String getCurrentAreaName() {
        if (state.getUnlockedAreaOrder() <= 1) {
            return AREA_1_NAME;
        }
        return "Area " + state.getUnlockedAreaOrder();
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