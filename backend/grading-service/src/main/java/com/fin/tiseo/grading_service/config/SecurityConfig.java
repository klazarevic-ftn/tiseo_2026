package com.fin.tiseo.grading_service.config;

import jakarta.servlet.DispatcherType;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers("/actuator/health").permitAll()
                        .requestMatchers("/api/assessments", "/api/student-assessments")
                        .hasAnyRole("ADMINISTRATOR", "STAFF")
                        .requestMatchers(HttpMethod.POST, "/api/student-assessments/bulk")
                        .hasAnyRole("ADMINISTRATOR", "STAFF")
                        .requestMatchers(HttpMethod.GET, "/api/exam-attempts/exam/*")
                        .hasAnyRole("ADMINISTRATOR", "STAFF")
                        .requestMatchers(HttpMethod.PUT,
                                "/api/exam-attempts/*/points", "/api/exam-attempts/exam/*/points")
                        .hasAnyRole("ADMINISTRATOR", "STAFF")
                        .requestMatchers("/api/grades/attempts/*/publish", "/api/grades/exam/*/publish")
                        .hasAnyRole("ADMINISTRATOR", "STAFF")
                        .requestMatchers(HttpMethod.GET, "/api/grades/me/passed")
                        .hasRole("STUDENT")
                        .requestMatchers(HttpMethod.GET,
                                "/api/grades/students/*",
                                "/api/grades/students/*/passed")
                        .hasRole("ADMINISTRATOR")
                        .anyRequest().denyAll())
                .oauth2ResourceServer(oauth -> oauth
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(roleConverter())))
                .build();
    }

    private JwtAuthenticationConverter roleConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();

        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            List<GrantedAuthority> authorities = new ArrayList<>();
            Map<String, Object> realmAccess = jwt.getClaimAsMap("realm_access");

            if (realmAccess != null && realmAccess.get("roles") instanceof List<?> roles) {
                for (Object role : roles) {
                    authorities.add(new SimpleGrantedAuthority("ROLE_" + role));
                }
            }

            return authorities;
        });

        return converter;
    }
}