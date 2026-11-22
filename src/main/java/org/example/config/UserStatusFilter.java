package org.example.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.example.entity.User;
import org.example.repository.UserRepository;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

/**
 * FR-14: изменения, сделанные администратором, применяются сразу, без повторного входа.
 * - заблокированный пользователь при следующем действии выходит из системы;
 * - новая роль подставляется в текущую сессию.
 * Регистрируется в SecurityConfig (не как @Component, чтобы не выполняться дважды).
 */
public class UserStatusFilter extends OncePerRequestFilter {

    private final UserRepository userRepository;
    private final SecurityContextRepository contextRepository = new HttpSessionSecurityContextRepository();

    public UserStatusFilter(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        return path.startsWith("/css/") || path.startsWith("/js/") || path.startsWith("/uploads/")
                || path.equals("/favicon.ico");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();

        if (auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)) {
            Optional<User> user = userRepository.findByEmail(auth.getName());

            if (user.isEmpty() || !user.get().isEnabled()) {
                new SecurityContextLogoutHandler().logout(request, response, auth);
                response.sendRedirect(request.getContextPath() + "/login?blocked=true");
                return;
            }

            String role = user.get().getRole().name();
            boolean sameRole = auth.getAuthorities().size() == 1
                    && auth.getAuthorities().stream().anyMatch(a -> role.equals(a.getAuthority()));
            if (!sameRole) {
                UsernamePasswordAuthenticationToken updated = new UsernamePasswordAuthenticationToken(
                        auth.getPrincipal(), auth.getCredentials(), List.of(new SimpleGrantedAuthority(role)));
                updated.setDetails(auth.getDetails());
                SecurityContext context = SecurityContextHolder.createEmptyContext();
                context.setAuthentication(updated);
                SecurityContextHolder.setContext(context);
                contextRepository.saveContext(context, request, response);
            }
        }
        chain.doFilter(request, response);
    }
}
