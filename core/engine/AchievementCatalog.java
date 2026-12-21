package core.engine;

import core.model.AchievementDefinition;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AchievementCatalog {
    public static final class Entry {
        private final AchievementDefinition definition;
        private final AchievementCondition condition;

        public Entry(AchievementDefinition definition, AchievementCondition condition) {
            this.definition = definition;
            this.condition = condition;
        }

        public AchievementDefinition getDefinition() { return definition; }
        public AchievementCondition getCondition() { return condition; }
    }

    private final List<Entry> entries = new ArrayList<>();
    private final Map<String, Integer> indexById = new HashMap<>();

    public void register(AchievementDefinition definition, AchievementCondition condition) {
        if (definition == null || condition == null) {
            return;
        }
        Integer existing = indexById.get(definition.getId());
        Entry entry = new Entry(definition, condition);
        if (existing != null) {
            entries.set(existing, entry);
            return;
        }
        indexById.put(definition.getId(), entries.size());
        entries.add(entry);
    }

    public boolean containsId(String id) {
        return indexById.containsKey(id);
    }

    public List<Entry> getEntries() {
        return Collections.unmodifiableList(entries);
    }

    public List<AchievementDefinition> getDefinitions() {
        List<AchievementDefinition> defs = new ArrayList<>(entries.size());
        for (Entry entry : entries) {
            defs.add(entry.getDefinition());
        }
        return Collections.unmodifiableList(defs);
    }
}