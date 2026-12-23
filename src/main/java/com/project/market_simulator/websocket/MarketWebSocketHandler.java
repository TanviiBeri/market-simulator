package com.project.market_simulator.websocket;

import tools.jackson.databind.ObjectMapper;
import com.project.market_simulator.model.MarketTick;
import com.project.market_simulator.model.SubscriptionRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.*;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;

@Component
public class MarketWebSocketHandler extends TextWebSocketHandler {

    // Maps Stock Symbol (e.g., "TCS") -> Set of connected client sessions watching it
    private final Map<String, Set<WebSocketSession>> subscriptions = new ConcurrentHashMap<>();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        System.out.println("[SERVER] Client connected: " + session.getId());
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        SubscriptionRequest req = objectMapper.readValue(message.getPayload(), SubscriptionRequest.class);

        if ("SUBSCRIBE".equalsIgnoreCase(req.getAction()) && req.getSymbols() != null) {
            for (String rawSymbol : req.getSymbols()) {
                String symbol = rawSymbol.toUpperCase();
                subscriptions.computeIfAbsent(symbol, k -> new CopyOnWriteArraySet<>()).add(session);
            }
            System.out.println("[SERVER] Session " + session.getId() + " subscribed to " + req.getSymbols());
            session.sendMessage(new TextMessage("{\"status\":\"SUBSCRIBED\", \"symbols\":"
                    + objectMapper.writeValueAsString(req.getSymbols()) + "}"));
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        // Remove disconnected client from every stock's subscriber list
        subscriptions.values().forEach(sessions -> sessions.remove(session));
        System.out.println("[SERVER] Client disconnected: " + session.getId());
    }

    public void broadcastTick(MarketTick tick) {
        Set<WebSocketSession> subscribers = subscriptions.get(tick.getSymbol());
        if (subscribers == null || subscribers.isEmpty()) {
            return; // Nobody is watching this stock right now
        }

        try {
            String jsonPayload = objectMapper.writeValueAsString(tick);
            TextMessage textMessage = new TextMessage(jsonPayload);

            for (WebSocketSession session : subscribers) {
                if (session.isOpen()) {
                    synchronized (session) { // Ensures single-threaded writes per socket
                        session.sendMessage(textMessage);
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("[SERVER] Broadcast error: " + e.getMessage());
        }
    }
}