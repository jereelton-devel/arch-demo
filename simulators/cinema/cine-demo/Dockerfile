# Cine Demo (simulated partner, spec 034) in a container: Angular build + nginx serving the static files.
# Build and run through resources/support/scripts/start-app.sh (docker compose, profile "app"), or:
#   docker build -t cine-demo simulators/cinema/cine-demo && docker run -p 4300:80 cine-demo
# The simulator address is in src/environments/environment.ts (compiled into the build).

FROM node:26.14.0-alpine AS build
WORKDIR /app
# dependencies first, so this layer is reused while package*.json does not change
COPY package.json package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY . .
RUN npx ng build --configuration production

FROM nginx:1.27-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist/cine-demo/browser /usr/share/nginx/html
EXPOSE 80
HEALTHCHECK --interval=10s --timeout=3s --retries=3 CMD wget -q -O /dev/null http://127.0.0.1/healthz || exit 1
