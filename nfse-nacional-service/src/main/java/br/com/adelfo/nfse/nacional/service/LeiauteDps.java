package br.com.adelfo.nfse.nacional.service;

import br.com.adelfo.nfse.nacional.client.TipoAmbiente;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

/**
 * Catálogo dos leiautes em que a biblioteca gera a DPS — escolhido em
 * {@link DpsBuilder#build(LeiauteDps)} e, para eventos e consultas, em {@link ConfiguracaoLeiaute}.
 *
 * <p><b>A unidade é a release, não a nota técnica.</b> Uma NT sai em várias releases (a NT 009 saiu
 * em quatro), uma release junta itens de várias NTs, e o número da versão não identifica o conteúdo:
 * o pacote de 20/10/2026 ainda se chamava {@code v1.01} e já era outro leiaute. Cada constante é um
 * pacote de XSD que a Sefin aceita, com a versão que ele declara e as rotas que o recebem.
 *
 * <p><b>Produção tem duas rotas desde 08/12/2026</b>: {@code /SefinNacional}, só com a 1.01
 * ({@link #FEVEREIRO_2026}), e {@code /v2}, com a 1.02 ({@link #NT009_DEZEMBRO_2026}). A data de
 * desligar a 1.01 virá "em nova Nota Técnica". Quem escolhe é a aplicação, por ambiente — ver
 * {@link ConfiguracaoLeiaute}; a rota sai da versão que o documento declara.
 *
 * <p>Acrescentar um leiaute ao catálogo é versão MINOR da biblioteca; remover, MAJOR.
 */
public enum LeiauteDps {

    /**
     * Pacote {@code NFSe-ESQUEMAS_XSD-v1.01-20260209} (NT 004 v2.0) — o que {@code /SefinNacional}
     * aceita em produção, sem data de desligamento anunciada. Gerado por conversão da DPS da NT 009;
     * o que não tem equivalente é recusado no {@code build}. Ver {@code ConversorLeiauteFevereiro2026}.
     */
    FEVEREIRO_2026("1.01", "NFSe-ESQUEMAS_XSD-v1.01-20260209", "NT 004 v2.0"),

    /**
     * Era o pacote {@code NFSe-ESQUEMAS_XSD-PRODREST-v1.01-20261020} (NT 009, release 1), que nenhuma
     * rota aceita mais: a produção restrita passou às releases 2 e 3, e produção nunca o recebeu.
     *
     * @deprecated use {@link #NT009_DEZEMBRO_2026}, que este nome passou a gerar. Mantido só por
     *             compatibilidade; sai na próxima versão MAJOR.
     */
    @Deprecated(since = "1.2.0", forRemoval = true)
    NT009_OUTUBRO_2026("1.02", "NFSe-ESQUEMAS_XSD-PRODREST-v1.02-20261208",
            "NT 009 releases 1 a 3 (substitui o pacote de 20/10/2026)"),

    /**
     * Pacote {@code NFSe-ESQUEMAS_XSD-PRODREST-v1.02-20261208} — o compilado pelo JAXB. NT 009
     * releases 1 a 3 (com o item 3 da NT 007, a NT 008 v1.3 e o Anexo VII v1.03): {@code indDest} e
     * {@code dest} na raiz da {@code infDPS}, condomínios, representante do emitente. Produção
     * restrita (rota única) e produção pela rota {@code /v2}, ambas desde 08/12/2026.
     */
    NT009_DEZEMBRO_2026("1.02", "NFSe-ESQUEMAS_XSD-PRODREST-v1.02-20261208",
            "NT 009 releases 1 a 3, NT 007 item 3, NT 008 v1.3, Anexo VII v1.03");

    private final String versao;
    private final String pacote;
    private final String normas;

    LeiauteDps(String versao, String pacote, String normas) {
        this.versao = versao;
        this.pacote = pacote;
        this.normas = normas;
    }

    /** Atributo {@code versao} que a DPS e o pedido de evento declaram — e que escolhe a rota. */
    public String versao() {
        return versao;
    }

    /** Nome do pacote oficial de XSD, como publicado no gov.br. */
    public String pacote() {
        return pacote;
    }

    /** Notas técnicas e anexos que o pacote implementa — para exibir numa tela de configuração. */
    public String normas() {
        return normas;
    }

    /** {@code true} se alguma rota da Sefin desse ambiente aceita este leiaute. */
    public boolean aceitoEm(TipoAmbiente ambiente) {
        return ambiente.versoesAceitas().contains(versao);
    }

    /** URL base da Sefin que recebe este leiaute no ambiente. */
    public String urlSefin(TipoAmbiente ambiente) {
        return ambiente.getUrlSefinNacional(versao);
    }

    /** {@code true} para os nomes mantidos só por compatibilidade. */
    public boolean obsoleto() {
        try {
            return LeiauteDps.class.getField(name()).isAnnotationPresent(Deprecated.class);
        } catch (NoSuchFieldException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Leiautes que a aplicação pode escolher hoje — sem os obsoletos —, do mais antigo ao mais novo. */
    public static List<LeiauteDps> catalogo() {
        return Arrays.stream(values()).filter(l -> !l.obsoleto()).toList();
    }

    /** O leiaute mais novo do catálogo — o que o JAXB compila e o {@link DpsBuilder#build()} gera. */
    public static LeiauteDps maisRecente() {
        List<LeiauteDps> catalogo = catalogo();
        return catalogo.get(catalogo.size() - 1);
    }

    /**
     * Data em que a biblioteca supunha que produção passaria à NT 009 — não aconteceu: a NT 009 foi
     * para a rota {@code /v2}. {@link #vigente} não a usa.
     *
     * @deprecated mantida só por compatibilidade; sai na próxima versão MAJOR.
     */
    @Deprecated(since = "1.1.1", forRemoval = true)
    public static final LocalDate INICIO_NT009_EM_PRODUCAO = LocalDate.of(2026, 12, 1);

    /**
     * Padrão da biblioteca quando a aplicação não escolhe: {@link #FEVEREIRO_2026} em produção (a rota
     * {@code /SefinNacional}, a mais estável) e {@link #maisRecente()} em produção restrita, que tem
     * uma rota só.
     *
     * <p>Prefira {@link ConfiguracaoLeiaute}: é ela que deixa a troca de leiaute nas mãos de quem
     * configura a aplicação, sem nova versão da biblioteca. A {@code data} segue na assinatura por
     * compatibilidade.
     */
    public static LeiauteDps vigente(TipoAmbiente ambiente, LocalDate data) {
        if (ambiente == null) throw new IllegalArgumentException("ambiente é obrigatório");
        if (data == null) throw new IllegalArgumentException("data é obrigatória");
        return ambiente == TipoAmbiente.PRODUCAO ? FEVEREIRO_2026 : maisRecente();
    }
}
