package com.project.market_simulator.controller;

import com.project.market_simulator.websocket.MarketWebSocketHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class MetricsController {

    private final MarketWebSocketHandler webSocketHandler;
    private final Instant startTime = Instant.now();

    public MetricsController(MarketWebSocketHandler webSocketHandler) {
        this.webSocketHandler = webSocketHandler;
    }

    @GetMapping("/metrics")
    public Map<String, Object> getMetrics() {
        long uptimeSeconds = Duration.between(startTime, Instant.now()).getSeconds();
        return Map.of(
                "activeSessions", webSocketHandler.getActiveSessions(),
                "totalTicksBroadcast", webSocketHandler.getTotalTicksBroadcast(),
                "activeSubscribedSymbols", webSocketHandler.getTrackedSymbolsCount(),
                "uptimeSeconds", uptimeSeconds
        );
    }
}