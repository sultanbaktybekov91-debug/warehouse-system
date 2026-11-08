package org.example.repository;

import jakarta.persistence.LockModeType;
import org.example.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {

    // Поиск (FR-4) и фильтр по категории (FR-5).
    // Пустая строка в параметре означает «без условия».
    @Query("SELECT p FROM Product p WHERE " +
            "(:category = '' OR p.category = :category) AND " +
            "(:keyword = '' OR " +
            " LOWER(p.name) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
            " LOWER(p.sku) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
            "ORDER BY p.name")
    List<Product> filter(@Param("keyword") String keyword, @Param("category") String category);

    // Список категорий для фильтра (FR-5)
    @Query("SELECT DISTINCT p.category FROM Product p ORDER BY p.category")
    List<String> findAllCategories();

    // Остатки по категориям для главной: [категория, кол-во позиций, сумма штук]
    @Query("SELECT p.category, COUNT(p), SUM(p.quantity) FROM Product p GROUP BY p.category ORDER BY p.category")
    List<Object[]> stockByCategory();

    List<Product> findByQuantityLessThanEqualOrderByQuantityAsc(Integer threshold);

    // Блокировка строки товара на время операции, чтобы два пользователя
    // одновременно не отгрузили больше, чем есть на складе
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Product p WHERE p.id = :id")
    Optional<Product> findByIdForUpdate(@Param("id") Long id);

    boolean existsBySku(String sku);

    boolean existsBySkuAndIdNot(String sku, Long id);

    // Поиск товара по артикулу из QR-кода
    Optional<Product> findFirstBySkuIgnoreCase(String sku);
}
