package org.example.service;

import org.example.entity.Product;
import org.example.repository.OperationRepository;
import org.example.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ProductService {

    // Порог «мало на складе» (используется для подсветки в списках)
    public static final int LOW_STOCK_THRESHOLD = 5;

    private final ProductRepository productRepository;
    private final OperationRepository operationRepository;
    private final ImageStorageService imageStorageService;

    public List<Product> getAllProducts() {
        return productRepository.findAll();
    }

    // FR-4 поиск + FR-5 фильтрация по категории
    public List<Product> filterProducts(String keyword, String category) {
        String kw = keyword == null ? "" : keyword.trim();
        String cat = category == null ? "" : category.trim();
        return productRepository.filter(kw, cat);
    }

    public List<String> getCategories() {
        return productRepository.findAllCategories();
    }

    public List<Product> getLowStock() {
        return productRepository.findByQuantityLessThanEqualOrderByQuantityAsc(LOW_STOCK_THRESHOLD);
    }

    public Product getProductById(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Товар не найден"));
    }

    public Optional<Product> findBySku(String sku) {
        if (sku == null || sku.isBlank()) {
            return Optional.empty();
        }
        return productRepository.findFirstBySkuIgnoreCase(sku.trim());
    }

    /**
     * Сохранение товара вместе с фото.
     * image — новый файл (может быть пустым), removeImage — удалить текущее фото.
     */
    public void saveProduct(Product product, MultipartFile image, boolean removeImage) {
        if (product.getId() == null && productRepository.existsBySku(product.getSku())) {
            throw new IllegalArgumentException("Товар с таким артикулом уже существует");
        }
        if (product.getId() != null && productRepository.existsBySkuAndIdNot(product.getSku(), product.getId())) {
            throw new IllegalArgumentException("Товар с таким артикулом уже существует");
        }
        if (product.getQuantity() != null && product.getQuantity() < 0) {
            throw new IllegalArgumentException("Количество не может быть отрицательным");
        }
        if (product.getPrice() != null && product.getPrice().signum() < 0) {
            throw new IllegalArgumentException("Цена не может быть отрицательной");
        }

        // Текущее фото берём из базы, а не из формы
        String oldImage = product.getId() == null ? null
                : productRepository.findById(product.getId()).map(Product::getImagePath).orElse(null);

        String newImage = imageStorageService.store(image);
        if (newImage != null) {
            product.setImagePath(newImage);
        } else if (removeImage) {
            product.setImagePath(null);
        } else {
            product.setImagePath(oldImage);
        }

        productRepository.save(product);

        if (oldImage != null && !Objects.equals(oldImage, product.getImagePath())) {
            imageStorageService.delete(oldImage);
        }
    }

    public void deleteProduct(Long id) {
        if (operationRepository.existsByProductId(id)) {
            throw new IllegalArgumentException("Нельзя удалить товар: по нему уже есть операции в истории");
        }
        String image = productRepository.findById(id).map(Product::getImagePath).orElse(null);
        productRepository.deleteById(id);
        imageStorageService.delete(image);
    }
}
