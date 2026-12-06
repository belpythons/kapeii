param(
    [string]$DumpDir = "",
    [int]$OraclePort = 15211
)

$ErrorActionPreference = "Stop"
$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$localDir  = Split-Path -Parent $scriptDir
$repoRoot  = Split-Path -Parent $localDir

if (-not $DumpDir) {
    $DumpDir = [System.IO.Path]::GetFullPath((Join-Path $repoRoot "..\belva\KPI\portal-kpi-local\local\db-backup"))
}

$dmpFile = Join-Path $DumpDir "kpi_scope.dmp"
if (-not (Test-Path -LiteralPath $dmpFile)) {
    throw "Dump file tidak ditemukan: $dmpFile. Gunakan parameter -DumpDir <folder>."
}

# 1. Pastikan Docker berjalan
docker info --format '{{.ServerVersion}}' | Out-Null
if ($LASTEXITCODE -ne 0) {
    throw "Docker Desktop belum berjalan. Nyalakan Docker Desktop sekali saja untuk konversi ini."
}

# 2. Cari ojdbc8 & h2 jar di ~/.m2
$m2 = Join-Path $env:USERPROFILE ".m2\repository"
$ojdbc = Get-ChildItem -Path (Join-Path $m2 "com\oracle\database\jdbc\ojdbc8") -Filter "ojdbc8-*.jar" -Recurse -ErrorAction SilentlyContinue |
    Where-Object { $_.Name -notmatch "sources|javadoc" } | Sort-Object FullName -Descending | Select-Object -First 1 -ExpandProperty FullName
if (-not $ojdbc) {
    $ojdbc = Get-ChildItem -Path (Join-Path $m2 "com\oracle\database\jdbc\ojdbc11") -Filter "ojdbc11-*.jar" -Recurse -ErrorAction SilentlyContinue |
        Where-Object { $_.Name -notmatch "sources|javadoc" } | Sort-Object FullName -Descending | Select-Object -First 1 -ExpandProperty FullName
}
$h2Jar = Get-ChildItem -Path (Join-Path $m2 "com\h2database\h2") -Filter "h2-*.jar" -Recurse -ErrorAction SilentlyContinue |
    Where-Object { $_.Name -notmatch "sources|javadoc" } | Sort-Object FullName -Descending | Select-Object -First 1 -ExpandProperty FullName

if (-not $ojdbc) { throw "ojdbc8/ojdbc11 jar tidak ditemukan di $m2" }
if (-not $h2Jar) { throw "h2 jar tidak ditemukan di $m2. Jalankan 'mvn -Ph2 dependency:resolve' terlebih dahulu." }

# Cari java (JDK 17+ / 25)
$javaExe = "java"
$jdkCandidates = @(
    (Get-ChildItem -Path (Join-Path $env:USERPROFILE "scoop\apps\temurin25-jdk") -Directory -ErrorAction SilentlyContinue | Select-Object -First 1 -ExpandProperty FullName),
    (Get-ChildItem -Path (Join-Path $env:USERPROFILE "scoop\apps\temurin17-jdk") -Directory -ErrorAction SilentlyContinue | Select-Object -First 1 -ExpandProperty FullName)
) | Where-Object { $_ }
if ($jdkCandidates.Count -gt 0) {
    $candExe = Join-Path $jdkCandidates[0] "bin\java.exe"
    if (Test-Path $candExe) { $javaExe = $candExe }
}

$composeFile = Join-Path $localDir "docker-compose.oracle-converter.yml"
$dataDir     = Join-Path $localDir "data"
New-Item -ItemType Directory -Force -Path $dataDir | Out-Null

$h2Base  = Join-Path $dataDir "kpi"
$h2Db    = "$h2Base.mv.db"
$h2Clean = "$h2Base.mv.db.clean"

# Bersihkan file H2 lama bila ada
Remove-Item -LiteralPath $h2Db -Force -ErrorAction SilentlyContinue
Remove-Item -LiteralPath "$h2Base.trace.db" -Force -ErrorAction SilentlyContinue

$env:KPI_DUMP_DIR       = $DumpDir
$env:KPI_CONVERTER_PORT = "$OraclePort"

try {
    Write-Host "[1/5] Menyalakan container sementara Oracle XE 11g..." -ForegroundColor Cyan
    docker compose -f $composeFile up -d
    if ($LASTEXITCODE -ne 0) { throw "Gagal menyalakan container Oracle XE." }

    Write-Host "[2/5] Menunggu Oracle XE healthy (pertama kali ~1-2 menit)..." -ForegroundColor Cyan
    $healthy = $false
    for ($i = 0; $i -lt 60; $i++) {
        $status = docker inspect -f '{{.State.Health.Status}}' kpi-oracle-converter 2>$null
        if ($status -eq "healthy") { $healthy = $true; break }
        Start-Sleep -Seconds 5
    }
    if (-not $healthy) { throw "Oracle XE tidak kunjung healthy dalam 5 menit." }

    Write-Host "[3/5] Membuat schema BADAK_UTIL dan mengimpor kpi_scope.dmp (720 MB)..." -ForegroundColor Cyan
    docker exec kpi-oracle-converter bash -c "sqlplus -S / as sysdba @/db-init/01_create_user.sql"
    if ($LASTEXITCODE -ne 0) { throw "Gagal membuat user BADAK_UTIL." }

    docker exec kpi-oracle-converter bash -c "impdp system/oracle@localhost:1521/XE DIRECTORY=KPI_DUMP_DIR DUMPFILE=kpi_scope.dmp SCHEMAS=BADAK_UTIL TABLE_EXISTS_ACTION=REPLACE NOLOGFILE=Y"
    if ($LASTEXITCODE -ne 0) { throw "impdp gagal." }

    Write-Host "[4/5] Menyalin 21 tabel & 567 BLOB PDF ke H2 + verifikasi + migrasi + seeder..." -ForegroundColor Cyan
    $cp = "$ojdbc;$h2Jar"
    $converter = Join-Path $localDir "tools\OracleToH2Converter.java"
    $sqlDir    = Join-Path $localDir "sql-h2"
    & $javaExe `
        "-Dora.url=jdbc:oracle:thin:@//localhost:$OraclePort/XE" `
        "-Dora.user=BADAK_UTIL" `
        "-Dora.pass=Badak2026" `
        "-Dh2.path=$h2Base" `
        "-Dsql.dir=$sqlDir" `
        "-Duser.timezone=UTC" `
        "-Doracle.jdbc.timezoneAsRegion=false" `
        -cp $cp $converter
    if ($LASTEXITCODE -ne 0) { throw "Konversi Oracle -> H2 gagal." }

    Copy-Item -LiteralPath $h2Db -Destination $h2Clean -Force
    Write-Host "Snapshot bersih tersimpan di: $h2Clean" -ForegroundColor Green
}
finally {
    Write-Host "[5/5] Mematikan & menghapus container sementara Oracle XE..." -ForegroundColor Cyan
    docker compose -f $composeFile down -v
}

Write-Host "`nSELESAI! Selanjutnya jalankan aplikasi TANPA Docker lewat:" -ForegroundColor Green
Write-Host "  powershell -ExecutionPolicy Bypass -File local/scripts/run-h2.ps1" -ForegroundColor Yellow
