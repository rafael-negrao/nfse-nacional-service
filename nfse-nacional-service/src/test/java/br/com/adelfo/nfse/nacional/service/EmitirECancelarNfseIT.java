package br.com.adelfo.nfse.nacional.service;

import br.com.adelfo.nfse.nacional.client.CertificadoDigital;
import br.com.adelfo.nfse.nacional.client.NfseHttpClient;
import br.com.adelfo.nfse.nacional.client.TipoAmbiente;
import br.com.adelfo.nfse.nacional.service.dto.request.CancelamentoRequest;
import br.com.adelfo.nfse.nacional.service.dto.request.ConsultaEventoRequest;
import br.com.adelfo.nfse.nacional.service.dto.request.ConsultaNfseRequest;
import br.com.adelfo.nfse.nacional.service.dto.request.EmissaoRequest;
import br.com.adelfo.nfse.nacional.service.dto.response.CancelamentoResponse;
import br.com.adelfo.nfse.nacional.service.dto.response.ConsultaEventoResponse;
import br.com.adelfo.nfse.nacional.service.dto.response.ConsultaNfseResponse;
import br.com.adelfo.nfse.nacional.service.dto.response.ConvenioResponse;
import br.com.adelfo.nfse.nacional.service.dto.response.EmissaoResponse;
import br.com.adelfo.nfse.nacional.service.exception.NfseException;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Ciclo de escrita completo em produção restrita: <b>emitir → imprimir o XML → cancelar</b>.
 *
 * <p>Diferente do {@link NfseServicosIT}, que exercita a fachada com a DPS mínima, aqui a DPS
 * <b>espelha uma NFS-e real</b> — a de número 236, emitida pela Adelfo em produção
 * ({@value #NFSE_REFERENCIA}). Todos os campos vêm da consulta a essa nota: prestador optante do
 * Simples Nacional, tomador identificado com endereço, {@code cTribNac 010401} + {@code cTribMun
 * 001}, {@code cNBS} genérico e alíquota zero. Só o valor muda: <b>R$ 1,00</b> no lugar dos
 * R$ 6.075,00 originais, no campo e no descritivo.
 *
 * <p>Espelhar uma nota aceita de verdade é o que dá valor ao teste: uma rejeição aqui aponta para
 * a biblioteca ou para o cadastro do CNPJ no ambiente, não para um leiaute inventado.
 *
 * <p><b>Estado em 08/08/2026 — por que isto ainda não emite.</b> O documento é aceito pelo schema
 * e chega às regras de negócio: assinatura, GZip, Base64, transporte e tradução da rejeição estão
 * validados contra a Sefin, <b>nos dois ambientes</b>. A emissão para em duas regras, e ambas
 * apontam para o mesmo lugar:
 *
 * <ul>
 *   <li>{@code E0120} — <i>"IM do prestador não deve ser informado, pois <b>não existem
 *       informações complementares registradas no CNC NFS-e do município emissor</b>"</i>;</li>
 *   <li>{@code E0084} — <i>"CNPJ do emitente prestador não possui estabelecimento ou domicílio em
 *       um município correspondente ao município emissor … conforme cadastros CNPJ e
 *       <b>CNC NFS-e</b>"</i>.</li>
 * </ul>
 *
 * <p><b>São Paulo não povoou o CNC NFS-e</b> — o cadastro nacional de contribuintes de que as duas
 * regras dependem. A cidade opera o sistema próprio dela, e é de lá que sai a nota de referência:
 * repare no {@code tpEmis=2} dela e no certificado da <i>Secretaria Municipal da Fazenda</i> na
 * assinatura. A nota nasceu no município e foi replicada ao ADN depois; não é exemplo do que o
 * Emissor Público aceita, e o IM que ela traz veio de quem a gerou.
 *
 * <p>O convênio confunde: São Paulo responde {@code aderenteEmissorNacional: 1} nos dois
 * ambientes. Isso diz que o município aderiu, não que os contribuintes dele estejam cadastrados
 * para emitir por esta rota. Descartadas também a data ({@code E0084} se repete com a competência
 * de julho) e o ambiente (produção e produção restrita recusam igual).
 *
 * <p>Para exercitar a emissão de fato é preciso um <b>município emissor cujo CNC esteja povoado e
 * no qual o CNPJ do certificado tenha estabelecimento</b> — informe com
 * {@code -Dnfse.municipio=<código IBGE>}.
 *
 * <p><b>Os dados bancários do descritivo original foram omitidos</b> — este repositório é público
 * e eles não têm papel nenhum no que se está verificando.
 *
 * <p><b>Ambiente:</b> a NFS-e Nacional não tem "homologação"; o ambiente de teste é a produção
 * restrita ({@code tpAmb=2}), que é o default de {@link CertificadoDeTeste}. A nota de referência
 * é de produção ({@code ambGer=1}), mas nada dela é reaproveitado além do leiaute.
 *
 * <pre>
 * mvn test -pl nfse-nacional-service -DfailIfNoTests=false \
 *     -Dsurefire.failIfNoSpecifiedTests=false -Dtest=EmitirECancelarNfseIT \
 *     -Dnfse.cert.p12=/caminho/cert.pfx -Dnfse.cert.senha=senha
 * </pre>
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class EmitirECancelarNfseIT {

    /** NFS-e real que serve de molde; consultada em produção para levantar o leiaute. */
    static final String NFSE_REFERENCIA = "35503081206169966000133000000000023626071910332505";

    /** Valor do serviço, no campo e no descritivo. */
    private static final BigDecimal VALOR_SERVICO = new BigDecimal("1.00");

    private static final String DESCRICAO_SERVICO =
            "Elaboração de programa de computador (software). Valor Bruto R$ 1,00";

    /** {@code 1} = erro na emissão ({@code TSCodJustCanc}). */
    private static final String MOTIVO_CANCELAMENTO_ERRO_NA_EMISSAO = "1";

    /** {@code TSMotivo} exige de 15 a 255 caracteres — uma justificativa curta é recusada. */
    private static final String JUSTIFICATIVA_CANCELAMENTO =
            "Cancelamento do teste de integracao de emissao em producao restrita";

    /**
     * Competência da DPS. Parametrizável porque {@code E0084} avalia o cadastro do CNPJ
     * <b>na data de competência</b> — testar outra data é a forma de separar "o CNPJ não está no
     * cadastro" de "não estava naquela data".
     */
    private static LocalDate competencia() {
        String informada = System.getProperty("nfse.competencia");
        return informada == null || informada.isBlank()
                ? DataHoraFiscal.hoje()
                : LocalDate.parse(informada);
    }

    /**
     * Uma das partes da nota de referência. O prestador é escolhido pelo CNPJ do certificado, e a
     * outra vira tomador — sem isso, usar o certificado da Comaho produziria uma DPS em que
     * prestador e tomador são o mesmo CNPJ.
     *
     * <p>Todos os campos saem do XML da NFS-e 236; nada aqui foi inventado.
     */
    private record Parte(String cnpj, String nome, String cep, String logradouro,
                         String numero, String bairro, String email) {
    }

    private static final Parte ADELFO = new Parte(
            "06169966000133", "ADELFO SERVICOS ADMINISTRATIVOS E TECNOLOGIA DA INFORMACAO LT",
            "04273200", "VERGUEIRO", "08787", "VL FIRMIANO PINTO", "rafael.negrao@gmail.com");

    private static final Parte COMAHO = new Parte(
            "54559893000139", "COMAHO COMERCIO DE MATERIAIS HOSPITALARES LTDA - EPP",
            "04316070", "SAO VENCESLAU", "00324", "VILA GUARANI",
            "administrativo.comaho@comaho.com.br");

    private static TipoAmbiente ambiente;
    private static NfseService service;
    private static String cnpjPrestador;

    /** As partes conhecidas, por CNPJ. Um certificado fora desta lista não tem endereço aqui. */
    private static final java.util.Map<String, Parte> PARTES_CONHECIDAS =
            java.util.Map.of(ADELFO.cnpj(), ADELFO, COMAHO.cnpj(), COMAHO);

    /**
     * Resolvidos no setup a partir do CNPJ do certificado. {@code prestador} é nulo quando o
     * certificado não é de nenhuma parte conhecida — nesse caso a DPS sai sem endereço de
     * prestador, em vez de atribuir a um CNPJ o endereço de outro.
     */
    private static Parte prestador;
    private static Parte tomador;

    /** Preenchidos pela emissão; nulos quando ela foi rejeitada. */
    private static String chaveAcesso;
    private static String xmlNfseEmitida;
    private static String idDps;

    /** Motivo da rejeição na emissão, usado nas mensagens de skip dos passos seguintes. */
    private static String motivoIndisponibilidade;

    /**
     * Rejeições que dependem de <b>cadastro no ambiente</b>, e não do documento enviado.
     *
     * <p>Nenhuma delas é corrigível pela biblioteca: o documento está certo, quem não está
     * habilitado é o CNPJ ou o município naquele ambiente. Elas <b>pulam</b> o teste com a
     * mensagem da Sefin, em vez de falharem — uma falha aqui sugeriria defeito de código e
     * mandaria o próximo a mexer procurar no lugar errado. Qualquer outro código continua
     * quebrando o teste, que é o que se quer de uma regressão de verdade.
     */
    private static final java.util.Set<String> PRE_REQUISITOS_CADASTRAIS = java.util.Set.of(
            "E0037",   // município emissor sem convênio ativo
            "E0084",   // CNPJ sem estabelecimento no município emissor, conforme CNPJ e CNC
            "E0120");  // IM informado sem dados complementares no CNC do município

    @BeforeAll
    static void setup() throws Exception {
        ambiente = CertificadoDeTeste.ambiente();
        CertificadoDigital certificado = CertificadoDeTeste.carregar(ambiente);
        cnpjPrestador = CertificadoDeTeste.inscricaoFederalDoCertificado(certificado);

        NfseHttpClient httpClient = new NfseHttpClient(
                certificado, Duration.ofSeconds(15), Duration.ofSeconds(60));
        service = new NfseServiceImpl(certificado, httpClient);

        // E0812/E1991: quem assina tem de ser o emitente, então o prestador sai do certificado.
        prestador = PARTES_CONHECIDAS.get(cnpjPrestador);
        tomador = prestador == COMAHO ? ADELFO : COMAHO;

        System.out.println("[setup] Ambiente    : " + ambiente + " (tpAmb=" + ambiente.getCodigo() + ")");
        System.out.println("[setup] Prestador   : " + cnpjPrestador + " — "
                + (prestador != null ? prestador.nome() : "certificado fora das partes conhecidas, "
                        + "DPS sem endereço de prestador"));
        System.out.println("[setup] Tomador     : " + tomador.cnpj() + " — " + tomador.nome());
        System.out.println("[setup] Município   : " + DpsDeTeste.municipio());
        System.out.println("[setup] Referência  : NFS-e " + NFSE_REFERENCIA);

        conferirHabilitacaoDoMunicipio(httpClient);
        System.out.println("[setup] Competência : " + competencia());
        System.out.println("[setup] Série       : " + DpsDeTeste.serie());
        if (ambiente == TipoAmbiente.PRODUCAO) {
            System.out.println("[setup] *** PRODUÇÃO: a emissão gera um documento fiscal real ***");
        }
    }

    /**
     * Pré-voo: os contribuintes deste município já emitem pelo padrão nacional?
     *
     * <p>Sem esta conferência a resposta vem como {@code E0084} — "CNPJ do emitente prestador não
     * possui estabelecimento…" —, que faz procurar erro no cadastro da empresa quando o que falta
     * é a migração do município inteiro. Custa uma chamada e troca uma rejeição enganosa por um
     * diagnóstico.
     *
     * <p>Note que {@code aderenteEmissorNacional} <b>não</b> serve aqui: São Paulo responde
     * {@code true} e ainda assim recusa.
     */
    private static void conferirHabilitacaoDoMunicipio(NfseHttpClient httpClient) {
        try {
            ConvenioResponse convenio = new ParametrosMunicipaisServiceImpl(httpClient)
                    .consultarConvenio(ambiente, DpsDeTeste.municipio());

            System.out.println("[setup] Convênio    : aderenteEmissorNacional="
                    + convenio.aderenteEmissorNacional() + ", situação="
                    + convenio.situacaoEmissaoPadraoContribuintesRFB()
                    + " → contribuintes emitem pelo padrão nacional: "
                    + convenio.contribuintesEmitemPeloPadraoNacional());

            if (!convenio.contribuintesEmitemPeloPadraoNacional()) {
                motivoIndisponibilidade = "o município " + DpsDeTeste.municipio()
                        + " ainda não migrou seus contribuintes para o Emissor Nacional "
                        + "(situacaoEmissaoPadraoContribuintesRFB="
                        + convenio.situacaoEmissaoPadraoContribuintesRFB() + "). Nenhuma emissão "
                        + "será aceita aqui, independentemente do CNPJ ou do documento";
            }
        } catch (Exception e) {
            // O ADN limita o ritmo e cai em 429. Não é motivo para abortar: o pré-voo é
            // conveniência, e a emissão continua sendo a fonte de verdade.
            System.out.println("[setup] Convênio    : não foi possível consultar (" + e.getMessage()
                    + "); seguindo assim mesmo");
        }
    }

    /**
     * DPS espelhando a nota de referência. Os valores literais foram extraídos do XML dela; estão
     * fixos no teste, e não em {@link DpsDeTeste}, justamente para que se leia lado a lado com a
     * nota real.
     */
    private static DpsBuilder dpsEspelhandoAReferencia(String numeroDps) {
        DpsBuilder dps = DpsBuilder.novo()
                .ambiente(ambiente)
                .municipioEmissor(DpsDeTeste.municipio())
                .identificacao(DpsDeTeste.serie(), numeroDps, competencia())
                .emitidaPeloPrestador()

                // --- prestador: o titular do certificado ---------------------------------------
                .prestadorCnpj(cnpjPrestador)
                // Sem IM, embora a nota de referência traga uma. E0120 recusa o campo nos DOIS
                // ambientes: "não existem informações complementares registradas no CNC NFS-e do
                // município emissor". A referência tem tpEmis=2 — não saiu do Emissor Público, e
                // sim do sistema próprio da Prefeitura de São Paulo, replicado ao ADN depois.
                // Quem preencheu o IM foi o município; por esta rota o campo não cabe.

                // opSimpNac=3 com regApTribSN=1, como na nota real
                .optanteSimplesNacionalMeEpp("1")
                .semRegimeEspecial()

                // --- tomador -------------------------------------------------------------------
                .tomadorCnpj(tomador.cnpj(), tomador.nome())
                // Idem para o tomador.
                .tomadorEndereco(DpsBuilder.Endereco.nacional(
                        DpsDeTeste.municipio(), tomador.cep(), tomador.logradouro(),
                        tomador.numero(), null, tomador.bairro()))
                .tomadorContato(null, tomador.email())

                // --- serviço -------------------------------------------------------------------
                .servicoPrestadoNoMunicipio(DpsDeTeste.municipio())
                .servico("010401", DESCRICAO_SERVICO)
                .codigoTributacaoMunicipal("001")
                .codigoNbs("999999999")

                // --- valores: ISSQN recolhido pelo Simples ----------------------------------------
                // Sem alíquota, embora a nota de referência traga 0.00. E0625 a recusa para ME/EPP
                // que apura pelo Simples sem retenção — quem a define é a plataforma.
                .valorServico(VALOR_SERVICO)
                .issqnTributavel()
                .issqnNaoRetido()
                .totalTributos(new BigDecimal("0.00"), new BigDecimal("0.00"), new BigDecimal("0.00"));

        return comContatoDoPrestador(dps);
    }

    /**
     * Só o contato do prestador entra. Nome e endereço a plataforma tira do cadastro, e recusa a
     * DPS que os traz — {@code E0121} e {@code E0128}, esta recebida na primeira emissão que
     * passou pelo schema, em 27/10/2026.
     */
    private static DpsBuilder comContatoDoPrestador(DpsBuilder dps) {
        if (prestador == null) {
            return dps;
        }
        return dps.prestadorContato(null, prestador.email());
    }

    private static void exigeNfseEmitida() {
        assumeTrue(chaveAcesso != null,
                "Passo ignorado: não há NFS-e emitida — " + motivoIndisponibilidade);
    }

    @Test
    @Order(1)
    void emitir_geraNfseComAChaveDeAcessoDe50Digitos() throws Exception {
        // Não gasta número de DPS quando já se sabe que o município não aceita.
        assumeTrue(motivoIndisponibilidade == null,
                "Emissão impossível neste município — " + motivoIndisponibilidade);

        DpsBuilder builder = dpsEspelhandoAReferencia(DpsDeTeste.proximoNumeroDps());
        idDps = builder.id();
        String xmlDps = builder.build();

        System.out.println();
        System.out.println("=== 1. DPS enviada ===");
        System.out.println("Id : " + idDps);
        System.out.println(xmlDps);

        try {
            EmissaoResponse resposta = service.emitir(new EmissaoRequest(ambiente, xmlDps));
            chaveAcesso = resposta.chaveAcesso();
            xmlNfseEmitida = resposta.xmlNfse();
        } catch (NfseException e) {
            motivoIndisponibilidade = "[" + e.getCodigo() + "] " + e.getMensagem();
            System.out.println();
            System.out.println("=== EMISSÃO REJEITADA ===");
            System.out.println("Rejeição : " + motivoIndisponibilidade);
            System.out.println("corpo    : " + e.getCorpoResposta());

            assumeTrue(!PRE_REQUISITOS_CADASTRAIS.contains(e.getCodigo()),
                    "Pré-requisito de cadastro não atendido no ambiente, não defeito da "
                            + "biblioteca — " + motivoIndisponibilidade);
            throw e;
        }

        System.out.println();
        System.out.println("=== NFS-e emitida ===");
        System.out.println("chaveAcesso: " + chaveAcesso);

        assertNotNull(chaveAcesso, "a emissão síncrona deve devolver a chave de acesso");
        assertTrue(chaveAcesso.matches(Documentos.PADRAO_CHAVE_ACESSO), "chave fora do formato: " + chaveAcesso);
        // Produção restrita gera com ambGer=2; a referência, de produção, tem 1 nessa posição.
        assertEquals("2", chaveAcesso.substring(7, 8),
                "a nota deve ter sido gerada no ambiente de produção restrita");
    }

    /**
     * O XML da nota, que é o objeto do pedido: impresso duas vezes de propósito — o que a emissão
     * devolveu e o que a Sefin guardou. Se divergissem, o problema estaria no envio, não no
     * armazenamento.
     */
    @Test
    @Order(2)
    void consultarPorChave_imprimeOXmlDaNotaFiscal() {
        exigeNfseEmitida();

        System.out.println();
        System.out.println("=== 2. XML devolvido pela emissão ===");
        System.out.println(xmlNfseEmitida);

        ConsultaNfseResponse resposta = service.consultarPorChave(
                new ConsultaNfseRequest(ambiente, chaveAcesso));

        System.out.println();
        System.out.println("=== 2. XML consultado por chave ===");
        System.out.println(resposta.xmlNfse());

        assertNotNull(resposta.xmlNfse(), "a consulta por chave deve devolver o XML da NFS-e");
        assertTrue(resposta.xmlNfse().contains("<nNFSe>"), "o XML devolvido deve ser uma NFS-e");
        assertTrue(resposta.xmlNfse().contains(chaveAcesso),
                "o XML deve trazer a chave da nota emitida");
        // O valor é o ponto do teste: R$ 1,00, e não os R$ 6.075,00 da nota de referência.
        assertTrue(resposta.xmlNfse().contains("<vServ>1.00</vServ>"),
                "o valor do serviço deveria ser 1.00");
    }

    @Test
    @Order(3)
    void cancelar_registraOEventoE101101() {
        exigeNfseEmitida();

        // Sem autor: a fachada o tira do certificado, como a regra E0812 exige.
        CancelamentoResponse resposta = service.cancelar(CancelamentoRequest.de(
                ambiente, chaveAcesso, MOTIVO_CANCELAMENTO_ERRO_NA_EMISSAO, JUSTIFICATIVA_CANCELAMENTO));

        System.out.println();
        System.out.println("=== 3. XML do evento de cancelamento ===");
        System.out.println(resposta.xmlEvento());

        assertEquals(chaveAcesso, resposta.chaveAcesso());
        assertNotNull(resposta.xmlEvento(), "o cancelamento síncrono deve devolver o XML do evento");
        assertTrue(resposta.xmlEvento().contains("101101"),
                "o evento registrado deve ser o e101101 (cancelamento)");
    }

    /**
     * Confirma que o cancelamento ficou registrado, em vez de confiar apenas na resposta síncrona
     * do POST. É a única forma de distinguir "a Sefin aceitou o pedido" de "a nota está cancelada".
     */
    @Test
    @Order(4)
    void consultarEvento_confirmaOCancelamentoRegistrado() {
        exigeNfseEmitida();

        ConsultaEventoResponse resposta = service.consultarEvento(
                ConsultaEventoRequest.cancelamento(ambiente, chaveAcesso));

        System.out.println();
        System.out.println("=== 4. evento de cancelamento consultado ===");
        System.out.println(resposta.xmlEvento());

        assertNotNull(resposta.xmlEvento(), "o evento de cancelamento deve constar na Sefin");
    }
}
