package org.example.service;

import lombok.RequiredArgsConstructor;
import org.example.dto.DayMovement;
import org.example.dto.MovementReport;
import org.example.dto.ProductMovement;
import org.example.entity.Operation;
import org.example.repository.OperationRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * FR-16: отчёт о движении товаров за выбранный период —
 * сколько поступило, отгружено и возвращено (всего, по товарам и по дням).
 */
@Service
@RequiredArgsConstructor
public class ReportService {

    /** Если период длиннее — график строится по месяцам, а не по дням. */
    private static final int MAX_DAILY_BARS = 62;

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd.MM");
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MM.yyyy");

    private final OperationRepository operationRepository;

    public MovementReport movement(LocalDate from, LocalDate to) {
        if (to == null) {
            to = LocalDate.now();
        }
        if (from == null) {
            from = to.withDayOfMonth(1);
        }
        if (from.isAfter(to)) {
            LocalDate tmp = from;
            from = to;
            to = tmp;
        }

        MovementReport report = new MovementReport();
        report.setFrom(from);
        report.setTo(to);
        boolean monthly = ChronoUnit.DAYS.between(from, to) + 1 > MAX_DAILY_BARS;
        report.setMonthly(monthly);

        // Заранее создаём все столбцы графика, чтобы были видны и «пустые» дни
        Map<String, DayMovement> buckets = new LinkedHashMap<>();
        if (monthly) {
            for (YearMonth m = YearMonth.from(from); !m.isAfter(YearMonth.from(to)); m = m.plusMonths(1)) {
                String label = m.format(MONTH);
                buckets.put(label, new DayMovement(label));
            }
        } else {
            for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
                String label = d.format(DAY);
                buckets.put(label, new DayMovement(label));
            }
        }

        List<Operation> operations = operationRepository
                .findByCreatedAtGreaterThanEqualAndCreatedAtLessThanOrderByCreatedAtAsc(
                        from.atStartOfDay(), to.plusDays(1).atStartOfDay());
        report.setOperationsCount(operations.size());

        Map<Long, ProductMovement> byProduct = new LinkedHashMap<>();
        for (Operation op : operations) {
            ProductMovement row = byProduct.computeIfAbsent(op.getProduct().getId(),
                    id -> new ProductMovement(op.getProduct()));
            String key = monthly ? YearMonth.from(op.getCreatedAt()).format(MONTH) : op.getCreatedAt().format(DAY);
            DayMovement bucket = buckets.get(key);

            long qty = op.getQuantity();
            BigDecimal price = op.getUnitPrice() != null ? op.getUnitPrice() : op.getProduct().getPrice();
            BigDecimal sum = price.multiply(BigDecimal.valueOf(Math.abs(qty)));

            switch (op.getType()) {
                case RECEIPT -> {
                    report.setReceivedQty(report.getReceivedQty() + qty);
                    report.setReceivedSum(report.getReceivedSum().add(sum));
                    row.addReceived(qty);
                    if (bucket != null) bucket.addReceived(qty);
                }
                case SHIPMENT -> {
                    report.setShippedQty(report.getShippedQty() + qty);
                    report.setShippedSum(report.getShippedSum().add(sum));
                    row.addShipped(qty, sum);
                    if (bucket != null) bucket.addShipped(qty);
                }
                case RETURN -> {
                    report.setReturnedQty(report.getReturnedQty() + qty);
                    report.setReturnedSum(report.getReturnedSum().add(sum));
                    row.addReturned(qty);
                    if (bucket != null) bucket.addReturned(qty);
                }
                case ADJUSTMENT -> {
                    report.setAdjustedQty(report.getAdjustedQty() + qty);
                    row.addAdjusted(qty);
                }
            }
        }

        List<ProductMovement> rows = new ArrayList<>(byProduct.values());
        rows.sort(Comparator.comparing(r -> r.getProduct().getName(), String.CASE_INSENSITIVE_ORDER));
        report.setProducts(rows);
        report.setDays(new ArrayList<>(buckets.values()));
        return report;
    }
}
