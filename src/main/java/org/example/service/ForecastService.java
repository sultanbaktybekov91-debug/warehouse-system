package org.example.service;

import lombok.RequiredArgsConstructor;
import org.example.dto.StockForecast;
import org.example.entity.OperationType;
import org.example.entity.Product;
import org.example.repository.OperationRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Прогноз «на сколько дней хватит товара».
 * Берём отгрузки за последние 30 дней, считаем среднюю отгрузку в день
 * и делим на неё текущий остаток.
 */
@Service
@RequiredArgsConstructor
public class ForecastService {

    public static final int WINDOW_DAYS = 30;

    private final OperationRepository operationRepository;

    public Map<Long, StockForecast> forecast(List<Product> products) {
        LocalDate today = LocalDate.now();
        LocalDateTime from = today.minusDays(WINDOW_DAYS - 1L).atStartOfDay();

        Map<Long, Object[]> shippedById = new HashMap<>();
        for (Object[] row : operationRepository.sumByProductSince(OperationType.SHIPMENT, from)) {
            shippedById.put(((Number) row[0]).longValue(), row);
        }

        Map<Long, StockForecast> result = new HashMap<>();
        for (Product product : products) {
            Object[] row = shippedById.get(product.getId());
            if (row == null || row[1] == null) {
                result.put(product.getId(), StockForecast.none());
                continue;
            }
            long shipped = ((Number) row[1]).longValue();
            LocalDateTime firstShipment = (LocalDateTime) row[2];
            // Считаем дни с первой отгрузки в периоде (минимум 1), чтобы прогноз
            // был честным и для товаров, которые начали отгружать недавно
            long days = Math.max(1, ChronoUnit.DAYS.between(firstShipment.toLocalDate(), today) + 1);
            double perDay = (double) shipped / days;
            if (perDay <= 0) {
                result.put(product.getId(), StockForecast.none());
                continue;
            }
            int daysLeft = (int) Math.floor(product.getQuantity() / perDay);
            result.put(product.getId(), new StockForecast(daysLeft, perDay));
        }
        return result;
    }

    public StockForecast forecast(Product product) {
        return forecast(List.of(product)).getOrDefault(product.getId(), StockForecast.none());
    }
}
