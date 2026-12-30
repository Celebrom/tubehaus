FROM eclipse-temurin:21-jdk-jammy
RUN apt-get update && apt-get install -y --no-install-recommends unzip curl git python3 && rm -rf /var/lib/apt/lists/*
ENV ANDROID_HOME=/opt/sdk ANDROID_SDK_ROOT=/opt/sdk
RUN mkdir -p /opt/sdk/cmdline-tools && curl -fsSL -o /tmp/c.zip https://dl.google.com/android/repository/commandlinetools-linux-13114758_latest.zip && unzip -q /tmp/c.zip -d /opt/sdk/cmdline-tools && mv /opt/sdk/cmdline-tools/cmdline-tools /opt/sdk/cmdline-tools/latest && rm /tmp/c.zip
RUN yes | /opt/sdk/cmdline-tools/latest/bin/sdkmanager --licenses >/dev/null && /opt/sdk/cmdline-tools/latest/bin/sdkmanager "platforms;android-36" "build-tools;35.0.0" "build-tools;36.0.0" "platform-tools"
