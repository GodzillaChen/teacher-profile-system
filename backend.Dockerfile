# ---------- build：在容器内编译，宿主机不需要装 JDK / Maven ----------
FROM maven:3.9-eclipse-temurin-17 AS build

WORKDIR /build
COPY backend/pom.xml .
COPY backend/src ./src
RUN mvn -B -q -DskipTests package

# ---------- prod ----------
FROM eclipse-temurin:17-jre-alpine

WORKDIR /app

COPY --from=build /build/target/*.jar app.jar

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "-Dspring.profiles.active=prod", "app.jar"]
