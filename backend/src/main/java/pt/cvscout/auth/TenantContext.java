package pt.cvscout.auth;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.UUID;

/** Empresa e utilizador do pedido atual, lidos do JWT autenticado. */
public final class TenantContext {

    private TenantContext() {
    }

    public static UUID empresaId() {
        return UUID.fromString(jwt().getClaimAsString("empresaId"));
    }

    public static UUID utilizadorId() {
        return UUID.fromString(jwt().getSubject());
    }

    private static Jwt jwt() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof Jwt jwt)) {
            throw new IllegalStateException("Pedido sem utilizador autenticado");
        }
        return jwt;
    }
}
