# syntax=docker/dockerfile:1
# Build: Maven + JDK dentro da imagem (nao precisa de Java na maquina). Projeto multi-modulo.
FROM maven:3.9.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY pom.xml .
COPY shared/pom.xml shared/
COPY lembretes/pom.xml lembretes/
COPY tarefas/pom.xml tarefas/
COPY docs/pom.xml docs/
COPY acesso/pom.xml acesso/
COPY agente/pom.xml agente/
COPY bootstrap/pom.xml bootstrap/
COPY shared/src shared/src
COPY lembretes/src lembretes/src
COPY tarefas/src tarefas/src
COPY docs/src docs/src
COPY acesso/src acesso/src
COPY agente/src agente/src
COPY bootstrap/src bootstrap/src
# cache do ~/.m2 entre builds (BuildKit)
RUN --mount=type=cache,target=/root/.m2 mvn -q -B -DskipTests package

# Runtime: so o JRE, rodando com usuario sem privilegios
FROM eclipse-temurin:17-jre
RUN groupadd --system api && useradd --system --gid api --no-create-home api
WORKDIR /app
COPY --from=build /build/bootstrap/target/api.jar app.jar
USER api
# Banco: DB_URL, DB_USUARIO e DB_SENHA vem do ambiente (docker-compose ou Secret do Kubernetes)
ENV SERVER_ADDRESS=0.0.0.0
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
