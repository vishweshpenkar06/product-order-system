#!/usr/bin/env bash
# Run Maven inside a JDK container (host needs no JDK/Maven).
# Uses the locally-cached JDK 21 Temurin image if present (_tomcat:9-jdk21_),
# otherwise pulls maven:3.9-eclipse-temurin-17. The pom targets Java 17 either way.
# Usage: ./docker-mvn.sh clean verify   (Testcontainers: pass --network host via EXTRA_DOCKER_ARGS)
set -euo pipefail
cd "$(dirname "$0")"
MAVEN_DIST="${HOME}/.m2/wrapper/dists/apache-maven-3.10.0/dae9a06d"
if docker image inspect tomcat:9-jdk21 >/dev/null 2>&1 && [ -d "$MAVEN_DIST" ]; then
  exec docker run --rm ${EXTRA_DOCKER_ARGS:-} \
    -v "$PWD:/work" -v shopcore-m2:/root/.m2 -v /var/run/docker.sock:/var/run/docker.sock \
    -v "$MAVEN_DIST:/opt/maven:ro" -w /work tomcat:9-jdk21 /opt/maven/bin/mvn "$@"
else
  exec docker run --rm ${EXTRA_DOCKER_ARGS:-} \
    -v "$PWD:/work" -v shopcore-m2:/root/.m2 -v /var/run/docker.sock:/var/run/docker.sock \
    -w /work maven:3.9-eclipse-temurin-17 mvn "$@"
fi
