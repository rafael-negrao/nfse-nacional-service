package br.com.adelfo.nfse.nacional.service;

import br.com.adelfo.nfse.nacional.client.TipoAmbiente;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A dhEmi da DPS sai um pouco no passado: a Sefin recusa com E0008 a DPS que chega no mesmo segundo em que foi
 * montada quando o relógio dela está atrás do nosso (MCamas, nota 9, 30/11/2026). O recuo não pode trocar a data
 * — a competência é a data de hoje e não pode ser posterior à emissão (E0015).
 */
class DataHoraFiscalEmissaoTest {

    private static final ZoneOffset BRASILIA = ZoneOffset.ofHours(-3);

    @AfterEach
    void restaurarPadrao() {
        DataHoraFiscal.definirAtrasoEmissao(DataHoraFiscal.ATRASO_EMISSAO_PADRAO);
    }

    @Test
    void padrao_sessentaSegundosAtras_semFracao() {
        OffsetDateTime agora = OffsetDateTime.of(2026, 11, 30, 13, 52, 55, 382_000_000, BRASILIA);
        assertEquals(OffsetDateTime.of(2026, 11, 30, 13, 51, 55, 0, BRASILIA),
                DataHoraFiscal.paraEmissao(agora, DataHoraFiscal.ATRASO_EMISSAO_PADRAO));
    }

    @Test
    void primeiroMinutoDoDia_naoVoltaParaOntem() {
        OffsetDateTime agora = OffsetDateTime.of(2026, 12, 1, 0, 0, 25, 0, BRASILIA);
        assertEquals(OffsetDateTime.of(2026, 12, 1, 0, 0, 0, 0, BRASILIA),
                DataHoraFiscal.paraEmissao(agora, Duration.ofSeconds(60)));
    }

    @Test
    void servidorEmUtc_recuoEDataSaoDeBrasilia() {
        // 02:30 UTC de 01/12 = 23:30 de 30/11 em Brasília: o dia que vale é o de Brasília
        OffsetDateTime agoraUtc = OffsetDateTime.of(2026, 12, 1, 2, 30, 10, 0, ZoneOffset.UTC);
        OffsetDateTime dhEmi = DataHoraFiscal.paraEmissao(agoraUtc, Duration.ofSeconds(60));
        assertEquals(OffsetDateTime.of(2026, 11, 30, 23, 29, 10, 0, BRASILIA), dhEmi);
        assertEquals(LocalDate.of(2026, 11, 30), dhEmi.toLocalDate());
    }

    @Test
    void agoraParaEmissao_estaAtrasDoRelogio() {
        OffsetDateTime antes = DataHoraFiscal.agora();
        OffsetDateTime dhEmi = DataHoraFiscal.agoraParaEmissao();
        assertTrue(dhEmi.isBefore(antes) || dhEmi.toLocalTime().toSecondOfDay() == 0,
                "dhEmi deveria estar atrás do relógio: " + dhEmi + " x " + antes);
        assertEquals(0, dhEmi.getNano());
    }

    @Test
    void atrasoConfiguravel_eZeroVoltaAHoraExata() {
        OffsetDateTime agora = OffsetDateTime.of(2026, 11, 30, 10, 0, 0, 0, BRASILIA);
        DataHoraFiscal.definirAtrasoEmissao(Duration.ofSeconds(5));
        assertEquals(Duration.ofSeconds(5), DataHoraFiscal.atrasoEmissao());
        assertEquals(agora.minusSeconds(5), DataHoraFiscal.paraEmissao(agora, DataHoraFiscal.atrasoEmissao()));
        assertEquals(agora, DataHoraFiscal.paraEmissao(agora, Duration.ZERO));
    }

    @Test
    void atrasoNegativoOuNulo_recusado() {
        assertThrows(IllegalArgumentException.class, () -> DataHoraFiscal.definirAtrasoEmissao(Duration.ofSeconds(-1)));
        assertThrows(IllegalArgumentException.class, () -> DataHoraFiscal.definirAtrasoEmissao(null));
    }

    @Test
    void dpsSemDataInformada_saiComDhEmiNoPassado() {
        OffsetDateTime antes = DataHoraFiscal.agora();
        DpsBuilder dps = DpsBuilder.novo()
                .ambiente(TipoAmbiente.PRODUCAO_RESTRITA)
                .identificacao("1", "1", DataHoraFiscal.hoje());
        OffsetDateTime dhEmi = dps.dataHoraEmissao();
        assertTrue(!dhEmi.isAfter(antes.minusSeconds(59)) || dhEmi.toLocalTime().toSecondOfDay() == 0,
                "a DPS deveria nascer ~60 s no passado: " + dhEmi + " x " + antes);
    }

    @Test
    void dataInformada_naoERecuada() {
        OffsetDateTime retroativa = OffsetDateTime.of(2026, 11, 28, 15, 0, 0, 0, BRASILIA);
        DpsBuilder dps = DpsBuilder.novo().dataHoraEmissao(retroativa);
        assertEquals(retroativa, dps.dataHoraEmissao());
    }
}
