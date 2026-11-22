package org.example.service;

import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.example.entity.Operation;
import org.example.entity.OperationType;
import org.example.repository.OperationRepository;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * FR-15: журнал всех поступлений, отгрузок и возвратов
 * с фильтром по типу операции, товару и периоду.
 */
@Service
@RequiredArgsConstructor
public class JournalService {

    private final OperationRepository operationRepository;

    /** Все операции под фильтром, новые сверху. Любой параметр может быть null — тогда он не учитывается. */
    public List<Operation> search(OperationType type, Long productId, LocalDate from, LocalDate to) {
        Specification<Operation> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (type != null) {
                predicates.add(cb.equal(root.get("type"), type));
            }
            if (productId != null) {
                predicates.add(cb.equal(root.get("product").get("id"), productId));
            }
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.<LocalDateTime>get("createdAt"), from.atStartOfDay()));
            }
            if (to != null) {
                // до конца выбранного дня включительно
                predicates.add(cb.lessThan(root.<LocalDateTime>get("createdAt"), to.plusDays(1).atStartOfDay()));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        return operationRepository.findAll(spec, Sort.by(Sort.Direction.DESC, "createdAt"));
    }
}
