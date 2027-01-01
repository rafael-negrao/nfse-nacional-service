package br.com.adelfo.nfse.nacional.service;

import br.com.adelfo.nfse.nacional.client.CertificadoDigital;
import br.com.adelfo.nfse.nacional.client.NfseHttpClient;
import br.com.adelfo.nfse.nacional.client.TipoAmbiente;
import br.com.adelfo.nfse.nacional.service.dto.request.CancelamentoRequest;
import br.com.adelfo.nfse.nacional.service.dto.request.ConsultaNfseRequest;
import br.com.adelfo.nfse.nacional.service.dto.request.EmissaoRequest;
import br.com.adelfo.nfse.nacional.service.dto.response.CancelamentoResponse;
import br.com.adelfo.nfse.nacional.service.dto.response.EmissaoResponse;
import br.com.adelfo.nfse.nacional.service.exception.NfseException;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import java.math.BigDecimal;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * A MCamas emite uma NFS-e de <b>locação de bem móvel</b> ({@code 990401}, R$ 1,00) para a Comaho e
 * a cancela — o grupo {@code IBSCBS/bensMoveis} contra a Sefin (NT 009, itens 2.7 e 2.15).
 *
 * <p><b>Só produção restrita</b>, no leiaute da NT 009 (fevereiro não tem o grupo). O NCM é
 * {@value #NCM} (outros aparelhos de eletrodiagnóstico) por padrão, ou {@code -Dnfse.ncm=}; o real
 * de cada equipamento vem da contabilidade. Passos: emitir → consultar por chave → cancelar.
 *
 * <pre>
 * mvn test -pl nfse-nacional-service -DfailIfNoTests=false \
 *     -Dsurefire.failIfNoSpecifiedTests=false -Dtest=LocacaoBensMoveisIT
 * </pre>
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class LocacaoBensMoveisIT {

    private static final String MUNICIPIO_SP = "3550308";
    private static final String MCAMAS = "37641093000143";
    private static final String COMAHO = "54559893000139";
    private static final String COMAHO_NOME = "COMAHO COMERCIO DE MATERIAIS HOSPITALARES LTDA";

    static final String NCM = "90189099";
    static final String NBS = "111019000";

    private static final String DESCRICAO =
            "NFS-E DE TESTE DO SISTEMA EMISSOR (LOCACAO), SERA CANCELADA EM SEGUIDA. VALOR R$ 1,00";
    private static final String JUSTIFICATIVA =
            "Nota de teste de integracao do sistema emissor; servico nao prestado";

    private static TipoAmbiente ambiente;
    private static NfseService service;
    private static String chaveAcesso;
    private static boolean cancelada;

    @BeforeAll
    static void setup() throws Exception {
        ambiente = CertificadoDeTeste.ambiente();
        assumeTrue(ambiente == TipoAmbiente.PRODUCAO_RESTRITA,
                "Teste ignorado: só roda em produção restrita (" + ambiente + ")");

        CertificadoDigital certificado = CertificadoDeTeste.carregarDaEmpresa(ambiente, "mcamas");
        assumeTrue(MCAMAS.equals(certificado.inscricaoFederal()),
                "Teste ignorado: o certificado não é da MCamas (" + certificado.inscricaoFederal() + ")");

        NfseHttpClient http = new NfseHttpClient(certificado, Duration.ofSeconds(15), Duration.ofSeconds(60));
        service = new NfseServiceImpl(certificado, http, amb -> LeiauteDps.NT009_DEZEMBRO_2026);
    }

    @Test
    @Order(1)
    void emitir() throws Exception {
        String ncm = System.getProperty("nfse.ncm", NCM);
        DpsBuilder builder = DpsBuilder.novo()
                .ambiente(ambiente)
                .municipioEmissor(MUNICIPIO_SP)
                .identificacao(DpsDeTeste.serie(), DpsDeTeste.proximoNumeroDps(), DataHoraFiscal.hoje())
                .emitidaPeloPrestador()
                .prestadorCnpj(MCAMAS)
                .optanteSimplesNacionalMeEpp("1")
                .semRegimeEspecial()
                .tomadorCnpj(COMAHO, COMAHO_NOME)
                .servicoPrestadoNoMunicipio(MUNICIPIO_SP)
                .semValidacaoDeCatalogo()   // 990401 fora do ANEXO_B v1.01 embutido
                .servico("990401", DESCRICAO)
                // E0322: com IBS/CBS a NBS é obrigatória. 1.1101.90.00 = locação de máquinas e
                // equipamentos sem operador, não classificados em outra subposição.
                .codigoNbs(System.getProperty("nfse.nbs", NBS))
                .valorServico(new BigDecimal("1.00"))
                .issqnNaoIncidencia()       // E0532
                .issqnNaoRetido()
                .totalTributos(new BigDecimal("0.00"), new BigDecimal("0.00"), new BigDecimal("0.00"))
                .ibsCbs(IbsCbsBuilder.novo()
                        .codigoIndicadorOperacao(System.getProperty("nfse.cIndOp", "010101"))
                        .destinatarioEhOProprioTomador()
                        .tributacao("000", "000001")
                        .bemMovel(new BemMovel(ncm, "Monitor multiparametro", 1)));

        DpsMontada dps = builder.montar(amb -> LeiauteDps.NT009_DEZEMBRO_2026);
        System.out.println("=== 1. DPS (" + dps.leiaute() + ") — Id " + builder.id() + " ===");
        System.out.println(dps.xml());

        try {
            EmissaoResponse resposta = service.emitir(new EmissaoRequest(ambiente, dps.xml()));
            chaveAcesso = resposta.chaveAcesso();
            System.out.println("=== NFS-e emitida: " + chaveAcesso + " ===");
            System.out.println(resposta.xmlNfse());
        } catch (NfseException e) {
            System.out.println("=== EMISSÃO REJEITADA: [" + e.getCodigo() + "] " + e.getMensagem());
            System.out.println("corpo: " + e.getCorpoResposta());
            throw e;
        }
        assertTrue(chaveAcesso.matches(Documentos.PADRAO_CHAVE_ACESSO), chaveAcesso);
    }

    @Test
    @Order(2)
    void consultarPorChave() {
        assumeTrue(chaveAcesso != null, "sem nota emitida");

        String xml = service.consultarPorChave(new ConsultaNfseRequest(ambiente, chaveAcesso)).xmlNfse();
        assertNotNull(xml);
        assertTrue(xml.contains("<cTribNac>990401</cTribNac>"), xml);
        assertTrue(xml.contains("<bensMoveis>"), "a NFS-e deve embutir a DPS com os bens móveis");
    }

    @Test
    @Order(3)
    void cancelar() {
        assumeTrue(chaveAcesso != null, "sem nota emitida");

        CancelamentoResponse resposta = cancelarNota();
        System.out.println("=== 3. evento de cancelamento ===");
        System.out.println(resposta.xmlEvento());
        assertEquals(chaveAcesso, resposta.chaveAcesso());
    }

    @AfterAll
    static void garantirCancelamento() {
        if (chaveAcesso == null || cancelada) return;
        try {
            cancelarNota();
            System.out.println("[afterAll] nota cancelada pela rede de segurança: " + chaveAcesso);
        } catch (Exception e) {
            System.out.println("*** NOTA NÃO CANCELADA — " + ambiente + ", chave " + chaveAcesso + ": " + e.getMessage());
        }
    }

    private static CancelamentoResponse cancelarNota() {
        CancelamentoResponse resposta = service.cancelar(CancelamentoRequest.de(ambiente, chaveAcesso, "2", JUSTIFICATIVA));
        cancelada = true;
        return resposta;
    }
}
