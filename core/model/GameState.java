package core.model;

import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;

public class GameState {
    private long coins;
    private long lifetimeCoinsEarned;
    private long totalCoinsSpent;

    private long totalClicks;
    private long totalManualClicks;
    private long totalAutoClicks;
    private long totalHits;
    private long totalMisses;
    private long totalCrits;

    private int currentMissStreak;
    private int longestMissStreak;
    private int currentHitStreak;
    private int longestHitStreak;

    private boolean nextClickDoubleArmed;
    private boolean autoClick5xArmed;
    private int unlockedAreaOrder = 1;
    private int coinPowerLevel = 0;
    private int autoClickUpgradeLevel = 0;

    private final Set<String> purchasedTiers = new HashSet<>();
    private final Set<String> claimableAchievements = new LinkedHashSet<>();
    private final Set<String> claimedAchievements = new LinkedHashSet<>();

    public void recordHit(long coinsGained, boolean isCritical, boolean isAutoClick) {
        totalClicks++;
        if (isAutoClick) {
            totalAutoClicks++;
        } else {
            totalManualClicks++;
        }
        totalHits++;
        if (isCritical) {
            totalCrits++;
        }

        coins += coinsGained;
        lifetimeCoinsEarned += coinsGained;

        currentMissStreak = 0;
        currentHitStreak++;
        if (currentHitStreak > longestHitStreak) {
            longestHitStreak = currentHitStreak;
        }
    }

    public void recordMiss(boolean isAutoClick) {
        totalClicks++;
        if (isAutoClick) {
            totalAutoClicks++;
        } else {
            totalManualClicks++;
        }
        totalMisses++;

        currentHitStreak = 0;
        currentMissStreak++;
        if (currentMissStreak > longestMissStreak) {
            longestMissStreak = currentMissStreak;
        }
    }

    public void spendCoins(long amount) {
        coins -= amount;
        totalCoinsSpent += amount;
    }

    public void addTier(String tierId) {
        purchasedTiers.add(tierId);
    }

    public boolean hasTier(String tierId) {
        return purchasedTiers.contains(tierId);
    }

    public boolean markAchievementClaimable(String achievementId) {
        if (claimedAchievements.contains(achievementId)) {
            return false;
        }
        return claimableAchievements.add(achievementId);
    }

    public boolean isAchievementClaimable(String achievementId) {
        return claimableAchievements.contains(achievementId) && !claimedAchievements.contains(achievementId);
    }

    public boolean claimAchievement(String achievementId) {
        if (!claimableAchievements.contains(achievementId) || claimedAchievements.contains(achievementId)) {
            return false;
        }
        claimableAchievements.remove(achievementId);
        claimedAchievements.add(achievementId);
        return true;
    }

    public boolean isAchievementClaimed(String achievementId) {
        return claimedAchievements.contains(achievementId);
    }

    public boolean hasAchievement(String achievementId) {
        return isAchievementClaimed(achievementId);
    }

    public int getCoinPowerLevel() { return coinPowerLevel; }
    public void incrementCoinPowerLevel() { this.coinPowerLevel++; }

    public int getAutoClickUpgradeLevel() { return autoClickUpgradeLevel; }
    public void setAutoClickUpgradeLevel(int level) { this.autoClickUpgradeLevel = Math.max(0, Math.min(2, level)); }
    public void incrementAutoClickUpgradeLevel() { this.autoClickUpgradeLevel = Math.min(2, this.autoClickUpgradeLevel + 1); }

    public boolean isNextClickDoubleArmed() { return nextClickDoubleArmed; }
    public void setNextClickDoubleArmed(boolean armed) { this.nextClickDoubleArmed = armed; }
    public boolean isAutoClick5xArmed() { return autoClick5xArmed; }
    public void setAutoClick5xArmed(boolean armed) { this.autoClick5xArmed = armed; }
    public int getUnlockedAreaOrder() { return unlockedAreaOrder; }
    public void unlockNextArea() { this.unlockedAreaOrder++; }

    public long getCoins() { return coins; }
    public long getLifetimeCoinsEarned() { return lifetimeCoinsEarned; }
    public long getTotalCoinsSpent() { return totalCoinsSpent; }
    public long getTotalClicks() { return totalClicks; }
    public long getTotalManualClicks() { return totalManualClicks; }
    public long getTotalAutoClicks() { return totalAutoClicks; }
    public long getTotalHits() { return totalHits; }
    public long getTotalMisses() { return totalMisses; }
    public long getTotalCrits() { return totalCrits; }
    public int getCurrentMissStreak() { return currentMissStreak; }
    public int getLongestMissStreak() { return longestMissStreak; }
    public int getCurrentHitStreak() { return currentHitStreak; }
    public int getLongestHitStreak() { return longestHitStreak; }

    public Set<String> getPurchasedTiers() {
        return Collections.unmodifiableSet(purchasedTiers);
    }

    public Set<String> getClaimableAchievements() {
        return Collections.unmodifiableSet(claimableAchievements);
    }

    public Set<String> getClaimedAchievements() {
        return Collections.unmodifiableSet(claimedAchievements);
    }

    public Set<String> getUnlockedAchievements() {
        return getClaimedAchievements();
    }
}