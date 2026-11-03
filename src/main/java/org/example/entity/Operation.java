package org.example.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Складская операция: поступление, отгрузка, возврат или изменение количества.
 * Хранится для истории операций (FR-15) и отчёта по движению товаров (FR-16).
 */
@Entity
@Table(name = "operations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Operation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OperationType type;

    @ManyToOne(optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    // Заполняется только для поступления
    @ManyToOne
    @JoinColumn(name = "supplier_id")
    private Supplier supplier;

    // Для поступления/отгрузки/возврата — количество (> 0);
    // для изменения количества — разница между новым и старым остатком (может быть < 0)
    @Column(nullable = false)
    private Integer quantity;

    // Остаток товара после операции
    @Column(nullable = false)
    private Integer stockAfter;

    // Цена товара на момент операции (для накладной)
    @Column(precision = 12, scale = 2)
    private BigDecimal unitPrice;

    // Комментарий или причина
    private String comment;

    @ManyToOne
    @JoinColumn(name = "user_id")
    private User user;

    @Column(nullable = false)
    private LocalDateTime createdAt;
}
