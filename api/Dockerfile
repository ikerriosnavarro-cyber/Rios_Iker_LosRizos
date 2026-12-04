# Imagen de la API para Render.
# Paso 1: compila el proyecto con Maven (los tests no, porque necesitan Docker dentro de Docker)
FROM maven:3.9-eclipse-temurin-21 AS compilar
WORKDIR /app
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B -DskipTests package

# Paso 2: imagen pequeña solo con Java y el .jar
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=compilar /app/target/api.jar api.jar
ENV TZ=Europe/Madrid
# El plan gratis de Render tiene 512 MB: que Java no use más del 75 %
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+UseSerialGC"
EXPOSE 8080
CMD ["java", "-jar", "api.jar"]
