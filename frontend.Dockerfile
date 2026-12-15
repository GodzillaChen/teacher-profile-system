# ---------- build ----------
FROM node:20-alpine AS build

WORKDIR /app
COPY package.json package-lock.json* ./
# 国内服务器直连 npm 官方源很慢，构建阶段统一走镜像源
RUN npm config set registry https://registry.npmmirror.com && (npm ci --no-audit --no-fund || npm install --no-audit --no-fund)

COPY . .
RUN npm run build

# ---------- prod ----------
FROM nginx:alpine

COPY --from=build /app/dist /usr/share/nginx/html
COPY nginx.conf /etc/nginx/conf.d/default.conf

EXPOSE 80
ENTRYPOINT ["nginx", "-g", "daemon off;"]
