# Ticker Desk — Real-Time Market Simulator

A Spring Boot WebSocket pub/sub market simulator featuring dynamic symbol subscriptions, live server telemetry, a custom dashboard, and Apache JMeter load-test benchmarks.

![Ticker Desk UI](docs/ui-screenshot.jpg)

## Features
- **Pub/Sub WebSocket Streaming (`/market`):** Clients dynamically send `SUBSCRIBE` and `UNSUBSCRIBE` JSON actions for individual symbols (`RELIANCE`, `TCS`, `INFY`, `HDFCBANK`, `ICICIBANK`).
- **Thread-Safe Session Management:** Uses `ConcurrentHashMap` and atomic counters (`AtomicInteger`, `AtomicLong`) to handle concurrent subscribers safely without blocking broadcasts.
- **REST Telemetry Endpoint (`/api/metrics`):** Exposes live active WebSocket sessions, subscribed symbol counts, total ticks broadcast, and server uptime.
- **Error Handling & Resilience:** Validates incoming JSON payloads and returns structured error messages (`{"status":"ERROR","message":"..."}`) instead of dropping connections.
- **Live Frontend Dashboard:** Hosted directly from `src/main/resources/static/` (Vanilla JS/CSS, zero build step) with a scrolling ticker tape, inline SVG sparklines, and real-time event logging.

## Tech Stack
- **Backend:** Java 17, Spring Boot, WebSockets, Maven
- **Frontend:** HTML5, CSS3, Vanilla JavaScript (SVG sparklines)
- **Testing:** Apache JMeter 5.6.3 (WebSocket Samplers plugin)

## Running Locally
```bash
./mvnw spring-boot:run