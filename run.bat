@echo off
cd /d "%~dp0"
javac -encoding UTF-8 -d out core\model\*.java core\engine\*.java core\area3\*.java desktop\*.java desktop\area3\*.java desktop\ui\*.java
if %errorlevel% neq 0 exit /b %errorlevel%
rem [DEV TESTE] Remova -Dclickdrop.dev=true antes da finalizacao
java -Dclickdrop.dev=true -cp out desktop.Main