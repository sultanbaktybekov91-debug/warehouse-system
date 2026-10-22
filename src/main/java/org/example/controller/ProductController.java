package org.example.controller;

import org.example.entity.Product;
import org.example.entity.User;
import org.example.repository.UserRepository;
import org.example.service.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Controller
@RequestMapping("/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;
    private final UserRepository userRepository;

    // Просмотр и поиск товаров
    @GetMapping
    public String listProducts(@RequestParam(value = "keyword", required = false) String keyword,
                               @AuthenticationPrincipal UserDetails userDetails,
                               Model model) {
        List<Product> products = productService.searchProducts(keyword);
        model.addAttribute("products", products);
        model.addAttribute("keyword", keyword);

        if (userDetails != null) {
            User user = userRepository.findByEmail(userDetails.getUsername()).orElse(null);
            model.addAttribute("currentUser", user);
        }

        return "products/list";
    }

    // Форма добавления (Только Администратор)
    @GetMapping("/new")
    public String showCreateForm(Model model) {
        model.addAttribute("product", new Product());
        return "products/form";
    }

    // Сохранение товара (Только Администратор)
    @PostMapping("/save")
    public String saveProduct(@ModelAttribute("product") Product product, Model model) {
        try {
            productService.saveProduct(product);
            return "redirect:/products";
        } catch (IllegalArgumentException e) {
            model.addAttribute("errorMessage", e.getMessage());
            return "products/form";
        }
    }

    // Форма редактирования (Только Администратор)
    @GetMapping("/edit/{id}")
    public String showEditForm(@PathVariable Long id, Model model) {
        model.addAttribute("product", productService.getProductById(id));
        return "products/form";
    }

    // Удаление товара (Только Администратор)
    @PostMapping("/delete/{id}")
    public String deleteProduct(@PathVariable Long id) {
        productService.deleteProduct(id);
        return "redirect:/products";
    }
}