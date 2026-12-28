package core.area3;

public enum PetEggType {
    BASIC("Ovo Básico", Area3Config.BASIC_EGG_COST, 0.75, 0.21, 0.038, 0.002, 0.0),
    GOLDEN("Ovo Dourado", Area3Config.GOLDEN_EGG_COST, 0.35, 0.45, 0.17, 0.03, 0.0),
    SECRET("Ovo Secreto", Area3Config.SECRET_EGG_COST, 0.05, 0.30, 0.52, 0.12, 0.01);

    private final String label;
    private final long cost;
    private final double commonChance;
    private final double rareChance;
    private final double epicChance;
    private final double legendaryChance;
    private final double secretChance;

    PetEggType(
            String label,
            long cost,
            double commonChance,
            double rareChance,
            double epicChance,
            double legendaryChance,
            double secretChance
    ) {
        this.label = label;
        this.cost = cost;
        this.commonChance = commonChance;
        this.rareChance = rareChance;
        this.epicChance = epicChance;
        this.legendaryChance = legendaryChance;
        this.secretChance = secretChance;
    }

    public String getLabel() { return label; }
    public long getCost() { return cost; }
    public double getCommonChance() { return commonChance; }
    public double getRareChance() { return rareChance; }
    public double getEpicChance() { return epicChance; }
    public double getLegendaryChance() { return legendaryChance; }
    public double getSecretChance() { return secretChance; }
}