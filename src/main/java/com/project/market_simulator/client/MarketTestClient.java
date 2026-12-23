package com.project.market_simulator.client;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.util.concurrent.CompletionStage;

public class MarketTestClient {

    public static void main(String[] args) throws InterruptedException {
        HttpClient client = HttpClient.newHttpClient();

        WebSocket ws = client.newWebSocketBuilder()
                .buildAsync(URI.create("ws://localhost:8080/market"), new WebSocket.Listener() {

                    @Override
                    public void onOpen(WebSocket webSocket) {
                        System.out.println("[CLIENT] Connected to Market Simulator!");
                        String subscribeJson = "{\"action\":\"SUBSCRIBE\", \"symbols\":[\"RELIANCE\",\"TCS\"]}";
                        webSocket.sendText(subscribeJson, true);
                        webSocket.request(1);
                    }

                    @Override
                    public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
                        System.out.println("[LIVE TICK] " + data);
                        webSocket.request(1);
                        return null;
                    }

                    @Override
                    public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
                        System.out.println("[CLIENT] Disconnected: " + statusCode + " " + reason);
                        return null;
                    }

                    @Override
                    public void onError(WebSocket webSocket, Throwable error) {
                        System.err.println("[CLIENT] Error: " + error.getMessage());
                    }
                }).join();

        // Keep client alive for 30 seconds to watch live ticks
        Thread.sleep(30_000);
        ws.sendClose(WebSocket.NORMAL_CLOSURE, "Demo complete").join();
    }
}