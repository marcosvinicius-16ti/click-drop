package core.model;

public class ClickResult {
    private final boolean hit;
    private final boolean autoClick;
    private final boolean doubledByPreviousCrit;
    private final boolean armedNextClickDouble;
    private final long coinsGained;
    private final long totalCoinsAfter;

    public ClickResult(
            boolean hit,
            boolean autoClick,
            boolean doubledByPreviousCrit,
            boolean armedNextClickDouble,
            long coinsGained,
            long totalCoinsAfter) {
        this.hit = hit;
        this.autoClick = autoClick;
        this.doubledByPreviousCrit = doubledByPreviousCrit;
        this.armedNextClickDouble = armedNextClickDouble;
        this.coinsGained = coinsGained;
        this.totalCoinsAfter = totalCoinsAfter;
    }

    public boolean isHit() { return hit; }
    public boolean isAutoClick() { return autoClick; }
    public boolean isDoubledByPreviousCrit() { return doubledByPreviousCrit; }
    public boolean isArmedNextClickDouble() { return armedNextClickDouble; }
    public long getCoinsGained() { return coinsGained; }
    public long getTotalCoinsAfter() { return totalCoinsAfter; }
}
