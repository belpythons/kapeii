$ErrorActionPreference = "Stop"
$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$localDir  = Split-Path -Parent $scriptDir
$dataDir   = Join-Path $localDir "data"

$h2Db    = Join-Path $dataDir "kpi.mv.db"
$h2Clean = Join-Path $dataDir "kpi.mv.db.clean"

if (-not (Test-Path -LiteralPath $h2Clean)) {
    throw "Snapshot bersih tidak ditemukan: $h2Clean. Jalankan convert-dmp-to-h2.ps1 terlebih dahulu."
}

Remove-Item -LiteralPath (Join-Path $dataDir "kpi.trace.db") -Force -ErrorAction SilentlyContinue
Remove-Item -LiteralPath (Join-Path $dataDir "kpi.lock.db")  -Force -ErrorAction SilentlyContinue
Copy-Item -LiteralPath $h2Clean -Destination $h2Db -Force

Write-Host "Database H2 berhasil di-reset ke kondisi bersih: $h2Db" -ForegroundColor Green
