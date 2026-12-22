# Profil Compose de HEIMDALL : image du prototype, sans réseau à la construction.
# Construire d'abord l'application : mvn -f prototypes/quarkus-gateway/pom.xml package
FROM eclipse-temurin:21.0.13.1_2-jre-resolute@sha256:894c3a4a5504a844f6b51d2c6c4b15cff27b5a87641cb8d2d89c810a82782be2

# Compte sans privilège : l'application n'écrit nulle part (système de fichiers en lecture seule dans Compose).
RUN useradd --system --uid 10001 --no-create-home --shell /usr/sbin/nologin heimdall
COPY --chown=10001:10001 target/quarkus-app /opt/heimdall
USER 10001
WORKDIR /opt/heimdall
EXPOSE 8085
# Liveness only: readiness also depends on the engine, which this image does not control.
HEALTHCHECK --interval=5s --timeout=3s --start-period=10s --retries=30 CMD ["curl", "-fsS", "http://127.0.0.1:8085/health/live"]
# Docker mounts an empty directory in place of a missing file: a declared clients file that cannot be read stops the start.
COPY --chmod=0555 deploiement/demarrer.sh /opt/demarrer.sh
ENTRYPOINT ["/opt/demarrer.sh"]
