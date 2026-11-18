package org.example.controller;

import lombok.RequiredArgsConstructor;
import org.example.entity.Role;
import org.example.entity.User;
import org.example.service.UserAdminService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * FR-14: управление пользователями (только администратор, см. SecurityConfig).
 */
@Controller
@RequestMapping("/admin/users")
@RequiredArgsConstructor
public class AdminUserController {

    private final UserAdminService userAdminService;

    @GetMapping
    public String list(@RequestParam(value = "q", required = false) String query, Model model) {
        model.addAttribute("users", userAdminService.findUsers(query));
        model.addAttribute("q", query);
        model.addAttribute("roles", Role.values());
        model.addAttribute("totalUsers", userAdminService.countAll());
        model.addAttribute("adminCount", userAdminService.countByRole(Role.ROLE_ADMIN));
        model.addAttribute("warehousemanCount", userAdminService.countByRole(Role.ROLE_WAREHOUSEMAN));
        model.addAttribute("blockedCount", userAdminService.countBlocked());
        return "admin/users";
    }

    @PostMapping("/{id}/role")
    public String changeRole(@PathVariable Long id,
                             @RequestParam("role") Role role,
                             @AuthenticationPrincipal UserDetails me,
                             RedirectAttributes redirect) {
        try {
            User user = userAdminService.changeRole(id, role, me.getUsername());
            redirect.addFlashAttribute("successMessage",
                    "Роль пользователя «" + user.getName() + "» изменена на «" + UserAdminService.roleLabel(role) + "»");
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/users";
    }

    @PostMapping("/{id}/block")
    public String block(@PathVariable Long id, @AuthenticationPrincipal UserDetails me, RedirectAttributes redirect) {
        return setEnabled(id, false, me, redirect);
    }

    @PostMapping("/{id}/unblock")
    public String unblock(@PathVariable Long id, @AuthenticationPrincipal UserDetails me, RedirectAttributes redirect) {
        return setEnabled(id, true, me, redirect);
    }

    private String setEnabled(Long id, boolean enabled, UserDetails me, RedirectAttributes redirect) {
        try {
            User user = userAdminService.setEnabled(id, enabled, me.getUsername());
            redirect.addFlashAttribute("successMessage", "Пользователь «" + user.getName() + "» "
                    + (enabled ? "разблокирован" : "заблокирован"));
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/users";
    }
}
