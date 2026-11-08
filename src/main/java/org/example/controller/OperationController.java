package org.example.controller;

import lombok.RequiredArgsConstructor;
import org.example.dto.JournalSummary;
import org.example.dto.OperationForm;
import org.example.entity.Operation;
import org.example.entity.OperationType;
import org.example.service.InvoicePdfService;
import org.example.service.JournalService;
import org.example.service.OperationService;
import org.example.service.ProductService;
import org.example.service.SupplierService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

/**
 * Страницы оформления операций:
 * /operations/receipt  — поступление (FR-10)
 * /operations/shipment — отгрузка (FR-11)
 * /operations/return   — возврат (FR-12)
 * /operations/{id}/invoice — PDF-накладная по операции
 * /operations/history  — журнал всех операций с фильтрами (FR-15)
 * Доступно администратору и кладовщику.
 */
@Controller
@RequestMapping("/operations")
@RequiredArgsConstructor
public class OperationController {

    private final OperationService operationService;
    private final ProductService productService;
    private final SupplierService supplierService;
    private final InvoicePdfService invoicePdfService;
    private final JournalService journalService;

    private static final int PAGE_SIZE = 20;

    // FR-15: журнал всех поступлений, отгрузок и возвратов с фильтром по типу, товару и дате
    @GetMapping("/history")
    public String history(@RequestParam(value = "type", required = false) String type,
                          @RequestParam(value = "productId", required = false) Long productId,
                          @RequestParam(value = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                          @RequestParam(value = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                          @RequestParam(value = "page", defaultValue = "1") int page,
                          Model model) {
        OperationType typeFilter = parseType(type);
        if (from != null && to != null && from.isAfter(to)) {
            LocalDate tmp = from;
            from = to;
            to = tmp;
        }

        List<Operation> all = journalService.search(typeFilter, productId, from, to);
        int totalPages = Math.max(1, (all.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        int current = Math.min(Math.max(page, 1), totalPages);
        int start = (current - 1) * PAGE_SIZE;
        int end = Math.min(start + PAGE_SIZE, all.size());

        model.addAttribute("operations", all.subList(start, end));
        model.addAttribute("summary", JournalSummary.of(all));
        model.addAttribute("totalFound", all.size());
        model.addAttribute("page", current);
        model.addAttribute("totalPages", totalPages);
        model.addAttribute("firstRow", all.isEmpty() ? 0 : start + 1);
        model.addAttribute("lastRow", end);

        model.addAttribute("types", OperationType.values());
        model.addAttribute("products", productService.filterProducts("", ""));
        model.addAttribute("type", typeFilter == null ? null : typeFilter.name());
        model.addAttribute("productId", productId);
        model.addAttribute("from", from);
        model.addAttribute("to", to);
        model.addAttribute("today", LocalDate.now());
        model.addAttribute("weekAgo", LocalDate.now().minusDays(6));
        model.addAttribute("monthAgo", LocalDate.now().minusDays(29));
        model.addAttribute("filtered", typeFilter != null || productId != null || from != null || to != null);
        return "operations/history";
    }

    @GetMapping("/{kind}")
    public String showForm(@PathVariable String kind,
                           @RequestParam(value = "productId", required = false) Long productId,
                           Model model) {
        OperationForm form = new OperationForm();
        form.setProductId(productId);
        return render(toType(kind), form, model);
    }

    @PostMapping("/{kind}")
    public String submit(@PathVariable String kind,
                         @ModelAttribute("form") OperationForm form,
                         @AuthenticationPrincipal UserDetails userDetails,
                         RedirectAttributes redirect,
                         Model model) {
        OperationType type = toType(kind);
        String email = userDetails == null ? null : userDetails.getUsername();
        try {
            var op = switch (type) {
                case RECEIPT -> operationService.registerReceipt(form, email);
                case SHIPMENT -> operationService.registerShipment(form, email);
                case RETURN -> operationService.registerReturn(form, email);
                default -> throw new IllegalArgumentException("Неизвестная операция");
            };
            redirect.addFlashAttribute("lastOperationId", op.getId());
            redirect.addFlashAttribute("successMessage",
                    doneMessage(type) + ": «" + op.getProduct().getName() + "», "
                            + op.getQuantity() + " шт. Остаток: " + op.getStockAfter() + " шт.");
            return "redirect:/operations/" + kind;
        } catch (IllegalArgumentException e) {
            model.addAttribute("errorMessage", e.getMessage());
            return render(type, form, model);
        }
    }

    // PDF-накладная по операции (открывается в браузере, можно скачать или распечатать)
    @GetMapping("/{id:\\d+}/invoice")
    public ResponseEntity<byte[]> invoice(@PathVariable Long id) {
        Operation operation = operationService.getById(id);
        byte[] pdf = invoicePdfService.build(operation);
        String filename = "Накладная_" + InvoicePdfService.number(operation) + ".pdf";
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename(filename, StandardCharsets.UTF_8).build().toString())
                .body(pdf);
    }

    private String render(OperationType type, OperationForm form, Model model) {
        model.addAttribute("type", type);
        model.addAttribute("kind", toKind(type));
        model.addAttribute("form", form);
        model.addAttribute("products", productService.filterProducts("", ""));
        if (type == OperationType.RECEIPT) {
            model.addAttribute("suppliers", supplierService.getAllSuppliers());
        }
        model.addAttribute("recent", operationService.getRecent(type));
        return "operations/form";
    }

    private OperationType parseType(String type) {
        if (type == null || type.isBlank()) {
            return null;
        }
        try {
            return OperationType.valueOf(type);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private String doneMessage(OperationType type) {
        return switch (type) {
            case RECEIPT -> "Поступление оформлено";
            case SHIPMENT -> "Отгрузка оформлена";
            case RETURN -> "Возврат оформлен";
            case ADJUSTMENT -> "Количество изменено";
        };
    }

    private OperationType toType(String kind) {
        return switch (kind) {
            case "receipt" -> OperationType.RECEIPT;
            case "shipment" -> OperationType.SHIPMENT;
            case "return" -> OperationType.RETURN;
            default -> throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        };
    }

    private String toKind(OperationType type) {
        return switch (type) {
            case RECEIPT -> "receipt";
            case SHIPMENT -> "shipment";
            case RETURN -> "return";
            default -> "";
        };
    }
}
