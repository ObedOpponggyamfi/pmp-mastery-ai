#!/usr/bin/env bash
# Signs the app that volunteers download. The private key is never kept in this repository.
# Usage: tools/sign_release.sh unsigned-or-test-signed.apk private-key.p12 password-file output.apk
set -euo pipefail
tmp=$(mktemp)
trap 'rm -f "$tmp"' EXIT
zipalign -f -p 4 "$1" "$tmp"
apksigner sign --ks "$2" --ks-type PKCS12 --ks-key-alias pmp-mastery-ai --ks-pass "file:$3" --v1-signing-enabled false --v2-signing-enabled true --v3-signing-enabled true --out "$4" "$tmp"
rm -f "$4.idsig"
apksigner verify --print-certs "$4" | grep -E "DN|SHA-256"
