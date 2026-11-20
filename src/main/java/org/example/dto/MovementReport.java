package org.example.dto;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Отчёт о движении товаров за период (FR-16).
 */
@Getter
@Setter
public class MovementReport {

    private LocalDate from;
    private LocalDate to;
    private boolean monthly;

    private int operationsCount;
    private long receivedQty;
    private long shippedQty;
    private long returnedQty;
    private long adjustedQty;
    private BigDecimal receivedSum = BigDecimal.ZERO;
    private BigDecimal shippedSum = BigDecimal.ZERO;
    private BigDecimal returnedSum = BigDecimal.ZERO;

    private List<ProductMovement> products = new ArrayList<>();
    private List<DayMovement> days = new ArrayList<>();

    /** Насколько изменился общий остаток склада за период. */
    public long getNetChange() {
        return receivedQty - shippedQty + returnedQty + adjustedQty;
    }

    /** Максимум по графику — для масштаба столбцов. */
    public long getChartMax() {
        return days.stream().mapToLong(DayMovement::getMax).max().orElse(0);
    }

    /** Самый отгружаемый товар периода (или null). */
    public ProductMovement getTopShipped() {
        return products.stream()
                .filter(p -> p.getShipped() > 0)
                .max((a, b) -> Long.compare(a.getShipped(), b.getShipped()))
                .orElse(null);
    }
}
