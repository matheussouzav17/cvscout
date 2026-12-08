package pt.cvscout.auth;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SegredoJwtTest {

    private final SecurityConfig config = new SecurityConfig();

    private static MockEnvironment ambiente(String... perfis) {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles(perfis);
        return env;
    }

    @Test
    void segredoDeDesenvolvimentoForaDeDevOuTestImpedeOArranque() {
        assertThatThrownBy(() -> config.jwtKey(SecurityConfig.SEGREDO_DEV, ambiente()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("CVSCOUT_JWT_SECRET");
        assertThatThrownBy(() -> config.jwtKey(SecurityConfig.SEGREDO_DEV, ambiente("prod")))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void segredoDeDesenvolvimentoEAceiteEmDevETest() {
        assertThat(config.jwtKey(SecurityConfig.SEGREDO_DEV, ambiente("dev"))).isNotNull();
        assertThat(config.jwtKey(SecurityConfig.SEGREDO_DEV, ambiente("test"))).isNotNull();
    }

    @Test
    void segredoProprioEAceiteSemPerfil() {
        assertThat(config.jwtKey("um-segredo-de-producao-com-mais-de-32-bytes!", ambiente())).isNotNull();
    }
}
