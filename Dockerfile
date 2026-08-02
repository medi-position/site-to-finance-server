# 저사양 VM(1GB RAM 등)에서 Gradle 빌드가 메모리를 너무 많이 먹어서
# 컨테이너 빌드 단계를 없앴다. 배포 전 로컬에서 `./gradlew bootJar`로
# 미리 빌드한 jar를 그대로 복사만 한다. README "배포" 절 참고.
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY build/libs/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
