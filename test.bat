@echo off
cd /d "%~dp0"
if not exist out mkdir out
if defined JAVA_HOME set "PATH=%JAVA_HOME%\bin;%PATH%"
if exist "C:\Program Files\Java\jdk-27.0.1.1\bin\javac.exe" set "PATH=C:\Program Files\Java\jdk-27.0.1.1\bin;%PATH%"
dir /s /b src\*.java test\*.java > out\sources.txt
javac -encoding UTF-8 -d out @out\sources.txt || exit /b 1
java -cp "out;lib\mysql-connector-j.jar" com.scheduler.TestRunner %*
