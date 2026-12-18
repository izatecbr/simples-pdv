@echo off
chcp 65001 >nul
rem Simples PDV nos outros computadores da loja: cria na área de trabalho o atalho "Simples PDV" apontando para o
rem computador onde o sistema roda (o "servidor", que abre o servidor.bat). Não instala nada e não precisa de Java.
rem Uso: copie só este arquivo para qualquer pasta deste computador e dê dois cliques.
rem O atalho abre o sistema numa janela própria (Edge ou Chrome em modo aplicativo), com o ícone do Simples PDV, e
rem imprime o cupom da NFC-e direto na impressora PADRÃO do Windows, sem a janela de impressão (--kiosk-printing).
rem No computador do próprio servidor também vale: rode este arquivo e informe localhost.
setlocal

rem ─── endereço do servidor (opcional): preencha para não perguntar, ex.: set "SERVIDOR=192.168.0.10" ───
set "SERVIDOR="
set "PORTA_PADRAO=9191"

title Simples PDV - atalho do cliente
set "SPDV_BAT=%~f0"
set "SPDV_PASTA=%~dp0"
powershell -NoProfile -ExecutionPolicy Bypass -Command "$t = [IO.File]::ReadAllText($env:SPDV_BAT, [Text.Encoding]::UTF8); iex ($t.Substring($t.LastIndexOf('#' + 'POWERSHELL#')))"
echo.
pause
exit /b 0

#POWERSHELL#
# (daqui para baixo é PowerShell, lido pelo próprio .bat)
$ErrorActionPreference = 'Stop'
Write-Host ''
Write-Host '  Simples PDV - atalho para este computador'
Write-Host '  ------------------------------------------'
Write-Host '  No computador do servidor, a janela preta do servidor.bat mostra o endereço (ex.: http://192.168.0.10:9191).'
Write-Host ''

$servidor = $env:SERVIDOR
while (-not $servidor) {
  $servidor = (Read-Host '  Endereço do servidor (ex.: 192.168.0.10)').Trim()
}
# aceita "192.168.0.10", "192.168.0.10:9191" ou "http://192.168.0.10:9191/"
$servidor = $servidor -replace '^https?://', '' -replace '/.*$', ''
if ($servidor -notmatch ':\d+$') { $servidor = $servidor + ':' + $env:PORTA_PADRAO }
$url = 'http://' + $servidor + '/'
$hostname, $porta = $servidor -split ':'

# o servidor responde? (só avisa: o atalho pode ser criado com ele desligado)
$responde = $false
try {
  $c = New-Object Net.Sockets.TcpClient
  $responde = $c.ConnectAsync($hostname, [int]$porta).Wait(3000) -and $c.Connected
  $c.Close()
} catch { }
if ($responde) {
  Write-Host ('  OK: o Simples PDV respondeu em ' + $url)
} else {
  Write-Host ''
  Write-Host ('  Atenção: ' + $url + ' não respondeu agora.')
  Write-Host '  Confira se o servidor.bat está aberto no servidor, se o endereço está certo e se o Java foi liberado'
  Write-Host '  no Firewall do servidor (Redes privadas).'
  $r = Read-Host '  Criar o atalho mesmo assim? (S/N)'
  if ($r -notmatch '^[sS]') { Write-Host '  Nada foi criado.'; return }
}

# o ícone vem do próprio servidor (favicon.ico) e fica ao lado deste .bat
$icone = Join-Path $env:SPDV_PASTA 'simples-pdv.ico'
if ($responde) {
  try { Invoke-WebRequest ($url + 'favicon.ico') -OutFile $icone -UseBasicParsing -TimeoutSec 5 } catch { }
}

# Edge (vem no Windows) ou Chrome, em modo aplicativo: janela própria, sem barra de endereço
$navegador = $null
foreach ($exe in 'msedge.exe', 'chrome.exe') {
  $chave = 'Registry::HKEY_LOCAL_MACHINE\SOFTWARE\Microsoft\Windows\CurrentVersion\App Paths\' + $exe
  $p = (Get-ItemProperty $chave -ErrorAction SilentlyContinue).'(default)'
  if ($p -and (Test-Path $p)) { $navegador = $p; break }
}

$desktop = [Environment]::GetFolderPath('Desktop')
if ($navegador) {
  $atalho = Join-Path $desktop 'Simples PDV.lnk'
  $s = (New-Object -ComObject WScript.Shell).CreateShortcut($atalho)
  $s.TargetPath = $navegador
  # perfil próprio do navegador (o --kiosk-printing não vale se o navegador pessoal já estiver aberto)
  $perfil = Join-Path $env:LOCALAPPDATA 'SimplesPDV\navegador'
  $s.Arguments = '--app=' + $url + ' --kiosk-printing --user-data-dir="' + $perfil + '"'
  $s.Description = 'Simples PDV em ' + $url
  if (Test-Path $icone) { $s.IconLocation = $icone }
  $s.Save()
} else {
  # sem Edge nem Chrome: um atalho de internet (abre no navegador padrão)
  $atalho = Join-Path $desktop 'Simples PDV.url'
  $linhas = @('[InternetShortcut]', ('URL=' + $url))
  if (Test-Path $icone) { $linhas += @(('IconFile=' + $icone), 'IconIndex=0') }
  [IO.File]::WriteAllLines($atalho, $linhas)
}
Write-Host ''
Write-Host ('  Pronto: atalho "Simples PDV" criado na área de trabalho, apontando para ' + $url)
if (-not (Test-Path $icone)) { Write-Host '  (sem o ícone: rode de novo com o servidor ligado para ele vir junto)' }
Write-Host '  Mudou o endereço do servidor? É só rodar este arquivo de novo.'
