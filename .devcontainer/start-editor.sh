#!/bin/sh
# The sandbox's main process: prepares the project copy, then serves the editor.
set -eu

sandbox-setup

# code-server writes a random password to ~/.config/code-server/config.yaml on
# first start. It listens on all of the container's addresses, which only the
# relay on the sandbox network can reach.
exec code-server \
    --bind-addr 0.0.0.0:8080 \
    --auth password \
    --extensions-dir /opt/code-extensions \
    --disable-telemetry \
    --disable-update-check \
    --disable-workspace-trust \
    --disable-proxy \
    /workspaces/WeightCalTracker
