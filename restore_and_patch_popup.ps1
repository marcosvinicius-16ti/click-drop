$root = "D:\click-drop"
$target = Join-Path $root "desktop\area3\PetsPanel.java"
$bakRoot = Join-Path $root "_backups"

$candidates = Get-ChildItem $bakRoot -Directory |
    Where-Object { $_.Name -notlike "slotpicker_direct_*" } |
    Sort-Object Name -Descending

$sourceBak = $null
foreach ($dir in $candidates) {
    $f = Join-Path $dir.FullName "PetsPanel.java"
    if (Test-Path $f) {
        $txt = [System.IO.File]::ReadAllText($f, [System.Text.Encoding]::UTF8)
        if ($txt -match 'private void rebuildCollectionGrid\(\)') {
            $sourceBak = $f
            break
        }
    }
}

if (-not $sourceBak) {
    throw "Nao encontrei um backup valido com rebuildCollectionGrid() em $bakRoot"
}

$stamp = Get-Date -Format "yyyyMMdd_HHmmss"
$safetyBak = Join-Path $bakRoot "pre_restore_$stamp"
New-Item -ItemType Directory -Path $safetyBak -Force | Out-Null
Copy-Item $target (Join-Path $safetyBak "PetsPanel.java") -Force

$utf8NoBom = New-Object System.Text.UTF8Encoding($false)
$code = [System.IO.File]::ReadAllText($sourceBak, [System.Text.Encoding]::UTF8)

# 1) Garante helper handleTileClick no nivel da classe (antes de PetMeta)
if ($code.IndexOf("private void handleTileClick(") -lt 0) {
    $helper = @'
    private void handleTileClick(MouseEvent e, PetMeta pet, boolean locked, Component invoker) {
        if (pet == null) return;
        selectedPetId = pet.id;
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
    if ($idxMeta -lt 0) { throw "Nao encontrei PetMeta no backup." }
    $code = $code.Insert($idxMeta, $helper + "`r`n`r`n")
}

# 2) Ajusta o listener do tile dentro de rebuildCollectionGrid() sem mexer em openSlotPicker
$gridMethodStart = $code.IndexOf("private void rebuildCollectionGrid()")
if ($gridMethodStart -lt 0) { throw "Nao encontrei rebuildCollectionGrid()." }

$addTileMarker = "collectionGrid.add(tile);"
$idxAddTile = $code.IndexOf($addTileMarker, $gridMethodStart)
if ($idxAddTile -lt 0) { throw "Nao encontrei collectionGrid.add(tile); dentro de rebuildCollectionGrid()." }

$windowStart = [Math]::Max($gridMethodStart, $idxAddTile - 1200)
$window = $code.Substring($windowStart, $idxAddTile - $windowStart)

$mouseBlockPattern = '(?s)tile\.addMouseListener\(new MouseAdapter\(\)\s*\{.*?\}\s*\);\s*'
if ($window -match $mouseBlockPattern) {
    $newListener = @'
tile.addMouseListener(new MouseAdapter() {
                @Override public void mousePressed(MouseEvent e) {
                    if (e.isPopupTrigger()) handleTileClick(e, pet, locked, tile);
                }
                @Override public void mouseReleased(MouseEvent e) {
                    if (e.isPopupTrigger()) handleTileClick(e, pet, locked, tile);
                }
                @Override public void mouseClicked(MouseEvent e) {
                    if (SwingUtilities.isLeftMouseButton(e) && e.getClickCount() == 1) {
                        handleTileClick(e, pet, locked, tile);
                    }
                }
            });
            
'@
    $replacedWindow = [System.Text.RegularExpressions.Regex]::Replace($window, $mouseBlockPattern, $newListener, 1)
    $code = $code.Substring(0, $windowStart) + $replacedWindow + $code.Substring($idxAddTile)
}

$normalized = ($code -replace "`r`n", "`n") -replace "`n", "`r`n"
$balance = ([regex]::Matches($normalized, "\{").Count) - ([regex]::Matches($normalized, "\}").Count)
if ($balance -ne 0) {
    throw "Saldo de chaves invalido ($balance). Backup em: $safetyBak"
}

[System.IO.File]::WriteAllBytes($target, $utf8NoBom.GetBytes($normalized))
Write-Host "Restaurado de: $sourceBak | Backup atual: $safetyBak | Balance: $balance"
Set-Location $root
.\run.bat