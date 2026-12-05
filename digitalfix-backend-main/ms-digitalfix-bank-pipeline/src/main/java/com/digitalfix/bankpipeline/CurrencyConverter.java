package com.digitalfix.bankpipeline;

import java.util.Locale;
import java.util.Map;

public final class CurrencyConverter {
    private static final Map<String, Double> USD_RATES = Map.of(
            "USD", 1.0,
            "CLP", 1.0 / 950.0,
            "EUR", 1.08,
            "GBP", 1.27);

    private CurrencyConverter() {
    }

    public static double toUsd(double amount, String currency) {
        String normalizedCurrency = currency == null || currency.isBlank()
                ? "USD"
                : currency.toUpperCase(Locale.ROOT);
        Double rate = USD_RATES.get(normalizedCurrency);
        if (rate == null) {
            throw new IllegalArgumentException("Moneda no soportada: " + normalizedCurrency);
        }
        return amount * rate;
    }
}