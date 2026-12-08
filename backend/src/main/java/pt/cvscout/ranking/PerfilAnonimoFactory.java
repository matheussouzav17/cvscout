package pt.cvscout.ranking;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import pt.cvscout.candidato.Candidato;
import pt.cvscout.candidato.CandidatoRepository;
import pt.cvscout.candidato.CompetenciaRepository;
import pt.cvscout.candidato.Competencia;
import pt.cvscout.candidato.ExperienciaRepository;
import pt.cvscout.candidato.FormacaoRepository;
import pt.cvscout.candidato.IdiomaRepository;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

/** Constrói o {@link PerfilAnonimo} de um candidato a partir das tabelas do perfil. */
@Component
public class PerfilAnonimoFactory {

    static final String SUBSTITUTO = "[candidato]";

    private final CandidatoRepository candidatos;
    private final ExperienciaRepository experiencias;
    private final FormacaoRepository formacoes;
    private final CompetenciaRepository competencias;
    private final IdiomaRepository idiomas;
    private final JdbcTemplate jdbc;

    public PerfilAnonimoFactory(CandidatoRepository candidatos, ExperienciaRepository experiencias,
                                FormacaoRepository formacoes, CompetenciaRepository competencias,
                                IdiomaRepository idiomas, JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        this.candidatos = candidatos;
        this.experiencias = experiencias;
        this.formacoes = formacoes;
        this.competencias = competencias;
        this.idiomas = idiomas;
    }

    @Transactional(readOnly = true)
    public PerfilAnonimo criar(UUID candidatoId) {
        Candidato c = candidatos.findById(candidatoId).orElseThrow();
        List<Pattern> pessoais = padroesPessoais(c, dadosDoCv(candidatoId));
        return new PerfilAnonimo(
                experiencias.findByCandidatoIdOrderByInicioDesc(candidatoId).stream()
                        .map(e -> new PerfilAnonimo.ExperienciaAnonima(e.getCargo(), e.getEmpresa(),
                                mes(e.getInicio()), mes(e.getFim()), anonimizar(e.getDescricao(), pessoais)))
                        .toList(),
                formacoes.findByCandidatoId(candidatoId).stream()
                        .map(f -> new PerfilAnonimo.FormacaoAnonima(f.getCurso(), f.getGrau(), f.getAnoFim()))
                        .toList(),
                competencias.findByCandidatoId(candidatoId).stream().map(Competencia::getNome).toList(),
                idiomas.findByCandidatoId(candidatoId).stream()
                        .map(i -> new PerfilAnonimo.IdiomaNivel(i.getNome(), i.getNivel()))
                        .toList());
    }

    /** Nome e e-mail que a IA leu no currículo mais recente (podem diferir dos do formulário). */
    private List<String> dadosDoCv(UUID candidatoId) {
        return jdbc.query("""
                SELECT dados->>'nome', dados->>'email' FROM curriculo
                WHERE candidato_id = ? AND estado = 'PROCESSADO' ORDER BY criado_em DESC LIMIT 1
                """, rs -> {
            List<String> r = new ArrayList<>();
            if (rs.next()) {
                for (int i = 1; i <= 2; i++) {
                    if (rs.getString(i) != null && !rs.getString(i).isBlank()) {
                        r.add(rs.getString(i).strip());
                    }
                }
            }
            return r;
        }, candidatoId);
    }

    /** Nomes completos, cada parte de nome com 3+ letras, e-mails e telefone (com ou sem espaços). */
    private static List<Pattern> padroesPessoais(Candidato c, List<String> doCv) {
        List<String> nomesEEmails = new ArrayList<>(List.of(c.getNome(), c.getEmail()));
        nomesEEmails.addAll(doCv);
        List<String> literais = new ArrayList<>();
        for (String s : nomesEEmails) {
            literais.add(s);
            for (String parte : s.split("\\s+")) {
                if (parte.length() >= 3) {
                    literais.add(parte);
                }
            }
        }
        List<Pattern> padroes = new ArrayList<>();
        literais.stream()
                .sorted((a, b) -> b.length() - a.length())
                .map(l -> Pattern.compile("(?<![\\p{L}\\p{N}])" + Pattern.quote(l) + "(?![\\p{L}\\p{N}])",
                        Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE))
                .forEach(padroes::add);
        if (c.getTelefone() != null) {
            String digitos = c.getTelefone().replaceAll("\\D", "");
            if (digitos.length() > 9) {
                digitos = digitos.substring(digitos.length() - 9); // sem indicativo (+351...)
            }
            if (digitos.length() >= 6) {
                padroes.add(Pattern.compile(String.join("[\\s.-]?", digitos.split(""))));
            }
        }
        return padroes;
    }

    private static String anonimizar(String texto, List<Pattern> padroes) {
        if (texto == null) {
            return null;
        }
        String resultado = texto;
        for (Pattern p : padroes) {
            resultado = p.matcher(resultado).replaceAll(SUBSTITUTO);
        }
        return resultado;
    }

    private static String mes(LocalDate data) {
        return data == null ? null : YearMonth.from(data).toString();
    }
}
