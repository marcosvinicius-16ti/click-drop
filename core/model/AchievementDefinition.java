package core.model;

public class AchievementDefinition {
    public enum Type {
        FIXED,
        AREA_REACHED
    }

    private final String id;
    private final Type type;
    private final int areaOrder;
    private final String badge;
    private final String title;
    private final String description;
    private final double hitChanceBonus;
    private final long baseRewardBonus;

    public AchievementDefinition(
            String id,
            Type type,
            int areaOrder,
            String badge,
            String title,
            String description,
            double hitChanceBonus,
            long baseRewardBonus) {
        this.id = id;
        this.type = type;
        this.areaOrder = areaOrder;
        this.badge = badge;
        this.title = title;
        this.description = description;
        this.hitChanceBonus = hitChanceBonus;
        this.baseRewardBonus = baseRewardBonus;
    }

    public String getId() { return id; }
    public Type getType() { return type; }
    public int getAreaOrder() { return areaOrder; }
    public String getBadge() { return badge; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public double getHitChanceBonus() { return hitChanceBonus; }
    public long getBaseRewardBonus() { return baseRewardBonus; }

    public String getBuffSummary() {
        StringBuilder sb = new StringBuilder();
        if (hitChanceBonus > 0.0) {
            sb.append(String.format("+%.0f%% chance de acerto", hitChanceBonus * 100.0));
        }
        if (baseRewardBonus > 0L) {
            if (sb.length() > 0) sb.append(" | ");
            sb.append("+").append(baseRewardBonus).append(" moeda base/acerto");
        }
        return sb.length() > 0 ? sb.toString() : "Sem buff direto";
    }
}