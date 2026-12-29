#!/usr/bin/env bash
set -euo pipefail

FILE="version.properties"
BUMP_TYPE="${1:-patch}"

MAJOR=$(grep '^VERSION_MAJOR=' "$FILE" | cut -d'=' -f2)
MINOR=$(grep '^VERSION_MINOR=' "$FILE" | cut -d'=' -f2)
PATCH=$(grep '^VERSION_PATCH=' "$FILE" | cut -d'=' -f2)
CODE=$(grep '^VERSION_CODE=' "$FILE" | cut -d'=' -f2)

case "$BUMP_TYPE" in
  major)
    MAJOR=$((MAJOR + 1))
    MINOR=0
    PATCH=0
    ;;
  minor)
    MINOR=$((MINOR + 1))
    PATCH=0
    ;;
  patch|*)
    PATCH=$((PATCH + 1))
    ;;
esac

CODE=$((CODE + 1))
VERSION_NAME="${MAJOR}.${MINOR}.${PATCH}"

cat > "$FILE" <<EOF
VERSION_MAJOR=${MAJOR}
VERSION_MINOR=${MINOR}
VERSION_PATCH=${PATCH}
VERSION_CODE=${CODE}
EOF

echo "version_name=${VERSION_NAME}"
echo "version_code=${CODE}"
