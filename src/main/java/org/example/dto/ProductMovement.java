package org.example.dto;

import lombok.Getter;
import org.example.entity.Product;

import java.math.BigDecimal;

/**
 * Строка отчёта о движении (FR-16): сколько единиц товара поступило, отгружено и возвращено за период.
 */
@Getter
public class ProductMovement {

    private final Product product;
    private long received;
    private long shipped;
    private long returned;
    private long adjusted;
    private BigDecimal shippedSum = BigDecimal.ZERO;

    public ProductMovement(Product product) {
        this.product = product;
    }

    public void addReceived(long qty) { received += qty; }

    public void addShipped(long qty, BigDecimal sum) {
        shipped += qty;
        shippedSum = shippedSum.add(sum);
    }

    public void addReturned(long qty) { returned += qty; }

    public void addAdjusted(long delta) { adjusted += delta; }

    /** Итоговое изменение остатка за период. */
    public long getNet() {
        return received - shipped + returned + adjusted;
    }
}
