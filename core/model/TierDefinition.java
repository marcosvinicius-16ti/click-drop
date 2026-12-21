package core.model;

public class TierDefinition {
    private final String id;
    private final String areaId;
    private final int areaOrder;
    private final String name;
    private final String description;
    private final long cost;
    private final double relativeLuckBonus;
    private final long baseRewardBonus;
    private final boolean unlocksCrit;
    private final double critChance;
    private final boolean unlocksAutoClicker;
    private final int autoClickIntervalSeconds;
    private final double autoClickHitChance;
    private final boolean unlocksNextArea;

    public TierDefinition(
            String id,
            String areaId,
            int areaOrder,
            String name,
            String description,
            long cost,
            double relativeLuckBonus,
            long baseRewardBonus,
            boolean unlocksCrit,
            double critChance,
            boolean unlocksAutoClicker,
            int autoClickIntervalSeconds,
            double autoClickHitChance,
            boolean unlocksNextArea) {
        this.id = id;
        this.areaId = areaId;
        this.areaOrder = areaOrder;
        this.name = name;
        this.description = description;
        this.cost = cost;
        this.relativeLuckBonus = relativeLuckBonus;
        this.baseRewardBonus = baseRewardBonus;
        this.unlocksCrit = unlocksCrit;
        this.critChance = critChance;
        this.unlocksAutoClicker = unlocksAutoClicker;
        this.autoClickIntervalSeconds = autoClickIntervalSeconds;
        this.autoClickHitChance = autoClickHitChance;
        this.unlocksNextArea = unlocksNextArea;
    }

    public String getId() { return id; }
    public String getAreaId() { return areaId; }
    public int getAreaOrder() { return areaOrder; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public long getCost() { return cost; }
    public double getRelativeLuckBonus() { return relativeLuckBonus; }
    public long getBaseRewardBonus() { return baseRewardBonus; }
    public boolean isUnlocksCrit() { return unlocksCrit; }
    public double getCritChance() { return critChance; }
    public boolean isUnlocksAutoClicker() { return unlocksAutoClicker; }
    public int getAutoClickIntervalSeconds() { return autoClickIntervalSeconds; }
    public double getAutoClickHitChance() { return autoClickHitChance; }
    public boolean isUnlocksNextArea() { return unlocksNextArea; }
}