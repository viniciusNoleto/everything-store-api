# Imagem de desenvolvimento: o código fica montado em /app e roda com `./mvnw spring-boot:run`
# (devtools reinicia a aplicação quando `make compile` atualiza target/classes).
FROM eclipse-temurin:25-jdk

ARG UID=1000
ARG GID=1000

# Mesmo UID/GID do usuário do host: target/ e afins não ficam com dono root na pasta montada.
# A imagem base já tem o usuário `ubuntu` (1000:1000); ele sai para dar lugar ao `app`.
RUN if getent passwd ${UID} > /dev/null; then userdel -r "$(getent passwd ${UID} | cut -d: -f1)"; fi \
    && if ! getent group ${GID} > /dev/null; then groupadd -g ${GID} app; fi \
    && useradd -m -u ${UID} -g ${GID} -d /home/app -s /bin/bash app \
    && mkdir -p /home/app/.m2 \
    && chown -R ${UID}:${GID} /home/app

USER app
WORKDIR /app
