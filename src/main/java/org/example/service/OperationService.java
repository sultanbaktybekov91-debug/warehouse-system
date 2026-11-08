package org.example.service;

import lombok.RequiredArgsConstructor;
import org.example.dto.OperationForm;
import org.example.entity.*;
import org.example.repository.OperationRepository;
import org.example.repository.ProductRepository;
import org.example.repository.SupplierRepository;
import org.example.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Складские операции: поступление (FR-10), отгрузка (FR-11), возврат (FR-12),
 * изменение количества (FR-6). Каждая операция пересчитывает остаток товара
 * и сохраняется в истории.
 */
@Service
@RequiredArgsConstructor
public class OperationService {

    private final OperationRepository operationRepository;
    private final ProductRepository productRepository;
    private final SupplierRepository supplierRepository;
    private final UserRepository userRepository;

    /** FR-10: приём товара от поставщика — остаток увеличивается. */
    @Transactional
    public Operation registerReceipt(OperationForm form, String userEmail) {
        int qty = requirePositive(form.getQuantity());
        if (form.getSupplierId() == null) {
            throw new IllegalArgumentException("Выберите поставщика");
        }
        Supplier supplier = supplierRepository.findById(form.getSupplierId())
                .orElseThrow(() -> new IllegalArgumentException("Поставщик не найден"));
        Product product = lockProduct(form.getProductId());

        product.setQuantity(product.getQuantity() + qty);
        return save(OperationType.RECEIPT, product, supplier, qty, form.getComment(), userEmail);
    }

    /** FR-11: отпуск товара со склада — остаток уменьшается, при нехватке операция не выполняется. */
    @Transactional
    public Operation registerShipment(OperationForm form, String userEmail) {
        int qty = requirePositive(form.getQuantity());
        Product product = lockProduct(form.getProductId());

        if (qty > product.getQuantity()) {
            throw new IllegalArgumentException(
                    "Недостаточно товара на складе для отгрузки. В наличии: "
                            + product.getQuantity() + " шт., запрошено: " + qty + " шт.");
        }
        product.setQuantity(product.getQuantity() - qty);
        return save(OperationType.SHIPMENT, product, null, qty, form.getComment(), userEmail);
    }

    /** FR-12: возврат товара на склад — остаток увеличивается, возврат сохраняется. */
    @Transactional
    public Operation registerReturn(OperationForm form, String userEmail) {
        int qty = requirePositive(form.getQuantity());
        Product product = lockProduct(form.getProductId());

        product.setQuantity(product.getQuantity() + qty);
        return save(OperationType.RETURN, product, null, qty, form.getComment(), userEmail);
    }

    /** FR-6: изменение количества с указанием причины; отрицательное количество запрещено. */
    @Transactional
    public Operation changeQuantity(Long productId, Integer newQuantity, String reason, String userEmail) {
        if (newQuantity == null || newQuantity < 0) {
            throw new IllegalArgumentException("Количество не может быть отрицательным");
        }
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Укажите причину изменения количества");
        }
        Product product = lockProduct(productId);
        int delta = newQuantity - product.getQuantity();
        if (delta == 0) {
            throw new IllegalArgumentException("Новое количество совпадает с текущим");
        }
        product.setQuantity(newQuantity);
        return save(OperationType.ADJUSTMENT, product, null, delta, reason, userEmail);
    }

    public List<Operation> getRecent(OperationType type) {
        return operationRepository.findTop10ByTypeOrderByCreatedAtDesc(type);
    }

    public Operation getById(Long id) {
        return operationRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Операция не найдена"));
    }

    public List<Operation> getRecentForProduct(Long productId) {
        return operationRepository.findTop10ByProductIdOrderByCreatedAtDesc(productId);
    }

    public List<Operation> getLatest() {
        return operationRepository.findTop6ByOrderByCreatedAtDesc();
    }

    public long countToday(OperationType type) {
        return operationRepository.countByTypeAndCreatedAtAfter(type, LocalDateTime.now().toLocalDate().atStartOfDay());
    }

    public long countAll(OperationType type) {
        return operationRepository.countByType(type);
    }

    // ---------- вспомогательные методы ----------

    private int requirePositive(Integer quantity) {
        if (quantity == null || quantity <= 0) {
            throw new IllegalArgumentException("Количество должно быть больше нуля");
        }
        return quantity;
    }

    private Product lockProduct(Long productId) {
        if (productId == null) {
            throw new IllegalArgumentException("Выберите товар");
        }
        return productRepository.findByIdForUpdate(productId)
                .orElseThrow(() -> new IllegalArgumentException("Товар не найден"));
    }

    private Operation save(OperationType type, Product product, Supplier supplier,
                           int qty, String comment, String userEmail) {
        productRepository.save(product);
        User user = userEmail == null ? null : userRepository.findByEmail(userEmail).orElse(null);
        Operation operation = Operation.builder()
                .type(type)
                .product(product)
                .supplier(supplier)
                .quantity(qty)
                .stockAfter(product.getQuantity())
                .unitPrice(product.getPrice())
                .comment(comment == null || comment.isBlank() ? null : comment.trim())
                .user(user)
                .createdAt(LocalDateTime.now())
                .build();
        return operationRepository.save(operation);
    }
}
