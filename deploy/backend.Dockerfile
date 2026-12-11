# 서버(1GB)에서 Maven 빌드를 돌리지 않도록, PC 에서 만든 jar(app.jar)만 넣는다 — deploy.ps1 참고
FROM eclipse-temurin:17-jre-jammy
WORKDIR /app
COPY app.jar app.jar
# 1GB VM: 힙 320MB, 가벼운 GC · JIT 로 메모리 절약
ENV JAVA_OPTS="-Xms128m -Xmx320m -XX:MaxMetaspaceSize=192m -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Xss512k"
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
