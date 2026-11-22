package org.example.dto;

import lombok.Getter;
import org.example.entity.Operation;
import org.example.entity.OperationType;

import java.util.List;

/**
 * Итоги по операциям, попавшим под фильтр журнала (FR-15).
 */
@Getter
public class JournalSummary {

    private int total;
    private int receipts;
    private int shipments;
    private int returns;
    private int adjustments;
    private long receivedQty;
    private long shippedQty;
    private long returnedQty;

    public static JournalSummary of(List<Operation> operations) {
        JournalSummary s = new JournalSummary();
        for (Operation op : operations) {
            s.total++;
            switch (op.getType()) {
                case RECEIPT -> { s.receipts++; s.receivedQty += op.getQuantity(); }
                case SHIPMENT -> { s.shipments++; s.shippedQty += op.getQuantity(); }
                case RETURN -> { s.returns++; s.returnedQty += op.getQuantity(); }
                case ADJUSTMENT -> s.adjustments++;
            }
        }
        return s;
    }

    public boolean has(OperationType type) {
        return switch (type) {
            case RECEIPT -> receipts > 0;
            case SHIPMENT -> shipments > 0;
            case RETURN -> returns > 0;
            case ADJUSTMENT -> adjustments > 0;
        };
    }
}
