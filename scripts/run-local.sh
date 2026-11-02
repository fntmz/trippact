#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
exec ./scripts/mvn-java25.sh spring-boot:run \
  -Dspring-boot.run.profiles=local \
  '-Dspring-boot.run.arguments=--server.address=127.0.0.1 --spring.datasource.url=jdbc:h2:file:./.local/trippact;DB_CLOSE_ON_EXIT=FALSE --spring.datasource.driver-class-name=org.h2.Driver --spring.datasource.username=sa --spring.datasource.password= --spring.jpa.hibernate.ddl-auto=update'
