@echo off
rem Simples PDV no Windows: dois cliques aqui sobem o sistema. Para usar, abra o atalho "Simples PDV" (criado pelo
rem cliente.bat; neste computador, informe localhost) ou o navegador no endereço mostrado.
rem Precisa só do Java 21 (ou mais novo). Os dados (banco e chave do token) ficam na pasta "dados", ao lado.
rem Para encerrar, feche esta janela.
setlocal

rem ─── porta do sistema (troque aqui se precisar; a variável PORT, se existir, vale mais) ───
set "PORTA_PADRAO=9191"

rem ─── NFC-e pelo izapay-nfe (a API fiscal da IzaTec): preencha o arquivo dados\nfe.txt (criado na primeira vez) ───
rem NFE_URL = endereço do izapay-nfe; NFE_TOKEN = o token que a IzaTec entregou à loja. O token fica só na pasta
rem dados (fora do Git): não escreva aqui.

chcp 65001 >nul
cd /d "%~dp0"
title Simples PDV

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
if "%PORT%"=="" set "PORT=%PORTA_PADRAO%"

echo.
echo  Simples PDV iniciando em http://localhost:%PORT%
echo  Nos outros computadores da rede, use o endereço desta máquina:
for /f "usebackq delims=" %%i in (`powershell -NoProfile -Command "(Get-NetIPAddress -AddressFamily IPv4 | Where-Object { $_.IPAddress -notlike '127.*' -and $_.IPAddress -notlike '169.254.*' }).IPAddress"`) do echo    http://%%i:%PORT%
if defined NFE_URL (echo  NFC-e: izapay-nfe em %NFE_URL%) else (echo  NFC-e: não configurada ^(dados\nfe.txt^))
echo  (abra pelo atalho "Simples PDV"; para encerrar, feche esta janela)
echo.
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
