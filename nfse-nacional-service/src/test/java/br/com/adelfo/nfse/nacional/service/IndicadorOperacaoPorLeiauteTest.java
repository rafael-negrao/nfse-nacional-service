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
 * {@code E0901} conferido no leiaute em que a DPS sai: a tabela de {@code cIndOp} de fevereiro
 * (ANEXO_C v1.01) e a da NT 009 (Anexo VII v1.03) não se contêm. Ver {@link TabelaIndicadoresOperacao}.
 */
class IndicadorOperacaoPorLeiauteTest {

    private static final String MUNICIPIO_SP = "3550308";

    /**
     * Locação de bem móvel (99.04.01, NT 009 §2.15). O código ainda não está no ANEXO_B v1.01 que a
     * biblioteca embute — a lista oficial não foi republicada —, daí o {@code semValidacaoDeCatalogo}.
     */
    private static DpsBuilder locacao(String cIndOp) {
        return DpsBuilder.novo()
                .ambiente(TipoAmbiente.PRODUCAO)
                .municipioEmissor(MUNICIPIO_SP)
                .identificacao("1", "1", LocalDate.of(2026, 12, 30))
                .emitidaPeloPrestador()
                .prestadorCnpj("12345678000195")
                .optanteSimplesNacionalMeEpp("1")
                .semRegimeEspecial()
                .tomadorCnpj("98765432000198", "Tomador Ltda")
                .servicoPrestadoNoMunicipio(MUNICIPIO_SP)
                .semValidacaoDeCatalogo()
                .servico("990401", "LOCAÇÃO DE EQUIPAMENTO")
                .valorServico(new BigDecimal("100.00"))
                .issqnTributavel()
                .issqnNaoRetido()
                .semTotalTributos()
                .ibsCbs(IbsCbsBuilder.novo()
                        .codigoIndicadorOperacao(cIndOp)
                        .destinatarioEhOProprioTomador()
                        .tributacao("000", "000001"));
    }

    @Test
    void bemMovelMaterial_aceitoNaNt009() throws Exception {
        String xml = locacao("010103").build(LeiauteDps.NT009_DEZEMBRO_2026);

        assertTrue(xml.contains("<cIndOp>010103</cIndOp>"), xml);
        assertEquals(List.of(), ValidacaoXsd.erros("DPS_v1.02.xsd", xml));
    }

    @Test
    void bemMovelMaterial_recusadoEmFevereiro() {
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> locacao("010103").build(LeiauteDps.FEVEREIRO_2026));

        assertTrue(e.getMessage().contains("E0901"), e.getMessage());
        assertTrue(e.getMessage().contains("ANEXO_C v1.01"), e.getMessage());
        assertTrue(e.getMessage().contains("NT009_DEZEMBRO_2026"), e.getMessage());
    }

    @Test
    void indicadorQueSaiuNaNt009_recusadoNelaEAceitoEmFevereiro() {
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> locacao("050103").build(LeiauteDps.NT009_DEZEMBRO_2026));
        assertTrue(e.getMessage().contains("E0901"), e.getMessage());
        assertTrue(e.getMessage().contains(TabelaIndicadoresOperacao.VERSAO_ANEXO), e.getMessage());

        String fevereiro = locacao("050103").build(LeiauteDps.FEVEREIRO_2026);
        assertTrue(fevereiro.contains("<cIndOp>050103</cIndOp>"), fevereiro);
    }

    @Test
    void aConfiguracaoDecide_oMesmoBuilderNosDoisLeiautes() {
        DpsBuilder dps = locacao("010101");

        assertEquals(LeiauteDps.NT009_DEZEMBRO_2026, dps.montar(ambiente -> LeiauteDps.NT009_DEZEMBRO_2026).leiaute());
        assertThrows(IllegalStateException.class, () -> dps.montar(ambiente -> LeiauteDps.FEVEREIRO_2026));
    }

    @Test
    void codigoQueNuncaExistiu_recusadoJaNoGrupo() {
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> locacao("999999").build());
        assertTrue(e.getMessage().contains("nem na de fevereiro/2026"), e.getMessage());
    }
}
