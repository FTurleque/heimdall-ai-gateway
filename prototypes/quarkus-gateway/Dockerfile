# Profil Compose de HEIMDALL : image du prototype, sans réseau à la construction.
# Construire d'abord l'application : mvn -f prototypes/quarkus-gateway/pom.xml package
FROM eclipse-temurin:21-jdk

# Compte sans privilège : l'application n'écrit nulle part (système de fichiers en lecture seule dans Compose).
RUN useradd --system --uid 10001 --no-create-home --shell /usr/sbin/nologin heimdall
COPY --chown=10001:10001 target/quarkus-app /opt/heimdall
USER 10001
WORKDIR /opt/heimdall
EXPOSE 8085
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=60", "-jar", "/opt/heimdall/quarkus-run.jar"]
