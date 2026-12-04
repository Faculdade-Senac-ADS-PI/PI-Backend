package br.com.chamaserv.core;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import br.com.chamaserv.usuarios.JwtParaUsuario;
import br.com.chamaserv.usuarios.JwtService;
import tools.jackson.databind.ObjectMapper;

/**
 * Segurança da API: autenticação por JWT (Bearer), sem sessão, com CORS e cabeçalhos de segurança.
 *
 * Quais rotas são públicas (iguais às permissões do Django):
 *  - login, cadastro, renovar/verificar token e health;
 *  - leitura (GET) de serviços, categorias, profissionais e estatísticas.
 * Todo o resto exige token. Regras mais finas (ex.: só o dono edita o serviço)
 * ficam nos serviços de cada módulo.
 */
@Configuration
public class SecurityConfig {

    /** Nestas rotas o Authorization é ignorado (um token vencido no navegador não pode bloquear o login). */
    private static final Set<String> SEM_TOKEN = Set.of(
            "/api/v1/auth/login/", "/api/v1/auth/token/refresh/", "/api/v1/auth/token/verify/");

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    SecurityFilterChain filtros(HttpSecurity http, JwtService jwt, JwtParaUsuario conversor,
            ErrosSeguranca erros, LimitadorTaxa limitador, ChamaservProperties props, ObjectMapper mapper)
            throws Exception {

        BearerTokenResolver padrao = new DefaultBearerTokenResolver();
        BearerTokenResolver resolver = request ->
                SEM_TOKEN.contains(request.getRequestURI()) ? null : padrao.resolve(request);

        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .headers(h -> h
                        .frameOptions(f -> f.deny())
                        .referrerPolicy(r -> r.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.SAME_ORIGIN))
                        .httpStrictTransportSecurity(s -> s
                                .includeSubDomains(true)
                                .preload(true)
                                .maxAgeInSeconds(31536000)))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(erros)
                        .accessDeniedHandler(erros))
                .oauth2ResourceServer(o -> o
                        .bearerTokenResolver(resolver)
                        .authenticationEntryPoint(erros)
                        .accessDeniedHandler(erros)
                        .jwt(j -> j
                                .decoder(jwt.decodificadorDeAcesso())
                                .jwtAuthenticationConverter(conversor)))
                .authorizeHttpRequests(a -> a
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/api/v1/health/").permitAll()
                        .requestMatchers("/api/v1/auth/login/", "/api/v1/auth/register/",
                                "/api/v1/auth/token/refresh/", "/api/v1/auth/token/verify/").permitAll()
                        // Serviços: só a leitura é pública (criar, editar e apagar exigem login).
                        .requestMatchers(HttpMethod.GET,
                                "/api/v1/servicos/", "/api/v1/servicos/{id}/", "/media/**").permitAll()
                        // Categorias, profissionais e estatísticas são somente leitura: qualquer outro método
                        // chega ao controller e recebe 405 (igual ao Django), em vez de pedir login.
                        .requestMatchers(
                                "/api/v1/categorias/", "/api/v1/categorias/{id}/",
                                "/api/v1/profissionais/", "/api/v1/profissionais/{id}/",
                                "/api/v1/estatisticas/").permitAll()
                        .requestMatchers("/api/docs/**", "/api/redoc/**", "/api/schema/**",
                                "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        .anyRequest().authenticated())
                // O limite de requisições roda depois da leitura do token, para saber quem é o usuário.
                .addFilterAfter(new FiltroLimiteRequisicoes(limitador, props, mapper),
                        BearerTokenAuthenticationFilter.class);
        return http.build();
    }

    /** CORS: só o frontend (Vercel) pode chamar a API pelo navegador. */
    @Bean
    CorsConfigurationSource corsConfigurationSource(ChamaservProperties props) {
        CorsConfiguration cors = new CorsConfiguration();
        if (props.corsLiberarTudo()) {
            cors.setAllowedOriginPatterns(List.of("*"));
        } else {
            cors.setAllowedOrigins(Arrays.stream(props.corsAllowedOrigins().split(","))
                    .map(String::trim)
                    .filter(o -> !o.isEmpty())
                    .toList());
        }
        cors.setAllowedMethods(List.of("DELETE", "GET", "OPTIONS", "PATCH", "POST", "PUT"));
        cors.setAllowedHeaders(List.of("*"));
        cors.setAllowCredentials(false);
        cors.setMaxAge(86400L);

        UrlBasedCorsConfigurationSource fonte = new UrlBasedCorsConfigurationSource();
        fonte.registerCorsConfiguration("/**", cors);
        return fonte;
    }
}
