"""Sign a release APK using the OXIDIZ GMediaProxy keystore."""

import argparse
import base64
import json
import os
from pathlib import Path
import re
import subprocess
import tempfile


CERTIFICATE_SHA256 = "2302c8ef9fbbadb9a007fffae2d1366930560ce545288f50fce4768d5145dd66"


def sign(apk: Path, output: Path, build_tools: Path) -> None:
    credentials = json.loads(os.environ["GMP_SIGNING"])
    keystore_bytes = base64.b64decode(credentials["keystore_base64"], validate=True)
    env = os.environ.copy()
    env.pop("GMP_SIGNING")
    env["GMP_STORE_PASSWORD"] = credentials["store_password"]

    output.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(prefix="gmp-signing-", dir=output.parent) as work_dir:
        work = Path(work_dir)
        keystore = work / "signing.p12"
        keystore.write_bytes(keystore_bytes)
        keystore.chmod(0o600)
        aligned = work / "aligned.apk"
        signed = work / "signed.apk"

        subprocess.run([build_tools / "zipalign", "-P", "16", "-f", "4", apk, aligned], check=True)
        subprocess.run([
            build_tools / "apksigner", "sign", "--ks", keystore, "--ks-type", "PKCS12",
            "--ks-key-alias", credentials["key_alias"], "--ks-pass", "env:GMP_STORE_PASSWORD",
            "--out", signed, aligned,
        ], check=True, env=env)
        certificate_output = subprocess.check_output([
            build_tools / "apksigner", "verify", "--print-certs", signed,
        ], text=True)
        certificates = re.findall(r"^Signer #\d+ certificate SHA-256 digest: (\w+)$",
                                  certificate_output, re.MULTILINE)
        if certificates != [CERTIFICATE_SHA256]:
            raise SystemExit("The signed APK does not have the OXIDIZ GMediaProxy certificate")
        signed.replace(output)

    print(f"Verified OXIDIZ GMediaProxy certificate SHA-256: {CERTIFICATE_SHA256}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk", type=Path)
    parser.add_argument("output", type=Path)
    parser.add_argument("build_tools", type=Path)
    args = parser.parse_args()
    sign(args.apk, args.output, args.build_tools)
