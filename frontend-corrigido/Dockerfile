# Frontend oficial com o JS compilado de ~/Projects/penpot (veja montar.py)
ARG BASE
FROM ${BASE}
RUN find /var/www/app/js -name '*.map' -delete
COPY --chown=penpot:penpot app/ /var/www/app/
COPY --chown=penpot:penpot csp-script-hashes.txt /etc/nginx/csp-script-hashes.txt
