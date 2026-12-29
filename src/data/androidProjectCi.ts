import type { AndroidSourceFile } from './androidProjectCore';

export const ANDROID_CI_FILES: AndroidSourceFile[] = [
  {
    path: 'version.properties',
    layer: 'CI/CD',
    language: 'properties',
    summary: 'Single source of truth for versionName and versionCode, auto-bumped by GitHub Actions on each push.',
    content: `VERSION_MAJOR=1
VERSION_MINOR=0
VERSION_PATCH=0
VERSION_CODE=1
`,
  },
  {
    path: 'scripts/bump-version.sh',
    layer: 'CI/CD',
    language: 'bash',
    summary: 'Conventional-commit aware script that increments patch/minor/major and versionCode automatically.',
    content: `#!/usr/bin/env bash
set -euo pipefail

FILE="version.properties"
BUMP_TYPE="\${1:-patch}"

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
VERSION_NAME="\${MAJOR}.\${MINOR}.\${PATCH}"

cat > "$FILE" <<EOF
VERSION_MAJOR=\${MAJOR}
VERSION_MINOR=\${MINOR}
VERSION_PATCH=\${PATCH}
VERSION_CODE=\${CODE}
EOF

echo "version_name=\${VERSION_NAME}"
echo "version_code=\${CODE}"
`,
  },
  {
    path: '.github/workflows/android-auto-release.yml',
    layer: 'CI/CD',
    language: 'yaml',
    summary: 'Runs MockK unit tests on every push to main, bumps patch version, builds APK, and publishes a GitHub Release.',
    content: `name: Android Auto Release

on:
  push:
    branches:
      - main
    paths-ignore:
      - '**.md'
  workflow_dispatch:
    inputs:
      bump:
        description: 'Version bump type (patch, minor, major)'
        required: false
        default: 'patch'
        type: choice
        options:
          - patch
          - minor
          - major

permissions:
  contents: write

concurrency:
  group: android-release-\${{ github.ref }}
  cancel-in-progress: false

jobs:
  build-and-release:
    name: Test, Auto-Bump Version & Release APK
    runs-on: ubuntu-latest
    if: "!contains(github.event.head_commit.message, '[skip ci]')"

    steps:
      - name: Checkout repository with full history
        uses: actions/checkout@v4
        with:
          fetch-depth: 0
          token: \${{ secrets.GITHUB_TOKEN }}

      - name: Setup JDK 17
        uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: '17'

      - name: Setup Gradle cache
        uses: gradle/actions/setup-gradle@v4

      - name: Run MockK Unit Tests
        run: ./gradlew testDebugUnitTest --stacktrace

      - name: Determine bump type & increment version.properties
        id: version
        run: |
          chmod +x scripts/bump-version.sh
          LAST_MSG="\$(git log -1 --pretty=%B)"
          BUMP="\${{ github.event.inputs.bump }}"

          if [ -z "\$BUMP" ]; then
            if echo "\$LAST_MSG" | grep -qE "BREAKING CHANGE|^[a-z]+(\(.+\))?!:"; then
              BUMP="major"
            elif echo "\$LAST_MSG" | grep -qE "^feat(\(.+\))?:"; then
              BUMP="minor"
            else
              BUMP="patch"
            fi
          fi

          OUTPUT="\$(./scripts/bump-version.sh "\$BUMP")"
          NEW_NAME="\$(echo "\$OUTPUT" | grep '^version_name=' | cut -d'=' -f2)"
          NEW_CODE="\$(echo "\$OUTPUT" | grep '^version_code=' | cut -d'=' -f2)"
          NEW_TAG="v\${NEW_NAME}"

          PREV_TAG="\$(git describe --tags --abbrev=0 2>/dev/null || echo "")"
          if [ -n "\$PREV_TAG" ]; then
            NOTES="\$(git log "\${PREV_TAG}..HEAD" --no-merges --pretty=format:"- %s (%h)" | grep -v "\\[skip ci\\]" || true)"
          else
            NOTES="\$(git log -n 15 --no-merges --pretty=format:"- %s (%h)" | grep -v "\\[skip ci\\]" || true)"
          fi
          [ -z "\$NOTES" ] && NOTES="- Patch & bugfix update (\${NEW_TAG})"

          echo "bump=\${BUMP}" >> "\$GITHUB_OUTPUT"
          echo "version_name=\${NEW_NAME}" >> "\$GITHUB_OUTPUT"
          echo "version_code=\${NEW_CODE}" >> "\$GITHUB_OUTPUT"
          echo "tag=\${NEW_TAG}" >> "\$GITHUB_OUTPUT"
          {
            echo "notes<<EOF"
            echo "### Tally \${NEW_TAG} (versionCode \${NEW_CODE} · \${BUMP})"
            echo ""
            echo "\$NOTES"
            echo "EOF"
          } >> "\$GITHUB_OUTPUT"

      - name: Decode Release Keystore (optional if secrets configured)
        id: keystore
        env:
          KEYSTORE_BASE64: \${{ secrets.ANDROID_KEYSTORE_BASE64 }}
        run: |
          if [ -n "\$KEYSTORE_BASE64" ]; then
            echo "\$KEYSTORE_BASE64" | base64 --decode > app/release.jks
            echo "has_keystore=true" >> "\$GITHUB_OUTPUT"
          else
            echo "has_keystore=false" >> "\$GITHUB_OUTPUT"
          fi

      - name: Build Signed Release APK (or Debug APK fallback)
        id: build_apk
        env:
          APP_VERSION_NAME: \${{ steps.version.outputs.version_name }}
          APP_VERSION_CODE: \${{ steps.version.outputs.version_code }}
          KEYSTORE_PATH: release.jks
          KEYSTORE_PASSWORD: \${{ secrets.ANDROID_KEYSTORE_PASSWORD }}
          KEY_ALIAS: \${{ secrets.ANDROID_KEY_ALIAS }}
          KEY_PASSWORD: \${{ secrets.ANDROID_KEY_PASSWORD }}
        run: |
          if [ "\${{ steps.keystore.outputs.has_keystore }}" = "true" ]; then
            ./gradlew assembleRelease --stacktrace
            cp app/build/outputs/apk/release/app-release.apk "Tally-\${{ steps.version.outputs.tag }}.apk"
          else
            ./gradlew assembleDebug --stacktrace
            cp app/build/outputs/apk/debug/app-debug.apk "Tally-\${{ steps.version.outputs.tag }}-debug.apk"
          fi
          echo "apk_file=\$(ls Tally-*.apk | head -n 1)" >> "\$GITHUB_OUTPUT"

      - name: Commit bumped version & push tag
        run: |
          git config user.name "github-actions[bot]"
          git config user.email "41898282+github-actions[bot]@users.noreply.github.com"
          git add version.properties
          git commit -m "chore(release): \${{ steps.version.outputs.tag }} [skip ci]"
          git tag -a "\${{ steps.version.outputs.tag }}" -m "Release \${{ steps.version.outputs.tag }}"
          git push origin main --follow-tags

      - name: Publish GitHub Release with APK
        uses: softprops/action-gh-release@v2
        with:
          tag_name: \${{ steps.version.outputs.tag }}
          name: "Tally \${{ steps.version.outputs.tag }}"
          body: \${{ steps.version.outputs.notes }}
          files: \${{ steps.build_apk.outputs.apk_file }}
          draft: false
          prerelease: false
`,
  },
  {
    path: '.github/workflows/android-pr-check.yml',
    layer: 'CI/CD',
    language: 'yaml',
    summary: 'Pull Request quality gate verifying MockK unit tests and debug compilation before merge.',
    content: `name: Android PR Check

on:
  pull_request:
    branches:
      - main

jobs:
  verify:
    name: Unit Tests & Debug Build
    runs-on: ubuntu-latest

    steps:
      - uses: actions/checkout@v4

      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: '17'

      - uses: gradle/actions/setup-gradle@v4

      - name: Run MockK Unit Tests
        run: ./gradlew testDebugUnitTest --stacktrace

      - name: Verify Debug APK builds cleanly
        run: ./gradlew assembleDebug --stacktrace
`,
  },
];
