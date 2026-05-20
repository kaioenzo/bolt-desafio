#!/usr/bin/env sh
set -eu

if command -v mvn >/dev/null 2>&1; then
  exec mvn "$@"
fi

MAVEN_VERSION="${MAVEN_VERSION:-3.9.11}"
MAVEN_HOME_DIR="${MAVEN_USER_HOME:-$HOME/.m2}/wrapper/dists/apache-maven-${MAVEN_VERSION}"
MAVEN_BIN="${MAVEN_HOME_DIR}/bin/mvn"
MAVEN_ARCHIVE="/tmp/apache-maven-${MAVEN_VERSION}-bin.tar.gz"
MAVEN_URL="https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/${MAVEN_VERSION}/apache-maven-${MAVEN_VERSION}-bin.tar.gz"

if [ ! -x "$MAVEN_BIN" ]; then
  mkdir -p "$MAVEN_HOME_DIR"
  if command -v curl >/dev/null 2>&1; then
    curl -C - --connect-timeout 10 --max-time 180 -fsSL "$MAVEN_URL" -o "$MAVEN_ARCHIVE"
  elif command -v wget >/dev/null 2>&1; then
    wget -T 120 -q "$MAVEN_URL" -O "$MAVEN_ARCHIVE"
  else
    echo "Maven nao encontrado e curl/wget indisponivel para baixar Maven ${MAVEN_VERSION}." >&2
    exit 1
  fi
  tar -xzf "$MAVEN_ARCHIVE" -C "$MAVEN_HOME_DIR" --strip-components=1
fi

exec "$MAVEN_BIN" "$@"
