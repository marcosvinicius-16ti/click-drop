package desktop;

import core.engine.GameEngine;
import core.model.ClickResult;
import core.model.GameState;
import core.model.TierDefinition;

import java.util.List;
import java.util.Scanner;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class ConsoleGame {
    private final GameEngine engine;
    private final Scanner scanner;
    private ScheduledExecutorService autoClickScheduler;

    public ConsoleGame(GameEngine engine) {
        this.engine = engine;
        this.scanner = new Scanner(System.in);
    }

    public void start() {
        System.out.println("=== CLICK DROP (v0.3) ===");
        System.out.println("ENTER = clicar | loja = ver tiers | stats = estatisticas | sair = encerrar");

        boolean running = true;
        try {
            while (running) {
                syncAutoClicker();

                String autoTag = engine.hasAutoClicker() ? " | MAO FANTASMA: ON" : "";
                String armedTag = engine.getState().isNextClickDoubleArmed() ? " | PROXIMO: 2x" : "";
                System.out.printf("%n[%s | Moedas: %d | Sorte: %s%s%s] > ",
                        engine.getCurrentAreaName(),
                        engine.getState().getCoins(),
                        engine.getLuckLabel(),
                        autoTag,
                        armedTag);

                String input = scanner.nextLine().trim().toLowerCase();

                if (input.isEmpty()) {
                    handleClick();
                } else if (input.equals("loja")) {
                    handleShop();
                } else if (input.equals("stats")) {
                    handleStats();
                } else if (input.equals("sair")) {
                    running = false;
                    System.out.println("Encerrando Click Drop...");
                } else {
                    System.out.println("Comando invalido. Use ENTER, 'loja', 'stats' ou 'sair'.");
                }
            }
        } finally {
            stopAutoClicker();
        }
    }

    private void syncAutoClicker() {
        if (!engine.hasAutoClicker()) {
            return;
        }
        if (autoClickScheduler != null && !autoClickScheduler.isShutdown()) {
            return;
        }
        int interval = Math.max(1, engine.getAutoClickIntervalSeconds());
        autoClickScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "ghost-hand-timer");
            t.setDaemon(true);
            return t;
        });
        autoClickScheduler.scheduleAtFixedRate(() -> {
            synchronized (engine) {
                ClickResult result = engine.tickAutoClick();
                if (result != null && result.isHit()) {
                    String tag = result.isDoubledByPreviousCrit() ? "CRIT 2x" : "AUTO";
                    System.out.printf("%n[Mao fantasma - %s] +%d moeda(s) (total: %d)",
                            tag, result.getCoinsGained(), result.getTotalCoinsAfter());
                }
            }
        }, interval, interval, TimeUnit.SECONDS);
    }

    private void stopAutoClicker() {
        if (autoClickScheduler != null) {
            autoClickScheduler.shutdownNow();
            autoClickScheduler = null;
        }
    }

    private void handleClick() {
        ClickResult result;
        synchronized (engine) {
            result = engine.click();
        }
        if (!result.isHit()) {
            System.out.println("Falhou! (+0 moedas)");
        } else if (result.isDoubledByPreviousCrit()) {
            System.out.printf("CRITICO DOBRADO! +%d moedas (total: %d)%n",
                    result.getCoinsGained(), result.getTotalCoinsAfter());
        } else {
            System.out.printf("Acertou! +%d moeda(s) (total: %d)%n",
                    result.getCoinsGained(), result.getTotalCoinsAfter());
        }

        if (result.isArmedNextClickDouble()) {
            System.out.println("Dedo de ouro ativou: proximo clique vai dobrar!");
        }
    }

    private void handleShop() {
        List<TierDefinition> tiers = engine.getCatalog();
        System.out.println("\n--- LOJA (" + engine.getCurrentAreaName() + ") ---");
        for (int i = 0; i < tiers.size(); i++) {
            TierDefinition tier = tiers.get(i);
            String status;
            if (engine.getState().hasTier(tier.getId())) {
                status = "[COMPRADO]";
            } else if (tier.getAreaOrder() > engine.getState().getUnlockedAreaOrder()) {
                status = "[BLOQUEADO]";
            } else {
                status = tier.getCost() + " moedas";
            }
            System.out.printf("%d. %s - %s%n   %s%n", i + 1, tier.getName(), status, tier.getDescription());
        }
        System.out.print("Digite o numero para comprar (ou ENTER para voltar): ");
        String choice = scanner.nextLine().trim();
        if (choice.isEmpty()) {
            return;
        }

        try {
            int index = Integer.parseInt(choice) - 1;
            if (index >= 0 && index < tiers.size()) {
                TierDefinition selected = tiers.get(index);
                boolean bought;
                synchronized (engine) {
                    bought = engine.buyTier(selected.getId());
                }
                if (bought) {
                    System.out.println("Comprado: " + selected.getName() + "!");
                    syncAutoClicker();
                } else if (engine.getState().hasTier(selected.getId())) {
                    System.out.println("Voce ja comprou esse tier.");
                } else if (selected.getAreaOrder() > engine.getState().getUnlockedAreaOrder()) {
                    System.out.println("Area ainda bloqueada.");
                } else {
                    System.out.println("Moedas insuficientes.");
                }
            } else {
                System.out.println("Numero invalido.");
            }
        } catch (NumberFormatException e) {
            System.out.println("Entrada invalida.");
        }
    }

    private void handleStats() {
        GameState s;
        synchronized (engine) {
            s = engine.getState();
        }
        double hitRate = s.getTotalClicks() > 0 ? (s.getTotalHits() * 100.0 / s.getTotalClicks()) : 0.0;

        System.out.println("\n--- ESTATISTICAS ---");
        System.out.printf("Area maxima liberada: %d | Sorte atual: %s%n",
                s.getUnlockedAreaOrder(), engine.getLuckLabel());
        System.out.printf("Moedas atuais: %d | Total ganho: %d | Total gasto: %d%n",
                s.getCoins(), s.getLifetimeCoinsEarned(), s.getTotalCoinsSpent());
        System.out.printf("Cliques: %d (manual: %d | auto: %d) | Acertos: %d (%.1f%%) | Falhas: %d | Criticos armados: %d%n",
                s.getTotalClicks(), s.getTotalManualClicks(), s.getTotalAutoClicks(),
                s.getTotalHits(), hitRate, s.getTotalMisses(), s.getTotalCrits());
        System.out.printf("Maior sequencia de acertos: %d | Maior sequencia de falhas: %d%n",
                s.getLongestHitStreak(), s.getLongestMissStreak());
        System.out.printf("Tiers comprados: %d%n", s.getPurchasedTiers().size());
    }
}
