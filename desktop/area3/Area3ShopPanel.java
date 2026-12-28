package desktop.area3;

import java.awt.BorderLayout;
import java.awt.Font;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

/**
 * Painel de itens e melhorias exclusivas da Area 3 (separado da loja antiga
 * e separado da aba Pets para manter a navegacao limpa).
 */
public class Area3ShopPanel extends JPanel {
    public Area3ShopPanel() {
        super(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));

        JLabel title = new JLabel("Área 3 — Melhorias & Itens", SwingConstants.CENTER);
        title.setFont(title.getFont().deriveFont(Font.BOLD, 16f));
        add(title, BorderLayout.NORTH);

        JLabel info = new JLabel(
                "<html><center>Espaço reservado para melhorias da Área 3 (ex.: multiplicador de área e bônus de ciclo).<br>"
                        + "Ovos, Forjador e Equipe ficam na aba superior <b>Pets</b>.</center></html>",
                SwingConstants.CENTER
        );
        add(info, BorderLayout.CENTER);
    }
}