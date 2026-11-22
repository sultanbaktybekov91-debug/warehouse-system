package org.example.dto;

import lombok.Getter;

/**
 * Столбец графика в отчёте (FR-16): движение товаров за день (или за месяц на длинном периоде).
 */
@Getter
public class DayMovement {

    private final String label;
    private long received;
    private long shipped;
    private long returned;

    public DayMovement(String label) {
        this.label = label;
    }

    public void addReceived(long qty) { received += qty; }

    public void addShipped(long qty) { shipped += qty; }

    public void addReturned(long qty) { returned += qty; }

    public long getMax() {
        return Math.max(received, Math.max(shipped, returned));
    }
}
