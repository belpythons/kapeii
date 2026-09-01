# smoke_test.ps1 — smoke test KPI Portal (produksi) via Invoke-RestMethod / curl.exe
#
# Environment:
#   $env:KPI_BASE_URL  URL publik, default https://portal.badaklng.home/kpi
#   $env:KPI_SMOKE_USER  badge ber-ACL (default 132083)
#   $env:KPI_SMOKE_TARGET (default "IT Section")
#   $env:KPI_DENY_USER    badge utk uji deny (default presdir)
#   $env:KPI_DENY_TARGET  (default "DIRECTORATE")
#
# Contoh:
#   .\smoke_test.ps1
$ErrorActionPreference = 'Stop'

$BASE_URL    = $env:KPI_BASE_URL ?? 'https://portal.badaklng.home/kpi'
$UploadUser  = $env:KPI_SMOKE_USER ?? '132083'
$AclTarget   = $env:KPI_SMOKE_TARGET ?? 'IT Section'
$DenyUser    = $env:KPI_DENY_USER ?? 'presdir'
$DenyTarget  = $env:KPI_DENY_TARGET ?? 'DIRECTORATE'
$Year        = 2025

$global:Pass = 0; $global:Fail = 0
function ok($m)  { Write-Host "  [OK] $m" -ForegroundColor Green; $global:Pass++ }
function bad($m) { Write-Host "  [FAIL] $m" -ForegroundColor Red;   $global:Fail++ }

$tmp = Join-Path ([System.IO.Path]::GetTempPath()) ("kpi-smoke-" + [guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $tmp | Out-Null
function Make-Pdf([string]$p) {
  $bytes = [System.Text.Encoding]::ASCII.GetBytes("%PDF-1.4`n1 0 obj<</Type/Catalog/Pages 2 0 R>>endobj`ntrailer<</Root 1 0 R>>`n%%EOF`n")
  [System.IO.File]::WriteAllBytes($p, $bytes)
}

function Post-Json([string]$path, [hashtable]$body) {
  $json = $body | ConvertTo-Json -Compress
  return Invoke-RestMethod -Uri "$BASE_URL$path" -Method Post -ContentType 'application/json' -Body $json -TimeoutSec 60
}

function Upload-Form([string]$user, [string]$target, [int]$period, [string]$file) {
  return & curl.exe -sS --max-time 90 -X POST "$BASE_URL/api/kpi/upload" `
    -F "username=$user" `
    -F "target_name=$target" -F "period_index=$period" `
    -F "pdf_file=@$file;type=application/pdf"
}

Write-Host "== Smoke Test KPI Portal: $BASE_URL =="

# 1. health
Write-Host "== 1. health (db + ldap) =="
try {
  $h = Invoke-RestMethod -Uri "$BASE_URL/api/kpi/health" -TimeoutSec 20
  Write-Host ("   db.ok={0} ldap.ok={1}" -f $h.db.ok, $h.ldap.ok)
  if ($h.db.ok -and $h.ldap.ok) { ok 'health db.ok+ldap.ok' } else { bad 'health db.ok+ldap.ok' }
} catch { bad "health: $_" }

# 2. root redirect
Write-Host "== 2. root redirect =="
try {
  $r = Invoke-WebRequest -Uri "$BASE_URL/" -MaximumRedirection 0 -TimeoutSec 20 -ErrorAction SilentlyContinue
  ok "root -> $($r.StatusCode)"
} catch {
  $code = $_.Exception.Response.StatusCode.value__
  if ($code -eq 302 -or $code -eq 200) { ok "root -> $code" } else { bad "root -> $code" }
}

# 3. static grid
Write-Host "== 3. static grid index.html =="
try {
  $html = Invoke-WebRequest -Uri "$BASE_URL/2025/index.html" -TimeoutSec 20
  if ($html.Content -match 'Key Performance Indicator') { ok 'index.html memuat grid' } else { bad 'index.html tidak memuat grid' }
} catch { bad "index.html: $_" }

# 3b. pics endpoint + pic.html drill-down
Write-Host "== 3b. pics: PIC section + pic.html drill-down =="
$encTarget = [uri]::EscapeDataString($AclTarget)
try {
  $pics = Invoke-RestMethod -Uri "$BASE_URL/api/kpi/pics?target=$encTarget&year=$Year" -TimeoutSec 20
  $has = @($pics.items | Where-Object { $_.target_name -eq $AclTarget -and $_.username -eq $UploadUser }).Count -gt 0
  if ($pics.ok -and $has) { ok "pics memuat PIC $UploadUser utk $AclTarget" } else { bad "pics endpoint: $($pics | ConvertTo-Json -Compress)" }
} catch { bad "pics: $_" }
try {
  $picHtml = Invoke-WebRequest -Uri "$BASE_URL/2025/pic.html?target=$encTarget" -TimeoutSec 20
  if ($picHtml.Content -match 'PIC') { ok 'pic.html drill-down tersedia' } else { bad 'pic.html drill-down' }
} catch { bad "pic.html: $_" }


# 4. upload roundtrip
Write-Host "== 4. upload (badge ber-ACL) =="
$upFile = Join-Path $tmp 'smoke.pdf'; Make-Pdf $upFile
$raw = Upload-Form $UploadUser $AclTarget 0 $upFile
Write-Host "   $raw"
$up = $raw | ConvertFrom-Json
if ($up.ok) { ok "upload doc_id=$($up.doc_id)" } else { bad "upload gagal: $raw" }
$docId = [int]$up.doc_id

# 5. docs memuat dokumen
Write-Host "== 5. docs memuat dokumen (retry 35s) =="
$found = $false
for ($i = 0; $i -lt 35; $i++) {
  try {
    $docs = Invoke-RestMethod -Uri "$BASE_URL/api/kpi/docs?year=$Year" -TimeoutSec 20
    if ($docs.items.doc_id -contains $docId) { $found = $true; break }
  } catch {}
  Start-Sleep -Seconds 1
}
if ($found) { ok "docs memuat doc_id=$docId" } else { bad "docs tidak memuat doc_id=$docId" }

# 6. download
Write-Host "== 6. download file =="
$outFile = Join-Path $tmp 'out.pdf'
try {
  Invoke-WebRequest -Uri "$BASE_URL/api/kpi/file?id=$docId&dl=0" -OutFile $outFile -TimeoutSec 60
  $len = (Get-Item $outFile).Length
  if ($len -gt 0) { ok "download 200 ($len B)" } else { bad 'download 0 B' }
} catch { bad "download: $_" }

# 7. delete
Write-Host "== 7. delete =="
try {
  $del = Post-Json '/api/kpi/delete' @{ username = $UploadUser; doc_id = $docId }
  if ($del.ok) { ok 'delete ok' } else { bad "delete: $($del | ConvertTo-Json -Compress)" }
} catch { bad "delete: $_" }

# 8. deny 403
Write-Host "== 8. deny: badge tanpa ACL -> 403 =="
$dFile = Join-Path $tmp 'd.pdf'; Make-Pdf $dFile
$raw = Upload-Form $DenyUser $DenyTarget 0 $dFile
Write-Host "   $raw"
if ($raw -match 'Akun ini tidak punya akses') { ok '403 ACL' } else { bad "403 ACL: $raw" }

# 8b. deny unknown badge
Write-Host "== 8b. deny: badge tak dikenal -> 403 =="
$raw = Upload-Form '999999' $AclTarget 0 $dFile
Write-Host "   $raw"
if ($raw -match 'Nomor badge tidak dikenal') { ok '403 unknown badge' } else { bad "403 unknown badge: $raw" }

# 9. deny 413
Write-Host "== 9. deny: file >30 MiB -> 413 =="
$bigFile = Join-Path $tmp 'big.pdf'
$fs = [System.IO.File]::OpenWrite($bigFile)
$zeros = New-Object byte[] (1MB)
for ($k = 0; $k -lt 31; $k++) { $fs.Write($zeros, 0, $zeros.Length) }
$fs.Write([System.Text.Encoding]::ASCII.GetBytes('%PDF-1.4'), 0, 7)
$fs.Close()
$raw = Upload-Form $UploadUser $AclTarget 0 $bigFile
Write-Host "   $raw"
if ($raw -match 'File melebihi 30 MB') { ok '413 ukuran' } else { bad "413 ukuran: $raw" }

# 10. deny 400 non-PDF
Write-Host "== 10. deny: non-PDF -> 400 =="
$fakeFile = Join-Path $tmp 'fake.pdf'
[System.IO.File]::WriteAllText($fakeFile, 'This is definitely not a pdf')
$raw = Upload-Form $UploadUser $AclTarget 0 $fakeFile
Write-Host "   $raw"
if ($raw -match 'File harus berupa PDF') { ok '400 non-PDF' } else { bad "400 non-PDF: $raw" }

# 11. deny 404 unknown doc
Write-Host "== 11. delete doc tak dikenal -> 404 =="
$raw = & curl.exe -sS --max-time 40 -X POST "$BASE_URL/api/kpi/delete" `
  -H 'Content-Type: application/json' `
  -d '{"username":"'$UploadUser'","doc_id":999999}'
Write-Host "   $raw"
if ($raw -match 'Dokumen tidak ditemukan') { ok '404 unknown doc' } else { bad "404 unknown doc: $raw" }

Remove-Item -Recurse -Force $tmp -ErrorAction SilentlyContinue

Write-Host "================================================="
Write-Host "PASS=$global:Pass FAIL=$global:Fail"
if ($global:Fail -gt 0) { exit 1 } else { exit 0 }
