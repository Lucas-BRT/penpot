# Imagens da nossa versão: pacotes compilados de ~/Projects/penpot-rc1 sobre as imagens oficiais 2.20.2
# (as bases oficiais dhi.io exigem login; entre 2.20.2 e RC1 só mudaram versões menores delas).
# Contexto: ~/Projects/penpot-rc1
FROM penpotapp/frontend:2.20.2 AS frontend
USER root
RUN rm -rf /var/www/app /etc/nginx/csp-script-hashes.txt
COPY bundles/frontend/ /var/www/app/
COPY docker/images/files/config.js /var/www/app/js/config.js
COPY docker/images/files/nginx.conf.template /tmp/nginx.conf.template
COPY docker/images/files/nginx-resolvers.conf.template /tmp/resolvers.conf.template
COPY docker/images/files/nginx-admin-console-locations.conf.template docker/images/files/nginx-mcp-locations.conf.template docker/images/files/nginx-security-headers.conf.template /tmp/
COPY docker/images/files/nginx-mime.types /etc/nginx/mime.types
COPY docker/images/files/nginx-external-locations.conf /etc/nginx/overrides/location.d/external-locations.conf
COPY docker/images/files/nginx-entrypoint.sh /entrypoint.sh
RUN mv /var/www/app/csp-script-hashes.txt /etc/nginx/csp-script-hashes.txt && chown -R 1001:0 /etc/nginx /var/www && chmod -R g+w /etc/nginx /var/www
USER penpot:penpot

FROM penpotapp/backend:2.20.2 AS backend
USER root
RUN rm -rf /opt/penpot/backend
COPY --chown=penpot:penpot bundles/backend/ /opt/penpot/backend/
USER penpot:penpot

FROM penpotapp/exporter:2.20.2 AS exporter
USER root
RUN find /opt/penpot/exporter -mindepth 1 -maxdepth 1 ! -name node_modules -exec rm -rf {} +
COPY --chown=penpot:penpot bundles/exporter/ /opt/penpot/exporter/
RUN ./setup && chown -R penpot:penpot /opt/penpot/exporter
USER penpot:penpot

FROM penpotapp/exporter:2.20.2 AS mcp-build
USER root
COPY bundles/mcp/ /m/
WORKDIR /m
RUN ./setup
FROM penpotapp/mcp:2.20.2 AS mcp
USER root
COPY --from=mcp-build --chown=node:node /m /opt/penpot/mcp-novo
WORKDIR /opt/penpot/mcp-novo
USER node
