# syntax=docker/dockerfile:1
# Build: JDK 21 + Maven; chạy: JRE 21. Cấu hình lấy từ biến môi trường (docker-compose.full.yml), image không chứa khoá.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
# Test chạy ở CI; ở đây chỉ đóng gói
RUN --mount=type=cache,target=/root/.m2 mvn -B -q -DskipTests package && cp target/*-SNAPSHOT.jar app.jar

FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S app && adduser -S app -G app
WORKDIR /app
COPY --from=build /app/app.jar .
USER app
ENV TZ=Asia/Ho_Chi_Minh
EXPOSE 8090
ENTRYPOINT ["java", "-jar", "app.jar"]
