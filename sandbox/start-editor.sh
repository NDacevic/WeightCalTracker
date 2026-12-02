#!/bin/sh
# Serves VS Code in the browser on port 8080, for the folder given as the first
# argument (default: the current folder). Started from Windows by start.ps1.
set -eu

folder="${1:-$PWD}"

# code-server writes a random password to ~/.config/code-server/config.yaml on
# first start. Listening on all addresses is safe: the port only leaves the
# sandbox where "sbx port publish" sends it, to 127.0.0.1 on Windows.
exec code-server \
    --bind-addr 0.0.0.0:8080 \
    --auth password \
    --extensions-dir /opt/code-extensions \
    --disable-telemetry \
    --disable-update-check \
    --disable-workspace-trust \
    --disable-proxy \
    "$folder"
