FROM maven:3.10.2-eclipse-temurin-21 AS build
WORKDIR /proyecto
COPY MinimarketRositaBackend/pom.xml MinimarketRositaBackend/pom.xml
COPY MinimarketRositaBackend/src MinimarketRositaBackend/src
COPY interfaz-rosita interfaz-rosita
RUN mvn -B -f MinimarketRositaBackend/pom.xml -DskipTests package

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /proyecto/MinimarketRositaBackend/target/MinimarketRositaBackend-*.jar app.jar
ENV SERVER_FORWARD_HEADERS_STRATEGY=framework
USER 10001
EXPOSE 10000
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
