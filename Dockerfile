# bidcli — Kotlin CLI, container image (Docker and Podman alike)
#
# Base image is Eclipse Temurin JDK 17, matching the README toolchain
# (JDK 17). The standalone Kotlin compiler 2.2.0 is installed from the
# JetBrains release, same version as the README. The jar is built inside
# the image with the repo's own ./build.sh — no secrets, keys, or
# credentials are used or baked in anywhere.
#
# Build (either engine):
#   docker build -t bidcli .
#   podman build -t bidcli .
#
# Run (sample data bundled in the image):
#   docker run --rm bidcli --file bids.csv --as-of 2026-12-07
#   podman run --rm bidcli --file bids.csv --as-of 2026-12-07
#
# Run against your own files (mount a directory, read by path only):
#   docker run --rm -v "$PWD:/data" bidcli --data /data/bids.json --status open
#   podman run --rm -v "$PWD:/data" bidcli --data /data/bids.json --status open

FROM eclipse-temurin:17-jdk

# Standalone Kotlin compiler 2.2.0 (JetBrains/kotlin releases) — ~75 MB.
RUN apt-get update && apt-get install -y --no-install-recommends curl unzip \
    && rm -rf /var/lib/apt/lists/* \
    && mkdir -p /tmp/dl /opt/kotlin \
    && curl -fsSL -o /tmp/dl/kotlin.zip \
       "https://github.com/JetBrains/kotlin/releases/download/v2.2.0/kotlin-compiler-2.2.0.zip" \
    && unzip -q -o /tmp/dl/kotlin.zip -d /tmp/dl/kotlin-tmp \
    && mv /tmp/dl/kotlin-tmp/kotlinc/* /opt/kotlin/ \
    && rm -rf /tmp/dl

ENV PATH="/opt/kotlin/bin:${PATH}"
WORKDIR /app

COPY build.sh bids.csv ./
COPY src/ ./src/
RUN ./build.sh

ENTRYPOINT ["java", "-jar", "bidcli.jar"]
CMD ["--file", "bids.csv"]
