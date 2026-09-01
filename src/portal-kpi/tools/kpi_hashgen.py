#!/usr/bin/env python3
"""tools/kpi_hashgen.py - generate / verify PBKDF2-HMAC-SHA256 hashes for
KPI_ACL_USER_T.PASSWORD_HASH.

FORMAT (wajib inline dengan verifyPasswordHash di KpiAuthService.java):
    <iterations>$<salt_HEX>$<hash_HEX>

Paritas dengan Java:
    - PBKDF2WithHmacSHA256 (hashlib.pbkdf2_hmac('sha256', ...))
    - salt 16 byte random (sec, dari os.urandom)
    - hash 32 byte (dklen=32); panjang jika-tidak sesuai => dipakai byte
      expected.length dari stored (verifikasi Java menggunakan
      expected.length*8 bits). Tool ini default dklen=32 agar konsisten
      dengan seed produksi (32 byte = SHA-256 output).

CONTOH PEMAKAIAN
    # generate hash baru (security-only, password via stdin/biar tidak
    # masuk ke shell history):
        python tools/kpi_hashgen.py generate
    # dengan iterasi khusus:
        python tools/kpi_hashgen.py generate --iterations 200000
    # verifikasi hash yang ada (misal seed H2 / seed DDL) terhadap password:
        python tools/kpi_hashgen.py verify "200000$MkOq...$..." admin123
    # jalankan smoke (self-check format, tanpa menyentuh DB):
        python tools/kpi_hashgen.py --self-test

KELUARAN
    hash tercetak ke stdout. SALIN HASH KE 05_kpi_seed_acl.sql PRODUKSI
    (bukan ke repo dev) dan jangan pernah commit password plaintext.
"""

import argparse
import getpass
import hashlib
import os
import secrets
import sys

DEFAULT_ITERATIONS = 200000
SALT_BYTES = 16
DIGEST_BYTES = 32


def generate_hash(password: str, iterations: int = DEFAULT_ITERATIONS) -> str:
    salt = secrets.token_bytes(SALT_BYTES)
    dk = hashlib.pbkdf2_hmac("sha256", password.encode("utf-8"), salt, iterations, dklen=DIGEST_BYTES)
    return "{}${}${}".format(iterations, salt.hex(), dk.hex())


def verify_hash(password: str, stored: str) -> bool:
    try:
        parts = stored.split("$")
        if len(parts) != 3:
            return False
        iterations = int(parts[0])
        salt = bytes.fromhex(parts[1])
        expected = bytes.fromhex(parts[2])
        dk = hashlib.pbkdf2_hmac(
            "sha256", password.encode("utf-8"), salt, iterations, dklen=len(expected)
        )
        return secrets.compare_digest(expected, dk)
    except (ValueError, TypeError):
        return False


def self_test() -> None:
    cases = [
        ("admin123", "200000$MkOqEOPgHBAW/WCmcFSDDQ==$8trpLjjoyxSQO+Y+dBU6A2PYNFozpMtF8u3e9dpxQ2Y=", False),  # base64 legacy -> HARUS salah
        ("admin123", "200000$3243aa10e3e01c1016fd60a67054830d$f2dae92e38e8cb14903be63e74153a0363d8345a33a4cb45f2eddef5da714366", True),  # hex seed H2
        ("admin123", "200000$"+ (os.urandom(16).hex()) + "$" + (b"\x00"*32).hex(), False),
    ]
    for pw, stored, want in cases:
        got = verify_hash(pw, stored)
        status = "OK " if got == want else "FAIL"
        print(f"[{status}] verify('{stored}') -> {got} (expected {want})")
        if got != want:
            sys.exit(1)
    new = generate_hash("smoke", DEFAULT_ITERATIONS)
    if not verify_hash("smoke", new):
        print("[FAIL] generate->verify roundtrip")
        sys.exit(1)
    print("[OK ] generate/verify roundtrip")


def main() -> None:
    p = argparse.ArgumentParser(description="KPI PBKDF2-HMAC-SHA256 hash tool")
    p.add_argument("--self-test", action="store_true", help="smoke check internal, tanpa password/DB")
    sub = p.add_subparsers(dest="cmd")
    g = sub.add_parser("generate", help="hash baru (password via prompt)")
    g.add_argument("--iterations", type=int, default=DEFAULT_ITERATIONS, help=f"iterasi (default {DEFAULT_ITERATIONS})")
    g.add_argument("--password", help="password langsung (hindari di shell history)")
    v = sub.add_parser("verify", help="verifikasi stored hash")
    v.add_argument("stored", help="hash $iters$salt$hash")
    v.add_argument("password", help="password plain")
    args = p.parse_args()

    if args.self_test:
        self_test()
    elif args.cmd == "generate":
        pw = args.password if args.password else getpass.getpass("password: ")
        if not pw:
            sys.exit("password kosong")
        print(generate_hash(pw, args.iterations))
    elif args.cmd == "verify":
        ok = verify_hash(args.password, args.stored)
        print("OK" if ok else "SALAH")
        sys.exit(0 if ok else 1)
    else:
        p.print_help()
        sys.exit(1)


if __name__ == "__main__":
    main()