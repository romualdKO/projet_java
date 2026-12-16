@echo off
rem Lance le client NEON DRIFT. Utilisation : run-client.bat [--build] [options du jeu]
rem Plusieurs clients peuvent etre lances en parallele (chacun dans son propre terminal).
rem Maven n'est utilise que pour la compilation initiale (ou avec --build), pas pour lancer le jeu.
cd /d "%~dp0"
set "ARGS=%*"
set BUILD=0
echo %* | find "--build" >nul && set BUILD=1
if defined ARGS set "ARGS=%ARGS:--build=%"
if not exist client\target\classpath.txt set BUILD=1
if "%BUILD%"=="1" (
  call "%~dp0mvnw.cmd" -q install -DskipTests || exit /b 1
  call "%~dp0mvnw.cmd" -q -pl client dependency:build-classpath -Dmdep.outputFile=target\classpath.txt -Dmdep.includeScope=runtime || exit /b 1
)
set /p DEPS=<client\target\classpath.txt
java -cp "client\target\classes;%DEPS%" com.esatic.neondrift.client.Launcher %ARGS%
