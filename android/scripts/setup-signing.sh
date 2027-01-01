#!/usr/bin/env bash
set -euo pipefail

# Generates a permanent Android release signing keystore for Tally,
# prints SHA-1 / SHA-256 for Firebase Console Google Sign-In,
# and uploads the 4 required GitHub Secrets automatically if `gh` CLI is logged in.

KEYSTORE_PATH="${1:-tally-release.jks}"
KEY_ALIAS="${2:-tally-release}"

if [ -f "$KEYSTORE_PATH" ]; then
  echo "Keystore '$KEYSTORE_PATH' already exists. Reusing it."
else
  read -r -s -p "Enter keystore password (min 6 chars, press Enter for random): " KEYSTORE_PASS
  echo ""
  if [ -z "$KEYSTORE_PASS" ]; then
    KEYSTORE_PASS="$(openssl rand -hex 16)"
    echo "Generated password (SAVE THIS SAFELY): $KEYSTORE_PASS"
  fi
  keytool -genkeypair -v \
    -keystore "$KEYSTORE_PATH" \
    -alias "$KEY_ALIAS" \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass "$KEYSTORE_PASS" \
    -keypass "$KEYSTORE_PASS" \
    -dname "CN=Tally Money Calendar, O=Tally, C=VN"
fi

if [ -z "${KEYSTORE_PASS:-}" ]; then
  read -r -s -p "Enter password for '$KEYSTORE_PATH': " KEYSTORE_PASS
  echo ""
fi

SHA1="$(keytool -list -v -keystore "$KEYSTORE_PATH" -alias "$KEY_ALIAS" -storepass "$KEYSTORE_PASS" | awk -F'SHA1: ' '/SHA1:/{print $2; exit}' | tr -d ' ')"
SHA256="$(keytool -list -v -keystore "$KEYSTORE_PATH" -alias "$KEY_ALIAS" -storepass "$KEYSTORE_PASS" | awk -F'SHA256: ' '/SHA256:/{print $2; exit}' | tr -d ' ')"

if base64 -w 0 "$KEYSTORE_PATH" >/dev/null 2>&1; then
  B64="$(base64 -w 0 "$KEYSTORE_PATH")"
else
  B64="$(base64 < "$KEYSTORE_PATH" | tr -d '\n')"
fi

echo ""
echo "===================================================="
echo "Tally Release Signing Ready (DO NOT COMMIT .jks!)"
echo "===================================================="
echo "SHA-1   : $SHA1"
echo "SHA-256 : $SHA256"
echo "Alias   : $KEY_ALIAS"
echo ""

if command -v gh >/dev/null 2>&1 && gh auth status >/dev/null 2>&1; then
  echo "Detected authenticated GitHub CLI — attempting to upload 4 secrets..."
  if printf '%s' "$B64" | gh secret set ANDROID_KEYSTORE_BASE64 2>/dev/null \
    && printf '%s' "$KEYSTORE_PASS" | gh secret set ANDROID_KEYSTORE_PASSWORD 2>/dev/null \
    && printf '%s' "$KEY_ALIAS" | gh secret set ANDROID_KEY_ALIAS 2>/dev/null \
    && printf '%s' "$KEYSTORE_PASS" | gh secret set ANDROID_KEY_PASSWORD 2>/dev/null; then
    echo "Done! All 4 GitHub Secrets are configured."
  else
    echo "Automatic upload lacked permission (common in Codespaces). Add these 4 secrets manually:"
    echo "  GitHub Repo -> Settings -> Secrets and variables -> Actions -> New repository secret"
    echo "  - ANDROID_KEYSTORE_BASE64   : (saved to $KEYSTORE_PATH.base64.txt — delete after copying!)"
    printf '%s' "$B64" > "${KEYSTORE_PATH}.base64.txt"
    echo "  - ANDROID_KEYSTORE_PASSWORD : $KEYSTORE_PASS"
    echo "  - ANDROID_KEY_ALIAS         : $KEY_ALIAS"
    echo "  - ANDROID_KEY_PASSWORD      : $KEYSTORE_PASS"
  fi
else
  printf '%s' "$B64" > "${KEYSTORE_PATH}.base64.txt"
  echo "Add these 4 GitHub Secrets manually (Settings -> Secrets and variables -> Actions):"
  echo "  - ANDROID_KEYSTORE_BASE64   : contents of ${KEYSTORE_PATH}.base64.txt (delete after copying!)"
  echo "  - ANDROID_KEYSTORE_PASSWORD : $KEYSTORE_PASS"
  echo "  - ANDROID_KEY_ALIAS         : $KEY_ALIAS"
  echo "  - ANDROID_KEY_PASSWORD      : $KEYSTORE_PASS"
fi

echo ""
echo "Next: Add SHA-1 above in Firebase Console:"
echo "  Project: ai-studio-applet-webapp-4d6fa"
echo "  Package: com.tally.moneycalendar"
echo "===================================================="
