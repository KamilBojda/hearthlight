#!/bin/bash
# Build and publish a Hearthlight release on GitHub.
#
#   ./release.sh test     test build from the test branch: 0.2.0-test.N, where
#                         N counts the commits since the last stable release.
#                         Replaces the one rolling "Test build" pre-release.
#   ./release.sh rc       release candidate from the test branch: 0.2.0-rc.N,
#                         a pre-release of its own, kept.
#   ./release.sh stable   stable release from master: 0.2.0, marked Latest.
#
# The version number comes from the VERSION file (the next release). Notes
# for rc and stable are the CHANGELOG.md section "## <version> ..."; test
# builds list the commits since the last stable release. Bump VERSION after
# a stable release.
set -euo pipefail
cd "$(dirname "$0")"

die() { echo "release: $*" >&2; exit 1; }

ch="${1:-}"
case "$ch" in test|rc|stable) ;; *) die "usage: $0 test|rc|stable" ;; esac

base="$(tr -d '[:space:]' < VERSION)"
branch="$(git branch --show-current)"
[ -z "$(git status --porcelain --untracked-files=no)" ] || die "commit or stash your changes first"

# The last stable release: the newest tag vX.Y.Z without a suffix.
last="$(git tag -l 'v[0-9]*' --sort=-v:refname | grep -E '^v[0-9]+\.[0-9]+\.[0-9]+$' | head -n1 || true)"

case "$ch" in
    test)
	[ "$branch" = "test" ] || die "test builds are made from the test branch (on $branch)"
	n="$(git rev-list --count ${last:+$last..}HEAD)"
	ver="$base-test.$n"
	tag="test-build"
	title="Test build $ver"
	;;
    rc)
	[ "$branch" = "test" ] || die "release candidates are made from the test branch (on $branch)"
	n=$(( $(git tag -l "v$base-rc.*" | wc -l) + 1 ))
	ver="$base-rc.$n"
	tag="v$ver"
	title="Hearthlight $ver"
	;;
    stable)
	[ "$branch" = "master" ] || die "stable releases are made from master (on $branch)"
	ver="$base"
	tag="v$ver"
	title="Hearthlight $ver"
	git rev-parse -q --verify "refs/tags/$tag" >/dev/null && die "$tag exists already; bump VERSION"
	;;
esac

echo "== Hearthlight $ver ($ch) from $branch"

# Notes.
notes="$(mktemp)"
trap 'rm -f "$notes"' EXIT
section="$(awk -v v="$base" '
    /^## / { if(on) exit; if(index($0, "## " v " ") == 1 || $0 == "## " v) { on = 1; next } }
    on { print }' CHANGELOG.md)"
{
    case "$ch" in
	test) echo "Test build — for trying things out; may be unfinished. The stable release is the one marked Latest." ;;
	rc) echo "Release candidate for $base. The stable release is the one marked Latest." ;;
    esac
    echo
    if [ "$ch" = "test" ]; then
	echo "Download \`hearthlight-$ver.jar\` and double-click it (Java 17 or newer)."
    else
	echo "Download \`hearthlight-launcher.jar\` and double-click it (Java 17 or newer): it keeps Hearthlight up to date, with release candidates if you choose them. Or download \`hearthlight-$ver.jar\` and run it directly."
    fi
    echo
    if [ "$ch" != "test" ] && [ -n "$section" ]; then
	echo "$section"
    else
	echo "### Changes since ${last:-the start}"
	# Notes name no other clients.
	git log --no-merges --format='- %s' ${last:+$last..}HEAD | sed -E 's/, as KamiClient( has| does)?//; s/^- KamiClient ports: /- /' 
    fi
    echo
    echo "Report problems in [Issues](https://github.com/KamilBojda/hearthlight/issues)."
} > "$notes"

# Build.
if [ -x /usr/libexec/java_home ]; then
    export JAVA_HOME="$(/usr/libexec/java_home -v 21)"
fi
rm -rf build/classes
ant -q dist -Dhl.version="$ver"
jar="dist/hearthlight-$ver.jar"
[ -f "$jar" ] || die "the build did not make $jar"
assets=("$jar")
if [ "$ch" != "test" ]; then
    # The launcher rides along with release candidates and stable releases.
    rm -rf build/launcher-classes
    ant -q launcher
    assets+=("dist/hearthlight-launcher.jar")
fi

# Publish.
git push -q origin "$branch"
case "$ch" in
    test)
	gh release delete "$tag" --cleanup-tag -y >/dev/null 2>&1 || true
	git tag -d "$tag" >/dev/null 2>&1 || true
	gh release create "$tag" "$jar" --prerelease --target "$(git rev-parse HEAD)" --title "$title" --notes-file "$notes"
	;;
    rc)
	git tag "$tag"
	git push -q origin "$tag"
	gh release create "$tag" "${assets[@]}" --prerelease --title "$title" --notes-file "$notes"
	;;
    stable)
	git tag "$tag"
	git push -q origin "$tag"
	gh release create "$tag" "${assets[@]}" --latest --title "$title" --notes-file "$notes"
	echo "Now bump VERSION to the next release."
	;;
esac
