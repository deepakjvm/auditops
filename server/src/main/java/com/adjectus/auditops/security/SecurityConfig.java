package com.adjectus.auditops.security;

import jakarta.servlet.http.HttpServletResponse;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import com.adjectus.auditops.auth.BusinessHeadRepository;
import com.adjectus.auditops.auth.ProjectMgrRepository;
import com.adjectus.auditops.internalauditor.InternalAuditorRepository;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

  @Bean
  public UserDetailsService userDetailsService(
      BusinessHeadRepository businessHeadRepository,
      ProjectMgrRepository projectMgrRepository,
      InternalAuditorRepository internalAuditorRepository,
      com.adjectus.auditops.oyo.internalauditor.OyoInternalAuditorRepository oyoInternalAuditorRepository) {
    return username -> {
      String cleanEmail = username.toLowerCase().trim();
      var businessHeadOpt = businessHeadRepository.findByEmailIgnoreCase(cleanEmail);
      if (businessHeadOpt.isPresent()) {
        var businessHead = businessHeadOpt.get();
        return User.builder()
            .username(businessHead.getEmail())
            .password(businessHead.getPassword() != null ? businessHead.getPassword() : "")
            .authorities(
                List.of(
                    new SimpleGrantedAuthority(
                        businessHead.getRole() != null && !businessHead.getRole().isBlank()
                            ? businessHead.getRole()
                            : "ROLE_BUSINESS_HEAD")))
            .build();
      }
      var pmOpt = projectMgrRepository.findByEmailIgnoreCase(cleanEmail);
      if (pmOpt.isPresent()) {
        var pm = pmOpt.get();
        boolean disabled = Boolean.FALSE.equals(pm.getActive());
        List<GrantedAuthority> authorities = new ArrayList<>();
        authorities.add(
            new SimpleGrantedAuthority(
                pm.getRole() != null && !pm.getRole().isBlank()
                    ? pm.getRole()
                    : "ROLE_PROJECT_MANAGER"));
        if (Boolean.TRUE.equals(pm.getIsOyo())) {
          authorities.add(new SimpleGrantedAuthority("ROLE_OYO_PM"));
        }
        return User.builder()
            .username(pm.getEmail())
            .password(pm.getPassword() != null ? pm.getPassword() : "")
            .disabled(disabled)
            .authorities(authorities)
            .build();
      }
      var empOpt = internalAuditorRepository.findByEmailIgnoreCase(cleanEmail);
      if (empOpt.isEmpty() && "deepak.ia@adjectus.com".equalsIgnoreCase(cleanEmail)) {
        empOpt = internalAuditorRepository.findByEmailIgnoreCase("deepak.emp@adjectus.com");
      }
      if (empOpt.isPresent()) {
        var emp = empOpt.get();
        boolean disabled = Boolean.FALSE.equals(emp.getActive());
        return User.builder()
            .username(emp.getEmail())
            .password(emp.getPassword() != null ? emp.getPassword() : "")
            .disabled(disabled)
            .authorities(
                List.of(
                    new SimpleGrantedAuthority(
                        emp.getRole() != null && !emp.getRole().isBlank()
                            ? emp.getRole()
                            : "ROLE_AUDITOR")))
            .build();
      }
      var oyoEmpOpt = oyoInternalAuditorRepository.findByEmailIgnoreCase(cleanEmail);
      if (oyoEmpOpt.isPresent()) {
        var oyoEmp = oyoEmpOpt.get();
        boolean disabled = Boolean.FALSE.equals(oyoEmp.getActive());
        return User.builder()
            .username(oyoEmp.getEmail())
            .password(oyoEmp.getPassword() != null ? oyoEmp.getPassword() : "")
            .disabled(disabled)
            .authorities(
                List.of(
                    new SimpleGrantedAuthority(
                        oyoEmp.getRole() != null && !oyoEmp.getRole().isBlank()
                            ? oyoEmp.getRole()
                            : "ROLE_AUDITOR")))
            .build();
      }
      throw new UsernameNotFoundException("User not found with email: " + username);
    };
  }

  @Bean
  public PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
  }

  @Bean
  public AuthenticationProvider authenticationProvider(
      UserDetailsService userDetailsService, PasswordEncoder passwordEncoder) {
    DaoAuthenticationProvider authProvider = new DaoAuthenticationProvider(userDetailsService);
    authProvider.setPasswordEncoder(passwordEncoder);
    return authProvider;
  }

  @Bean
  public AuthenticationManager authenticationManager(AuthenticationConfiguration config)
      throws Exception {
    return config.getAuthenticationManager();
  }

  @Bean
  public CorsConfigurationSource corsConfigurationSource(
      @Value("${app.cors.allowed-origin:${CORS_ALLOWED_ORIGIN:http://localhost:5173}}")
          String allowedOrigin) {
    CorsConfiguration configuration = new CorsConfiguration();
    List<String> origins = new java.util.ArrayList<>();
    origins.add("http://localhost:*");
    origins.add("http://127.0.0.1:*");
    origins.add("https://*.cloudfront.net");
    if (allowedOrigin != null && !allowedOrigin.isBlank()) {
      for (String o : allowedOrigin.split(",")) {
        String trimmed = o.trim();
        if (!trimmed.isEmpty()) {
          origins.add(trimmed);
        }
      }
    }
    configuration.setAllowedOriginPatterns(origins);
    configuration.setAllowedMethods(
        List.of("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS", "HEAD"));
    configuration.setAllowedHeaders(List.of("*"));
    configuration.setExposedHeaders(List.of("Content-Range", "Authorization", "X-Total-Count"));
    configuration.setAllowCredentials(true);
    configuration.setMaxAge(3600L);

    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/**", configuration);
    return source;
  }

  @Bean
  public SecurityFilterChain securityFilterChain(
      HttpSecurity http,
      JwtAuthenticationFilter jwtAuthFilter,
      AuthenticationProvider authenticationProvider,
      CorsConfigurationSource corsConfigurationSource)
      throws Exception {
    http.cors(cors -> cors.configurationSource(corsConfigurationSource))
        .csrf(AbstractHttpConfigurer::disable)
        .sessionManagement(
            session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authenticationProvider(authenticationProvider)
        .authorizeHttpRequests(
            auth ->
                auth.requestMatchers(
                        "/",
                        "/index.html",
                        "/assets/**",
                        "/favicon.ico",
                        "/*.webp",
                        "/*.ico",
                        "/*.png",
                        "/*.svg",
                        "/*.jpg",
                        "/*.jpeg",
                        "/*.json",
                        "/*.js",
                        "/manifest.webmanifest",
                        "/*.webmanifest",
                        "/sw.js",
                        "/workbox-*.js",
                        "/api/auth/**",
                        "/api/proformas/audits-template",
                        "/api/audits/audits-template",
                        "/api/proformas/*/document",
                        "/api/proformas/*/invoice-document",
                        "/api/proformas/*/purchase-order",
                        "/api/proformas/*/purchase-order-document",
                        "/api/auditor/audits/*/variance-report",
                        "/api/audits/*/variance-report",
                        "/api/auditor/audits/*/sign-off-copy",
                        "/api/audits/*/sign-off-copy",
                        "/api/auditor/audits/*/selfies/*/file",
                        "/api/auditor/audits/*/selfies/*/image",
                        "/api/audits/*/selfies/*/file",
                        "/api/audits/*/selfies/*/image",
                        "/api/auditor/audits/*/qc-media/*/file",
                        "/api/auditor/audits/*/qc-media/*/stream",
                        "/api/audits/*/qc-media/*/file",
                        "/api/audits/*/qc-media/*/stream",
                        "/error",
                        "/swagger-ui/**",
                        "/swagger-ui.html",
                        "/v3/api-docs/**",
                        "/v3/api-docs",
                        "/actuator/health",
                        "/actuator/health/**",
                        "/actuator/info",
                        "/api/public/**")
                    .permitAll()
                    .requestMatchers(HttpMethod.OPTIONS, "/**")
                    .permitAll()
                    .requestMatchers("/api/business-head", "/api/business-head/**")
                    .hasRole("BUSINESS_HEAD")
                    .requestMatchers(
                        HttpMethod.GET,
                        "/api/auditor/audits/*/selfies",
                        "/api/auditor/audits/*/qc-media",
                        "/api/audits/*/selfies",
                        "/api/audits/*/qc-media")
                    .hasAnyRole("BUSINESS_HEAD", "PROJECT_MANAGER", "AUDITOR")
                    .requestMatchers(HttpMethod.GET, "/api/auditor", "/api/auditor/**")
                    .hasAnyRole("AUDITOR", "PROJECT_MANAGER", "BUSINESS_HEAD")
                    .requestMatchers("/api/auditor", "/api/auditor/**")
                    .hasAnyRole("AUDITOR", "PROJECT_MANAGER")
                    .requestMatchers(HttpMethod.GET, "/api/audits/{id}")
                    .hasAnyRole("BUSINESS_HEAD", "PROJECT_MANAGER", "AUDITOR")
                    .requestMatchers("/api/internal-auditors/workload")
                    .hasAnyRole("BUSINESS_HEAD", "PROJECT_MANAGER")
                    .requestMatchers(
                        HttpMethod.GET,
                        "/api/internal-auditors",
                        "/api/internal-auditors/**",
                        "/api/project-managers",
                        "/api/project-managers/**",
                        "/api/vendors",
                        "/api/vendors/**",
                        "/api/variables",
                        "/api/variables/**",
                        "/api/cities",
                        "/api/cities/**",
                        "/api/clients",
                        "/api/clients/**",
                        "/api/brands",
                        "/api/brands/**",
                        "/api/freelancers",
                        "/api/freelancers/**")
                    .hasAnyRole("BUSINESS_HEAD", "PROJECT_MANAGER", "AUDITOR")
                    .requestMatchers(
                        "/api/variables",
                        "/api/variables/**",
                        "/api/freelancers",
                        "/api/freelancers/**",
                        "/api/vendors",
                        "/api/vendors/**",
                        "/api/clients",
                        "/api/clients/**",
                        "/api/brands",
                        "/api/brands/**")
                    .hasAnyRole("BUSINESS_HEAD", "PROJECT_MANAGER")
                    .requestMatchers(
                        "/api/internal-auditors",
                        "/api/internal-auditors/**",
                        "/api/project-managers",
                        "/api/project-managers/**",
                        "/api/cities",
                        "/api/cities/**")
                    .hasRole("BUSINESS_HEAD")
                    .requestMatchers(
                        HttpMethod.GET,
                        "/api/audits/post-completion-changes")
                    .hasRole("BUSINESS_HEAD")
                    .requestMatchers(
                        HttpMethod.GET,
                        "/api/audits",
                        "/api/audits/**",
                        "/api/proformas",
                        "/api/proformas/**",
                        "/api/reschedulings",
                        "/api/reschedulings/**")
                    .hasAnyRole("BUSINESS_HEAD", "PROJECT_MANAGER")
                    .requestMatchers(
                        "/api/audits",
                        "/api/audits/**",
                        "/api/proformas",
                        "/api/proformas/**",
                        "/api/reschedulings",
                        "/api/reschedulings/**")
                    .hasRole("PROJECT_MANAGER")
                    .requestMatchers("/api/**")
                    .authenticated()
                    .anyRequest()
                    .permitAll())
        .exceptionHandling(
            ex ->
                ex.authenticationEntryPoint(
                    (request, response, authException) -> {
                      response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                      response.setContentType("application/json");
                      response
                          .getWriter()
                          .write(
                              "{\"error\": \"Unauthorized\", \"message\": \""
                                  + authException.getMessage()
                                  + "\"}");
                    }))
        .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

    return http.build();
  }
}
