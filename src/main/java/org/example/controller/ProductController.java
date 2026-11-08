package org.example.controller;

import org.example.entity.Product;
import org.example.service.ExcelExportService;
import org.example.service.ForecastService;
import org.example.service.OperationService;
import org.example.service.ProductService;
import org.example.service.QrCodeService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Controller
@RequestMapping("/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;
    private final OperationService operationService;
    private final ForecastService forecastService;
    private final QrCodeService qrCodeService;
    private final ExcelExportService excelExportService;

    // Просмотр, поиск (FR-4), фильтрация по категории (FR-5), заканчивающиеся товары (FR-13) + прогноз остатка
    @GetMapping
    public String listProducts(@RequestParam(value = "keyword", required = false) String keyword,
                               @RequestParam(value = "category", required = false) String category,
                               @RequestParam(value = "lowStock", defaultValue = "false") boolean lowStock,
                               Model model) {
        List<Product> products = productService.filterProducts(keyword, category);
        // FR-13: «только заканчивающиеся» — остаток не выше порога
        if (lowStock) {
            products = products.stream()
                    .filter(p -> p.getQuantity() <= ProductService.LOW_STOCK_THRESHOLD)
                    .toList();
        }
        model.addAttribute("lowStockOnly", lowStock);
        model.addAttribute("products", products);
        model.addAttribute("forecast", forecastService.forecast(products));
        model.addAttribute("categories", productService.getCategories());
        model.addAttribute("keyword", keyword);
        model.addAttribute("category", category);
        model.addAttribute("lowStock", ProductService.LOW_STOCK_THRESHOLD);
        return "products/list";
    }

    // Карточка товара: фото, QR-код, прогноз и последние операции
    @GetMapping("/{id:\\d+}")
    public String showProduct(@PathVariable Long id, Model model) {
        Product product = productService.getProductById(id);
        model.addAttribute("product", product);
        model.addAttribute("forecast", forecastService.forecast(product));
        model.addAttribute("operations", operationService.getRecentForProduct(id));
        model.addAttribute("lowStock", ProductService.LOW_STOCK_THRESHOLD);
        model.addAttribute("windowDays", ForecastService.WINDOW_DAYS);
        return "products/view";
    }

    // QR-код товара (в коде — артикул)
    @GetMapping("/{id:\\d+}/qr")
    public ResponseEntity<byte[]> qr(@PathVariable Long id,
                                     @RequestParam(value = "size", defaultValue = "320") int size) {
        Product product = productService.getProductById(id);
        int safeSize = Math.max(120, Math.min(size, 1000));
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .cacheControl(CacheControl.maxAge(1, TimeUnit.HOURS))
                .body(qrCodeService.png(product.getSku(), safeSize));
    }

    // Этикетка для печати
    @GetMapping("/{id:\\d+}/label")
    public String label(@PathVariable Long id, Model model) {
        model.addAttribute("product", productService.getProductById(id));
        return "products/label";
    }

    // Переход по отсканированному артикулу
    @GetMapping("/by-sku")
    public String bySku(@RequestParam("sku") String sku, RedirectAttributes redirect) {
        return productService.findBySku(sku)
                .map(p -> "redirect:/products/" + p.getId())
                .orElseGet(() -> {
                    redirect.addFlashAttribute("errorMessage", "Товар с артикулом «" + sku + "» не найден");
                    return "redirect:/products";
                });
    }

    // Экспорт в Excel с учётом текущих фильтров
    @GetMapping("/export")
    public ResponseEntity<byte[]> export(@RequestParam(value = "keyword", required = false) String keyword,
                                         @RequestParam(value = "category", required = false) String category,
                                         @RequestParam(value = "lowStock", defaultValue = "false") boolean lowStock) {
        List<Product> products = productService.filterProducts(keyword, category);
        if (lowStock) {
            products = products.stream()
                    .filter(p -> p.getQuantity() <= ProductService.LOW_STOCK_THRESHOLD)
                    .toList();
        }
        byte[] file = excelExportService.products(products, forecastService.forecast(products));
        String filename = "Товары_" + LocalDate.now() + ".xlsx";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(filename, StandardCharsets.UTF_8).build().toString())
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(file);
    }

    // Форма добавления (Только Администратор)
    @GetMapping("/new")
    public String showCreateForm(Model model) {
        model.addAttribute("product", new Product());
        model.addAttribute("categories", productService.getCategories());
        return "products/form";
    }

    // Сохранение товара (Только Администратор)
    @PostMapping("/save")
    public String saveProduct(@ModelAttribute("product") Product product,
                              @RequestParam(value = "image", required = false) MultipartFile image,
                              @RequestParam(value = "removeImage", defaultValue = "false") boolean removeImage,
                              RedirectAttributes redirect,
                              Model model) {
        try {
            boolean isNew = product.getId() == null;
            productService.saveProduct(product, image, removeImage);
            redirect.addFlashAttribute("successMessage",
                    (isNew ? "Товар «" : "Изменения сохранены: «") + product.getName() + (isNew ? "» добавлен" : "»"));
            return "redirect:/products";
        } catch (IllegalArgumentException e) {
            model.addAttribute("errorMessage", e.getMessage());
            model.addAttribute("categories", productService.getCategories());
            if (product.getId() != null) {
                // чтобы в форме осталось текущее фото
                product.setImagePath(productService.getProductById(product.getId()).getImagePath());
            }
            return "products/form";
        }
    }

    // Форма редактирования (Только Администратор)
    @GetMapping("/edit/{id}")
    public String showEditForm(@PathVariable Long id, Model model) {
        model.addAttribute("product", productService.getProductById(id));
        model.addAttribute("categories", productService.getCategories());
        return "products/form";
    }

    // Удаление товара (Только Администратор)
    @PostMapping("/delete/{id}")
    public String deleteProduct(@PathVariable Long id, RedirectAttributes redirect) {
        try {
            productService.deleteProduct(id);
            redirect.addFlashAttribute("successMessage", "Товар удалён");
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/products";
    }

    // FR-6: форма изменения количества (Администратор, кладовщик)
    @GetMapping("/quantity/{id}")
    public String showQuantityForm(@PathVariable Long id, Model model) {
        model.addAttribute("product", productService.getProductById(id));
        return "products/quantity";
    }

    @PostMapping("/quantity/{id}")
    public String changeQuantity(@PathVariable Long id,
                                 @RequestParam(value = "newQuantity", required = false) Integer newQuantity,
                                 @RequestParam(value = "reason", required = false) String reason,
                                 @AuthenticationPrincipal UserDetails userDetails,
                                 RedirectAttributes redirect,
                                 Model model) {
        try {
            operationService.changeQuantity(id, newQuantity, reason,
                    userDetails == null ? null : userDetails.getUsername());
            redirect.addFlashAttribute("successMessage", "Количество обновлено");
            return "redirect:/products";
        } catch (IllegalArgumentException e) {
            model.addAttribute("errorMessage", e.getMessage());
            model.addAttribute("product", productService.getProductById(id));
            model.addAttribute("newQuantity", newQuantity);
            model.addAttribute("reason", reason);
            return "products/quantity";
        }
    }
}
