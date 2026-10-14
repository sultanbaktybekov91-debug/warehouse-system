package org.example.config;

import org.example.entity.Product;
import org.example.entity.Role;
import org.example.entity.Supplier;
import org.example.entity.User;
import org.example.repository.ProductRepository;
import org.example.repository.SupplierRepository;
import org.example.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final SupplierRepository supplierRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {
        // 1. Создание Администратора
        if (userRepository.findByEmail("admin@sklad.kg").isEmpty()) {
            User admin = User.builder()
                    .name("Администратор")
                    .email("admin@sklad.kg")
                    .password(passwordEncoder.encode("admin123"))
                    .role(Role.ROLE_ADMIN)
                    .enabled(true)
                    .build();
            userRepository.save(admin);
        }

        // 2. Добавление начальных товаров в базу данных
        if (productRepository.count() == 0) {
            productRepository.save(Product.builder()
                    .name("Ноутбук HP")
                    .sku("HP001")
                    .category("Электроника")
                    .price(new BigDecimal("120000.00"))
                    .quantity(12)
                    .build());

            productRepository.save(Product.builder()
                    .name("Смартфон Samsung")
                    .sku("SM010")
                    .category("Электроника")
                    .price(new BigDecimal("90000.00"))
                    .quantity(8)
                    .build());

            productRepository.save(Product.builder()
                    .name("Кресло офисное")
                    .sku("KR005")
                    .category("Мебель")
                    .price(new BigDecimal("25000.00"))
                    .quantity(5)
                    .build());

            productRepository.save(Product.builder()
                    .name("Принтер Canon")
                    .sku("PR003")
                    .category("Электроника")
                    .price(new BigDecimal("45000.00"))
                    .quantity(2)
                    .build());

            productRepository.save(Product.builder()
                    .name("Наушники JBL")
                    .sku("NH007")
                    .category("Аксессуары")
                    .price(new BigDecimal("8000.00"))
                    .quantity(15)
                    .build());

            productRepository.save(Product.builder()
                    .name("Блокнот A5")
                    .sku("BL001")
                    .category("Канцелярия")
                    .price(new BigDecimal("500.00"))
                    .quantity(40)
                    .build());
        }

        // 3. Добавление тестового поставщика
        if (supplierRepository.count() == 0) {
            supplierRepository.save(Supplier.builder()
                    .name("ООО «ТехноПлюс»")
                    .contactPerson("Иванов Иван")
                    .phone("+996 555 12-34-56")
                    .address("г. Бишкек, пр. Чуй 120")
                    .build());
        }
    }
}