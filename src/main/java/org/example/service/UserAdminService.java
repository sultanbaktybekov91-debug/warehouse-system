package org.example.service;

import lombok.RequiredArgsConstructor;
import org.example.entity.Role;
import org.example.entity.User;
import org.example.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

/**
 * FR-14: управление пользователями — просмотр, смена роли, блокировка.
 * Администратор не может заблокировать или понизить сам себя,
 * и в системе всегда остаётся хотя бы один активный администратор.
 */
@Service
@RequiredArgsConstructor
public class UserAdminService {

    private final UserRepository userRepository;

    public List<User> findUsers(String query) {
        List<User> all = userRepository.findAllByOrderByIdAsc();
        if (query == null || query.isBlank()) {
            return all;
        }
        String q = query.trim().toLowerCase(Locale.ROOT);
        return all.stream()
                .filter(u -> u.getName().toLowerCase(Locale.ROOT).contains(q)
                        || u.getEmail().toLowerCase(Locale.ROOT).contains(q))
                .toList();
    }

    public long countAll() {
        return userRepository.count();
    }

    public long countByRole(Role role) {
        return userRepository.countByRole(role);
    }

    public long countBlocked() {
        return userRepository.countByEnabledFalse();
    }

    @Transactional
    public User changeRole(Long userId, Role newRole, String currentUserEmail) {
        if (newRole == null) {
            throw new IllegalArgumentException("Выберите роль");
        }
        User user = getUser(userId);
        if (user.getEmail().equalsIgnoreCase(currentUserEmail)) {
            throw new IllegalArgumentException("Нельзя изменить роль самому себе");
        }
        if (user.getRole() == newRole) {
            throw new IllegalArgumentException("У пользователя уже эта роль");
        }
        if (user.getRole() == Role.ROLE_ADMIN && user.isEnabled() && isLastActiveAdmin()) {
            throw new IllegalArgumentException("Нельзя снять роль с последнего активного администратора");
        }
        user.setRole(newRole);
        return userRepository.save(user);
    }

    @Transactional
    public User setEnabled(Long userId, boolean enabled, String currentUserEmail) {
        User user = getUser(userId);
        if (user.getEmail().equalsIgnoreCase(currentUserEmail)) {
            throw new IllegalArgumentException("Нельзя заблокировать самого себя");
        }
        if (user.isEnabled() == enabled) {
            throw new IllegalArgumentException(enabled ? "Пользователь уже активен" : "Пользователь уже заблокирован");
        }
        if (!enabled && user.getRole() == Role.ROLE_ADMIN && isLastActiveAdmin()) {
            throw new IllegalArgumentException("Нельзя заблокировать последнего активного администратора");
        }
        user.setEnabled(enabled);
        return userRepository.save(user);
    }

    public static String roleLabel(Role role) {
        return role == Role.ROLE_ADMIN ? "Администратор" : "Кладовщик";
    }

    private boolean isLastActiveAdmin() {
        return userRepository.countByRoleAndEnabledTrue(Role.ROLE_ADMIN) <= 1;
    }

    private User getUser(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Пользователь не найден"));
    }
}
