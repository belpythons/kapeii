#!/usr/bin/env bash
# check_ldap.sh — uji TCP + bind LDAP untuk KPI Portal (produksi)
#
# Contoh:
#   LDAP_BIND_DN='cn=12345,o=users' LDAP_BIND_PW='<secret>' \
#     bash check_ldap.sh rldapbtg.badaklng.com 389
set -u

HOST="${1:-rldapbtg.badaklng.com}"
PORT="${2:-389}"

echo "== TCP $HOST:$PORT =="
if timeout 5 bash -c "echo > /dev/tcp/$HOST/$PORT" 2>/dev/null; then
  echo "TCP OK"
else
  echo "TCP GAGAL ($HOST:$PORT tidak terbuka / timeout)"
  exit 1
fi

if command -v ldapsearch >/dev/null 2>&1; then
  echo "== BIND (ldapsearch, base o=users, -s base) =="
  if ldapsearch -x -H "ldap://$HOST:$PORT" \
      -D "$LDAP_BIND_DN" -w "$LDAP_BIND_PW" \
      -b "o=users" -s base "(objectClass=*)" >/dev/null 2>&1; then
    echo "LDAP BIND OK"
  else
    echo "LDAP BIND GAGAL (cek DN/password/batas ACL)"
    exit 2
  fi
else
  echo "(ldapsearch tidak terpasang; hanya tes TCP yang dijalankan)"
fi

echo "OK"
