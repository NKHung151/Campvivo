# syntax=docker/dockerfile:1
# Bản build hoàn chỉnh của Next.js (standalone). Biến NEXT_PUBLIC_* được ghi cứng lúc build → đổi giá trị phải build lại.
FROM node:20-slim AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN --mount=type=cache,target=/root/.npm npm ci --no-audit --no-fund
COPY . .
ARG NEXT_PUBLIC_API_URL
ARG NEXT_PUBLIC_CHATBOT_API_URL
ARG NEXT_PUBLIC_ZALO_PHONE
ARG NEXT_PUBLIC_MESSENGER_ID
ENV NEXT_TELEMETRY_DISABLED=1 NEXT_OUTPUT=standalone NODE_OPTIONS=--max-old-space-size=1792
RUN npm run build

FROM node:20-slim
WORKDIR /app
ENV NODE_ENV=production NEXT_TELEMETRY_DISABLED=1 HOSTNAME=0.0.0.0 PORT=3000 TZ=Asia/Ho_Chi_Minh
COPY --from=build --chown=node:node /app/.next/standalone ./
COPY --from=build --chown=node:node /app/.next/static ./.next/static
COPY --from=build --chown=node:node /app/public ./public
USER node
EXPOSE 3000
CMD ["node", "server.js"]
