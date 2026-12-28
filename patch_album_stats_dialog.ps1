$p = "D:\click-drop\desktop\area3\PetsPanel.java"
$bakDir = "D:\click-drop\_backups\stats_dialog_20261228_143457"
$sourceFile = Join-Path $bakDir "PetsPanel.java"
if (-not (Test-Path $sourceFile)) { throw "Backup nao encontrado: $sourceFile" }

$stamp = Get-Date -Format "yyyyMMdd_HHmmss"
$safetyBak = "D:\click-drop\_backups\stats_dialog_fix_$stamp"
New-Item -ItemType Directory -Path $safetyBak -Force | Out-Null
Copy-Item $p (Join-Path $safetyBak "PetsPanel.java") -Force

$utf8NoBom = New-Object System.Text.UTF8Encoding($false)
$code = [System.IO.File]::ReadAllText($sourceFile, [System.Text.Encoding]::UTF8)

$marker = 'getDeclaredMethod("showPetStatusPopup"'
$idxMarker = $code.IndexOf($marker)
if ($idxMarker -ge 0) {
    $tryStart = $code.LastIndexOf("try", $idxMarker)
    if ($tryStart -ge 0) {
        $braceStart = $code.IndexOf("{", $tryStart)
        $depth = 0
        $endIdx = -1
        for ($i = $braceStart; $i -lt $code.Length; $i++) {
            $ch = $code[$i]
            if ($ch -eq "{") { $depth++ }
            elseif ($ch -eq "}") {
                $depth--
                if ($depth -eq 0) {
                    $endIdx = $i + 1
                    break
                }
            }
        }
        if ($endIdx -lt 0) { throw "Nao achei o fechamento do bloco try/catch de showPetStatusPopup." }
        $code = $code.Substring(0, $tryStart) + "showAlbumStatsDialog(pet);" + $code.Substring($endIdx)
    }
} else {
    $directCall = "showPetStatusPopup(pet.id, pet.ownedCount, pet.highestTier);"
    if ($code.IndexOf($directCall) -ge 0) {
        $code = $code.Replace($directCall, "showAlbumStatsDialog(pet);")
    } else {
        throw "Nao encontrei chamada para showPetStatusPopup."
    }
}

if ($code.IndexOf("private void showAlbumStatsDialog(PetMeta pet)") -lt 0) {
    $dialogMethod = @'
    private void showAlbumStatsDialog(PetMeta pet) {
        if (pet == null) return;
        Window owner = SwingUtilities.getWindowAncestor(this);
        JDialog dlg = new JDialog(owner, "Status do Pet - " + pet.name, Dialog.ModalityType.APPLICATION_MODAL);
        dlg.setSize(420, 260);
        dlg.setLocationRelativeTo(this);

        JPanel root = new JPanel(new BorderLayout(10, 10));
        root.setBackground(BG_DARK);
        root.setBorder(new EmptyBorder(14, 14, 14, 14));

        JLabel header = new JLabel(pet.name + "  [" + rarityLabelPt(pet.rarity) + "]");
        header.setForeground(rarityColor(pet.rarity));
        header.setFont(new Font("SansSerif", Font.BOLD, 15));
        root.add(header, BorderLayout.NORTH);

        String[] cols = { "Tier", "Multiplicador / Efeito" };
        Object[][] rows = new Object[4][2];
        String[] labels = { "Base (T0)", "+1 (T1)", "+2 (T2)", "+3 (T3)" };

        for (int t = 0; t < 4; t++) {
            rows[t][0] = labels[t];
            rows[t][1] = formatTierStatFallback(pet, t);
        }

        javax.swing.JTable table = new javax.swing.JTable(rows, cols);
        table.setEnabled(false);
        table.setBackground(CARD_BG);
        table.setForeground(TEXT_MAIN);
        table.setRowHeight(28);
        table.setFont(new Font("SansSerif", Font.PLAIN, 12));
        table.getTableHeader().setBackground(PANEL_BG);
        table.getTableHeader().setForeground(TEXT_MAIN);
        table.getTableHeader().setFont(new Font("SansSerif", Font.BOLD, 12));

        JScrollPane sp = new JScrollPane(table);
        sp.setBorder(new LineBorder(BORDER_SUBTLE, 1));
        root.add(sp, BorderLayout.CENTER);

        JButton closeBtn = new JButton("Fechar");
        closeBtn.setBackground(ACCENT_PURPLE);
        closeBtn.setForeground(Color.WHITE);
        closeBtn.setFocusPainted(false);
        closeBtn.addActionListener(e -> dlg.dispose());

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        footer.setOpaque(false);
        footer.add(closeBtn);
        root.add(footer, BorderLayout.SOUTH);

        dlg.setContentPane(root);
        dlg.setVisible(true);
    }

    private String formatTierStatFallback(PetMeta pet, int tier) {
        try {
            Class<?> cfg = Class.forName("core.area3.Area3Config");
            for (String methodName : new String[] { "petMultiplier", "tierMultiplier", "statMultiplier" }) {
                try {
                    java.lang.reflect.Method m = cfg.getMethod(methodName, String.class, int.class);
                    Object val = m.invoke(null, pet.id, tier);
                    if (val != null) return String.valueOf(val);
                } catch (NoSuchMethodException ignored) {}
            }
        } catch (Throwable ignored) {}
        double base = 1.0 + (tier * 0.25);
        return String.format(java.util.Locale.ROOT, "%.2fx (estimado)", base);
    }
'@
    $metaAnchor = "    private static final class PetMeta {"
    $idxMeta = $code.IndexOf($metaAnchor)
    if ($idxMeta -lt 0) { throw "Nao encontrei PetMeta." }
    $code = $code.Insert($idxMeta, $dialogMethod + "`r`n`r`n")
}

$normalized = ($code -replace "`r`n", "`n") -replace "`n", "`r`n"
$balance = ([regex]::Matches($normalized, "\{").Count) - ([regex]::Matches($normalized, "\}").Count)
if ($balance -ne 0) {
    throw "Saldo de chaves invalido ($balance). Backup em: $safetyBak"
}

[System.IO.File]::WriteAllBytes($p, $utf8NoBom.GetBytes($normalized))
Write-Host "Dialog de stats aplicado com sucesso! Balance: $balance"
cd D:\click-drop
.\run.bat