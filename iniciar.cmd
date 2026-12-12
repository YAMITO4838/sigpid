@echo off
rem Doble clic para iniciar SIGPID con MySQL. Para el modo de respaldo sin MySQL: iniciar.cmd -Demo
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0iniciar.ps1" %*
pause
