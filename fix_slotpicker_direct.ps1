$p = "D:\click-drop\desktop\area3\PetsPanel.java"
if (-not (Test-Path $p)) { throw "Arquivo nao encontrado: $p" }

$stamp = Get-Date -Format "yyyyMMdd_HHmmss"
$bakDir = "D:\click-drop\_backups\slotpicker_direct_$stamp"
New-Item -ItemType Directory -Path $bakDir -Force | Out-Null
Copy-Item $p "$bakDir\PetsPanel.java" -Force

$utf8NoBom = New-Object System.Text.UTF8Encoding($false)
$code = [System.IO.File]::ReadAllText($p, [System.Text.Encoding]::UTF8)

$startMarker = "MouseAdapter openSlotPicker = new MouseAdapter() {"
$startIdx = $code.IndexOf($startMarker)
if ($startIdx -lt 0) { throw "Nao encontrei openSlotPicker." }

$braceStart = $code.IndexOf("{", $startIdx)
$depth = 0
$endIdx = -1
for ($i = $braceStart; $i -lt $code.Length; $i++) {
    $ch = $code[$i]
    if ($ch -eq "{") { $depth++ }
    elseif ($ch -eq "}") {
        $depth--
        if ($depth -eq 0) {
            $semi = $code.IndexOf(");", $i)
            if ($semi -ge 0) { $endIdx = $semi + 2 }
            break
        }
    }
}
if ($endIdx -lt 0) { throw "Nao consegui achar o fechamento de openSlotPicker." }

$cleanSlotPicker = @'
MouseAdapter openSlotPicker = new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    openBagDialog(slotIdx);
                }
            };
'@

$code = $code.Substring(0, $startIdx) + $cleanSlotPicker + $code.Substring($endIdx)

if ($code.IndexOf("private void handleTileClick(MouseEvent e, PetMeta pet, boolean locked, Component invoker)") -lt 0) {
    $helper = @'
    private void handleTileClick(MouseEvent e, PetMeta pet, boolean locked, Component invoker) {
        if (pet == null) return;
        selectedPetId = pet.id;
        System.out.println("[Album] clique em " + pet.id + " (locked=" + locked + ")");
        if (!locked) {
            javax.swing.JPopupMenu menu = new javax.swing.JPopupMenu();
            menu.setOpaque(true);
            menu.setBackground(CARD_BG);
            menu.setBorder(new LineBorder(BORDER_SUBTLE, 1));

            javax.swing.JMenuItem statusItem = new javax.swing.JMenuItem("Ver Status (" + pet.name + ")");
            statusItem.setOpaque(true);
            statusItem.setBackground(CARD_BG);
            statusItem.setForeground(TEXT_MAIN);
            statusItem.setFont(new Font("SansSerif", Font.BOLD, 12));
            statusItem.addActionListener(ev -> {
                menu.setVisible(false);
                showPetStatusPopup(pet.id, pet.ownedCount, pet.highestTier);
            });
            menu.add(statusItem);

            menu.addPopupMenuListener(new javax.swing.event.PopupMenuListener() {
                @Override public void popupMenuWillBecomeVisible(javax.swing.event.PopupMenuEvent ev) {}
                @Override public void popupMenuWillBecomeInvisible(javax.swing.event.PopupMenuEvent ev) {
                    SwingUtilities.invokeLater(() -> rebuildCollectionGrid());
                }
                @Override public void popupMenuCanceled(javax.swing.event.PopupMenuEvent ev) {
                    SwingUtilities.invokeLater(() -> rebuildCollectionGrid());
                }
            });

            menu.show(invoker, e.getX(), e.getY());
        } else {
            rebuildCollectionGrid();
        }
    }
'@
    $metaAnchor = "    private static final class PetMeta {"
    $idxMeta = $code.IndexOf($metaAnchor)
    if ($idxMeta -lt 0) { throw "Nao encontrei PetMeta." }
    $code = $code.Insert($idxMeta, $helper + "`r`n`r`n")
}

$gridAdd = "collectionGrid.add(tile);"
$idxGrid = $code.IndexOf($gridAdd)
if ($idxGrid -ge 0) {
    $winStart = [Math]::Max(0, $idxGrid - 500)
    $win = $code.Substring($winStart, $idxGrid - $winStart)
    if ($win -notmatch "handleTileClick") {
        $tileListener = @'
            tile.addMouseListener(new MouseAdapter() {
                @Override public void mousePressed(MouseEvent e) { if (e.isPopupTrigger()) handleTileClick(e, pet, locked, tile); }
                @Override public void mouseReleased(MouseEvent e) { if (e.isPopupTrigger()) handleTileClick(e, pet, locked, tile); }
                @Override public void mouseClicked(MouseEvent e) {
                    if (SwingUtilities.isLeftMouseButton(e) && e.getClickCount() == 1) {
                        handleTileClick(e, pet, locked, tile);
                    }
                }
            });
'@
        $code = $code.Insert($idxGrid, $tileListener + "`r`n")
    }
}

$normalized = ($code -replace "`r`n", "`n") -replace "`n", "`r`n"
$balance = ([regex]::Matches($normalized, "\{").Count) - ([regex]::Matches($normalized, "\}").Count)
if ($balance -ne 0) {
    throw "Saldo de chaves invalido ($balance). Backup em: $bakDir\PetsPanel.java"
}

[System.IO.File]::WriteAllBytes($p, $utf8NoBom.GetBytes($normalized))
Write-Host "Corrigido! Backup: $bakDir\PetsPanel.java | Balance: $balance"
.\run.bat