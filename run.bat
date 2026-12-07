@echo off
cd /d "%~dp0"
javac -encoding UTF-8 MovieShowTracker.java
if errorlevel 1 (pause & exit /b 1)
java MovieShowTracker
if errorlevel 1 pause
