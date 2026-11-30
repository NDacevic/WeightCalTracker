#!/bin/sh
# Runs inside the container after it is created. Safe to run again.
set -eu

repo=/workspaces/WeightCalTracker

git config --global --replace-all safe.directory /host-repo.git

if [ ! -d "$repo/.git" ]; then
    git clone --origin host /host-repo.git "$repo"
fi

cd "$repo"

# Commits need an author: reuse the one from the latest commit.
git config user.name >/dev/null || git config user.name "$(git log -1 --format=%an)"
git config user.email >/dev/null || git config user.email "$(git log -1 --format=%ae)"
