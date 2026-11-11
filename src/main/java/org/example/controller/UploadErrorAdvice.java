package org.example.controller;

import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Понятное сообщение, если загружаемое фото больше допустимого размера.
 */
@ControllerAdvice
public class UploadErrorAdvice {

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public String fileTooLarge(RedirectAttributes redirect) {
        redirect.addFlashAttribute("errorMessage", "Файл слишком большой: максимальный размер фото — 5 МБ");
        return "redirect:/products";
    }
}
