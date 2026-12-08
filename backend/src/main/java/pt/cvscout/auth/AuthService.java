package pt.cvscout.auth;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.cvscout.comum.ApiException;
import pt.cvscout.empresa.Empresa;
import pt.cvscout.empresa.EmpresaRepository;

import java.text.Normalizer;
import java.util.Locale;
import java.util.UUID;

@Service
public class AuthService {

    private final EmpresaRepository empresas;
    private final UtilizadorRepository utilizadores;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(EmpresaRepository empresas, UtilizadorRepository utilizadores,
                       PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.empresas = empresas;
        this.utilizadores = utilizadores;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    /** Cria a empresa e o seu primeiro utilizador ADMIN; devolve o token desse admin. */
    @Transactional
    public String registar(AuthDtos.RegistoPedido pedido) {
        String email = normalizarEmail(pedido.email());
        garantirEmailLivre(email);
        Empresa empresa = empresas.save(new Empresa(pedido.nomeEmpresa().trim(), gerarSlug(pedido.nomeEmpresa())));
        Utilizador admin = utilizadores.save(new Utilizador(empresa.getId(), pedido.nome().trim(), email,
                passwordEncoder.encode(pedido.password()), Papel.ADMIN));
        return jwtService.emitir(admin);
    }

    @Transactional(readOnly = true)
    public String login(AuthDtos.LoginPedido pedido) {
        return utilizadores.findByEmail(normalizarEmail(pedido.email()))
                .filter(u -> passwordEncoder.matches(pedido.password(), u.getPasswordHash()))
                .map(jwtService::emitir)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "credenciais_invalidas",
                        "E-mail ou palavra-passe incorretos."));
    }

    /** Cria um utilizador na empresa indicada (a do admin autenticado). */
    @Transactional
    public UUID criarUtilizador(UUID empresaId, AuthDtos.NovoUtilizadorPedido pedido) {
        String email = normalizarEmail(pedido.email());
        garantirEmailLivre(email);
        return utilizadores.save(new Utilizador(empresaId, pedido.nome().trim(), email,
                passwordEncoder.encode(pedido.password()), pedido.papel())).getId();
    }

    private void garantirEmailLivre(String email) {
        if (utilizadores.existsByEmail(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "email_em_uso", "Já existe uma conta com este e-mail.");
        }
    }

    private static String normalizarEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private static String gerarSlug(String nome) {
        String semAcentos = Normalizer.normalize(nome, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        String base = semAcentos.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
        if (base.length() > 100) {
            base = base.substring(0, 100);
        }
        return (base.isEmpty() ? "empresa" : base) + "-" + UUID.randomUUID().toString().substring(0, 8);
    }
}
