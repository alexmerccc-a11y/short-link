FROM maven:3.9.9-eclipse-temurin-17 AS build

WORKDIR /workspace

COPY pom.xml .
COPY admin/pom.xml admin/pom.xml
COPY project/pom.xml project/pom.xml
COPY gateway/pom.xml gateway/pom.xml
COPY aggregation/pom.xml aggregation/pom.xml
COPY . .

ARG MODULE=aggregation
ARG JAR_NAME=shortlink-aggregation

RUN mvn -q -DskipTests \
    -Dspotless.apply.skip=true \
    -Dspotless.check.skip=true \
    -pl ${MODULE} -am package

FROM eclipse-temurin:17-jre

WORKDIR /app

ARG MODULE=aggregation
ARG JAR_NAME=shortlink-aggregation

COPY --from=build /workspace/${MODULE}/target/${JAR_NAME}.jar /app/app.jar

ENV JAVA_OPTS=""

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar /app/app.jar"]
