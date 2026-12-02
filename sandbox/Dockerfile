# Image for the Docker Sandboxes (sbx) sandbox: Docker's Claude Code image plus
# the Android SDK and VS Code in the browser. It already has OpenJDK 25, which
# gradle/gradle-daemon-jvm.properties asks for.
FROM docker/sandbox-templates:claude-code

# Keep in step with compileSdk in app/build.gradle.kts.
ARG ANDROID_PLATFORM=android-37.0
ARG ANDROID_BUILD_TOOLS=36.0.0
# From https://developer.android.com/studio ("Command line tools only").
ARG CMDLINE_TOOLS_ZIP=commandlinetools-linux-15859902_latest.zip
ARG CMDLINE_TOOLS_SHA256=4e4c464f145a7512b57d088ac6c278c03c9eea610886b35a5e0804e74eedf583
# VS Code in the browser: https://github.com/coder/code-server/releases
ARG CODE_SERVER_VERSION=4.146.0
ARG CODE_SERVER_SHA256=e4825ae7afb441dfa63a4f579c121569de7c7958d2f35c3d18d803c8a3c7018f
# Editor extensions, from https://open-vsx.org
ARG CLAUDE_EXTENSION_VERSION=2.1.332
ARG ICON_THEME_VERSION=5.40.0

ENV ANDROID_HOME=/opt/android-sdk

USER root
RUN mkdir -p "$ANDROID_HOME" /opt/code-extensions \
    && chown agent:agent "$ANDROID_HOME" /opt/code-extensions \
    && curl -fsSL -o /tmp/code-server.deb \
        "https://github.com/coder/code-server/releases/download/v${CODE_SERVER_VERSION}/code-server_${CODE_SERVER_VERSION}_amd64.deb" \
    && echo "${CODE_SERVER_SHA256}  /tmp/code-server.deb" | sha256sum -c - \
    && dpkg -i /tmp/code-server.deb \
    && rm /tmp/code-server.deb
COPY --chmod=755 start-editor.sh /usr/local/bin/start-editor
USER agent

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

ENV PATH="${PATH}:${ANDROID_HOME}/platform-tools:${ANDROID_HOME}/cmdline-tools/latest/bin"

# The editor and its extensions. The config file written here holds a random
# password: remove it, so that one is generated on first start instead.
RUN code-server --extensions-dir /opt/code-extensions \
        --install-extension "anthropic.claude-code@${CLAUDE_EXTENSION_VERSION}" \
        --install-extension "PKief.material-icon-theme@${ICON_THEME_VERSION}" \
    && rm -f /home/agent/.config/code-server/config.yaml
COPY --chown=agent:agent editor-settings.json /home/agent/.local/share/code-server/User/settings.json

# Fetch Gradle now: its download goes through GitHub, which the sandbox cannot reach.
# Build with: docker build --build-context wrapper=gradle/wrapper ...
COPY --from=wrapper --chown=agent:agent . /tmp/seed/gradle/wrapper/
RUN cd /tmp/seed && java -jar gradle/wrapper/gradle-wrapper.jar --version && rm -rf /tmp/seed
