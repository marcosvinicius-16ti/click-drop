package core.area3;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * DTO de persistencia do sistema de pets da Area 3.
 * Mantido separado do PetManager para facilitar serializacao/desserializacao
 * no save sem quebrar saves antigos (campos ausentes assumem padrao seguro).
 */
public class PetSaveData {
    // Mapa petId -> array de quantidades por tier de forja [0=+0, 1=+1, 2=+2, 3=+3].
    public Map<String, int[]> inventoryByTier = new HashMap<>();

    // Slots equipados (tamanho maximo definido em Area3Config.MAX_EQUIPPED_PETS = 2).
    public List<String> equippedPetIds = new ArrayList<>();

    // Tier de forja ativo de cada pet equipado (para exibir +0..+3 e calcular buffs).
    public Map<String, Integer> equippedTiers = new HashMap<>();

    // Controle individual de silencio da bolinha vermelha por tipo de ovo.
    public EnumMap<PetEggType, Boolean> mutedEggNotifications = new EnumMap<>(PetEggType.class);

    // Contador acumulado de Ovos Secretos abertos (usado no pity de 250).
    public int secretEggsOpened = 0;

    // Garante que a conquista do pity seja concedida apenas uma vez.
    public boolean secretPityAchievementUnlocked = false;
}