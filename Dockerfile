# syntax=docker/dockerfile:1
# Imagem da API do ARGOS. O Compose de produção do argos-infra constrói esta imagem no
# servidor, a partir da tag do deploy (INF-I4, INF-I8, SPEC-012 do argos-infra).

FROM eclipse-temurin:21-jdk-noble AS build
WORKDIR /workspace
COPY . .
# Testes, Spotless e Checkstyle já rodam no CI deste repositório; aqui só empacota o jar.
# O jar é aberto em camadas para que uma versão nova reaproveite a camada das dependências.
RUN --mount=type=cache,target=/root/.m2 \
    sh ./mvnw -B -q -DskipTests -Dspotless.check.skip=true -Dcheckstyle.skip=true package \
    && cp application/target/application-*.jar /workspace/app.jar \
    && java -Djarmode=tools -jar /workspace/app.jar extract --layers --launcher --destination /workspace/extracted

FROM eclipse-temurin:21-jre-noble
RUN groupadd --system argos \
    && useradd --system --gid argos --home-dir /app --shell /usr/sbin/nologin argos
WORKDIR /app
COPY --from=build /workspace/extracted/dependencies/ ./
COPY --from=build /workspace/extracted/spring-boot-loader/ ./
COPY --from=build /workspace/extracted/snapshot-dependencies/ ./
COPY --from=build /workspace/extracted/application/ ./
USER argos
EXPOSE 8080
# O heap acompanha o limite de memória do contêiner definido no Compose.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
