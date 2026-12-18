@echo off
rem Simples PDV no Windows: o SERVIDOR (o computador que guarda o banco). Dois cliques aqui sobem o sistema.
rem Loja de um computador só (LOCAL=S, abaixo): este arquivo também abre a janela do Simples PDV quando ele estiver
rem pronto, imprimindo o cupom direto na impressora padrão, e cria o atalho "Simples PDV" na área de trabalho.
rem Loja com outros computadores (LOCAL=N): só sobe o sistema; nos outros, rode o cliente.bat (neste também, se quiser).
rem Precisa só do Java 21 (ou mais novo). Os dados (banco e chave do token) ficam na pasta "dados", ao lado.
rem Para encerrar, feche a janela preta.
setlocal

rem ─── LOCAL: S = só este computador (abre a janela sozinho) | N = a loja usa o cliente.bat nos computadores ───
set "LOCAL=S"

rem ─── porta do sistema (troque aqui se precisar; a variável PORT, se existir, vale mais) ───
set "PORTA_PADRAO=9191"

rem ─── NFC-e pelo izapay-nfe (a API fiscal da IzaTec): preencha o arquivo dados\nfe.txt (criado na primeira vez) ───
rem NFE_URL = endereço do izapay-nfe; NFE_TOKEN = o token que a IzaTec entregou à loja. O token fica só na pasta
rem dados (fora do Git): não escreva aqui.

chcp 65001 >nul
cd /d "%~dp0"
title Simples PDV
if "%PORT%"=="" set "PORT=%PORTA_PADRAO%"
set "SPDV_BAT=%~f0"
set "SPDV_PASTA=%~dp0"
set "SPDV_PORTA=%PORT%"

rem já está rodando (ex.: dois cliques de novo no atalho)? Local: só abre a janela; senão, avisa
powershell -NoProfile -Command "try { (New-Object Net.Sockets.TcpClient('localhost', %PORT%)).Close(); exit 0 } catch { exit 1 }"
if errorlevel 1 goto subir
if /i "%LOCAL%"=="S" (
  set "SPDV_ESPERAR=N"
  powershell -NoProfile -ExecutionPolicy Bypass -Command "$t = [IO.File]::ReadAllText($env:SPDV_BAT, [Text.Encoding]::UTF8); iex ($t.Substring($t.LastIndexOf('#' + 'POWERSHELL#')))"
  exit /b 0
)
echo.
echo  O Simples PDV já está rodando em http://localhost:%PORT% (a janela preta dele está aberta).
echo.
pause
exit /b 0

:subir
where java >nul 2>nul
if errorlevel 1 goto semjava
set "JV="
for /f "tokens=3" %%v in ('java -version 2^>^&1 ^| findstr /i "version"') do set "JV=%%~v"
for /f "delims=." %%m in ("%JV%") do set "JM=%%m"
if "%JM%"=="" goto semjava
if %JM% LSS 21 goto semjava

if not exist "simples-pdv.jar" (
  echo.
  echo  Não achei o simples-pdv.jar nesta pasta.
  echo  Baixe o zip pronto na página de Releases do projeto, ou gere com: cd api ^&^& mvn package
  echo.
  pause
  exit /b 1
)

if not exist "dados" mkdir "dados"
rem chave do token só desta instalação, gerada na primeira vez (nunca vai para o Git)
if not exist "dados\jwt.chave" powershell -NoProfile -Command "$b = New-Object byte[] 64; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); [IO.File]::WriteAllText((Join-Path (Get-Location) 'dados\jwt.chave'), [Convert]::ToBase64String($b))"
set /p JWT_SECRET=<"dados\jwt.chave"
rem NFC-e: o modelo do dados\nfe.txt na primeira vez; as linhas com # não valem
if not exist "dados\nfe.txt" (
  echo # NFC-e pelo izapay-nfe: tire o # das duas linhas e preencha. Não compartilhe este arquivo: tem o token da loja.
  echo # NFE_URL=http://localhost:9292
  echo # NFE_TOKEN=
) > "dados\nfe.txt"
for /f "usebackq eol=# tokens=1,* delims==" %%a in ("dados\nfe.txt") do set "%%a=%%b"

echo.
echo  Simples PDV iniciando em http://localhost:%PORT%
if /i "%LOCAL%"=="S" (
  echo  A janela do Simples PDV abre sozinha quando estiver pronto.
) else (
  echo  Nos computadores da loja, use o atalho criado pelo cliente.bat com o endereço desta máquina:
  for /f "usebackq delims=" %%i in (`powershell -NoProfile -Command "(Get-NetIPAddress -AddressFamily IPv4 | Where-Object { $_.IPAddress -notlike '127.*' -and $_.IPAddress -notlike '169.254.*' }).IPAddress"`) do echo    http://%%i:%PORT%
)
if defined NFE_URL (echo  NFC-e: izapay-nfe em %NFE_URL%) else (echo  NFC-e: não configurada ^(dados\nfe.txt^))
echo  (para encerrar, feche esta janela)
echo.
rem local: espera a porta responder e abre a janela (em segundo plano, sem atrapalhar esta)
if /i "%LOCAL%"=="S" (
  set "SPDV_ESPERAR=S"
  start "" /b powershell -NoProfile -ExecutionPolicy Bypass -WindowStyle Hidden -Command "$t = [IO.File]::ReadAllText($env:SPDV_BAT, [Text.Encoding]::UTF8); iex ($t.Substring($t.LastIndexOf('#' + 'POWERSHELL#')))"
)
java -jar simples-pdv.jar
echo.
echo  O Simples PDV parou.
pause
exit /b 0

:semjava
echo.
echo  O Simples PDV precisa do Java 21 (ou mais novo) instalado.
echo  Baixe em https://adoptium.net (Temurin 21, instalador .msi) e rode este arquivo de novo.
echo.
pause
exit /b 1

#POWERSHELL#
# (daqui para baixo é PowerShell, lido pelo próprio .bat): a janela do Simples PDV neste computador (LOCAL=S)
$ErrorActionPreference = 'SilentlyContinue'
$porta = [int]$env:SPDV_PORTA
$url = 'http://localhost:' + $porta + '/'

# espera o sistema responder (até 3 minutos)
if ($env:SPDV_ESPERAR -eq 'S') {
  for ($i = 0; $i -lt 180; $i++) {
    try { (New-Object Net.Sockets.TcpClient('localhost', $porta)).Close(); break } catch { Start-Sleep -Seconds 1 }
  }
}

# Edge (vem no Windows) ou Chrome, em modo aplicativo: janela própria e o cupom direto na impressora PADRÃO
# (--kiosk-printing), com perfil próprio (o --kiosk-printing não vale se o navegador pessoal já estiver aberto).
# O mesmo jeito do atalho do cliente.bat
$navegador = $null
foreach ($exe in 'msedge.exe', 'chrome.exe') {
  $chave = 'Registry::HKEY_LOCAL_MACHINE\SOFTWARE\Microsoft\Windows\CurrentVersion\App Paths\' + $exe
  $p = (Get-ItemProperty $chave -ErrorAction SilentlyContinue).'(default)'
  if ($p -and (Test-Path $p)) { $navegador = $p; break }
}
$perfil = Join-Path $env:LOCALAPPDATA 'SimplesPDV\navegador'
$argumentos = '--app=' + $url + ' --kiosk-printing --user-data-dir="' + $perfil + '"'
if ($navegador) { Start-Process $navegador $argumentos } else { Start-Process $url }

# na primeira vez, o atalho "Simples PDV" na área de trabalho, apontando para este arquivo (sobe e abre)
$atalho = Join-Path ([Environment]::GetFolderPath('Desktop')) 'Simples PDV.lnk'
if (-not (Test-Path $atalho)) {
  $s = (New-Object -ComObject WScript.Shell).CreateShortcut($atalho)
  $s.TargetPath = $env:SPDV_BAT
  $s.WorkingDirectory = $env:SPDV_PASTA
  $s.Description = 'Simples PDV (sobe o sistema e abre a janela)'
  # o mesmo ícone do Simples PDV com a tela abóbora: este atalho liga o sistema (o do cliente.bat, verde, só abre a tela)
  $icone = Join-Path $env:SPDV_PASTA 'simples-pdv-servidor.ico'
  if (-not (Test-Path $icone)) { $icone = Join-Path $env:SPDV_PASTA 'simples-pdv.ico' }
  if (Test-Path $icone) { $s.IconLocation = $icone }
  $s.Save()
}
