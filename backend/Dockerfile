FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY backend/pom.xml .
COPY backend/src ./src
RUN mvn -q -DskipTests package

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
COPY DataBase/demo/imagenes/ /app/uploads/imagenes/
ENV JAVA_TOOL_OPTIONS="-Xmx384m"
ENTRYPOINT ["java","-jar","app.jar"]
