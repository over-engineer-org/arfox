#!/usr/bin/env bash
set -euo pipefail

: "${ARFOX_OVERLAY_BASE:?}" "${ARFOX_TARGET_SHA:?}" "${ARFOX_STABLE_TAG:?}" "${ARFOX_STABLE_VERSION:?}"
test "$(git rev-parse HEAD)" = "$ARFOX_OVERLAY_BASE"
patch="$RUNNER_TEMP/arfox-mobile.patch"
git add -A -- mobile/android/
git diff --cached --binary --full-index -- mobile/android/ > "$patch"
test -s "$patch"

# All mutations are confined to this ephemeral checkout. Retain base objects so
# git apply --3way can detect conflicts against the exact historical source.
git restore --staged --worktree --source=HEAD -- mobile/android/
git fetch --no-tags --depth=1 origin "refs/tags/$ARFOX_STABLE_TAG"
test "$(git rev-parse 'FETCH_HEAD^{commit}')" = "$ARFOX_TARGET_SHA"
git checkout --detach "$ARFOX_TARGET_SHA"
test "$(git rev-parse HEAD)" = "$ARFOX_TARGET_SHA"
test "$(tr -d '\r\n' < mobile/android/version.txt)" = "$ARFOX_STABLE_VERSION"

# No conflict markers, silent overwrites of stable Android files, or fallback to nightly.
git apply --3way --index --whitespace=nowarn "$patch"
test -z "$(git ls-files -u)"
test "$(tr -d '\r\n' < mobile/android/version.txt)" = "$ARFOX_STABLE_VERSION"
echo "MOZILLA_CENTRAL_REV=$ARFOX_TARGET_SHA" >> "$GITHUB_ENV"
git diff --cached --stat
git diff --cached --binary --full-index -- mobile/android/ > "$GITHUB_WORKSPACE/arfox-overlay-on-stable.patch"
