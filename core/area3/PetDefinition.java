package core.area3;

public record PetDefinition(
        String id,
        String name,
        PetRarity rarity,
        String primaryStat,
        double basePrimaryValue,
        double maxPrimaryValue,
        String secondaryStat,
        double baseSecondaryValue,
        double maxSecondaryValue
) {
    public double valueForTier(boolean primary, int forgeTier) {
        int clampedTier = Math.max(0, Math.min(Area3Config.MAX_FORGE_TIER, forgeTier));
        double base = primary ? basePrimaryValue : baseSecondaryValue;
        double max = primary ? maxPrimaryValue : maxSecondaryValue;
        double t = clampedTier / (double) Area3Config.MAX_FORGE_TIER;
        double raw = base + (max - base) * t;
        String stat = primary ? primaryStat : secondaryStat;
        if (stat != null && stat.endsWith("_pct")) {
            return Math.min(Area3Config.MAX_STAT_CAP_PCT, raw);
        }
        return raw;
    }
}