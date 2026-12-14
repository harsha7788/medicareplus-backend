# ---- Step 1: build the .jar ----
FROM eclipse-temurin:25-jdk AS build
WORKDIR /app
COPY . .
# Windows line endings would break the script on Linux, so remove them
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw && ./mvnw -B -q -DskipTests package

# ---- Step 2: run it ----
FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
# Render tells the app which port to use through the PORT variable
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=70", "-jar", "app.jar"]
