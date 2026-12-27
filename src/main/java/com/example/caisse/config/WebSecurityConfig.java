package com.example.caisse.config;

import com.example.caisse.jwt.AuthEntryPointJwt;
import com.example.caisse.jwt.AuthTokenFilter;
import com.example.caisse.services.UserDetailsServiceImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
public class WebSecurityConfig {

    @Autowired
    private UserDetailsServiceImpl userDetailsService;

    @Autowired
    private AuthEntryPointJwt unauthorizedHandler;

    @Autowired
    private AuthTokenFilter authTokenFilter;

    // Checks the username and the password at login
    @Bean
    public DaoAuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider authProvider = new DaoAuthenticationProvider(userDetailsService);
        authProvider.setPasswordEncoder(passwordEncoder());
        return authProvider;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration authConfig) throws Exception {
        return authConfig.getAuthenticationManager();
    }

    // static: this bean does not need the rest of the class
    @Bean
    public static PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    // Who can do what. Spring reads the rules from top to bottom and stops at the first one that matches
    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http.csrf(csrf -> csrf.disable())
                .exceptionHandling(exception -> exception.authenticationEntryPoint(unauthorizedHandler))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // "/error" is the page where Spring writes our 400, 404 and 409 answers
                        .requestMatchers("/api/auth/signin", "/error").permitAll()
                        // Users: only the admin
                        .requestMatchers("/api/auth/signup", "/user/**").hasRole("ADMIN")
                        // Read everything else: any user with a token
                        .requestMatchers(HttpMethod.GET).authenticated()
                        // Change the menu and the tables: only the admin
                        .requestMatchers("/category/**", "/product/**", "/cafetable/**").hasRole("ADMIN")
                        // Change the orders: only the waiter
                        .requestMatchers("/order/**", "/orderitem/**").hasRole("WAITER")
                        // Take payments: the waiter and the cashier
                        .requestMatchers("/payment/**", "/cashsession/**").hasAnyRole("WAITER", "CASHIER")
                        .anyRequest().authenticated());

        http.authenticationProvider(authenticationProvider());
        http.addFilterBefore(authTokenFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}
