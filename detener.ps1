# Detiene la instancia de MySQL que levantó iniciar.ps1 (la aplicación se detiene con Ctrl+C en su ventana).
$datos = Join-Path $PSScriptRoot 'mysql-data'
$procesos = Get-CimInstance Win32_Process -Filter "Name='mysqld.exe'" | Where-Object { $_.CommandLine -like "*$datos*" }
foreach ($p in $procesos) { Stop-Process -Id $p.ProcessId -Force; Write-Host "MySQL detenido (PID $($p.ProcessId))." }
if (-not $procesos) { Write-Host 'No había una instancia de MySQL de SIGPID en ejecución.' }
