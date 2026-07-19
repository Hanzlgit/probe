FROM eclipse-temurin:21-jre-alpine AS runtime

WORKDIR /app

COPY target-simulator/target/*.jar app.jar

EXPOSE 8083

ENTRYPOINT ["java", "-jar", "app.jar"]
