package br.com.adelfo.nfse.nacional.service;

import br.com.adelfo.nfse.nacional.client.TipoAmbiente;
import br.com.adelfo.nfse.nacional.service.dto.request.CancelamentoRequest;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * O catálogo de leiautes, a configuração por ambiente e a rota por versão.
 *
 * <p>O que estes testes guardam é o defeito da 1.1.0: a escolha do leiaute e a rota andavam
 * separadas, e a DPS da NT 009 ia para {@code /SefinNacional}, que só aceita a 1.01 ({@code E1235}
 * em produção, 01 e 03/12/2026). Agora a versão que o documento declara escolhe a rota.
 */
class CatalogoLeiauteTest {

    private static final String MUNICIPIO_SP = "3550308";
    private static final String CHAVE = "35503082123456780001950000000000000126100000000011";

    private static DpsBuilder dps(IbsCbsBuilder ibsCbs) {
        DpsBuilder dps = DpsBuilder.novo()
                .ambiente(TipoAmbiente.PRODUCAO)
                .municipioEmissor(MUNICIPIO_SP)
                .identificacao("1", "1", LocalDate.of(2026, 12, 30))
                .emitidaPeloPrestador()
                .prestadorCnpj("12345678000195")
                .optanteSimplesNacionalMeEpp("1")
                .semRegimeEspecial()
                .tomadorCnpj("98765432000198", "Tomador Ltda")
                .servicoPrestadoNoMunicipio(MUNICIPIO_SP)
                .servico("140101", "MANUTENÇÃO EM EQUIPAMENTO")
                .codigoNbs("120018200")
                .valorServico(new BigDecimal("1.00"))
                .issqnTributavel()
                .issqnNaoRetido()
                .semTotalTributos();
        return ibsCbs == null ? dps : dps.ibsCbs(ibsCbs);
    }

    private static IbsCbsBuilder destinatarioDistinto() {
        return IbsCbsBuilder.novo()
                .codigoIndicadorOperacao("030101")
                .destinatarioDistintoDoTomador(
                        IbsCbsBuilder.Destinatario.porCnpj("11222333000181", "Destinatario Ltda"))
                .tributacao("000", "000001");
    }

    // ---------------------------------------------------------------------------------------------
    // Catálogo
    // ---------------------------------------------------------------------------------------------

    @Test
    void catalogo_semOsObsoletos_doMaisAntigoAoMaisNovo() {
        assertEquals(List.of(LeiauteDps.FEVEREIRO_2026, LeiauteDps.NT009_DEZEMBRO_2026), LeiauteDps.catalogo());
        assertEquals(LeiauteDps.NT009_DEZEMBRO_2026, LeiauteDps.maisRecente());
        assertTrue(LeiauteDps.NT009_OUTUBRO_2026.obsoleto());
    }

    @Test
    void cadaLeiaute_temSuaRota() {
        assertEquals("https://sefin.nfse.gov.br/SefinNacional",
                LeiauteDps.FEVEREIRO_2026.urlSefin(TipoAmbiente.PRODUCAO));
        assertEquals("https://sefin.nfse.gov.br/v2",
                LeiauteDps.NT009_DEZEMBRO_2026.urlSefin(TipoAmbiente.PRODUCAO));
        assertEquals("https://sefin.producaorestrita.nfse.gov.br/API/SefinNacional",
                LeiauteDps.NT009_DEZEMBRO_2026.urlSefin(TipoAmbiente.PRODUCAO_RESTRITA));
    }

    @Test
    void producaoRestrita_naoTemRotaParaFevereiro() {
        // A produção restrita passou à NT 009 em ~21/10/2026 e tem uma rota só.
        assertFalse(LeiauteDps.FEVEREIRO_2026.aceitoEm(TipoAmbiente.PRODUCAO_RESTRITA));
        assertThrows(IllegalArgumentException.class,
                () -> LeiauteDps.FEVEREIRO_2026.urlSefin(TipoAmbiente.PRODUCAO_RESTRITA));
    }

    @Test
    void nomeObsoleto_geraOMesmoQueONovo() {
        DpsBuilder dps = dps(null);
        assertEquals(dps.build(LeiauteDps.NT009_DEZEMBRO_2026), dps.build(LeiauteDps.NT009_OUTUBRO_2026));
        assertEquals(dps.build(), dps.build(LeiauteDps.NT009_DEZEMBRO_2026));
    }

    // ---------------------------------------------------------------------------------------------
    // Configuração por ambiente
    // ---------------------------------------------------------------------------------------------

    @Test
    void producaoSemConfiguracao_falhaComAInstrucao() {
        ConfiguracaoLeiaute configuracao = ConfiguracaoLeiaute.de(null, null);

        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> configuracao.leiaute(TipoAmbiente.PRODUCAO));
        assertTrue(e.getMessage().contains("nfse.nacional.leiaute-producao"), e.getMessage());
        assertEquals(LeiauteDps.maisRecente(), configuracao.leiaute(TipoAmbiente.PRODUCAO_RESTRITA));
    }

    @Test
    void configuracaoExplicita_valeParaCadaAmbiente() {
        ConfiguracaoLeiaute configuracao =
                ConfiguracaoLeiaute.de(LeiauteDps.NT009_DEZEMBRO_2026, LeiauteDps.NT009_DEZEMBRO_2026);

        assertEquals(LeiauteDps.NT009_DEZEMBRO_2026, configuracao.leiaute(TipoAmbiente.PRODUCAO));
        assertEquals(LeiauteDps.NT009_DEZEMBRO_2026, configuracao.leiaute(TipoAmbiente.PRODUCAO_RESTRITA));
    }

    @Test
    void leiauteQueOAmbienteNaoAceita_eRecusadoNaCriacao() {
        // Na criação — ao subir a aplicação —, e não como E1235 na primeira emissão.
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> ConfiguracaoLeiaute.de(LeiauteDps.FEVEREIRO_2026, LeiauteDps.FEVEREIRO_2026));
        assertTrue(e.getMessage().contains("PRODUCAO_RESTRITA"), e.getMessage());
    }

    @Test
    void padrao_eOVigente() {
        ConfiguracaoLeiaute padrao = ConfiguracaoLeiaute.padrao();
        assertEquals(LeiauteDps.FEVEREIRO_2026, padrao.leiaute(TipoAmbiente.PRODUCAO));
        assertEquals(LeiauteDps.NT009_DEZEMBRO_2026, padrao.leiaute(TipoAmbiente.PRODUCAO_RESTRITA));
    }

    // ---------------------------------------------------------------------------------------------
    // Versão do documento → rota
    // ---------------------------------------------------------------------------------------------

    @Test
    void aVersaoDeclaradaEscolheARota() {
        DpsBuilder dps = dps(null);
        String nt009 = dps.build(LeiauteDps.NT009_DEZEMBRO_2026);
        String fevereiro = dps.build(LeiauteDps.FEVEREIRO_2026);

        assertEquals("1.02", NfseServiceImpl.versaoDoDocumento(nt009));
        assertEquals("1.01", NfseServiceImpl.versaoDoDocumento(fevereiro));
        assertEquals("https://sefin.nfse.gov.br/v2",
                TipoAmbiente.PRODUCAO.getUrlSefinNacional(NfseServiceImpl.versaoDoDocumento(nt009)));
        assertEquals("https://sefin.nfse.gov.br/SefinNacional",
                TipoAmbiente.PRODUCAO.getUrlSefinNacional(NfseServiceImpl.versaoDoDocumento(fevereiro)));
    }

    @Test
    void versaoDoDocumento_lidaComDeclaracaoEComentario() {
        assertEquals("1.02", NfseServiceImpl.versaoDoDocumento(
                "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<!-- x versao=\"9\" -->"
                        + "<DPS xmlns=\"http://www.sped.fazenda.gov.br/nfse\" versao=\"1.02\"><infDPS versao=\"0\"/></DPS>"));
        assertThrows(IllegalArgumentException.class,
                () -> NfseServiceImpl.versaoDoDocumento("<DPS><infDPS versao=\"1.02\"/></DPS>"));
    }

    // ---------------------------------------------------------------------------------------------
    // indDest/dest na raiz (1.02) e de volta ao IBSCBS (fevereiro)
    // ---------------------------------------------------------------------------------------------

    @Test
    void semIbsCbs_indDestZeroNaRaiz() throws Exception {
        String xml = dps(null).build();

        assertTrue(xml.contains("</toma><indDest>0</indDest><serv>"), xml);
        assertEquals(List.of(), ValidacaoXsd.erros("DPS_v1.02.xsd", xml));
    }

    @Test
    void destinatarioDistinto_vaiParaARaizNa102() throws Exception {
        String xml = dps(destinatarioDistinto()).build();

        assertTrue(xml.contains("</toma><indDest>1</indDest><dest><CNPJ>11222333000181</CNPJ>"), xml);
        assertFalse(xml.substring(xml.indexOf("<IBSCBS>")).contains("indDest"), "fora do grupo IBS/CBS");
        assertEquals(List.of(), ValidacaoXsd.erros("DPS_v1.02.xsd", xml));
    }

    @Test
    void destinatarioDistinto_voltaAoIbsCbsEmFevereiro() throws Exception {
        String xml = dps(destinatarioDistinto()).build(LeiauteDps.FEVEREIRO_2026);

        String ibsCbs = xml.substring(xml.indexOf("<IBSCBS>"));
        assertTrue(ibsCbs.contains("<indDest>1</indDest><dest><CNPJ>11222333000181</CNPJ>"), xml);
        assertFalse(xml.substring(0, xml.indexOf("<IBSCBS>")).contains("indDest"), "fora da raiz");
        assertEquals(List.of(), ValidacaoXsd.erros("fevereiro-2026/DPS_v1.01.xsd", xml));
    }

    // ---------------------------------------------------------------------------------------------
    // Evento na versão da rota
    // ---------------------------------------------------------------------------------------------

    @Test
    void cancelamento_validaNoXsdDaVersaoDeclarada() throws Exception {
        CancelamentoRequest pedido = CancelamentoRequest.de(TipoAmbiente.PRODUCAO, CHAVE, "1",
                "Erro na emissão da nota fiscal de serviço");

        String v102 = EventoBuilder.cancelamento(pedido, "12345678000195", LeiauteDps.NT009_DEZEMBRO_2026);
        String v101 = EventoBuilder.cancelamento(pedido, "12345678000195", LeiauteDps.FEVEREIRO_2026);

        assertEquals("1.02", NfseServiceImpl.versaoDoDocumento(v102));
        assertEquals("1.01", NfseServiceImpl.versaoDoDocumento(v101));
        assertEquals(List.of(), ValidacaoXsd.erros("pedRegEvento_v1.02.xsd", v102));
        assertEquals(List.of(), ValidacaoXsd.erros("fevereiro-2026/pedRegEvento_v1.01.xsd", v101));
        assertFalse(ValidacaoXsd.erros("pedRegEvento_v1.02.xsd", v101).isEmpty(), "cada rota só aceita a sua");
    }
}
