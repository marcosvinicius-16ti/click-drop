@echo off
cd /d "%~dp0"
javac -encoding UTF-8 -d out core\model\*.java core\engine\*.java desktop\*.java
if %errorlevel% neq 0 exit /b %errorlevel%
java -cp out desktop.Main