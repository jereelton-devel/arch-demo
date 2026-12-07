# CineGate customer app (spec 014) in a container: Flutter web build + nginx serving the static files.
# Build and run through resources/support/scripts/start-app.sh (docker compose, profile "app"), or:
#   docker build -t cinegate-app frontend/cinegate-app && docker run -p 4200:80 cinegate-app
# The --dart-define values are build arguments: they are compiled into the app (one image per environment).

FROM ghcr.io/cirruslabs/flutter:3.24.5 AS build
WORKDIR /app
# dependencies first, so this layer is reused while pubspec.* does not change
COPY pubspec.yaml pubspec.lock ./
RUN flutter pub get
COPY . .
ARG API_BASE_URL=http://localhost:33001
ARG APP_ACCESS_CODE=APP-WEB
ARG APP_CLIENT_ID=cinegate_customer_app
ARG APP_CLIENT_SECRET=11111111-2222-3333-4444-999999999999
ARG APP_RULES_CODE=XYZ12345
# without the service worker (--pwa-strategy=none), so a new build is seen on reload
RUN flutter build web --release --pwa-strategy=none \
      --dart-define=API_BASE_URL=${API_BASE_URL} \
      --dart-define=APP_ACCESS_CODE=${APP_ACCESS_CODE} \
      --dart-define=APP_CLIENT_ID=${APP_CLIENT_ID} \
      --dart-define=APP_CLIENT_SECRET=${APP_CLIENT_SECRET} \
      --dart-define=APP_RULES_CODE=${APP_RULES_CODE}

FROM nginx:1.27-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/build/web /usr/share/nginx/html
EXPOSE 80
HEALTHCHECK --interval=10s --timeout=3s --retries=3 CMD wget -q -O /dev/null http://127.0.0.1/healthz || exit 1
