package com.project.market_simulator.model;

public class MarketTick {
    private String symbol;
    private double price;
    private double change;
    private int volume;
    private String timestamp;

    public MarketTick(String symbol, double price, double change, int volume, String timestamp) {
        this.symbol = symbol;
        this.price = price;
        this.change = change;
        this.volume = volume;
        this.timestamp = timestamp;
    }

    public String getSymbol() {
        return symbol;
    }

    public double getPrice() {
        return price;
    }

    public double getChange() {
        return change;
    }

    public int getVolume() {
        return volume;
    }

    public String getTimestamp() {
        return timestamp;
    }
}