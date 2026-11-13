package org.example.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * Прогноз: на сколько дней хватит товара при текущем темпе отгрузок.
 */
@Getter
@AllArgsConstructor
public class StockForecast {

    /** Сколько дней хватит; null — отгрузок за период не было, прогноз невозможен. */
    private final Integer daysLeft;

    /** Средняя отгрузка в день, шт. */
    private final double perDay;

    public static StockForecast none() {
        return new StockForecast(null, 0);
    }

    /** Уровень для цвета: none / danger / warn / ok. */
    public String getLevel() {
        if (daysLeft == null) return "none";
        if (daysLeft <= 3) return "danger";
        if (daysLeft <= 10) return "warn";
        return "ok";
    }

    public String getLabel() {
        if (daysLeft == null) return "нет отгрузок";
        if (daysLeft == 0) return "закончился";
        if (daysLeft > 365) return "больше года";
        return "≈ " + daysLeft + " " + dayWord(daysLeft);
    }

    private static String dayWord(int n) {
        int mod100 = n % 100;
        int mod10 = n % 10;
        if (mod100 >= 11 && mod100 <= 14) return "дней";
        if (mod10 == 1) return "день";
        if (mod10 >= 2 && mod10 <= 4) return "дня";
        return "дней";
    }
}
