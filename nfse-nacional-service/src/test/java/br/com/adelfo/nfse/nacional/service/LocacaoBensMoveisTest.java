package br.com.adelfo.nfse.nacional.service;

import br.com.adelfo.nfse.nacional.client.TipoAmbiente;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Locação de bens móveis — {@code cTribNac} 99.04.01 e o grupo {@code IBSCBS/bensMoveis} (NT 009,
 * itens 2.7 e 2.15). Regras do Anexo I 1.02: {@code E0963}, {@code E0967}, {@code E0974} e
 * {@code E0532}. Ver {@link BemMovel}.
 */
class LocacaoBensMoveisTest {

    private static final String MUNICIPIO_SP = "3550308";
    private static final BemMovel MONITOR = new BemMovel("9018.90.99", "Monitor multiparâmetro", 2);

    private static DpsBuilder dps(String cTribNac, IbsCbsBuilder ibsCbs) {
        return DpsBuilder.novo()
                .ambiente(TipoAmbiente.PRODUCAO_RESTRITA)
                .municipioEmissor(MUNICIPIO_SP)
                .identificacao("1", "1", LocalDate.of(2026, 12, 30))
                .emitidaPeloPrestador()
                .prestadorCnpj("12345678000195")
                .optanteSimplesNacionalMeEpp("1")
                .semRegimeEspecial()
                .tomadorCnpj("98765432000198", "Tomador Ltda")
                .servicoPrestadoNoMunicipio(MUNICIPIO_SP)
                .semValidacaoDeCatalogo()   // 990401 ainda não está no ANEXO_B v1.01 embutido
                .servico(cTribNac, "LOCAÇÃO DE EQUIPAMENTO HOSPITALAR")
                .codigoNbs("111019000")   // E0322
                .valorServico(new BigDecimal("100.00"))
                .issqnNaoIncidencia()
                .issqnNaoRetido()
                .semTotalTributos()
                .ibsCbs(ibsCbs);
    }

    private static IbsCbsBuilder ibsCbs() {
        return IbsCbsBuilder.novo()
                .codigoIndicadorOperacao("010101")
                .destinatarioEhOProprioTomador()
                .tributacao("000", "000001");
    }

    @Test
    void locacaoComBens_eValidaNoSchema() throws Exception {
        String xml = dps("990401", ibsCbs()
                .bemMovel(MONITOR)
                .bemMovel(new BemMovel("90192010", "Ventilador pulmonar", 1))).build();

        assertEquals(List.of(), ValidacaoXsd.erros("DPS_v1.02.xsd", xml));
        assertTrue(xml.contains("<bensMoveis><cNCMBemMovel>90189099</cNCMBemMovel>"
                + "<xNCMBemMovel>Monitor multiparâmetro</xNCMBemMovel>"
                + "<qtdNCMBemMovel>2</qtdNCMBemMovel></bensMoveis>"), xml);
        assertTrue(xml.contains("<cNCMBemMovel>90192010</cNCMBemMovel>"), xml);
        assertTrue(xml.contains("<tribISSQN>4</tribISSQN>"), xml);
        assertTrue(xml.indexOf("<bensMoveis>") < xml.indexOf("<valores><trib>"), "bensMoveis vem antes de valores");
    }

    @Test
    void locacaoSemBens_eRecusada_E0963() {
        IllegalStateException semBens = assertThrows(IllegalStateException.class,
                () -> dps("990401", ibsCbs()).build());
        assertTrue(semBens.getMessage().contains("E0963"), semBens.getMessage());

        IllegalStateException semGrupo = assertThrows(IllegalStateException.class,
                () -> dps("990401", null).build());
        assertTrue(semGrupo.getMessage().contains("E0963"), semGrupo.getMessage());
    }

    @Test
    void bensEmOutroServico_saoRecusados_E0967() {
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> dps("140101", ibsCbs().bemMovel(MONITOR)).issqnTributavel().build());
        assertTrue(e.getMessage().contains("E0967"), e.getMessage());
    }

    @Test
    void itemNoventaENove_exigeNaoIncidenciaDeIssqn_E0532() {
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> dps("990401", ibsCbs().bemMovel(MONITOR)).issqnTributavel().build());
        assertTrue(e.getMessage().contains("E0532"), e.getMessage());
        assertTrue(e.getMessage().contains("issqnNaoIncidencia"), e.getMessage());
    }

    @Test
    void bemMovel_normalizaNcmEConfereLimites() {
        assertEquals("90189099", MONITOR.ncm());

        assertThrows(IllegalArgumentException.class, () -> new BemMovel("9018909", "Monitor", 1));
        assertThrows(IllegalArgumentException.class, () -> new BemMovel(null, "Monitor", 1));
        assertThrows(IllegalArgumentException.class, () -> new BemMovel("90189099", " ", 1));
        assertThrows(IllegalArgumentException.class, () -> new BemMovel("90189099", "x".repeat(151), 1));
        IllegalArgumentException zero = assertThrows(IllegalArgumentException.class,
                () -> new BemMovel("90189099", "Monitor", 0));
        assertTrue(zero.getMessage().contains("E0974"), zero.getMessage());
        assertThrows(IllegalArgumentException.class, () -> new BemMovel("90189099", "Monitor", 1000));
        assertEquals(999, new BemMovel("90189099", "Monitor", 999).quantidade());
    }

    @Test
    void fevereiroNaoTemOGrupo_eALocacaoNaoSaiPorLa() {
        // cIndOp 0101xx só existe no Anexo VII; sem ele, bensMoveis cai no CampoSemSuporte (RECUSAR).
        assertThrows(IllegalStateException.class,
                () -> dps("990401", ibsCbs().bemMovel(MONITOR)).build(LeiauteDps.FEVEREIRO_2026));
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> dps("990401", IbsCbsBuilder.novo()
                        .codigoIndicadorOperacao("030101")
                        .destinatarioEhOProprioTomador()
                        .tributacao("000", "000001")
                        .bemMovel(MONITOR)).build(LeiauteDps.FEVEREIRO_2026));
        assertTrue(e.getMessage().contains("BENS_MOVEIS"), e.getMessage());
    }
}
