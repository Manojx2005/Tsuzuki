#!/usr/bin/env bash
# Lists what Mihon and Tsundoku have added since Tsuzuki last took from them, grouped by area,
# and predicts which commits will conflict or touch Tsuzuki's design. See docs/UPSTREAM.md.
#
#   scripts/upstream-report.sh            # report on both upstreams
#   scripts/upstream-report.sh mihon      # just one
#
# Columns: area, flags, sha, date, subject.
#   T = touches a file Tsuzuki changed (check the design after picking; likely conflict)
#   D = touches a file Tsundoku changed from Mihon (likely conflict; Mihon only)
#   . = neither: usually picks cleanly
# Commits in docs/upstream-settled.txt (taken by hand, or decided against) are only counted.
set -euo pipefail
cd "$(git rev-parse --show-toplevel)"

ensure_remote() {
    git remote get-url "$1" >/dev/null 2>&1 || git remote add "$1" "$2"
}
ensure_remote tsundoku https://github.com/tsundoku-otaku/tsundoku.git
ensure_remote mihon https://github.com/mihonapp/mihon.git

targets=("${@:-tsundoku mihon}")
# shellcheck disable=SC2206
targets=(${targets[*]})

for remote in "${targets[@]}"; do
    git fetch "$remote" main --no-tags -q
done

tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT

# Files Tsuzuki changed on top of Tsundoku, and files Tsundoku changed on top of Mihon.
git diff --name-only tsundoku/main...HEAD | sort -u > "$tmp/tsuzuki"
mihon_base=$(git merge-base tsundoku/main mihon/main)
git diff --name-only "$mihon_base" tsundoku/main | sort -u > "$tmp/tsundoku"

# First nine characters of every settled commit.
sed -n 's/^\([0-9a-f]\{9\}\) .*/\1/p' docs/upstream-settled.txt > "$tmp/settled"

area_of() {
    case "$1" in
        *data/download/* | *DownloadPreferences* | *download*) echo download ;;
        *ui/reader/* | *presentation/reader/* | *viewer/*) echo reader ;;
        *library/*) echo library ;;
        *backup/*) echo backup ;;
        *track/*) echo tracking ;;
        *extension/* | *browse/* | *source/*) echo browse ;;
        *network/* | *Cloudflare* | *webview/* | *WebView*) echo network ;;
        *.sq | *.sqm | data/src/*) echo database ;;
        i18n/*) echo strings ;;
        *.gradle.kts | *.toml | .github/* | gradle/*) echo build ;;
        *presentation/* | *ui/*) echo ui ;;
        *) echo other ;;
    esac
}

for remote in "${targets[@]}"; do
    : > "$tmp/open"
    settled=0
    routine=0
    git log --no-merges --cherry-pick --right-only --reverse --format='%H %ad %s' --date=short "HEAD...$remote/main" > "$tmp/log"
    while read -r sha date subject; do
        if grep -qxF "${sha:0:9}" "$tmp/settled"; then
            settled=$((settled + 1))
            continue
        fi
        # Dependency bumps and translation syncs are taken wholesale or not at all.
        case "$subject" in
            Update\ dependency* | Update\ *\ to\ v* | Translations\ update* | Bump\ * | Release\ v*)
                routine=$((routine + 1))
                continue
                ;;
        esac
        files=$(git show --name-only --format= "$sha")
        flags=""
        grep -qxFf "$tmp/tsuzuki" <<<"$files" && flags+="T"
        [ "$remote" = mihon ] && grep -qxFf "$tmp/tsundoku" <<<"$files" && flags+="D"
        area=$(area_of "$(head -1 <<<"$files")")
        printf '%-9s %-3s %s %s %s\n' "$area" "${flags:-.}" "${sha:0:9}" "$date" "$subject" >> "$tmp/open"
    done < "$tmp/log"
    echo
    echo "## $remote/main: $(wc -l < "$tmp/open") commits to review"
    echo "($settled already taken or decided against, $routine dependency and translation updates left out)"
    echo
    sort -s -k1,1 "$tmp/open"
done
