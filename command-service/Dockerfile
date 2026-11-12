FROM maven:3.9-eclipse-temurin-25-alpine AS builder
WORKDIR /workspace

COPY pom.xml .
COPY pix-automatico-domain/pom.xml pix-automatico-domain/pom.xml
COPY pix-automatico-command/pom.xml pix-automatico-command/pom.xml
COPY pix-automatico-query/pom.xml pix-automatico-query/pom.xml
COPY command-service/pom.xml command-service/pom.xml
COPY query-service/pom.xml query-service/pom.xml
COPY authorization-api/pom.xml authorization-api/pom.xml

RUN mvn dependency:go-offline -pl command-service -am -B

COPY pix-automatico-domain/src pix-automatico-domain/src
COPY pix-automatico-command/src pix-automatico-command/src
COPY command-service/src command-service/src

RUN mvn package -pl command-service -am -DskipTests -B \
    && cp command-service/target/command-service-1.0.0-SNAPSHOT.jar /workspace/application.jar \
    && java -Djarmode=tools -jar /workspace/application.jar extract --layers --destination /workspace/extracted \
    && jlink \
        --add-modules java.base,java.compiler,java.desktop,java.instrument,java.logging,java.management,java.naming,java.net.http,java.prefs,java.scripting,java.security.jgss,java.security.sasl,java.sql,java.transaction.xa,java.xml,jdk.crypto.ec,jdk.jfr,jdk.management,jdk.net,jdk.unsupported \
        --strip-debug \
        --no-man-pages \
        --no-header-files \
        --compress=zip-6 \
        --output /javaruntime \
    && find /javaruntime/lib \( -name "lib*awt*" -o -name "libsplashscreen*" -o -name "libjsound*" -o -name "libfontmanager*" \) -delete

FROM alpine:3.17 AS runtime
RUN addgroup -g 10001 -S spring \
    && adduser -u 10001 -S -G spring -H -s /sbin/nologin spring \
    && rm -rf /sbin/apk /etc/apk /lib/apk /usr/share/apk /var/lib/apk

ENV JAVA_HOME=/opt/jre
ENV PATH="${JAVA_HOME}/bin:${PATH}"
ENV JAVA_TOOL_OPTIONS="-Djava.awt.headless=true -XX:MaxRAMPercentage=75.0"

WORKDIR /app

COPY --from=builder --chown=root:root --chmod=0555 /javaruntime ${JAVA_HOME}
COPY --from=builder --chown=root:root --chmod=0555 /workspace/extracted/dependencies/ ./
COPY --from=builder --chown=root:root --chmod=0555 /workspace/extracted/spring-boot-loader/ ./
COPY --from=builder --chown=root:root --chmod=0555 /workspace/extracted/snapshot-dependencies/ ./
COPY --from=builder --chown=root:root --chmod=0555 /workspace/extracted/application/ ./

USER 10001:10001
EXPOSE 8081
ENTRYPOINT ["java", "-jar", "/app/application.jar"]
