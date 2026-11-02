#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
exec ./scripts/mvn-java25.sh spring-boot:run \
  -Dspring-boot.run.profiles=postgres \
  -Dspring-boot.run.arguments=--server.address=127.0.0.1
