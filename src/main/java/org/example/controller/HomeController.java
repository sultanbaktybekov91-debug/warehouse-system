package org.example.controller;

import org.example.entity.OperationType;
import org.example.repository.ProductRepository;
import org.example.repository.SupplierRepository;
import org.example.service.ForecastService;
import org.example.service.OperationService;
import org.example.service.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;

@Controller
@RequiredArgsConstructor
public class HomeController {

    private final ProductService productService;
    private final OperationService operationService;
    private final ForecastService forecastService;
    private final SupplierRepository supplierRepository;
    private final ProductRepository productRepository;

    @GetMapping("/")
    public String home(Model model) {
        model.addAttribute("totalProducts", productRepository.count());
        model.addAttribute("totalCategories", productService.getCategories().size());
        model.addAttribute("totalSuppliers", supplierRepository.count());

        model.addAttribute("receiptsToday", operationService.countToday(OperationType.RECEIPT));
        model.addAttribute("shipmentsToday", operationService.countToday(OperationType.SHIPMENT));
        model.addAttribute("returnsToday", operationService.countToday(OperationType.RETURN));
        model.addAttribute("receiptsTotal", operationService.countAll(OperationType.RECEIPT));
        model.addAttribute("shipmentsTotal", operationService.countAll(OperationType.SHIPMENT));

        var lowStockProducts = productService.getLowStock();
        model.addAttribute("lowStockProducts", lowStockProducts);
        model.addAttribute("forecast", forecastService.forecast(lowStockProducts));
        model.addAttribute("lowStock", ProductService.LOW_STOCK_THRESHOLD);
        model.addAttribute("latestOperations", operationService.getLatest());
        List<Object[]> byCategory = productRepository.stockByCategory();
        long maxQty = byCategory.stream()
                .mapToLong(row -> row[2] == null ? 0 : ((Number) row[2]).longValue())
                .max().orElse(0);
        model.addAttribute("stockByCategory", byCategory);
        model.addAttribute("maxCategoryQty", maxQty);
        return "index";
    }
}
