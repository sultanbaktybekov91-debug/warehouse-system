package org.example.repository;

import org.example.entity.Operation;
import org.example.entity.OperationType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface OperationRepository extends JpaRepository<Operation, Long>, JpaSpecificationExecutor<Operation> {

    List<Operation> findTop10ByTypeOrderByCreatedAtDesc(OperationType type);

    List<Operation> findTop6ByOrderByCreatedAtDesc();

    List<Operation> findTop10ByProductIdOrderByCreatedAtDesc(Long productId);

    long countByType(OperationType type);

    // Для прогноза: [id товара, сколько отгружено, дата первой отгрузки в периоде]
    @Query("SELECT o.product.id, SUM(o.quantity), MIN(o.createdAt) FROM Operation o " +
            "WHERE o.type = :type AND o.createdAt >= :from GROUP BY o.product.id")
    List<Object[]> sumByProductSince(@Param("type") OperationType type, @Param("from") LocalDateTime from);

    long countByTypeAndCreatedAtAfter(OperationType type, LocalDateTime from);

    boolean existsByProductId(Long productId);

    boolean existsBySupplierId(Long supplierId);

    // FR-16: все операции за период (для отчёта о движении товаров)
    List<Operation> findByCreatedAtGreaterThanEqualAndCreatedAtLessThanOrderByCreatedAtAsc(LocalDateTime from, LocalDateTime to);
}
