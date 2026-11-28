# SkillUp backend — image de production (Railway). Construction en deux étapes.
# Les tests s'exécutent en local / CI (ils nécessitent une base MySQL) : -DskipTests ici.

FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q -DskipTests package && cp target/*.jar /app/app.jar

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/app.jar /app/app.jar

# Mémoire bornée pour tenir dans un conteneur de 512 Mo ; heure tunisienne (UTC+1, sans heure d'été)
ENV SPRING_PROFILES_ACTIVE=prod \
    TZ=Africa/Tunis \
    JAVA_OPTS="-XX:MaxRAMPercentage=70 -XX:+UseSerialGC -Xss512k -XX:+ExitOnOutOfMemoryError"

# Railway injecte PORT ; 8081 en exécution locale du conteneur
EXPOSE 8081
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
