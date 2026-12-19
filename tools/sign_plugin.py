#!/usr/bin/env python3
"""Creates signature.json for a Strata plugin package directory.

Usage:
    python3 tools/sign_plugin.py <plugin-dir> <ed25519-private-key.pem>

The key can be created with:
    openssl genpkey -algorithm ED25519 -out plugin-key.pem
"""

import base64
import hashlib
import json
import subprocess
import sys
import tempfile
from pathlib import Path

SIGNATURE_FILE = "signature.json"


def find_root(directory: Path) -> Path:
    if (directory / "manifest.json").is_file():
        return directory
    children = [p for p in directory.iterdir() if p.is_dir()]
    if len(children) == 1 and (children[0] / "manifest.json").is_file():
        return children[0]
    raise SystemExit("manifest.json is not at the package root")


def payload(root: Path) -> bytes:
    files = []
    for path in root.rglob("*"):
        if not path.is_file():
            continue
        rel = path.relative_to(root).as_posix()
        if rel == SIGNATURE_FILE:
            continue
        files.append((rel, path))
    lines = []
    for rel, path in sorted(files):
        digest = hashlib.sha256(path.read_bytes()).hexdigest()
        lines.append(f"{digest}  {rel}\n")
    return "".join(lines).encode("utf-8")


def main() -> None:
    if len(sys.argv) != 3:
        raise SystemExit(__doc__)
    root = find_root(Path(sys.argv[1]))
    key = Path(sys.argv[2])
    if not key.is_file():
        raise SystemExit(f"private key not found: {key}")

    with tempfile.NamedTemporaryFile(delete=False) as data:
        data.write(payload(root))
        payload_file = data.name
    try:
        signature = subprocess.check_output(
            ["openssl", "pkeyutl", "-sign", "-inkey", str(key), "-rawin", "-in", payload_file]
        )
        der = subprocess.check_output(
            ["openssl", "pkey", "-in", str(key), "-pubout", "-outform", "DER"]
        )
    finally:
        Path(payload_file).unlink(missing_ok=True)
    if len(signature) != 64:
        raise SystemExit("unexpected Ed25519 signature length")
    public = der[-32:]
    document = {
        "algorithm": "Ed25519",
        "publicKey": base64.b64encode(public).decode("ascii"),
        "signature": base64.b64encode(signature).decode("ascii"),
    }
    (root / SIGNATURE_FILE).write_text(json.dumps(document, indent=2) + "\n", encoding="utf-8")
    print(f"wrote {root / SIGNATURE_FILE}")


if __name__ == "__main__":
    main()
