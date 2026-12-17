# ==========================================
# Estágio 1: Build da aplicação e cache de testes
# ==========================================
FROM --platform=$BUILDPLATFORM maven:3.9-eclipse-temurin-25-alpine AS builder
WORKDIR /build

# Cache de dependências do Maven
COPY pom.xml .
RUN mvn dependency:go-offline -B || true

# Copia código-fonte, pré-baixa dependências de teste e empacota
COPY src ./src
RUN mvn test-compile
RUN mvn test -Dtest=WalletServiceTest
RUN mvn package -DskipTests

# ==========================================
# Estágio 2: Imagem final de runtime enxuta
# ==========================================
FROM eclipse-temurin:25-jre-alpine
WORKDIR /app

# Criação de usuário não-root para segurança
RUN addgroup -S appgroup && adduser -S appuser -G appgroup

# Copia o artefato compilado do estágio builder
COPY --from=builder /build/target/mini-ledger-0.0.1-SNAPSHOT.jar app.jar
RUN chown -R appuser:appgroup /app

USER appuser

EXPOSE 8080

ENV JAVA_OPTS="-XX:+EnableDynamicAgentLoading"

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
