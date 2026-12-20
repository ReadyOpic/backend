# 프론트를 빌드해서 Nginx에 담는다. VITE_API_BASE는 빌드할 때 JS에 들어간다.
FROM node:22-alpine AS build
WORKDIR /app
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend ./
ARG VITE_API_BASE
ENV VITE_API_BASE=${VITE_API_BASE}
RUN npm run build

FROM nginx:1.27-alpine
COPY --from=build /app/dist /usr/share/nginx/html
# templates/*.template 안의 ${FRONTEND_DOMAIN}, ${API_DOMAIN}은 컨테이너 시작 때 환경변수로 바뀐다.
COPY deploy/nginx/default.conf.template /etc/nginx/templates/default.conf.template
