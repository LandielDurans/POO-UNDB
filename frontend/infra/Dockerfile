FROM node:22-bookworm-slim

WORKDIR /app

COPY package.json package-lock.json ./

# O hash do lock vai junto com o node_modules: um volume novo já nasce "em dia" e não reinstala
RUN npm ci --no-audit --no-fund \
 && sha256sum package-lock.json | cut -d' ' -f1 > node_modules/.package-lock.sha256

COPY . .

# Fora de /app, para o bind mount (./frontend:/app) não esconder o script.
# O sed tira o \r caso o arquivo tenha vindo com fim de linha do Windows.
COPY infra/entrypoint.sh /usr/local/bin/ff-entrypoint
RUN sed -i 's/\r$//' /usr/local/bin/ff-entrypoint && chmod +x /usr/local/bin/ff-entrypoint

ENV NODE_ENV=development
ENV NEXT_TELEMETRY_DISABLED=1

EXPOSE 3000

# Antes de subir o Next, reinstala as dependências se o package-lock.json mudou (ver entrypoint.sh)
ENTRYPOINT ["ff-entrypoint"]
CMD ["npm", "run", "dev", "--", "--hostname", "0.0.0.0"]
