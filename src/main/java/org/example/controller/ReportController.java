package org.example.controller;

import lombok.RequiredArgsConstructor;
import org.example.dto.MovementReport;
import org.example.service.ExcelExportService;
import org.example.service.ReportService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

/**
 * FR-16: отчёт о движении товаров за выбранный период (только администратор, см. SecurityConfig).
 */
@Controller
@RequestMapping("/reports")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;
    private final ExcelExportService excelExportService;

    @GetMapping("/movement")
    public String movement(@RequestParam(value = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                           @RequestParam(value = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                           Model model) {
        MovementReport report = reportService.movement(from, to);
        LocalDate today = LocalDate.now();
        model.addAttribute("report", report);
        // Быстрый выбор периода
        model.addAttribute("today", today);
        model.addAttribute("monthStart", today.withDayOfMonth(1));
        model.addAttribute("prevMonthStart", today.minusMonths(1).withDayOfMonth(1));
        model.addAttribute("prevMonthEnd", today.withDayOfMonth(1).minusDays(1));
        model.addAttribute("weekAgo", today.minusDays(6));
        model.addAttribute("yearStart", today.withDayOfYear(1));
        return "reports/movement";
    }

    @GetMapping("/movement/export")
    public ResponseEntity<byte[]> export(@RequestParam(value = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                         @RequestParam(value = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        MovementReport report = reportService.movement(from, to);
        byte[] file = excelExportService.movement(report);
        String filename = "Движение_товаров_" + report.getFrom() + "_" + report.getTo() + ".xlsx";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(filename, StandardCharsets.UTF_8).build().toString())
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(file);
    }
}
