#!/usr/bin/env python3
"""Admin tool for Android Island access codes. Needs:  pip install cryptography

  python3 tools/admin_license.py genkey                 # ONCE: makes admin_private_key.pem + prints the public key
  python3 tools/admin_license.py issue [--days N]       # makes a device-free code (v2) to send to a buyer
  python3 tools/admin_license.py issue ID [--days N]    # legacy v1: code bound to one phone's device ID
  python3 tools/admin_license.py check CODE [ID]        # test a code against the public key in admin_private_key.pem

Keep admin_private_key.pem SECRET and OUTSIDE the app project and any git repo. Anyone with it can make codes.
"""
import argparse, base64, datetime, os, sys
from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import ec

DOMAIN = b"ISLAND-ACCESS-v1"
KEY_FILE = "admin_private_key.pem"
B32 = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

def b32(data: bytes) -> str:
    return base64.b32encode(data).decode().rstrip("=")

def device_bytes(text: str) -> bytes:
    h = text.replace("-", "").replace(" ", "").upper()
    if len(h) != 16 or any(c not in "0123456789ABCDEF" for c in h):
        sys.exit("ID perangkat harus 16 karakter hex (contoh: 1A2B-3C4D-5E6F-7A8B).")
    return bytes.fromhex(h)

def load_key(path):
    with open(path, "rb") as f:
        return serialization.load_pem_private_key(f.read(), password=None)

def cmd_genkey(a):
    if os.path.exists(a.key):
        sys.exit(f"{a.key} sudah ada. Tidak ditimpa (menimpa berarti semua kode lama tidak berlaku).")
    key = ec.generate_private_key(ec.SECP256R1())
    fd = os.open(a.key, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
    with os.fdopen(fd, "wb") as f:
        f.write(key.private_bytes(serialization.Encoding.PEM, serialization.PrivateFormat.PKCS8, serialization.NoEncryption()))
    pub = key.public_key().public_bytes(serialization.Encoding.DER, serialization.PublicFormat.SubjectPublicKeyInfo)
    print("Kunci privat disimpan di:", a.key, "(RAHASIA, backup di tempat aman, jangan masuk proyek/git)")
    print("\nSalin baris ini ke app/src/main/java/com/android/island/security/LicensePublicKey.kt :\n")
    print(f'internal const val LICENSE_PUBLIC_KEY_B64: String = "{base64.b64encode(pub).decode()}"')

def make_code(key, dev: bytes, expiry_day: int) -> str:
    payload = bytes([1]) + dev + expiry_day.to_bytes(2, "big")
    sig = key.sign(DOMAIN + payload, ec.ECDSA(hashes.SHA256()))
    raw = b32(payload + sig)
    return "-".join(raw[i:i + 5] for i in range(0, len(raw), 5))

def make_code_v2(key, serial: bytes, expiry_day: int) -> str:
    payload = bytes([2]) + serial + expiry_day.to_bytes(2, "big")
    sig = key.sign(DOMAIN + payload, ec.ECDSA(hashes.SHA256()))
    raw = b32(payload + sig)
    return "-".join(raw[i:i + 5] for i in range(0, len(raw), 5))

def cmd_issue(a):
    expiry = 0
    if a.days:
        expiry = (datetime.datetime.now(datetime.timezone.utc).date() + datetime.timedelta(days=a.days) - datetime.date(1970, 1, 1)).days
        if not 0 < expiry < 65536:
            sys.exit("Tanggal kedaluwarsa di luar jangkauan.")
    span = "(selamanya)" if not expiry else f"(berlaku {a.days} hari)"
    if a.device:
        code = make_code(load_key(a.key), device_bytes(a.device), expiry)
        print("Kode akses untuk", a.device.upper(), span)
    else:
        serial = os.urandom(4)
        code = make_code_v2(load_key(a.key), serial, expiry)
        print("Kode akses (tanpa ID perangkat) nomor seri", serial.hex().upper(), span)
    print(code)

def cmd_check(a):
    key = load_key(a.key)
    raw = base64.b32decode((lambda t: t + "=" * (-len(t) % 8))("".join(c for c in a.code.upper() if c not in "- \n")))
    version = raw[0]
    plen = {1: 11, 2: 7}.get(version)
    if plen is None:
        sys.exit("TIDAK VALID: versi kode tidak dikenal.")
    payload, sig = raw[:plen], raw[plen:]
    try:
        key.public_key().verify(sig, DOMAIN + payload, ec.ECDSA(hashes.SHA256()))
    except Exception:
        sys.exit("TIDAK VALID: tanda tangan salah.")
    if version == 1:
        if not a.device:
            sys.exit("VALID, tetapi kode lama ini terikat perangkat; beri ID untuk memeriksa.")
        if payload[1:9] != device_bytes(a.device):
            sys.exit("VALID tetapi untuk perangkat lain.")
    print("VALID" + (f" (nomor seri {payload[1:5].hex().upper()})" if version == 2 else " untuk perangkat ini."))

p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
p.add_argument("--key", default=KEY_FILE)
sub = p.add_subparsers(dest="cmd", required=True)
sub.add_parser("genkey").set_defaults(fn=cmd_genkey)
i = sub.add_parser("issue"); i.add_argument("device", nargs="?", default=""); i.add_argument("--days", type=int, default=0); i.set_defaults(fn=cmd_issue)
c = sub.add_parser("check"); c.add_argument("code"); c.add_argument("device", nargs="?", default=""); c.set_defaults(fn=cmd_check)
a = p.parse_args(); a.fn(a)
