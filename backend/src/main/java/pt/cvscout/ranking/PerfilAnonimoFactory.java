package pt.cvscout.ranking;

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

    public PerfilAnonimoFactory(CandidatoRepository candidatos, ExperienciaRepository experiencias,
                                FormacaoRepository formacoes, CompetenciaRepository competencias,
                                IdiomaRepository idiomas) {
        this.candidatos = candidatos;
        this.experiencias = experiencias;
        this.formacoes = formacoes;
        this.competencias = competencias;
        this.idiomas = idiomas;
    }

    @Transactional(readOnly = true)
    public PerfilAnonimo criar(UUID candidatoId) {
        Candidato c = candidatos.findById(candidatoId).orElseThrow();
        List<Pattern> pessoais = padroesPessoais(c);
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

    /** Nome completo, cada parte do nome com 3+ letras, e-mail e telefone (com ou sem espaços). */
    private static List<Pattern> padroesPessoais(Candidato c) {
        List<String> literais = new ArrayList<>();
        literais.add(c.getNome());
        for (String parte : c.getNome().split("\\s+")) {
            if (parte.length() >= 3) {
                literais.add(parte);
            }
        }
        literais.add(c.getEmail());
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
