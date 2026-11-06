package br.com.fuelfinder.shared.infrastructure.security;

import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;

/**
 * Regras de acesso que cada modulo declara para as
 * proprias rotas (ex.: buscas publicas de postos).
 *
 * Aplicadas depois das regras globais (rotas de
 * autenticacao e /api/v1/admin/** exigindo ADMIN) e
 * antes do padrao "toda outra rota exige login".
 * Um modulo nao consegue abrir uma rota de admin.
 */
@FunctionalInterface
public interface RouteAuthorization {

    void configure(
            AuthorizeHttpRequestsConfigurer<HttpSecurity>
                    .AuthorizationManagerRequestMatcherRegistry routes
    );
}
