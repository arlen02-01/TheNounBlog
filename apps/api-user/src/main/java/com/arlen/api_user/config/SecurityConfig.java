package com.arlen.api_user.config;

import com.arlen.weberror.ApiException;
import com.arlen.weberror.auth.AuthErrorCode;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.web.servlet.HandlerExceptionResolver;

@Configuration(proxyBeanMethods = false)
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            @Qualifier("handlerExceptionResolver")
            HandlerExceptionResolver exceptionResolver,
            SecurityContextRepository securityContextRepository
    ) throws Exception {

        return http
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(HttpMethod.GET, "/auth").permitAll()
                        .requestMatchers(HttpMethod.POST, "/auth/signup").permitAll()
                        .requestMatchers(HttpMethod.POST, "/auth/login").permitAll()
                        .requestMatchers(HttpMethod.GET, "/public/blogs/media/content").permitAll()
                        .requestMatchers(HttpMethod.GET, "/public/blogs/*/pages/*").permitAll()
                        .requestMatchers(HttpMethod.GET, "/public/blogs/*/posts/*").permitAll()
                        .requestMatchers(HttpMethod.GET, "/public/blogs/*/posts").permitAll()
                        .requestMatchers(HttpMethod.GET, "/public/blogs/*/pages/*/media/*/content").permitAll()
                        .requestMatchers(HttpMethod.GET, "/public/blogs/*/modals/*").permitAll()
                        .requestMatchers(HttpMethod.GET, "/search").permitAll()
                        .requestMatchers(HttpMethod.GET, "/public/blogs/*/modals/*/media/*/content").permitAll()
                        .requestMatchers(HttpMethod.GET, "/public/blogs/popular").permitAll()
                        .requestMatchers(HttpMethod.GET, "/public/posts/popular").permitAll()
                        .anyRequest().authenticated())
                .exceptionHandling(e -> e.authenticationEntryPoint(
                                (request, response, exception) -> exceptionResolver.resolveException(
                                        request,
                                        response,
                                        null,
                                        new ApiException(AuthErrorCode.AUTHENTICATION_REQUIRED)
                                )
                ))
                .securityContext(context -> context.securityContextRepository(securityContextRepository))
                .logout(logout -> logout
                        .logoutUrl("/auth/logout")
                        .logoutSuccessHandler(((request, response, authentication) ->
                                response.setStatus(HttpServletResponse.SC_NO_CONTENT))))
                .build();
    }

    @Bean
    public SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }
}
