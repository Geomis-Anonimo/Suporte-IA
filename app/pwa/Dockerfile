# syntax=docker/dockerfile:1
# PWA (Next.js) com BFF. Imagem com tag fixa; roda como usuario sem privilegios; so o resultado do build vai para a
# imagem final (saida "standalone": sem node_modules de desenvolvimento).
FROM node:22.23.5-alpine AS dependencias
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci

FROM node:22.23.5-alpine AS build
WORKDIR /app
ENV NEXT_TELEMETRY_DISABLED=1
COPY --from=dependencias /app/node_modules ./node_modules
COPY . .
RUN npm run build

FROM node:22.23.5-alpine
WORKDIR /app
ENV NODE_ENV=production NEXT_TELEMETRY_DISABLED=1 HOSTNAME=0.0.0.0 PORT=3000
RUN addgroup -S pwa && adduser -S pwa -G pwa
COPY --from=build --chown=pwa:pwa /app/.next/standalone ./
COPY --from=build --chown=pwa:pwa /app/.next/static ./.next/static
COPY --from=build --chown=pwa:pwa /app/public ./public
USER pwa
EXPOSE 3000
# API_URL e SERVICO_TOKEN vem do ambiente (docker-compose ou Secret do Kubernetes), nunca da imagem
CMD ["node", "server.js"]
