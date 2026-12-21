package core.engine;

import core.model.AreaDefinition;
import core.model.TierDefinition;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public class AreaCatalog {
    public static final String AREA_1_ID = "area_1";
    public static final String AREA_2_ID = "area_2";

    private final Map<Integer, AreaDefinition> areas = new TreeMap<>();

    public AreaCatalog() {
        register(buildArea1());
        register(buildArea2());
    }

    public void register(AreaDefinition area) {
        if (area != null) {
            areas.put(area.getOrder(), area);
        }
    }

    public AreaDefinition getArea(int order) {
        return areas.get(order);
    }

    public List<AreaDefinition> getAllAreas() {
        return Collections.unmodifiableList(new ArrayList<>(areas.values()));
    }

    public List<TierDefinition> getAllTiers() {
        List<TierDefinition> all = new ArrayList<>();
        for (AreaDefinition area : areas.values()) {
            all.addAll(area.getTiers());
        }
        return Collections.unmodifiableList(all);
    }

    private AreaDefinition buildArea1() {
        List<TierDefinition> tiers = new ArrayList<>();
        tiers.add(new TierDefinition(
                "one_leaf_clover", AREA_1_ID, 1,
                "Trevo de uma folha",
                "Aumenta 10% da sua sorte atual.",
                20, 0.10, 0, false, 0.0, false, 0, 0.0, false));
        tiers.add(new TierDefinition(
                "lucky_click", AREA_1_ID, 1,
                "Clique da sorte",
                "Aumenta 15% da sua sorte atual.",
                60, 0.15, 0, false, 0.0, false, 0, 0.0, false));
        tiers.add(new TierDefinition(
                "golden_finger", AREA_1_ID, 1,
                "Dedo de ouro",
                "Aumenta 15% da sorte atual e desbloqueia critico: 20% de chance de dobrar o proximo clique.",
                100, 0.15, 0, true, 0.20, false, 0, 0.0, false));
        tiers.add(new TierDefinition(
                "ghost_hand", AREA_1_ID, 1,
                "Mao fantasma",
                "Clica automaticamente a cada 2 segundos com 65% de chance de acerto, podendo sofrer efeito do critico.",
                130, 0.0, 0, false, 0.0, true, 2, 0.65, false));
        tiers.add(new TierDefinition(
                "step_ahead", AREA_1_ID, 1,
                "Um passo a frente",
                "Aumenta 25% da sorte atual e desbloqueia a proxima area.",
                280, 0.25, 0, false, 0.0, false, 0, 0.0, true));
        return new AreaDefinition(1, AREA_1_ID, "Sorte de principiante", 0.45, tiers);
    }

    private AreaDefinition buildArea2() {
        List<TierDefinition> tiers = new ArrayList<>();
        tiers.add(new TierDefinition(
                "golden_clover", AREA_2_ID, 2,
                "Trevo dourado",
                "Aumenta 10% da sorte de clique.",
                720, 0.10, 0, false, 0.0, false, 0, 0.0, false));
        tiers.add(new TierDefinition(
                "lucky_screen", AREA_2_ID, 2,
                "Tela sortuda",
                "Aumenta 15% da sorte de clique.",
                1150, 0.15, 0, false, 0.0, false, 0, 0.0, false));
        tiers.add(new TierDefinition(
                "golden_rain", AREA_2_ID, 2,
                "Chuva de ouro",
                "Aumenta 15% da sorte e eleva a chance de critico para 35% (sem niveis adicionais).",
                1300, 0.15, 0, true, 0.35, false, 0, 0.0, false));
        tiers.add(new TierDefinition(
                "ghost_prince_1", AREA_2_ID, 2,
                "Principe fantasma (Nv. 1)",
                "Evolui o auto-click para 1.6s de intervalo mantendo 65% de chance de acerto.",
                650, 0.0, 0, false, 0.0, true, 2, 0.65, false));
        tiers.add(new TierDefinition(
                "ghost_prince_2", AREA_2_ID, 2,
                "Principe fantasma (Nv. 2)",
                "Reduz o auto-click para 1.3s, sobe o acerto para 70% e da 25% de chance do proximo auto dar 5x.",
                2500, 0.0, 0, false, 0.0, true, 1, 0.70, false));
        tiers.add(new TierDefinition(
                "area2_pets_gate", AREA_2_ID, 2,
                "Chamado dos Pets",
                "Com essa melhoria voce vai desbloquear \"Pets\". Alem disso, aumenta 20% da sorte.",
                4500, 0.20, 0, false, 0.0, false, 0, 0.0, true));
        return new AreaDefinition(2, AREA_2_ID, "Sentimento sortudo", 0.70, tiers);
    }
}