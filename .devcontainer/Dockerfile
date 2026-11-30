# JDK 25 matches gradle/gradle-daemon-jvm.properties.
FROM eclipse-temurin:25-jdk-noble

# Keep in step with compileSdk in app/build.gradle.kts.
ARG ANDROID_PLATFORM=android-37.0
ARG ANDROID_BUILD_TOOLS=36.0.0
# From https://developer.android.com/studio ("Command line tools only").
ARG CMDLINE_TOOLS_ZIP=commandlinetools-linux-15859902_latest.zip
ARG CMDLINE_TOOLS_SHA256=4e4c464f145a7512b57d088ac6c278c03c9eea610886b35a5e0804e74eedf583

# VS Code in the browser: https://github.com/coder/code-server/releases
ARG CODE_SERVER_VERSION=4.146.0
ARG CODE_SERVER_SHA256=e4825ae7afb441dfa63a4f579c121569de7c7958d2f35c3d18d803c8a3c7018f
# Claude Code extension, from https://open-vsx.org/extension/anthropic/claude-code
ARG CLAUDE_EXTENSION_VERSION=2.1.332

ENV ANDROID_HOME=/opt/android-sdk

RUN apt-get update \
    && apt-get install -y --no-install-recommends ca-certificates curl git less ripgrep unzip \
    && rm -rf /var/lib/apt/lists/*

# Android SDK. This accepts the Android SDK licences.
RUN curl -fsSL -o /tmp/tools.zip "https://dl.google.com/android/repository/${CMDLINE_TOOLS_ZIP}" \
    && echo "${CMDLINE_TOOLS_SHA256}  /tmp/tools.zip" | sha256sum -c - \
    && mkdir -p "$ANDROID_HOME/cmdline-tools" \
    && unzip -q /tmp/tools.zip -d "$ANDROID_HOME/cmdline-tools" \
    && mv "$ANDROID_HOME/cmdline-tools/cmdline-tools" "$ANDROID_HOME/cmdline-tools/latest" \
    && rm /tmp/tools.zip \
    && yes | "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" --licenses > /dev/null \
    && "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" \
        "platform-tools" "platforms;${ANDROID_PLATFORM}" "build-tools;${ANDROID_BUILD_TOOLS}"

RUN curl -fsSL -o /tmp/code-server.deb \
        "https://github.com/coder/code-server/releases/download/v${CODE_SERVER_VERSION}/code-server_${CODE_SERVER_VERSION}_amd64.deb" \
    && echo "${CODE_SERVER_SHA256}  /tmp/code-server.deb" | sha256sum -c - \
    && dpkg -i /tmp/code-server.deb \
    && rm /tmp/code-server.deb

# An ordinary user without sudo. The base image's own uid 1000 user is replaced.
# Directories that get a volume must exist here, so that "dev" owns them.
RUN userdel -r ubuntu 2>/dev/null || true; \
    useradd --create-home --uid 1000 --shell /bin/bash dev \
    && mkdir -p /workspaces/WeightCalTracker /home/dev/.claude /home/dev/.gradle \
        /home/dev/.config/code-server /home/dev/.local/share/code-server/User /opt/code-extensions \
    && chown -R dev:dev /workspaces /home/dev /opt/code-extensions "$ANDROID_HOME"

COPY --chmod=755 sandbox-setup.sh /usr/local/bin/sandbox-setup
COPY --chmod=755 start-editor.sh /usr/local/bin/start-editor

USER dev
ENV PATH="/home/dev/.local/bin:${ANDROID_HOME}/platform-tools:${ANDROID_HOME}/cmdline-tools/latest/bin:${PATH}" \
    CLAUDE_CONFIG_DIR=/home/dev/.claude

RUN curl -fsSL https://claude.ai/install.sh | bash

COPY --chown=dev:dev claude-settings.json /home/dev/.claude/settings.json

# The config file written here holds a password: remove it, so that one is
# generated on first start instead of being part of the image.
RUN code-server --extensions-dir /opt/code-extensions \
        --install-extension "anthropic.claude-code@${CLAUDE_EXTENSION_VERSION}" \
    && rm /home/dev/.config/code-server/config.yaml
COPY --chown=dev:dev editor-settings.json /home/dev/.local/share/code-server/User/settings.json

# Fetch Gradle now: its download goes through GitHub, which the sandbox cannot reach.
COPY --from=wrapper --chown=dev:dev . /tmp/seed/gradle/wrapper/
RUN cd /tmp/seed && java -jar gradle/wrapper/gradle-wrapper.jar --version && rm -rf /tmp/seed

# Java ignores HTTP_PROXY, so Gradle is told about the proxy here.
COPY --chown=dev:dev gradle-user.properties /home/dev/.gradle/gradle.properties

WORKDIR /workspaces/WeightCalTracker
