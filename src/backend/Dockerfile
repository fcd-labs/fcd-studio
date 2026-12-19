# Build context: the repository root (the schema in contracts/ and the fixtures in e2e/ are part of the build and tests).
FROM maven:3.9-eclipse-temurin-21-alpine@sha256:308cba8b638ed7e4658cea3f8399066219466211c805f6d5728c3c9c7614661b AS build
ARG APP_VERSION=0.0.0-dev
# Same layout as the repository: the pom reads ../../contracts and ../../e2e/fixtures.
WORKDIR /work/src/backend
COPY src/backend/pom.xml .
RUN mvn -B -q -Daether.connector.http.retryHandler.count=5 dependency:go-offline
COPY contracts /work/contracts
COPY e2e/fixtures /work/e2e/fixtures
COPY src/backend/src ./src
# Unit tests run in 'package'. Reports are kept; the result is checked in the 'checked' stage,
# so the image is only made when all tests pass.
RUN mvn -B -Daether.connector.http.retryHandler.count=5 package -Drevision=${APP_VERSION} -Dmaven.test.failure.ignore=true

# Test reports only: exported by the pipeline (docker build --target test-reports --output ...).
FROM scratch AS test-reports
COPY --from=build /work/src/backend/target/surefire-reports/ /

FROM build AS checked
RUN ls target/surefire-reports/TEST-*.xml >/dev/null && ! grep -qE '<(failure|error)[ >]' target/surefire-reports/TEST-*.xml

FROM eclipse-temurin:21-jre-alpine@sha256:ac05c3c42b7c2f1a52c9bd52f01041fa1958231b15ebeae7420429cbc5baf474
# Apply Alpine security fixes released after the base image was built (as in fcd-policy). Minimum versions, so a
# cached layer rebuilds: CVE-2026-140044 (busybox); CVE-2026-107494, CVE-2026-124709 (openssl).
# Remove what the backend does not use, so it cannot be vulnerable: gnupg with sqlite-libs (only for verifying the JDK
# when the base image was built; CVE-2026-119371 to 119379, 119586, 119591).
# Open: busybox and ssl_client (CVE-2026-124747, CVE-2026-38753/38754/38755); Alpine 3.24 has no fixed package yet.
RUN apk upgrade --no-cache \
 && apk add --no-cache 'busybox>=1.37.0-r32' \
    'libssl3>=3.5.10-r0' 'libcrypto3>=3.5.10-r0' 'openssl>=3.5.10-r0' \
 && apk del --no-cache gnupg gnupg-dirmngr gnupg-gpgconf gnupg-keyboxd gnupg-utils gnupg-wks-client gpg gpg-agent \
    gpg-wks-server gpgsm gpgv pinentry sqlite-libs
ARG APP_VERSION=0.0.0-dev
ENV APP_VERSION=${APP_VERSION}
WORKDIR /app
COPY --from=checked /work/src/backend/target/app.jar /app/app.jar
# FCD-basis, the workspace with the FCD-‹naam› folders, and ShowKitchen are mounted directories.
RUN mkdir -p /data/fcd-basis /data/werkmap /data/sk-bestellen && chown 10001:10001 /data/fcd-basis /data/werkmap
# Run as an unprivileged user, not root.
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
