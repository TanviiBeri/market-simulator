package com.project.market_simulator.websocket;

import com.project.market_simulator.model.MarketTick;
import com.project.market_simulator.model.SubscriptionRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

@Component
public class MarketWebSocketHandler extends TextWebSocketHandler {

    private final ObjectMapper objectMapper = new ObjectMapper();

    // Symbol -> Set of subscribed WebSocket sessions
    private final ConcurrentHashMap<String, Set<WebSocketSession>> subscriptions = new ConcurrentHashMap<>();

    // Track active sessions and broadcast volume for /api/metrics
    private final AtomicInteger activeSessions = new AtomicInteger(0);
    private final AtomicLong totalTicksBroadcast = new AtomicLong(0);

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        activeSessions.incrementAndGet();
        System.out.println("[SERVER] Client connected: " + session.getId());
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        try {
            SubscriptionRequest request = objectMapper.readValue(message.getPayload(), SubscriptionRequest.class);

            if (request.getAction() == null || request.getSymbols() == null || request.getSymbols().isEmpty()) {
                sendSafe(session, "{\"status\":\"ERROR\",\"message\":\"Provide both 'action' and non-empty 'symbols'.\"}");
                return;
            }

            String action = request.getAction().trim().toUpperCase();
            List<String> symbols = request.getSymbols().stream()
                    .map(s -> s.trim().toUpperCase())
                    .toList();

            switch (action) {
                case "SUBSCRIBE" -> {
                    for (String symbol : symbols) {
                        subscriptions
                                .computeIfAbsent(symbol, k -> ConcurrentHashMap.newKeySet())
                                .add(session);
                    }
                    System.out.println("[SERVER] Session " + session.getId() + " subscribed to " + symbols);
                    sendSafe(session, "{\"status\":\"SUBSCRIBED\",\"symbols\":" + objectMapper.writeValueAsString(symbols) + "}");
                }
                case "UNSUBSCRIBE" -> {
                    for (String symbol : symbols) {
                        Set<WebSocketSession> clients = subscriptions.get(symbol);
                        if (clients != null) {
                            clients.remove(session);
                            if (clients.isEmpty()) {
                                subscriptions.remove(symbol, clients);
                            }
                        }
                    }
                    System.out.println("[SERVER] Session " + session.getId() + " unsubscribed from " + symbols);
                    sendSafe(session, "{\"status\":\"UNSUBSCRIBED\",\"symbols\":" + objectMapper.writeValueAsString(symbols) + "}");
                }
                default -> sendSafe(session, "{\"status\":\"ERROR\",\"message\":\"Unknown action: " + action + ". Use SUBSCRIBE or UNSUBSCRIBE.\"}");
            }
        } catch (Exception e) {
            sendSafe(session, "{\"status\":\"ERROR\",\"message\":\"Invalid JSON payload.\"}");
        }
    }

    public void broadcastTick(MarketTick tick) {
        Set<WebSocketSession> clients = subscriptions.get(tick.getSymbol());
        if (clients == null || clients.isEmpty()) {
            return;
        }

        try {
            String json = objectMapper.writeValueAsString(tick);
            for (WebSocketSession session : clients) {
                if (session.isOpen()) {
                    sendSafe(session, json);
                    totalTicksBroadcast.incrementAndGet();
                } else {
                    clients.remove(session);
                }
            }
        } catch (Exception e) {
            System.err.println("[SERVER] Failed to serialize tick: " + e.getMessage());
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        activeSessions.decrementAndGet();
        subscriptions.values().forEach(clients -> clients.remove(session));
        System.out.println("[SERVER] Client disconnected: " + session.getId());
    }

    private void sendSafe(WebSocketSession session, String payload) {
        synchronized (session) {
            try {
                if (session.isOpen()) {
                    session.sendMessage(new TextMessage(payload));
                }
            } catch (IOException e) {
                System.err.println("[SERVER] Send failed for " + session.getId() + ": " + e.getMessage());
            }
        }
    }

    public int getActiveSessions() {
        return activeSessions.get();
    }

    public long getTotalTicksBroadcast() {
        return totalTicksBroadcast.get();
    }

    public int getTrackedSymbolsCount() {
        return subscriptions.size();
    }
}