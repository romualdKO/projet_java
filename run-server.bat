@echo off
rem Lance le serveur NEON DRIFT. Utilisation : run-server.bat [--build] [--port=5555] [--min-players=1]
cd /d "%~dp0"
set "ARGS=%*"
set BUILD=0
echo %* | find "--build" >nul && set BUILD=1
if defined ARGS set "ARGS=%ARGS:--build=%"
if not exist server\target\classpath.txt set BUILD=1
if "%BUILD%"=="1" (
  call "%~dp0mvnw.cmd" -q install -DskipTests || exit /b 1
  call "%~dp0mvnw.cmd" -q -pl server dependency:build-classpath -Dmdep.outputFile=target\classpath.txt -Dmdep.includeScope=runtime || exit /b 1
)
set /p DEPS=<server\target\classpath.txt
java -cp "server\target\classes;%DEPS%" com.esatic.neondrift.server.GameServer %ARGS%
