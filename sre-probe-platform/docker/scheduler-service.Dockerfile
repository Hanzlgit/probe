FROM eclipse-temurin:21-jre-alpine AS runtime

WORKDIR /app

COPY scheduler-service/target/*.jar app.jar

EXPOSE 8081

ENTRYPOINT ["java", "-jar", "app.jar"]
