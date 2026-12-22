package com.stowa.FlareAPI.auth;

import static org.springframework.security.authorization.AuthenticatedAuthorizationManager.authenticated;
import static org.springframework.security.authorization.AuthorityAuthorizationManager.hasAuthority;
import static org.springframework.security.authorization.AuthorizationManagers.allOf;
import static org.springframework.security.authorization.AuthorizationManagers.not;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.savedrequest.NullRequestCache;
import org.springframework.web.servlet.HandlerExceptionResolver;

@Configuration
@EnableMethodSecurity
@EnableConfigurationProperties(AdminProperties.class)
class SecurityConfig {

    /**
     * Security errors are passed to the MVC exception resolver, so they get the same ProblemDetail
     * responses as the rest of the API (see ApiExceptionHandler).
     */
    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver exceptionResolver) {
        AuthorizationManager<RequestAuthorizationContext> passwordChanged =
                allOf(authenticated(), not(hasAuthority(AccountService.PASSWORD_CHANGE_REQUIRED)));
        return http.authorizeHttpRequests(requests ->
                        requests.requestMatchers("/api/auth/**")
                                .authenticated()
                                .anyRequest()
                                .access(passwordChanged))
                .formLogin(login ->
                        login.loginPage("/login")
                                .loginProcessingUrl("/api/auth/login")
                                .usernameParameter("email")
                                .successHandler((request, response, authentication) ->
                                        response.setStatus(HttpStatus.NO_CONTENT.value()))
                                .failureHandler((request, response, exception) ->
                                        exceptionResolver.resolveException(
                                                request, response, null, exception))
                                .permitAll())
                .logout(logout ->
                        logout.logoutUrl("/api/auth/logout")
                                .logoutSuccessHandler(
                                        new HttpStatusReturningLogoutSuccessHandler(
                                                HttpStatus.NO_CONTENT)))
                .csrf(csrf -> csrf.spa())
                // spa() writes the XSRF-TOKEN cookie only once the token is used, but the SPA needs
                // it
                // before its first POST (the login), so load the token on every request.
                .addFilterAfter(
                        (request, response, chain) -> {
                            ((CsrfToken) request.getAttribute(CsrfToken.class.getName()))
                                    .getToken();
                            chain.doFilter(request, response);
                        },
                        CsrfFilter.class)
                .requestCache(cache -> cache.requestCache(new NullRequestCache()))
                .exceptionHandling(exceptions ->
                        exceptions
                                .authenticationEntryPoint((request, response, exception) ->
                                        exceptionResolver.resolveException(
                                                request, response, null, exception))
                                .accessDeniedHandler((request, response, exception) ->
                                        exceptionResolver.resolveException(
                                                request, response, null, exception)))
                .build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }
}
