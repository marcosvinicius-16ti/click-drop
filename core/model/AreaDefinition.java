package core.model;

import java.util.Collections;
import java.util.List;

public class AreaDefinition {
    private final int order;
    private final String id;
    private final String name;
    private final double hitChanceCap;
    private final List<TierDefinition> tiers;

    public AreaDefinition(int order, String id, String name, double hitChanceCap, List<TierDefinition> tiers) {
        this.order = order;
        this.id = id;
        this.name = name;
        this.hitChanceCap = hitChanceCap;
        this.tiers = tiers == null ? Collections.emptyList() : Collections.unmodifiableList(tiers);
    }

    public int getOrder() { return order; }
    public String getId() { return id; }
    public String getName() { return name; }
    public double getHitChanceCap() { return hitChanceCap; }
    public List<TierDefinition> getTiers() { return tiers; }
}