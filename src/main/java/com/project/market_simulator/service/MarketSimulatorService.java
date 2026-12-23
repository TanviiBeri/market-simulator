package com.project.market_simulator.service;

import com.project.market_simulator.model.MarketTick;
import com.project.market_simulator.websocket.MarketWebSocketHandler;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class MarketSimulatorService {

    private final MarketWebSocketHandler webSocketHandler;
    private final Map<String, Double> currentPrices = new ConcurrentHashMap<>();
    private final List<String> symbols = List.of("RELIANCE", "TCS", "INFY", "HDFCBANK", "ICICIBANK");
    private final DateTimeFormatter timeFmt = DateTimeFormatter.ofPattern("HH:mm:ss.SSS");

    public MarketSimulatorService(MarketWebSocketHandler webSocketHandler) {
        this.webSocketHandler = webSocketHandler;

        // Initialize realistic opening stock prices (INR)
        currentPrices.put("RELIANCE", 2950.00);
        currentPrices.put("TCS", 4120.00);
        currentPrices.put("INFY", 1840.00);
        currentPrices.put("HDFCBANK", 1680.00);
        currentPrices.put("ICICIBANK", 1290.00);
    }

    @Scheduled(fixedRate = 500) // Runs every 500 milliseconds (2 ticks/sec)
    public void generateMarketTrade() {
        String symbol = symbols.get(ThreadLocalRandom.current().nextInt(symbols.size()));
        double oldPrice = currentPrices.get(symbol);

        // Random walk between -0.30% and +0.30%
        double pctMove = ThreadLocalRandom.current().nextDouble(-0.003, 0.003);
        double delta = Math.round(oldPrice * pctMove * 100.0) / 100.0;
        double newPrice = Math.round((oldPrice + delta) * 100.0) / 100.0;

        currentPrices.put(symbol, newPrice);

        int tradeQty = ThreadLocalRandom.current().nextInt(10, 500);
        String now = LocalTime.now().format(timeFmt);

        MarketTick tick = new MarketTick(symbol, newPrice, delta, tradeQty, now);
        webSocketHandler.broadcastTick(tick);
    }
}