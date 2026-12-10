# Banco Demo (simulated bank of the customer, spec 042) in a container: Angular build + nginx serving the static files.
# Build and run through resources/support/scripts/start-app.sh bank-demo (docker compose, profile "app"), or:
#   docker build -t bank-demo simulators/bank/bank-demo && docker run -p 4400:80 bank-demo
# The bank address is in src/environments/environment.ts (compiled into the build).

FROM node:26.14.0-alpine AS build
WORKDIR /app
# dependencies first, so this layer is reused while package*.json does not change
COPY package.json package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY . .
RUN npx ng build --configuration production

FROM nginx:1.27-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist/bank-demo/browser /usr/share/nginx/html
EXPOSE 80
HEALTHCHECK --interval=10s --timeout=3s --retries=3 CMD wget -q -O /dev/null http://127.0.0.1/healthz || exit 1
