FROM gradle:8.11.1-jdk21 AS builder
WORKDIR /app
COPY . .
RUN gradle installDist --no-daemon

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=builder /app/build/install/p-pay-backend /app/p-pay-backend
EXPOSE 8080
CMD ["/app/p-pay-backend/bin/p-pay-backend"]
