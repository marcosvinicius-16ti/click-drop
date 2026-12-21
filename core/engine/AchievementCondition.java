package core.engine;

import core.model.GameState;

@FunctionalInterface
public interface AchievementCondition {
    boolean isMet(GameState state);
}