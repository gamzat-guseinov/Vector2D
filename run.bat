@echo off
rem Запуск без Gradle на Windows: run.bat [platformer|clicker|sandbox|mygame]
cd /d "%~dp0"
if not exist build mkdir build
call kotlinc core\src\commonMain core\src\desktopMain app\src\commonMain\kotlin\examples app\src\commonMain\kotlin\mygame swing\Main.kt -include-runtime -d build\game.jar
if errorlevel 1 exit /b 1
set EXAMPLE=%1
if "%EXAMPLE%"=="" set EXAMPLE=platformer
java %JAVA_OPTS% -jar build\game.jar %EXAMPLE%
