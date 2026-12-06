param(
    [int]$Port = 8119,
    [switch]$Reset,
    [switch]$SkipCompile
)

$ErrorActionPreference = "Stop"
$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$localDir  = Split-Path -Parent $scriptDir
$repoRoot  = Split-Path -Parent $localDir
$dataDir   = Join-Path $localDir "data"
$h2Base    = Join-Path $dataDir "kpi"
$h2Db      = "$h2Base.mv.db"
$h2Clean   = "$h2Base.mv.db.clean"

if ($Reset -or (-not (Test-Path -LiteralPath $h2Db))) {
    if (-not (Test-Path -LiteralPath $h2Clean)) {
        throw "Database H2 ($h2Db) dan snapshot ($h2Clean) belum ada. Jalankan sekali: powershell -ExecutionPolicy Bypass -File local/scripts/convert-dmp-to-h2.ps1"
    }
    & (Join-Path $scriptDir "reset-h2.ps1")
}

# Gunakan JDK 25 jika tersedia (sesuai <java.version>25</java.version> di pom.xml)
$jdk25 = Get-ChildItem -Path (Join-Path $env:USERPROFILE "scoop\apps\temurin25-jdk") -Directory -ErrorAction SilentlyContinue | Select-Object -First 1 -ExpandProperty FullName
if ($jdk25 -and (Test-Path (Join-Path $jdk25 "bin\java.exe"))) {
    $env:JAVA_HOME = $jdk25
    $env:PATH = "$jdk25\bin;$env:PATH"
}

$env:KPI_H2_DB_PATH = $h2Base

Push-Location $repoRoot
try {
    if (-not $SkipCompile) {
        Write-Host "Mengkompilasi project (profil h2)..." -ForegroundColor Cyan
        mvn -Ph2 compile -q
        if ($LASTEXITCODE -ne 0) { throw "Kompilasi Maven gagal." }
    }

    Write-Host "Menjalankan KPI Portal (H2 Offline) di http://localhost:$Port/kpi ..." -ForegroundColor Green
    Write-Host "H2 Console: http://localhost:$Port/kpi/h2-console" -ForegroundColor DarkCyan
    if ($Port -ne 8119) {
        mvn -Ph2 spring-boot:run -pl boot "-Dspring-boot.run.arguments=--server.port=$Port"
    } else {
        mvn -Ph2 spring-boot:run -pl boot
    }
}
finally {
    Pop-Location
}
