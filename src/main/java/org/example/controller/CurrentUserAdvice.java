package org.example.controller;

import lombok.RequiredArgsConstructor;
import org.example.entity.Product;
import org.example.entity.User;
import org.example.repository.UserRepository;
import org.example.service.ProductService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.util.List;

/**
 * Добавляет на все страницы текущего пользователя и уведомления о низком остатке (FR-13).
 */
@ControllerAdvice
@RequiredArgsConstructor
public class CurrentUserAdvice {

    private final UserRepository userRepository;
    private final ProductService productService;

    @ModelAttribute("currentUser")
    public User currentUser(@AuthenticationPrincipal UserDetails userDetails) {
        if (userDetails == null) {
            return null;
        }
        return userRepository.findByEmail(userDetails.getUsername()).orElse(null);
    }

    // FR-13: товары с остатком не выше порога — для колокольчика в верхней панели
    @ModelAttribute("lowStockAlerts")
    public List<Product> lowStockAlerts(@AuthenticationPrincipal UserDetails userDetails) {
        if (userDetails == null) {
            return List.of();
        }
        return productService.getLowStock();
    }

    @ModelAttribute("lowStockThreshold")
    public int lowStockThreshold() {
        return ProductService.LOW_STOCK_THRESHOLD;
    }
}
