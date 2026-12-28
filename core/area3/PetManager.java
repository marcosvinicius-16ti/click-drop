package core.area3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;

/**
 * Gerencia o catalogo fixo de pets, sorteio de ovos, forja (+0 -> +3),
 * equipe de 2 slots (sem duplicatas) e calculo de buffs com teto de 50%.
 */
public class PetManager {
    // Pity garantido do Ovo Secreto: ao atingir 250 aberturas, dispara flag/conquista.
    public static final int SECRET_PITY_THRESHOLD = 250;

    // Catalogo deterministico: nomes, raridades e faixas de buff nao mudam entre runs.
    public static final List<PetDefinition> CATALOG = List.of(
            // Comuns: sem critico, sem loja e sem ganho extra direto de moedas.
            new PetDefinition("pedrinha", "Pedrinha", PetRarity.COMMON, "dps_pct", 3.0, 9.0, "streak_pct", 3.0, 8.0),
            new PetDefinition("toco", "Toco", PetRarity.COMMON, "dps_pct", 4.0, 10.0, "click_pct", 3.0, 8.0),
            new PetDefinition("brisa", "Brisa", PetRarity.COMMON, "streak_pct", 3.0, 8.0, "combo_retention_pct", 3.0, 8.0),
            new PetDefinition("faisca", "Faísca", PetRarity.COMMON, "click_pct", 4.0, 10.0, "dps_pct", 3.0, 9.0),

            // Raros: critico apenas no piso (11% no base) e sem outros itens de loja.
            new PetDefinition("lince_cinza", "Lince Cinza", PetRarity.RARE, "dps_pct", 11.0, 20.0, "crit_pct", 11.0, 18.0),
            new PetDefinition("coruja_ferro", "Coruja de Ferro", PetRarity.RARE, "streak_pct", 12.0, 21.0, "dps_pct", 11.0, 19.0),
            new PetDefinition("raposa_ambar", "Raposa Âmbar", PetRarity.RARE, "click_pct", 11.0, 20.0, "crit_pct", 11.0, 18.0),
            new PetDefinition("tartaruga_musgo", "Tartaruga Musgo", PetRarity.RARE, "dps_pct", 13.0, 23.0, "streak_pct", 11.0, 20.0),

            // Epicos: moeda base contida (1-3 no base) e ajustes de auto-click com piso seguro.
            new PetDefinition("hidra_cobre", "Hidra de Cobre", PetRarity.EPIC, "dps_pct", 18.0, 28.0, "base_coin_flat", 1.0, 3.0),
            new PetDefinition("espectro_veloz", "Espectro Veloz", PetRarity.EPIC, "auto_cooldown_sec", -0.15, -0.24, "crit_pct", 18.0, 28.0),
            new PetDefinition("golem_prismatico", "Golem Prismático", PetRarity.EPIC, "auto_hit_pct", 20.0, 30.0, "base_coin_flat", 1.0, 3.0),

            // Lendarios: teto mais alto da grade, ainda sujeitos ao clamp global de 50% nos stats %.
            new PetDefinition("soberano_critico", "Soberano do Crítico", PetRarity.LEGENDARY, "crit_pct", 26.0, 38.0, "base_coin_flat", 3.0, 5.0),
            new PetDefinition("imperador_fantasma", "Imperador Fantasma", PetRarity.LEGENDARY, "auto_cooldown_sec", -0.22, -0.35, "auto_hit_pct", 28.0, 38.0)
    );

    public record HatchResult(
            PetDefinition pet,
            int forgeTier,
            boolean pityTriggered,
            boolean secretPityAchievementUnlocked
    ) {}

    private final Random random;
    private final Map<String, int[]> inventoryByTier = new HashMap<>();
    private final List<String> equippedPetIds = new ArrayList<>(Area3Config.MAX_EQUIPPED_PETS);
    private final Map<String, Integer> equippedTiers = new HashMap<>();
    private final EnumMap<PetEggType, Boolean> mutedEggNotifications = new EnumMap<>(PetEggType.class);

    private int secretEggsOpened = 0;
    private boolean secretPityAchievementUnlocked = false;

    public PetManager() {
        this(new Random());
    }

    public PetManager(Random random) {
        this.random = Objects.requireNonNull(random, "random");
        resetState();
    }

    /** Reinicia inventario, slots (mantendo tamanho fixo com null), mudo e contadores de pity. */
    public void resetState() {
        inventoryByTier.clear();
        equippedPetIds.clear();
        equippedTiers.clear();
        mutedEggNotifications.clear();
        secretEggsOpened = 0;
        secretPityAchievementUnlocked = false;

        for (PetEggType egg : PetEggType.values()) {
            mutedEggNotifications.put(egg, false);
        }
        for (PetDefinition pet : CATALOG) {
            inventoryByTier.put(pet.id(), new int[Area3Config.MAX_FORGE_TIER + 1]);
        }
        // Preenche com null para evitar IndexOutOfBounds e permitir unequipSlot sem encolher a lista.
        for (int i = 0; i < Area3Config.MAX_EQUIPPED_PETS; i++) {
            equippedPetIds.add(null);
        }
    }

    public PetDefinition findDefinition(String petId) {
        if (petId == null) return null;
        for (PetDefinition def : CATALOG) {
            if (def.id().equals(petId)) {
                return def;
            }
        }
        return null;
    }

    public int getCount(String petId, int tier) {
        int[] tiers = inventoryByTier.get(petId);
        if (tiers == null || tier < 0 || tier > Area3Config.MAX_FORGE_TIER) {
            return 0;
        }
        return tiers[tier];
    }

    public void addPetCopy(String petId, int tier, int amount) {
        if (petId == null || amount <= 0) return;
        int[] tiers = inventoryByTier.computeIfAbsent(petId, k -> new int[Area3Config.MAX_FORGE_TIER + 1]);
        int t = Math.max(0, Math.min(Area3Config.MAX_FORGE_TIER, tier));
        tiers[t] += amount;
    }

    public boolean isEggNotificationMuted(PetEggType eggType) {
        return Boolean.TRUE.equals(mutedEggNotifications.get(eggType));
    }

    public void setEggNotificationMuted(PetEggType eggType, boolean muted) {
        if (eggType != null) {
            mutedEggNotifications.put(eggType, muted);
        }
    }

    /** Usado pela bolinha vermelha da aba Pets: ignora ovos silenciados pelo jogador. */
    public boolean hasUnmutedAffordableEgg(long coins) {
        for (PetEggType egg : PetEggType.values()) {
            if (!isEggNotificationMuted(egg) && coins >= egg.getCost()) {
                return true;
            }
        }
        return false;
    }

    public int getSecretEggsOpened() {
        return secretEggsOpened;
    }

    public boolean isSecretPityAchievementUnlocked() {
        return secretPityAchievementUnlocked;
    }

    /** Sorteia um pet do ovo escolhido e atualiza o contador/conquista do pity de 250. */
    public HatchResult hatchEgg(PetEggType eggType) {
        Objects.requireNonNull(eggType, "eggType");
        boolean pityTriggered = false;
        boolean achJustUnlocked = false;

        if (eggType == PetEggType.SECRET) {
            secretEggsOpened++;
            if (secretEggsOpened >= SECRET_PITY_THRESHOLD && !secretPityAchievementUnlocked) {
                secretPityAchievementUnlocked = true;
                pityTriggered = true;
                achJustUnlocked = true;
            }
        }

        PetRarity chosenRarity = rollRarity(eggType);
        List<PetDefinition> pool = petsForRarity(chosenRarity);
        if (pool.isEmpty()) {
            pool = petsForRarity(PetRarity.COMMON);
        }
        PetDefinition chosen = pool.get(random.nextInt(pool.size()));
        addPetCopy(chosen.id(), 0, 1);

        return new HatchResult(chosen, 0, pityTriggered, achJustUnlocked);
    }

    private PetRarity rollRarity(PetEggType egg) {
        double r = random.nextDouble();
        double c = egg.getCommonChance();
        double ra = c + egg.getRareChance();
        double ep = ra + egg.getEpicChance();
        double le = ep + egg.getLegendaryChance();
        if (r < c) return PetRarity.COMMON;
        if (r < ra) return PetRarity.RARE;
        if (r < ep) return PetRarity.EPIC;
        if (r < le) return PetRarity.LEGENDARY;
        return PetRarity.SECRET;
    }

    private List<PetDefinition> petsForRarity(PetRarity rarity) {
        List<PetDefinition> list = new ArrayList<>();
        for (PetDefinition def : CATALOG) {
            if (def.rarity() == rarity) {
                list.add(def);
            }
        }
        return list;
    }

    /** Regra de forja: +0->+1 (3), +1->+2 (4), +2->+3 (3). Retorna -1 no maximo (+3). */
    public int requiredCopiesForForge(int currentTier) {
        return switch (currentTier) {
            case 0 -> 3;
            case 1 -> 4;
            case 2 -> 3;
            default -> -1;
        };
    }

    public boolean canForge(String petId, int currentTier) {
        int required = requiredCopiesForForge(currentTier);
        if (required < 0) return false;
        return getCount(petId, currentTier) >= required;
    }

    public boolean forgeNextTier(String petId, int currentTier) {
        int required = requiredCopiesForForge(currentTier);
        if (required < 0 || !canForge(petId, currentTier)) {
            return false;
        }
        int[] tiers = inventoryByTier.get(petId);
        tiers[currentTier] -= required;
        tiers[currentTier + 1] += 1;
        return true;
    }

    /**
     * Equipa um pet no slot 0 ou 1.
     * Bloqueia duplicatas no outro slot e evita NPE quando o outro slot esta vazio (null).
     */
    public boolean equipPet(int slotIndex, String petId, int tier) {
        if (slotIndex < 0 || slotIndex >= Area3Config.MAX_EQUIPPED_PETS) {
            return false;
        }
        if (findDefinition(petId) == null || getCount(petId, tier) <= 0) {
            return false;
        }
        for (int i = 0; i < equippedPetIds.size(); i++) {
            if (i == slotIndex) continue;
            String otherId = equippedPetIds.get(i);
            if (petId.equals(otherId)) {
                return false;
            }
        }
        String previous = equippedPetIds.get(slotIndex);
        if (previous != null && !previous.equals(petId)) {
            equippedTiers.remove(previous);
        }
        equippedPetIds.set(slotIndex, petId);
        equippedTiers.put(petId, Math.max(0, Math.min(Area3Config.MAX_FORGE_TIER, tier)));
        return true;
    }

    public void unequipSlot(int slotIndex) {
        if (slotIndex >= 0 && slotIndex < equippedPetIds.size()) {
            String removed = equippedPetIds.set(slotIndex, null);
            if (removed != null) {
                equippedTiers.remove(removed);
            }
        }
    }

    public String getEquippedPetId(int slotIndex) {
        if (slotIndex < 0 || slotIndex >= equippedPetIds.size()) return null;
        return equippedPetIds.get(slotIndex);
    }

    public int getEquippedTier(int slotIndex) {
        String id = getEquippedPetId(slotIndex);
        if (id == null) return 0;
        return equippedTiers.getOrDefault(id, 0);
    }

    public List<String> getEquippedPetIds() {
        return Collections.unmodifiableList(equippedPetIds);
    }

    /**
     * Soma os buffs dos pets equipados e aplica clamp em Area3Config.MAX_STAT_CAP_PCT (50%)
     * para qualquer stat percentual (*_pct), evitando inflacao com 2 slots + forja.
     */
    public Map<String, Double> computeCappedStatTotals() {
        Map<String, Double> totals = new HashMap<>();
        for (int i = 0; i < equippedPetIds.size(); i++) {
            String petId = equippedPetIds.get(i);
            if (petId == null) continue;
            PetDefinition def = findDefinition(petId);
            if (def == null) continue;
            int tier = equippedTiers.getOrDefault(petId, 0);

            accumulateStat(totals, def.primaryStat(), def.valueForTier(true, tier));
            accumulateStat(totals, def.secondaryStat(), def.valueForTier(false, tier));
        }
        for (Map.Entry<String, Double> entry : totals.entrySet()) {
            if (entry.getKey().endsWith("_pct")) {
                entry.setValue(Math.min(Area3Config.MAX_STAT_CAP_PCT, entry.getValue()));
            }
        }
        return totals;
    }

    private void accumulateStat(Map<String, Double> totals, String stat, double value) {
        totals.merge(stat, value, Double::sum);
    }

    public PetSaveData exportSaveData() {
        PetSaveData data = new PetSaveData();
        for (Map.Entry<String, int[]> entry : inventoryByTier.entrySet()) {
            data.inventoryByTier.put(entry.getKey(), entry.getValue().clone());
        }
        data.equippedPetIds.addAll(equippedPetIds);
        data.equippedTiers.putAll(equippedTiers);
        data.mutedEggNotifications.putAll(mutedEggNotifications);
        data.secretEggsOpened = secretEggsOpened;
        data.secretPityAchievementUnlocked = secretPityAchievementUnlocked;
        return data;
    }

    public void importSaveData(PetSaveData data) {
        resetState();
        if (data == null) return;

        if (data.inventoryByTier != null) {
            for (Map.Entry<String, int[]> entry : data.inventoryByTier.entrySet()) {
                if (findDefinition(entry.getKey()) == null || entry.getValue() == null) continue;
                int[] target = inventoryByTier.get(entry.getKey());
                int[] src = entry.getValue();
                for (int t = 0; t <= Area3Config.MAX_FORGE_TIER && t < src.length; t++) {
                    target[t] = Math.max(0, src[t]);
                }
            }
        }

        if (data.mutedEggNotifications != null) {
            for (PetEggType egg : PetEggType.values()) {
                Boolean muted = data.mutedEggNotifications.get(egg);
                if (muted != null) {
                    mutedEggNotifications.put(egg, muted);
                }
            }
        }

        secretEggsOpened = Math.max(0, data.secretEggsOpened);
        secretPityAchievementUnlocked = data.secretPityAchievementUnlocked;

        if (data.equippedPetIds != null) {
            for (int i = 0; i < Area3Config.MAX_EQUIPPED_PETS && i < data.equippedPetIds.size(); i++) {
                String petId = data.equippedPetIds.get(i);
                if (petId == null) continue;
                int tier = data.equippedTiers != null ? data.equippedTiers.getOrDefault(petId, 0) : 0;
                equipPet(i, petId, tier);
            }
        }
    }
}