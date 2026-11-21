package org.example.config;

import org.example.repository.UserRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, UserRepository userRepository) throws Exception {
        http
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/register", "/login", "/css/**", "/js/**", "/error").permitAll()
                        // Только админ может создавать, изменять и удалять товары и поставщиков
                        .requestMatchers("/products/new", "/products/edit/**", "/products/delete/**", "/products/save").hasRole("ADMIN")
                        .requestMatchers("/suppliers/new", "/suppliers/edit/**", "/suppliers/delete/**", "/suppliers/save").hasRole("ADMIN")
                        // FR-14 управление пользователями и FR-16 отчёты — только администратор
                        .requestMatchers("/admin/**", "/reports/**").hasRole("ADMIN")
                        .requestMatchers("/suppliers").hasAnyRole("ADMIN", "WAREHOUSEMAN")
                        .requestMatchers("/products").hasAnyRole("ADMIN", "WAREHOUSEMAN")
                        .anyRequest().authenticated()
                )
                .formLogin(form -> form
                        .loginPage("/login")
                        .loginProcessingUrl("/login")
                        .usernameParameter("email")
                        .passwordParameter("password")
                        .defaultSuccessUrl("/", true)
                        .failureUrl("/login?error=true")
                        .permitAll()
                )
                .logout(logout -> logout
                        .logoutUrl("/logout")
                        .logoutSuccessUrl("/login?logout=true")
                        .permitAll()
                )
                // Блокировка и смена роли применяются сразу, без повторного входа
                .addFilterBefore(new UserStatusFilter(userRepository), AuthorizationFilter.class);

        return http.build();
    }
}