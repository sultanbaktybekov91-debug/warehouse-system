package org.example.repository;

import org.example.entity.Role;
import org.example.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);
    boolean existsByEmail(String email);

    // FR-14: список пользователей и проверка «последнего администратора»
    List<User> findAllByOrderByIdAsc();
    long countByRoleAndEnabledTrue(Role role);
    long countByRole(Role role);
    long countByEnabledFalse();
}
