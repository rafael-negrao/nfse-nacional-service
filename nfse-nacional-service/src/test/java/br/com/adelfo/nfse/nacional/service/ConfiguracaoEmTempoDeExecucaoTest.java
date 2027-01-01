package br.com.adelfo.nfse.nacional.service;

import br.com.adelfo.nfse.nacional.client.TipoAmbiente;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A configuração que a aplicação guarda (no SGA, no banco, alimentado por uma tela) e que a
 * biblioteca lê a cada montagem: leiaute por ambiente, tratamento de grupo sem suporte (decisão 1)
 * e data de vigência das regras da norma (decisão 2). Os testes trocam a configuração entre duas
 * chamadas na mesma instância — é o que garante que a troca vale sem reiniciar.
 */
class ConfiguracaoEmTempoDeExecucaoTest {

    private static final String MUNICIPIO_SP = "3550308";

    /** O que o SGA guardaria no banco; mutável, como a tela o deixa. */
    private static final class Guardada implements ConfiguracaoLeiaute {
        LeiauteDps producao = LeiauteDps.FEVEREIRO_2026;
        final Map<CampoSemSuporte, TratamentoSemSuporte> tratamentos = new EnumMap<>(CampoSemSuporte.class);
        final Map<RegraVigencia, LocalDate> inicios = new EnumMap<>(RegraVigencia.class);

        @Override
        public LeiauteDps leiaute(TipoAmbiente ambiente) {
            return ambiente == TipoAmbiente.PRODUCAO ? producao : LeiauteDps.maisRecente();
        }

        @Override
        public TratamentoSemSuporte semSuporte(CampoSemSuporte campo) {
            return tratamentos.getOrDefault(campo, campo.padrao());
        }

        @Override
        public LocalDate inicioVigencia(RegraVigencia regra) {
            return inicios.get(regra);   // null = data da norma
        }
    }

    private static DpsBuilder dps(LocalDate competencia) {
        return DpsBuilder.novo()
                .ambiente(TipoAmbiente.PRODUCAO)
                .municipioEmissor(MUNICIPIO_SP)
                .identificacao("1", "1", competencia)
                .emitidaPeloPrestador()
                .prestadorCnpj("12345678000195")
                .optanteSimplesNacionalMeEpp("1")
                .semRegimeEspecial()
                .tomadorCnpj("98765432000198", "Tomador Ltda")
                .servicoPrestadoNoMunicipio(MUNICIPIO_SP)
                .servico("140101", "MANUTENÇÃO EM EQUIPAMENTO")
                .codigoNbs("120018200")
                .valorServico(new BigDecimal("100.00"))
                .issqnTributavel()
                .issqnNaoRetido()
                .semTotalTributos();
    }

    private static IbsCbsBuilder ibsCbs() {
        return IbsCbsBuilder.novo()
                .codigoIndicadorOperacao("030101")
                .destinatarioEhOProprioTomador()
                .tributacao("000", "000001");
    }

    private static final LocalDate EM_2026 = LocalDate.of(2026, 12, 30);
    private static final LocalDate EM_2027 = LocalDate.of(2027, 1, 1);

    // ---------------------------------------------------------------------------------------------
    // Leiaute
    // ---------------------------------------------------------------------------------------------

    @Test
    void trocarOLeiauteNaConfiguracao_valeNaMontagemSeguinte() {
        Guardada configuracao = new Guardada();
        DpsBuilder dps = dps(EM_2026);

        DpsMontada antes = dps.montar(configuracao);
        configuracao.producao = LeiauteDps.NT009_DEZEMBRO_2026;   // a tela salvou
        DpsMontada depois = dps.montar(configuracao);

        assertEquals(LeiauteDps.FEVEREIRO_2026, antes.leiaute());
        assertEquals("1.01", NfseServiceImpl.versaoDoDocumento(antes.xml()));
        assertEquals(LeiauteDps.NT009_DEZEMBRO_2026, depois.leiaute());
        assertEquals("1.02", NfseServiceImpl.versaoDoDocumento(depois.xml()));
    }

    // ---------------------------------------------------------------------------------------------
    // Decisão 1 — grupo que o leiaute não comporta
    // ---------------------------------------------------------------------------------------------

    @Test
    void grupoSemSuporte_porPadraoRecusa() {
        Guardada configuracao = new Guardada();
        DpsBuilder dps = dps(EM_2026).deducaoPercentual(new BigDecimal("10.00"));

        IllegalStateException e = assertThrows(IllegalStateException.class, () -> dps.montar(configuracao));
        assertTrue(e.getMessage().contains("AJUSTE_BC como OMITIR_COM_ALERTA"), e.getMessage());
    }

    @Test
    void grupoSemSuporte_configuradoParaOmitir_saiComAlerta() throws Exception {
        Guardada configuracao = new Guardada();
        DpsBuilder dps = dps(EM_2026)
                .ibsCbs(ibsCbs().imovel(ImovelIbsCbs.de(MUNICIPIO_SP, ImovelIbsCbs.UnidadeImobiliaria.porCib("12345678"))));

        assertThrows(IllegalStateException.class, () -> dps.montar(configuracao));
        configuracao.tratamentos.put(CampoSemSuporte.IMOVEL, TratamentoSemSuporte.OMITIR_COM_ALERTA);
        DpsMontada montada = dps.montar(configuracao);

        assertFalse(montada.xml().contains("imovel"), montada.xml());
        assertEquals(List.of(CampoSemSuporte.IMOVEL), montada.alertas().stream().map(AlertaLeiaute::campo).toList());
        assertEquals(List.of(), ValidacaoXsd.erros("fevereiro-2026/DPS_v1.01.xsd", montada.xml()));
    }

    @Test
    void grupoSuportadoPeloLeiaute_naoGeraAlerta() {
        Guardada configuracao = new Guardada();
        configuracao.producao = LeiauteDps.NT009_DEZEMBRO_2026;
        DpsMontada montada = dps(EM_2026).deducaoPercentual(new BigDecimal("10.00")).montar(configuracao);

        assertTrue(montada.xml().contains("vAjusteBC"));
        assertEquals(List.of(), montada.alertas());
    }

    @Test
    void matriz_campoPorLeiaute() {
        for (CampoSemSuporte campo : CampoSemSuporte.values()) {
            assertFalse(campo.suportadoEm(LeiauteDps.FEVEREIRO_2026), campo.name());
            assertTrue(campo.suportadoEm(LeiauteDps.NT009_DEZEMBRO_2026), campo.name());
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Decisão 2 — data de vigência de regra da norma
    // ---------------------------------------------------------------------------------------------

    @Test
    void simplesSemIbsCbs_aPartirDaDataDaNorma_eRecusado() {
        Guardada configuracao = new Guardada();

        dps(EM_2026).montar(configuracao);   // antes: passa
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> dps(EM_2027).montar(configuracao));
        assertTrue(e.getMessage().contains("IBSCBS_OBRIGATORIO_SIMPLES"), e.getMessage());
        assertTrue(e.getMessage().contains("2027-01-01"), e.getMessage());
    }

    @Test
    void normaAdiada_mudaADataNaConfiguracao() {
        Guardada configuracao = new Guardada();
        DpsBuilder dps = dps(EM_2027);

        assertThrows(IllegalStateException.class, () -> dps.montar(configuracao));
        configuracao.inicios.put(RegraVigencia.IBSCBS_OBRIGATORIO_SIMPLES, LocalDate.of(2027, 7, 1));
        dps.montar(configuracao);   // a mesma DPS, agora aceita: a regra só vale em julho
    }

    @Test
    void dataNula_voltaANorma_aRegraNaoSeDesliga() {
        Guardada configuracao = new Guardada();
        configuracao.inicios.put(RegraVigencia.IBSCBS_OBRIGATORIO_SIMPLES, null);

        assertThrows(IllegalStateException.class, () -> dps(EM_2027).montar(configuracao));
    }

    @Test
    void regraDoSimples_naoAlcancaQuemInformaOGrupoNemNaoOptante() {
        Guardada configuracao = new Guardada();
        configuracao.producao = LeiauteDps.NT009_DEZEMBRO_2026;

        dps(EM_2027).ibsCbs(ibsCbs()).montar(configuracao);
        dps(EM_2027).naoOptanteSimplesNacional().montar(configuracao);
    }

    @Test
    void configuracaoDasProperties_aplicaTratamentoEData() {
        ConfiguracaoLeiaute configuracao = ConfiguracaoLeiaute.de(LeiauteDps.FEVEREIRO_2026, null,
                Map.of(CampoSemSuporte.AJUSTE_BC, TratamentoSemSuporte.OMITIR_COM_ALERTA),
                Map.of(RegraVigencia.IBSCBS_OBRIGATORIO_SIMPLES, LocalDate.of(2027, 7, 1)));

        DpsMontada montada = dps(EM_2027).deducaoPercentual(new BigDecimal("10.00")).montar(configuracao);

        assertEquals(List.of(CampoSemSuporte.AJUSTE_BC), montada.alertas().stream().map(AlertaLeiaute::campo).toList());
        assertEquals(TratamentoSemSuporte.RECUSAR, configuracao.semSuporte(CampoSemSuporte.IMOVEL));
    }

    @Test
    void build_semConfiguracao_usaADataDaNorma() {
        assertThrows(IllegalStateException.class, () -> dps(EM_2027).build());
        assertThrows(IllegalStateException.class, () -> dps(EM_2027).build(LeiauteDps.FEVEREIRO_2026));
    }
}
