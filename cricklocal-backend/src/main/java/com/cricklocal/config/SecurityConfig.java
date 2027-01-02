package com.cricklocal.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.access.expression.method.DefaultMethodSecurityExpressionHandler;
import org.springframework.security.access.expression.method.MethodSecurityExpressionHandler;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.client.web.AuthorizationRequestRepository;
import org.springframework.security.oauth2.client.web.HttpSessionOAuth2AuthorizationRequestRepository;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import com.cricklocal.service.AuthenticationService;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestResolver;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import java.util.Arrays;

@EnableMethodSecurity
@Configuration
public class SecurityConfig {

    @Bean
    AuthorizationRequestRepository<OAuth2AuthorizationRequest>
            authorizationRequestRepository() {
        return new HttpSessionOAuth2AuthorizationRequestRepository();
    }

    private final OAuth2LoginSuccessHandler oAuth2LoginSuccessHandler;
    private final ClientRegistrationRepository clientRegistrationRepository;
    private final AccountStatusAuthorizationFilter accountStatusAuthorizationFilter;
    private final String corsAllowedOrigins;

    public SecurityConfig(
                OAuth2LoginSuccessHandler oAuth2LoginSuccessHandler,
                ClientRegistrationRepository clientRegistrationRepository,
                AccountStatusAuthorizationFilter accountStatusAuthorizationFilter,
                @Value("${app.cors.allowed-origins}") String corsAllowedOrigins) {
        this.oAuth2LoginSuccessHandler = oAuth2LoginSuccessHandler;
        this.clientRegistrationRepository = clientRegistrationRepository;
        this.accountStatusAuthorizationFilter = accountStatusAuthorizationFilter;
        this.corsAllowedOrigins = corsAllowedOrigins;
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, AuthenticationService authenticationService)
            throws Exception {

        http
                .csrf(csrf -> csrf.disable())

                .cors(cors -> cors.configurationSource(
                        corsConfigurationSource()
                ))

                .authorizeHttpRequests(auth -> auth

                        // OAuth login and callback
                        .requestMatchers(
                                "/oauth2/**",
                                "/login/**"
                        ).permitAll()

                        // Public demo login creates a workspace-isolated demo session.
                        .requestMatchers(HttpMethod.POST, "/api/demo/login").permitAll()

                        // Public registration invitation lookup
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/player-registration/invitations/*"
                        ).permitAll()

                        // Public score display and operator read APIs.
                        // Actual access is protected by controller-level
                        // @PreAuthorize checks using user permissions, a valid
                        // display token, or a match-scoped operator session.
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/matches/*/scorecard",
                                "/api/matches/*",
                                "/api/matches/*/lineup",
                                "/api/matches/*/innings",
                                "/api/innings/*/state",
                                "/api/innings/*/deliveries"
                        ).permitAll()

                        // Public token validation endpoints
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/matches/score-display/access/*"
                        ).permitAll()

                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/matches/score-operator/access/validate"
                        ).permitAll()

                        // Operator routes are public at the HTTP layer only;
                        // method security requires a valid match-scoped session
                        // or the usual authenticated permissions.
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/matches/*/innings",
                                "/api/matches/*/complete",
                                "/api/innings/*/state",
                                "/api/innings/*/deliveries",
                                "/api/innings/*/retired-hurt",
                                "/api/innings/*/deliveries/undo",
                                "/api/innings/*/short-run-adjustments"
                        ).permitAll()
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/series/public/**",
                                "/api/public/players/*/photo",
                                "/api/public/teams/*",
                                "/api/public/player-distributions/*"
                        ).permitAll()
                        // All remaining APIs require authentication
                        .requestMatchers("/api/**").authenticated()

                        .anyRequest().permitAll()
                )
                .exceptionHandling(exception -> exception
                        .defaultAuthenticationEntryPointFor(
                                new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED),
                                request -> request.getServletPath().startsWith("/api/")
                        )
                )

                .oauth2Login(oauth2 -> oauth2
                        .authorizationEndpoint(endpoint -> endpoint
                                .authorizationRequestRepository(
                                        authorizationRequestRepository()
                                )
                                .authorizationRequestResolver(
                                        authorizationRequestResolver(
                                                null
                                        )
                                )
                        )
                        .successHandler(oAuth2LoginSuccessHandler)
                )

                .logout(logout -> logout
                        .logoutSuccessHandler(
                                (request, response, authentication) -> {
                                    response.setStatus(
                                            jakarta.servlet.http.HttpServletResponse
                                                    .SC_NO_CONTENT
                                    );
                                }
                        )
                );

        http.addFilterAfter(
                accountStatusAuthorizationFilter,
                SecurityContextHolderFilter.class
        );
        http.addFilterAfter(
                new DemoReadOnlyAuthorizationFilter(authenticationService),
                AnonymousAuthenticationFilter.class
        );
        return http.build();
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource() {
    CorsConfiguration configuration = new CorsConfiguration();

        configuration.setAllowedOrigins(
                Arrays.stream(corsAllowedOrigins.split(","))
                        .map(String::trim)
                        .filter(origin -> !origin.isEmpty())
                        .toList()
        );

        configuration.setAllowedMethods(
                java.util.List.of(
                        "GET",
                        "POST",
                        "PUT",
                        "DELETE",
                        "OPTIONS"
                )
        );

        configuration.setAllowedHeaders(
                java.util.List.of("*")
        );

        configuration.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source =
                new UrlBasedCorsConfigurationSource();

        source.registerCorsConfiguration("/**", configuration);

        return source;
    }

    @Bean
    OAuth2AuthorizationRequestResolver authorizationRequestResolver(
                ClientRegistrationRepository clientRegistrationRepository) {

        DefaultOAuth2AuthorizationRequestResolver resolver =
                new DefaultOAuth2AuthorizationRequestResolver(
                        clientRegistrationRepository,
                        "/oauth2/authorization"
                );

        resolver.setAuthorizationRequestCustomizer(
                customizer -> customizer
                        .additionalParameters(parameters ->
                                parameters.put(
                                        "prompt",
                                        "select_account"
                                )
                        )
        );

        return resolver;
    }

    @Bean(name = "methodSecurityExpressionHandler")
                static MethodSecurityExpressionHandler methodSecurityExpressionHandler(
                        ApplicationContext applicationContext) {

                DefaultMethodSecurityExpressionHandler handler =
                        new DefaultMethodSecurityExpressionHandler();

                handler.setApplicationContext(applicationContext);

                return handler;
    }
}