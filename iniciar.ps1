# Inicia SIGPID: levanta una instancia propia de MySQL 8.0 (puerto 3307, datos en .\mysql-data) y la aplicación Spring Boot.
# Uso:  .\iniciar.ps1          (MySQL)
#       .\iniciar.ps1 -Demo    (respaldo sin MySQL: base H2 en memoria)
param([switch]$Demo, [switch]$SinNavegador)
$ErrorActionPreference = 'Stop'
$raiz = $PSScriptRoot

# Java 17 o superior
if (-not $env:JAVA_HOME -or -not (Test-Path "$env:JAVA_HOME\bin\java.exe")) {
    $jdk = Get-ChildItem 'C:\Program Files\Java', 'C:\Program Files\Eclipse Adoptium', 'C:\Program Files\Microsoft' -Directory -ErrorAction SilentlyContinue |
        Where-Object Name -match '^jdk-?(1[7-9]|[2-9]\d)' | Sort-Object Name | Select-Object -First 1
    if (-not $jdk) { throw 'No se encontró un JDK 17 o superior. Instale Java 17 y vuelva a intentarlo.' }
    $env:JAVA_HOME = $jdk.FullName
}
$java = "$env:JAVA_HOME\bin\java.exe"

# Compila la primera vez (descarga dependencias con el Maven Wrapper)
$jar = Join-Path $raiz 'target\sigpid.jar'
if (-not (Test-Path $jar)) {
    Write-Host 'Compilando SIGPID (solo la primera vez)...'
    & (Join-Path $raiz 'mvnw.cmd') -q -B -DskipTests -f (Join-Path $raiz 'pom.xml') package
    if ($LASTEXITCODE -ne 0) { throw 'La compilación falló.' }
}

$bin = Get-ChildItem 'C:\Program Files\MySQL' -Directory -Filter 'MySQL Server 8*' -ErrorAction SilentlyContinue | Select-Object -First 1
if (-not $Demo -and -not $bin) {
    Write-Warning 'No se encontró MySQL Server 8. Se inicia en modo demo (H2 en memoria).'
    $Demo = $true
}

if (-not $Demo) {
    $mysqld = Join-Path $bin.FullName 'bin\mysqld.exe'
    $datos = Join-Path $raiz 'mysql-data'
    if (-not (Test-Path $datos)) {
        Write-Host 'Creando la base de datos MySQL local (solo la primera vez)...'
        & $mysqld --no-defaults --initialize-insecure "--datadir=$datos" 2>&1 | Out-Null
    }
    if (-not (Get-NetTCPConnection -LocalPort 3307 -State Listen -ErrorAction SilentlyContinue)) {
        Start-Process $mysqld -ArgumentList '--no-defaults', "--datadir=$datos", '--port=3307', '--bind-address=127.0.0.1', '--mysqlx=OFF' -WindowStyle Hidden
        $limite = (Get-Date).AddSeconds(40)
        while (-not (Get-NetTCPConnection -LocalPort 3307 -State Listen -ErrorAction SilentlyContinue)) {
            if ((Get-Date) -gt $limite) { throw 'MySQL no respondió en el puerto 3307.' }
            Start-Sleep -Milliseconds 500
        }
    }
    Write-Host 'MySQL 8.0 activo en 127.0.0.1:3307 (base sigpid_db).'
}

# Abre el navegador cuando la aplicación esté lista
if (-not $SinNavegador) { Start-Process powershell -WindowStyle Hidden -ArgumentList '-NoProfile', '-Command', @'
$fin = (Get-Date).AddSeconds(90)
while ((Get-Date) -lt $fin) { try { Invoke-WebRequest http://localhost:8090 -UseBasicParsing -TimeoutSec 2 | Out-Null; Start-Process http://localhost:8090; break } catch { Start-Sleep 1 } }
'@ }
Write-Host 'SIGPID se abrirá en http://localhost:8090 (Ctrl+C para detener la aplicación).'
if ($Demo) { & $java -jar $jar --spring.profiles.active=demo } else { & $java -jar $jar }
