#!/usr/bin/env bash
# Turns a store release-notes file into the per-language "what's new" files the Play
# upload needs.
#
# docs/store/release-notes/<version>-<code>.txt is the single source: the same file is
# pasted into Play Console by hand and split here for the automated upload, so the two
# cannot drift apart.
#
#   scripts/play-whatsnew.sh                     # the highest <version>-<code>.txt
#   scripts/play-whatsnew.sh path/to/notes.txt
#
# Writes distribution/whatsnew/whatsnew-<LOCALE> (BCP 47, e.g. whatsnew-en-GB), which is
# what r0adkll/upload-google-play reads through `whatsNewDirectory`. Play allows 500
# characters per language, so this fails loudly here rather than at upload time.
set -euo pipefail
cd "$(dirname "$0")/.."

notes=${1:-}
if [ -z "$notes" ]; then
    notes=$(ls docs/store/release-notes/*.txt | sort -V | tail -1)
fi
[ -f "$notes" ] || { echo "play-whatsnew: no release notes file: $notes" >&2; exit 1; }

out=distribution/whatsnew
rm -rf "$out"
mkdir -p "$out"

awk -v out="$out" '
    /^<[A-Za-z-]+>$/ {
        loc = substr($0, 2, length($0) - 2)
        file = out "/whatsnew-" loc
        next
    }
    /^<\/[A-Za-z-]+>$/ { file = ""; next }
    file != "" { print > file }
' "$notes"

if [ -z "$(ls -A "$out")" ]; then
    echo "play-whatsnew: $notes has no <locale> blocks" >&2
    exit 1
fi

status=0
for f in "$out"/whatsnew-*; do
    # Play counts characters, not bytes, and a trailing newline counts. Trim it.
    perl -0pi -e 's/\s+\z//' "$f"
    chars=$(LC_ALL=C.UTF-8 wc -m < "$f" | tr -d ' ')
    if [ "$chars" -gt 500 ]; then
        echo "::error file=$f::$f is $chars characters; Play allows 500 per language" >&2
        status=1
    fi
done
[ "$status" -eq 0 ] || exit 1

echo "Play release notes from $notes:"
for f in "$out"/whatsnew-*; do
    printf '  %-40s %s characters\n' "$f" "$(LC_ALL=C.UTF-8 wc -m < "$f" | tr -d ' ')"
done
