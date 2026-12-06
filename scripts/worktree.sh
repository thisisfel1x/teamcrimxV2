#!/usr/bin/env bash
# Creates a git worktree for one roadmap package: ../teamcrimxV2-<name> on branch ws/<name>,
# branched from feat/new-cloud-system. See docs/roadmap/WORKFLOW.md.
set -euo pipefail

if [[ $# -ne 1 || ! "$1" =~ ^[a-z0-9-]+$ ]]; then
    echo "Usage: $0 <package>   (e.g. match-framework, network-lobby, cloud, bedwars, keksturm, mlgwars, bingo, floorislava)" >&2
    exit 1
fi

root="$(git rev-parse --show-toplevel)"
target="$(dirname "$root")/teamcrimxV2-$1"
branch="ws/$1"
base="feat/new-cloud-system"

if git -C "$root" show-ref --verify --quiet "refs/heads/$branch"; then
    git -C "$root" worktree add "$target" "$branch"
else
    git -C "$root" worktree add -b "$branch" "$target" "$base"
fi
echo "Worktree ready: $target (branch $branch)"
echo "Next: cd \"$target\" && claude   - then paste the start prompt from docs/roadmap/"
