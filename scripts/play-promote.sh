#!/usr/bin/env bash
# Promotes the newest completed release from one Play track to another without rebuilding.
# Run by .github/workflows/promote.yml, which mints ACCESS_TOKEN from the service account.
#
#   scripts/play-promote.sh internal production 0.1   # 10% staged rollout
#   scripts/play-promote.sh internal production       # 100%
#
# The release Play already holds is reused as-is (version codes, name, release notes), so
# no AAB is uploaded and the version code that internal testing proved cannot collide with
# one Play has seen. Promotion is an edit on the target track, then a commit.
set -euo pipefail

package=com.wahdahapp.id
from_track=${1:-internal}
to_track=${2:-production}
fraction=${3:-}

: "${ACCESS_TOKEN:?ACCESS_TOKEN is not set (the workflow mints it from PLAY_SERVICE_ACCOUNT_JSON)}"
command -v jq >/dev/null || { echo "play-promote: jq is required" >&2; exit 1; }

if [ -n "$fraction" ]; then
    awk -v f="$fraction" 'BEGIN { exit !(f + 0 > 0 && f + 0 <= 1) }' || {
        echo "play-promote: rollout fraction must be greater than 0 and at most 1, got '$fraction'" >&2
        exit 1
    }
fi

api="https://androidpublisher.googleapis.com/androidpublisher/v3/applications/$package"
auth=(-H "Authorization: Bearer $ACCESS_TOKEN" -H "Content-Type: application/json")

edit=$(curl -fsS -X POST "${auth[@]}" "$api/edits" | jq -r .id)
[ -n "$edit" ] && [ "$edit" != "null" ] || { echo "play-promote: could not open a Play edit" >&2; exit 1; }

# An edit left open blocks the next one; always close it, including on failure.
cleanup() { curl -fsS -X DELETE "${auth[@]}" "$api/edits/$edit" >/dev/null 2>&1 || true; }
trap cleanup EXIT

track=$(curl -fsS "${auth[@]}" "$api/edits/$edit/tracks/$from_track")
release=$(jq -c '(.releases // []) | map(select(.status == "completed")) | first // empty' <<<"$track")
if [ -z "$release" ]; then
    echo "play-promote: $from_track has no completed release to promote" >&2
    exit 1
fi

release=$(jq -c 'del(.status, .userFraction)' <<<"$release")
versions=$(jq -r '.versionCodes | join(", ")' <<<"$release")

if [ -z "$fraction" ] || [ "$fraction" = "1" ] || [ "$fraction" = "1.0" ]; then
    body=$(jq -c --arg track "$to_track" --argjson release "$release" \
        '{track: $track, releases: [$release + {status: "completed"}]}')
else
    body=$(jq -c --arg track "$to_track" --argjson release "$release" --argjson fraction "$fraction" \
        '{track: $track, releases: [$release + {status: "inProgress", userFraction: $fraction}]}')
fi

curl -fsS -X PUT "${auth[@]}" -d "$body" "$api/edits/$edit/tracks/$to_track" >/dev/null
curl -fsS -X POST "${auth[@]}" "$api/edits/$edit:commit" >/dev/null
trap - EXIT

echo "Promoted versionCode $versions from $from_track to $to_track${fraction:+ (rollout $fraction)}."
echo "Play reviews $to_track next; follow it in Play Console › Publishing overview."
