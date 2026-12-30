#!/usr/bin/env python3
"""Sign a RimeGua update with the maintainer's existing key, or verify an APK."""
import argparse
import getpass
import io
import os
from pathlib import Path
import re
import subprocess
import tempfile
import zipfile

PACKAGE = "com.local.waylith.port.custom"
BASE_CODE = 73
# apksigner verify --print-certs RimeGua-1.0.8.apk
CERT = "fbae0ca2461e23894f3f3363f28a4c4ec8ae397a6ebee7374d7b05156d8aa3c3"


def run(*command, env=None):
    return subprocess.run(command, check=True, stdout=subprocess.PIPE, env=env,
                          encoding="utf-8", errors="replace").stdout


def check_apk(bt, apk, minimum):
    exe = ".exe" if os.name == "nt" else ""
    info = run(bt / ("aapt2" + exe), "dump", "badging", apk)
    match = re.search(r"^package: name='([^']+)' versionCode='([0-9]+)'", info, re.M)
    if not match or match[1] != PACKAGE or int(match[2]) < minimum:
        raise ValueError(f"Expected {PACKAGE} with versionCode >= {minimum}")
    run(bt / ("zipalign" + exe), "-c", "-p", "4", apk)
    with zipfile.ZipFile(apk) as outer:
        stamp = outer.read("assets/payload.txt")
        if not (stamp.startswith(b"port ") or (match[2] == "73" and stamp.startswith(b"rg108-"))):
            raise ValueError("Expected a port-only build (PAYLOAD=port)")
        with zipfile.ZipFile(io.BytesIO(outer.read("assets/payload.zip"))) as payload:
            if "setup/version.txt" not in payload.namelist() or any(
                name.lower().startswith(("game/data/", "game/assembly-csharp.dll", "game/assets.zip"))
                for name in payload.namelist()
            ):
                raise ValueError("Unexpected game payload")
    print(match[0])


def verify(signer, apk):
    info = run(*signer, "verify", "--verbose", "--print-certs", apk)
    certs = re.findall(r"^Signer #\d+ certificate SHA-256 digest: (\w+)$", info, re.M)
    if certs != [CERT] or not re.search(r"^Number of signers: 1$", info, re.M):
        raise ValueError("Signing certificate does not match RimeGua 1.0.8")
    if not re.search(r"^Verified using v2 scheme .*: true$", info, re.M):
        raise ValueError("APK Signature Scheme v2 required for Android 8")
    print("Verified RimeGua 1.0.8 certificate SHA-256", CERT)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk", type=Path)
    parser.add_argument("--build-tools", type=Path, required=True)
    mode = parser.add_mutually_exclusive_group(required=True)
    mode.add_argument("--verify-only", action="store_true")
    mode.add_argument("--keystore", type=Path, help="Existing release keystore")
    parser.add_argument("--out", type=Path, help="New signed APK path")
    args = parser.parse_args()
    java = Path(os.environ["JAVA_HOME"]) / "bin/java" if os.getenv("JAVA_HOME") else "java"
    signer = [java, "-jar", args.build_tools / "lib/apksigner.jar"]
    if args.verify_only:
        if args.out:
            parser.error("--verify-only does not write an APK")
        check_apk(args.build_tools, args.apk, BASE_CODE)
        verify(signer, args.apk)
        return

    if not args.keystore.is_file():
        parser.error("Missing original keystore. No key will be generated.")
    if not args.out or args.out.exists() or args.out.suffix.lower() != ".apk":
        parser.error("Specify a new .apk path with --out")
    check_apk(args.build_tools, args.apk, BASE_CODE + 1)
    password = os.getenv("PORT17_KS_PASS") or getpass.getpass("Keystore password: ")
    with tempfile.TemporaryDirectory(dir=args.out.parent) as tmp:
        signed = Path(tmp) / "signed.apk"
        run(*signer, "sign", "--ks", args.keystore, "--ks-pass", "env:PORT17_KS_PASS",
            "--key-pass", "env:PORT17_KS_PASS", "--v4-signing-enabled", "false",
            "--out", signed, args.apk, env=dict(os.environ, PORT17_KS_PASS=password))
        verify(signer, signed)
        check_apk(args.build_tools, signed, BASE_CODE + 1)
        # Publish only a verified APK and never overwrite an existing file.
        if os.name == "nt":
            signed.rename(args.out)
        else:
            os.link(signed, args.out)
    print("Signed", args.out)


if __name__ == "__main__":
    try:
        main()
    except (OSError, ValueError, KeyError, zipfile.BadZipFile, subprocess.CalledProcessError) as exc:
        raise SystemExit(f"Release check failed: {exc}")
