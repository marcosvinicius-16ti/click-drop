package desktop.area3;

import core.area3.PetEggType;
import core.area3.PetManager;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.util.function.BooleanSupplier;
import java.util.function.LongSupplier;
import javax.swing.Icon;
import javax.swing.JOptionPane;
import javax.swing.JTabbedPane;

/**
 * Auxiliar de integracao da Aba Pets no JTabbedPane do SwingGame.
 * Centraliza:
 * - Bloqueio com pop-up antes do desbloqueio da Area 3.
 * - Bolinha vermelha de notificacao respeitando o mudo individual de cada ovo.
 */
public final class Area3IntegrationHelper {
    private Area3IntegrationHelper() {
    }

    public static void installPetsTabGuard(
            JTabbedPane tabs,
            int petsTabIndex,
            BooleanSupplier area3UnlockedSupplier,
            int[] lastValidTabHolder
    ) {
        tabs.addChangeListener(e -> {
            int selected = tabs.getSelectedIndex();
            if (selected == petsTabIndex && !area3UnlockedSupplier.getAsBoolean()) {
                int fallback = (lastValidTabHolder != null && lastValidTabHolder.length > 0)
                        ? lastValidTabHolder[0]
                        : 0;
                if (fallback == petsTabIndex) {
                    fallback = 0;
                }
                tabs.setSelectedIndex(fallback);
                JOptionPane.showMessageDialog(
                        tabs,
                        "A aba Pets será liberada ao desbloquear a Área 3.",
                        "Área 3 bloqueada",
                        JOptionPane.INFORMATION_MESSAGE
                );
                return;
            }
            if (selected >= 0 && selected != petsTabIndex && lastValidTabHolder != null && lastValidTabHolder.length > 0) {
                lastValidTabHolder[0] = selected;
            }
        });
    }

    public static void refreshPetsTabBadge(
            JTabbedPane tabs,
            int petsTabIndex,
            PetManager petManager,
            boolean area3Unlocked,
            LongSupplier coinsSupplier
    ) {
        if (petsTabIndex < 0 || petsTabIndex >= tabs.getTabCount()) return;
        boolean showDot = area3Unlocked && petManager.hasUnmutedAffordableEgg(coinsSupplier.getAsLong());
        tabs.setIconAt(petsTabIndex, showDot ? new NotificationDotIcon() : null);
    }

    private static final class NotificationDotIcon implements Icon {
        private static final int SIZE = 9;

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            g.setColor(new Color(220, 53, 69));
            g.fillOval(x, y + 2, SIZE, SIZE);
        }

        @Override
        public int getIconWidth() {
            return SIZE + 2;
        }

        @Override
        public int getIconHeight() {
            return SIZE + 4;
        }
    }

    public static String formatHatchSummary(PetEggType egg, PetManager.HatchResult result) {
        String base = egg.getLabel() + " -> " + result.pet().name() + " (" + result.pet().rarity() + ")";
        return result.pityTriggered() ? base + " [PITY 250!]" : base;
    }
}