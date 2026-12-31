#!/usr/bin/env bash
set -euo pipefail

STEP="${1:-unknown}"
STATE="${2:-running}"

echo "$STEP" > .ci-step

{
  echo "# Build status"
  echo
  echo "| Field | Value |"
  echo "|---|---|"
  echo "| State | $STATE |"
  echo "| Current step | $STEP |"
  echo "| Commit | \`$GITHUB_SHA\` |"
  echo "| Ref | \`$GITHUB_REF_NAME\` |"
  echo "| Updated (UTC) | $(date -u +%Y-%m-%dT%H:%M:%SZ) |"
  echo "| Run | $GITHUB_SERVER_URL/$GITHUB_REPOSITORY/actions/runs/$GITHUB_RUN_ID |"
  echo
  echo "## What is happening"
  if [ "$STATE" = "failed" ]; then
    echo "Build failed during: **$STEP**"
    echo
    echo "## Kotlin compile errors"
    echo '```text'
    grep -E '^e: |^error:' build.log 2>/dev/null | head -n 80 || echo "No Kotlin e: lines found."
    echo '```'
    echo
    echo "## Build log tail (last 120 lines)"
    echo '```text'
    tail -n 120 build.log 2>/dev/null || echo "build.log not available."
    echo '```'
  elif [ "$STATE" = "succeeded" ]; then
    echo "APK built and published successfully."
  else
    echo "Now running: **$STEP**"
  fi
} > build-status.md

git add build-status.md
git diff --cached --quiet || git commit -m "ci: status -> $STEP [skip ci]"
git push origin "HEAD:${GITHUB_REF_NAME}" || true
