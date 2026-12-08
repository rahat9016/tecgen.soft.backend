package com.tecgensoft.common.configs;


import com.tecgensoft.common.component.FilterApiRequest;
import com.tecgensoft.common.exceptions.ErrorUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

import static com.tecgensoft.common.utils.Constants.*;
import static org.springframework.http.HttpMethod.*;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {
    private final ErrorUtils errorUtils;
    @Value("${cors.allowed-origins:http://localhost:3000, https://familiemunshi.com}")
    private String[] allowedOrigins;

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(Arrays.asList(allowedOrigins));

        configuration.setAllowedMethods(Arrays.asList("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS"));
        configuration.setAllowCredentials(true);
        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept", "X-Organization-Id"));

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    @Bean
    public SecurityFilterChain defaultSecurityFilterChain(HttpSecurity http, FilterApiRequest filterApiRequest) throws Exception {
        return http.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS)).csrf(AbstractHttpConfigurer::disable).cors(cors -> cors.configurationSource(corsConfigurationSource()))
                // =========== PUBLIC — infrastructure & API docs ===========
                .authorizeHttpRequests(authorize -> authorize
                        // =========== PUBLIC — infrastructure & API docs ===========
                        .requestMatchers(API_DOCS, SWAGGER_UI, "/api-docs-ui/**", "/ws/**").permitAll()
                        .requestMatchers("/internal/v1/**").permitAll()

                        // =========== PUBLIC — authentication ===========
                        .requestMatchers(POST, API_BASE + AUTH + "/login").permitAll()
                        .requestMatchers(POST, API_BASE + AUTH + "/signup").permitAll()
                        .requestMatchers(POST, API_BASE + AUTH + "/refresh-token").permitAll()
                        .requestMatchers(POST, API_BASE + AUTH + "/change-password").authenticated()
                        .requestMatchers(POST, API_BASE + AUTH + "/logout").authenticated()

                        // =========== PUBLIC — tenant site information ===========
                        .requestMatchers(GET, API_BASE + PUBLIC + TENANT).permitAll()

                        // User management endpoints
                        .requestMatchers(GET, API_BASE + USERS + "/me")
                        .authenticated()
                        .requestMatchers(API_BASE + USERS, API_BASE + USERS + "/**")
                        .authenticated()

                        // =========== PUBLIC — role management ===========
                        .requestMatchers(GET, API_BASE + SYSTEM + ROLES, API_BASE + SYSTEM + ROLES + "/**").authenticated().requestMatchers(POST, API_BASE + SYSTEM + ROLES).authenticated()
                        .requestMatchers( POST,API_BASE + SYSTEM + ROLES + "/*" + PERMISSIONS)
                        .authenticated()

                        .requestMatchers(
                                POST,
                                API_BASE + SYSTEM + USERS + "/*" + ROLES
                        )
                        .authenticated()

                        .requestMatchers(
                                DELETE,
                                API_BASE + SYSTEM + USERS + "/*" + ROLES + "/*"
                        )
                        .authenticated()

                        // =========== PERMISSION MANAGEMENT ===========
                        .requestMatchers(GET, API_BASE  + PERMISSIONS, API_BASE + PERMISSIONS + "/**").authenticated()
                        .requestMatchers(POST, API_BASE + ORGANIZATIONS + "/**").authenticated()
                        // =========== PLATFORM — organization management ==========
                        .requestMatchers(GET, API_BASE + ORGANIZATIONS, API_BASE + ORGANIZATIONS + "/**")
                        .authenticated()
                        .requestMatchers(POST, API_BASE + ORGANIZATIONS)
                        .authenticated()
                        .requestMatchers(PATCH, API_BASE + ORGANIZATIONS + "/**")
                        .authenticated()
                        .requestMatchers("/error")
                        .permitAll()
                        .anyRequest()
                        .authenticated()).addFilterBefore(filterApiRequest, UsernamePasswordAuthenticationFilter.class).exceptionHandling(ex -> ex.authenticationEntryPoint((request, response, exception) -> errorUtils.writeErrorResponse(response, HttpStatus.UNAUTHORIZED.value(), "UNAUTHORIZED", "Authentication required or invalid token")).accessDeniedHandler((request, response, exception) -> errorUtils.writeErrorResponse(response, HttpStatus.FORBIDDEN.value(), "FORBIDDEN", "You do not have permission"))).build();
    }
}
