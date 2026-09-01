#!/usr/bin/env bash
# publish_release.sh — build kpi.war lalu unggah sebagai aset Gitea Release.
#
# WAR adalah hasil build (63 MB, biner, berubah total tiap build) sehingga
# TIDAK di-commit ke git — history akan tumbuh 63 MB per versi dan tidak bisa
# dikecilkan tanpa rewrite. Gitea Releases menyimpannya di luar object store
# git, jadi ter-versioning tanpa membebani clone.
#
# Environment:
#   GITEA_TOKEN  (wajib) personal access token, scope: write:repository
#                Buat di: https://gitea.badaklng.com/user/settings/applications
#   TAG          (wajib) tag rilis, mis. v1.0.0 atau 2026.09.01
#   GITEA_URL    default https://gitea.badaklng.com
#   GITEA_REPO   default PTB_IT/kpi
#   MVN_PROFILE  default prod
#   SKIP_BUILD   set ke 1 untuk mengunggah target/kpi.war yang sudah ada
#
# Contoh:
#   GITEA_TOKEN=xxx TAG=v1.0.0 ./scripts/prod/publish_release.sh
set -euo pipefail

GITEA_URL="${GITEA_URL:-https://gitea.badaklng.com}"
GITEA_REPO="${GITEA_REPO:-PTB_IT/kpi}"
MVN_PROFILE="${MVN_PROFILE:-prod}"
API="$GITEA_URL/api/v1/repos/$GITEA_REPO"

: "${GITEA_TOKEN:?GITEA_TOKEN belum diset — buat token di $GITEA_URL/user/settings/applications}"
: "${TAG:?TAG belum diset — mis. TAG=v1.0.0}"

PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
WAR="$PROJECT_DIR/target/kpi.war"

if [ "${SKIP_BUILD:-0}" != "1" ]; then
  echo "== build ($MVN_PROFILE) =="
  (cd "$PROJECT_DIR" && mvn -P"$MVN_PROFILE" clean package -DskipTests -q)
fi

[ -f "$WAR" ] || { echo "ERROR: $WAR tidak ada. Jalankan tanpa SKIP_BUILD=1."; exit 1; }

# Jaring pengaman: WAR yang membawa PDF berarti exclude di pom.xml jebol dan
# artefak membengkak dari 63 MB ke 246 MB. Lebih baik gagal di sini.
if unzip -l "$WAR" | grep -qi '\.pdf$'; then
  echo "ERROR: kpi.war memuat PDF — periksa <resources><excludes> di pom.xml."
  exit 1
fi
echo "== WAR siap: $(du -h "$WAR" | cut -f1) =="

auth=(-H "Authorization: token $GITEA_TOKEN")

# ponytail: JSON di-parse dengan sed/grep supaya skrip jalan di server tanpa jq.
# Cukup untuk bentuk respons Gitea 1.24; ganti ke jq kalau formatnya berubah.

# Gitea mengembalikan rilis yang sudah ada lewat endpoint by-tag; pakai ulang
# supaya skrip idempoten (mis. saat mengunggah ulang setelah build gagal).
id=$(curl -sS "${auth[@]}" "$API/releases/tags/$TAG" | sed -n 's/.*"id":\([0-9]*\).*/\1/p' | head -1)

if [ -z "$id" ]; then
  echo "== membuat release $TAG =="
  id=$(curl -sS -X POST "${auth[@]}" -H "Content-Type: application/json" \
        -d "{\"tag_name\":\"$TAG\",\"name\":\"$TAG\",\"body\":\"KPI Portal $TAG\"}" \
        "$API/releases" | sed -n 's/.*"id":\([0-9]*\).*/\1/p' | head -1)
  [ -n "$id" ] || { echo "ERROR: gagal membuat release (token/permission?)"; exit 1; }
else
  echo "== release $TAG sudah ada (id=$id), menimpa aset =="
  old=$(curl -sS "${auth[@]}" "$API/releases/$id/assets" \
        | tr ',' '\n' | grep -B2 '"name":"kpi.war"' | sed -n 's/.*"id":\([0-9]*\).*/\1/p' | head -1)
  [ -n "$old" ] && curl -sS -X DELETE "${auth[@]}" "$API/releases/$id/assets/$old" >/dev/null
fi

echo "== mengunggah kpi.war =="
curl -sS -X POST "${auth[@]}" -F "attachment=@$WAR;filename=kpi.war" \
     "$API/releases/$id/assets?name=kpi.war" >/dev/null

echo
echo "Selesai. Unduh di server produksi dengan:"
echo "  curl -fL -o kpi.war $GITEA_URL/$GITEA_REPO/releases/download/$TAG/kpi.war"
