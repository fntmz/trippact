#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
project_root=$(pwd)

is_jdk25() {
  [ -x "$1/bin/java" ] && [ -x "$1/bin/javac" ] || return 1
  jdk_version=$("$1/bin/java" -XshowSettings:properties -version 2>&1 |
    awk '$1 == "java.specification.version" && $2 == "=" { print $3; exit }')
  [ "$jdk_version" = 25 ]
}

mac_jdk25=
if [ -x /usr/libexec/java_home ]; then
  mac_jdk25=$(/usr/libexec/java_home -v 25 2>/dev/null || true)
fi
path_java_home=$(java -XshowSettings:properties -version 2>&1 |
  sed -n 's/^[[:space:]]*java.home = //p' || true)

for jdk_home in "${JAVA_HOME:-}" "$mac_jdk25" \
  "$project_root/.local/jdk-25/Contents/Home" "$project_root/.local/jdk-25" "$path_java_home"; do
  if [ -n "$jdk_home" ] && is_jdk25 "$jdk_home"; then
    JAVA_HOME=$jdk_home
    PATH="$JAVA_HOME/bin:$PATH"
    export JAVA_HOME PATH
    printf 'Using JDK 25: %s\n' "$JAVA_HOME" >&2
    exec ./mvnw "$@"
  fi
done

printf '%s\n' \
  'TripPact requires JDK 25. No JDK 25 was found.' \
  'Install JDK 25 and set JAVA_HOME to it, or put an SDK in .local/jdk-25.' \
  'A JDK is required: both java and javac must be available.' >&2
exit 1
