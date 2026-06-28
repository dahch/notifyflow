FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY notifyflow-common/target/*.jar common.jar
COPY notifyflow-api/target/*.jar app.jar
ENTRYPOINT ["java", "-jar", "app.jar"]
