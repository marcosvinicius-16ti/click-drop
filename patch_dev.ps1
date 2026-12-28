$swingPath = "D:\click-drop\desktop\SwingGame.java"
$bakPath   = "$swingPath.before_move_dev.bak"
$utf8NoBom = New-Object System.Text.UTF8Encoding($false)

if (Test-Path $bakPath) { Copy-Item $bakPath $swingPath -Force }
$code = [System.IO.File]::ReadAllText($swingPath, [System.Text.Encoding]::UTF8)

if ($code -notmatch 'import java\.awt\.FlowLayout;') {
    $code = $code -replace 'import java\.awt\.Cursor;',
        "import java.awt.Cursor;`r`nimport java.awt.FlowLayout;"
}

$idxStart = $code.IndexOf("private JPanel buildPlayTab()")
if ($idxStart -ge 0) {
    $idxReturn = $code.IndexOf("return panel;", $idxStart)
    if ($idxReturn -ge 0 -and $code.Substring($idxStart, $idxReturn - $idxStart) -notmatch 'devAdd10kBtn') {
        $devBlock = @(
            '        if (Boolean.getBoolean("clickdrop.dev")) {'
            '            JButton devAdd10kBtn = new JButton("DEV +10k");'
            '            devAdd10kBtn.addActionListener(e -> {'
            '                engine.getState().recordHit(10_000L, false, false);'
            '                appendLog("[DEV] +10.000 moedas adicionadas.");'
            '                syncAutoClickTimerDelay();'
            '                refreshAll();'
            '                startStatsUiTimer();'
            '            });'
            '            JPanel devBar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 4));'
            '            devBar.add(devAdd10kBtn);'
            '            panel.add(devBar, BorderLayout.SOUTH);'
            '        }'
            ''
        ) -join "`r`n"
        $code = $code.Insert($idxReturn, $devBlock)
    }
}

[System.IO.File]::WriteAllBytes($swingPath, $utf8NoBom.GetBytes(($code -replace "`r`n", "`n" -replace "`n", "`r`n")))
Write-Host "OK: SwingGame.java atualizado."