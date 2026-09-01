#!/usr/bin/env bash
# smoke_test.sh — smoke test + parity untuk KPI Portal (produksi)
#
# Environment:
#   KPI_BASE_URL   URL publik, default https://portal.badaklng.home/kpi
#   KPI_SMOKE_USER badge ber-ACL utk upload (default 132083)
#   KPI_SMOKE_TARGET target_name yang dimiliki badge (default "IT Section")
#   KPI_DENY_USER   badge untuk uji deny (default presdir)
#   KPI_DENY_TARGET target yang TIDAK dimiliki badge deny (default "DIRECTORATE")
#
# Exit 0 jika semua uji lulus, selain itu >0.
set -uo pipefail

BASE_URL="${KPI_BASE_URL:-https://portal.badaklng.home/kpi}"
UPLOAD_USER="${KPI_SMOKE_USER:-132083}"
ACL_TARGET="${KPI_SMOKE_TARGET:-IT Section}"
DENY_USER="${KPI_DENY_USER:-presdir}"
DENY_TARGET="${KPI_DENY_TARGET:-DIRECTORATE}"

WORKDIR="$(mktemp -d)"
trap 'rm -rf "$WORKDIR"' EXIT
PASS=0; FAIL=0

ok()  { echo "  [OK] $1"; PASS=$((PASS+1)); }
bad() { echo "  [FAIL] $1"; FAIL=$((FAIL+1)); }

check_health() {
  echo "== 1. health (db + ldap) =="
  local j
  j=$(curl -sS --max-time 20 "$BASE_URL/api/kpi/health") || { bad "health curl gagal"; return; }
  echo "$j" | head -c 300; echo
  if echo "$j" | python3 -c "
import sys,json
d=json.load(sys.stdin)
assert d.get('db',{}).get('ok') is True, 'db.ok != true'
assert d.get('ldap',{}).get('ok') is True, 'ldap.ok != true'
" 2>/dev/null; then ok "health db.ok+ldap.ok"; else bad "health db.ok+ldap.ok"; fi
}

check_root() {
  echo "== 2. root redirect =="
  local code
  code=$(curl -s -o /dev/null -w '%{http_code}' --max-time 20 "$BASE_URL/")
  if [ "$code" = "302" ] || [ "$code" = "200" ]; then ok "root -> $code"; else bad "root -> $code"; fi
  echo "   Location: $(curl -s -D - -o /dev/null --max-time 20 "$BASE_URL/" | grep -i '^Location:' | tr -d '\r' | awk '{print $2}')"
}

check_pics() {
  echo "== 3. pics: PIC section + pic.html drill-down =="
  local j
  j=$(curl -sS --max-time 20 "$BASE_URL/api/kpi/pics?target=$(python3 -c "import urllib.parse,sys;print(urllib.parse.quote('$ACL_TARGET'))")&year=2025") || { bad "pics curl gagal"; return; }
  echo "   $j"
  if echo "$j" | python3 -c "
import sys,json
d=json.load(sys.stdin)
assert d.get('ok') is True, 'pics ok != true'
items=d.get('items') or []
assert any(item.get('target_name')=='$ACL_TARGET' and item.get('username')=='$UPLOAD_USER' for item in items), 'PIC tidak memuat $UPLOAD_USER untuk $ACL_TARGET'
" 2>/dev/null; then ok "pics memuat PIC $UPLOAD_USER utk $ACL_TARGET"; else bad "pics endpoint"; fi

  if curl -sS --max-time 20 "$BASE_URL/2025/pic.html?target=$(python3 -c "import urllib.parse;print(urllib.parse.quote('$ACL_TARGET'))")" | grep -q "PIC"; then
    ok "pic.html drill-down tersedia"
  else
    bad "pic.html drill-down"
  fi
}

check_static() {
  echo "== 3. static grid index.html =="
  if curl -sS --max-time 20 "$BASE_URL/2025/index.html" | grep -q "Key Performance Indicator"; then
    ok "index.html memuat grid"
  else
    bad "index.html tidak memuat grid"
  fi
}

make_pdf() { # file
  printf '%%PDF-1.4\n1 0 obj<</Type/Catalog/Pages 2 0 R>>endobj\ntrailer<</Root 1 0 R>>\n%%%%EOF\n' > "$1"
}

upload() { # user target period file   (badge-only: no password)
  curl -sS --max-time 90 -X POST "$BASE_URL/api/kpi/upload" \
    -F "username=$1" \
    -F "target_name=$2" -F "period_index=$3" \
    -F "pdf_file=@$4;type=application/pdf"
}

check_roundtrip() {
  echo "== 4. upload (badge ber-ACL) =="
  make_pdf "$WORKDIR/smoke.pdf"
  local up docid
  up=$(upload "$UPLOAD_USER" "$ACL_TARGET" 0 "$WORKDIR/smoke.pdf")
  echo "   $up"
  docid=$(echo "$up" | python3 -c "
import sys,json
d=json.load(sys.stdin)
assert d.get('ok') is True, 'upload ok != true'
print(d['doc_id'])
" 2>/dev/null) || { bad "upload gagal"; return; }
  ok "upload doc_id=$docid"

  echo "== 5. docs memuat dokumen (retry 35s, cache TTL) =="
  local found=""
  for i in $(seq 1 35); do
    if curl -sS --max-time 20 "$BASE_URL/api/kpi/docs?year=2025" | grep -q "\"doc_id\":$docid"; then
      found=1; break
    fi
    sleep 1
  done
  if [ -n "$found" ]; then ok "docs memuat doc_id=$docid"; else bad "docs tidak memuat doc_id=$docid"; fi

  echo "== 6. download file =="
  local dl
  dl=$(curl -sS -o "$WORKDIR/out.pdf" -w '%{http_code}' --max-time 40 "$BASE_URL/api/kpi/file?id=$docid&dl=0")
  if [ "$dl" = "200" ] && [ -s "$WORKDIR/out.pdf" ]; then
    ok "download 200 ($(wc -c < "$WORKDIR/out.pdf") B)"
  else
    bad "download $dl"
  fi

  echo "== 7. delete =="
  local del
  del=$(curl -sS --max-time 40 -X POST "$BASE_URL/api/kpi/delete" \
        -H 'Content-Type: application/json' \
        -d "{\"username\":\"$UPLOAD_USER\",\"doc_id\":$docid}")
  echo "   $del"
  if echo "$del" | python3 -c "import sys,json;d=json.load(sys.stdin);assert d.get('ok') is True, d" 2>/dev/null; then
    ok "delete ok"
  else
    bad "delete gagal"
  fi
}

check_deny() {
  echo "== 8. deny: badge tanpa ACL -> 403 =="
  make_pdf "$WORKDIR/d.pdf"
  local r
  r=$(upload "$DENY_USER" "$DENY_TARGET" 0 "$WORKDIR/d.pdf")
  echo "   $r"
  if echo "$r" | grep -q "Akun ini tidak punya akses"; then ok "403 ACL"; else bad "403 ACL: $r"; fi

  echo "== 8b. deny: badge tak dikenal -> 403 =="
  r=$(upload "999999" "$ACL_TARGET" 0 "$WORKDIR/d.pdf")
  echo "   $r"
  if echo "$r" | grep -q "Nomor badge tidak dikenal"; then ok "403 unknown badge"; else bad "403 unknown badge: $r"; fi

  echo "== 9. deny: file >30 MiB -> 413 =="
  dd if=/dev/zero of="$WORKDIR/big.pdf" bs=1M count=31 2>/dev/null
  printf '%%PDF-1.4\n' | dd of="$WORKDIR/big.pdf" conv=notrunc 2>/dev/null
  r=$(upload "$UPLOAD_USER" "$ACL_TARGET" 0 "$WORKDIR/big.pdf")
  echo "   $r"
  if echo "$r" | grep -q "File melebihi 30 MB"; then ok "413 ukuran"; else bad "413 ukuran: $r"; fi

  echo "== 10. deny: non-PDF -> 400 =="
  printf 'This is definitely not a pdf' > "$WORKDIR/fake.pdf"
  r=$(upload "$UPLOAD_USER" "$ACL_TARGET" 0 "$WORKDIR/fake.pdf")
  echo "   $r"
  if echo "$r" | grep -q "File harus berupa PDF"; then ok "400 non-PDF"; else bad "400 non-PDF: $r"; fi

  echo "== 11. delete doc tak dikenal -> 404 =="
  r=$(curl -sS --max-time 40 -X POST "$BASE_URL/api/kpi/delete" \
       -H 'Content-Type: application/json' \
       -d "{\"username\":\"$UPLOAD_USER\",\"doc_id\":999999}")
  echo "   $r"
  if echo "$r" | grep -q "Dokumen tidak ditemukan"; then ok "404 unknown doc"; else bad "404 unknown doc: $r"; fi
}

echo "== Smoke Test KPI Portal: $BASE_URL =="
check_health
check_root
check_static
check_pics
check_roundtrip
check_deny
echo "================================================="
echo "PASS=$PASS FAIL=$FAIL"
[ "$FAIL" -eq 0 ]
