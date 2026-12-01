package br.com.adelfo.nfse.nacional.service;

import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * Carimbos de data e hora no formato que o {@code TSDateTimeUTC} dos XSDs oficiais aceita.
 *
 * <p>Existe para que a biblioteca produza o mesmo documento independentemente do fuso do servidor.
 * Duas armadilhas justificam cada decisão daqui, e ambas só aparecem fora de uma máquina brasileira:
 *
 * <ul>
 *   <li><b>O padrão {@code XXX} emite {@code Z} quando o offset é zero.</b> O pattern do
 *       {@code TSDateTimeUTC} exige offset numérico ({@code -03:00}, {@code +00:00}) e não
 *       comporta o {@code Z}. Num servidor em UTC, todo XML era rejeitado no schema com
 *       {@code cvc-pattern-valid ... 'TSDateTimeUTC'}. O padrão {@code xxx} sempre emite a forma
 *       numérica;
 *   <li><b>o relógio do servidor não é o relógio do fato gerador.</b> Numa VM em UTC, tudo o que
 *       acontece depois das 21h no Brasil cai no dia seguinte — e a competência da DPS, que é uma
 *       data sem fuso, iria para o mês errado na virada do mês. Por isso o fuso é fixado em
 *       {@code America/Sao_Paulo}, o horário oficial de Brasília a que o fisco se refere, em vez
 *       do fuso padrão da JVM.
 * </ul>
 *
 * <p>Também não se usa {@code ISO_OFFSET_DATE_TIME}: ele emite fração de segundos, que o pattern
 * do XSD igualmente não admite.
 */
public final class DataHoraFiscal {

    /** Horário oficial de Brasília — a referência do fisco, independentemente de onde a JVM roda. */
    public static final ZoneId FUSO_BRASILIA = ZoneId.of("America/Sao_Paulo");

    /** {@code AAAA-MM-DDThh:mm:ssTZD}, sem fração de segundos e sempre com offset numérico. */
    public static final DateTimeFormatter FORMATO =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssxxx");

    /**
     * Quanto a {@code dhEmi} da DPS fica atrás do relógio do servidor, por padrão.
     *
     * <p>A Sefin recusa com {@code E0008} ("A data de emissão da DPS não pode ser posterior à data do seu
     * processamento") quando o relógio dela está uma fração de segundo atrás do nosso e a DPS chega no mesmo segundo
     * em que foi montada — caso real da MCamas em 30/11/2026: {@code dhEmi} 13:52:55, rejeição às 13:52:55.382, com o
     * servidor sincronizado por NTP. Um minuto de folga cobre a defasagem sem mudar a data da nota.
     */
    public static final Duration ATRASO_EMISSAO_PADRAO = Duration.ofSeconds(60);

    /** Propriedade de JVM que troca o atraso sem recompilar, em ISO-8601 ({@code -Dnfse.nacional.atraso-emissao=PT30S}). */
    public static final String PROPRIEDADE_ATRASO_EMISSAO = "nfse.nacional.atraso-emissao";

    private static volatile Duration atrasoEmissao = lerAtrasoDaPropriedade();

    private DataHoraFiscal() {
    }

    private static Duration lerAtrasoDaPropriedade() {
        String valor = System.getProperty(PROPRIEDADE_ATRASO_EMISSAO);
        if (valor == null || valor.isBlank()) {
            return ATRASO_EMISSAO_PADRAO;
        }
        try {
            Duration d = Duration.parse(valor.trim());
            return d.isNegative() ? ATRASO_EMISSAO_PADRAO : d;
        } catch (RuntimeException e) {
            return ATRASO_EMISSAO_PADRAO;
        }
    }

    /** Atraso em uso na {@code dhEmi} da DPS. */
    public static Duration atrasoEmissao() {
        return atrasoEmissao;
    }

    /**
     * Troca o atraso da {@code dhEmi} (a autoconfiguração aplica {@code nfse.nacional.atraso-emissao}). Zero volta a
     * emitir com a hora exata; negativo é recusado — poria a emissão no futuro, o que a Sefin rejeita sempre.
     */
    public static void definirAtrasoEmissao(Duration atraso) {
        if (atraso == null || atraso.isNegative()) {
            throw new IllegalArgumentException("O atraso da emissão não pode ser nulo nem negativo: " + atraso);
        }
        atrasoEmissao = atraso;
    }

    /**
     * {@code dhEmi} de uma DPS emitida agora: o instante corrente menos o {@linkplain #atrasoEmissao() atraso}, sem
     * fração de segundos.
     */
    public static OffsetDateTime agoraParaEmissao() {
        return paraEmissao(agora(), atrasoEmissao);
    }

    /**
     * O recuo nunca atravessa a meia-noite: a competência da DPS é a data de hoje e não pode ser posterior à data de
     * emissão ({@code E0015}). No primeiro minuto do dia a {@code dhEmi} fica em 00:00:00 — ainda atrás do relógio.
     */
    static OffsetDateTime paraEmissao(OffsetDateTime agora, Duration atraso) {
        OffsetDateTime emBrasilia = agora.atZoneSameInstant(FUSO_BRASILIA).toOffsetDateTime();
        OffsetDateTime inicioDoDia = emBrasilia.toLocalDate().atStartOfDay(FUSO_BRASILIA).toOffsetDateTime();
        OffsetDateTime recuado = emBrasilia.minus(atraso);
        return (recuado.isBefore(inicioDoDia) ? inicioDoDia : recuado).withNano(0);
    }

    /** Instante corrente no horário de Brasília. */
    public static OffsetDateTime agora() {
        return OffsetDateTime.now(FUSO_BRASILIA);
    }

    /** Data corrente no horário de Brasília — use no lugar de {@code LocalDate.now()}. */
    public static LocalDate hoje() {
        return LocalDate.now(FUSO_BRASILIA);
    }

    /**
     * Formata para o {@code TSDateTimeUTC}, convertendo para o horário de Brasília antes.
     *
     * <p>A conversão preserva o instante e torna o texto previsível: o offset sai sempre
     * {@code -03:00}, mesmo que o chamador tenha montado o {@link OffsetDateTime} em outro fuso.
     */
    public static String formatar(OffsetDateTime instante) {
        return instante.atZoneSameInstant(FUSO_BRASILIA).format(FORMATO);
    }

    /** Carimbo do instante corrente, pronto para ir ao XML. */
    public static String agoraFormatado() {
        return agora().format(FORMATO);
    }
}
