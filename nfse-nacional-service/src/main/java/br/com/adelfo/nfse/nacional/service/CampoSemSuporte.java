package br.com.adelfo.nfse.nacional.service;

import java.util.EnumSet;
import java.util.Set;

/**
 * Grupos que o {@link DpsBuilder} sabe montar e que algum leiaute do catálogo não tem — a matriz
 * campo × release. O que a biblioteca faz com cada um, quando o leiaute escolhido não o comporta, é
 * decisão da aplicação: {@link ConfiguracaoLeiaute#semSuporte(CampoSemSuporte)}.
 *
 * <p>O padrão de cada campo é {@link TratamentoSemSuporte#RECUSAR}: todos os de hoje mudam o valor
 * do imposto ou a operação declarada se forem tirados em silêncio — sem o {@code vAjusteBC}, por
 * exemplo, a Sefin calcula o ISSQN sobre a base cheia. Os campos que vierem da release 4 da NT 009
 * ({@code cAtvSN}, {@code regApIBSCBSSN}) entram aqui com padrão {@link TratamentoSemSuporte#OMITIR_COM_ALERTA}.
 */
public enum CampoSemSuporte {

    AJUSTE_BC("vAjusteBC", "ajuste de base de cálculo (dedução do ISSQN, reembolso do IBS/CBS)",
            EnumSet.of(LeiauteDps.FEVEREIRO_2026)),

    IMOVEL("IBSCBS/imovel", "imóvel do IBS/CBS (refeito pela NT 009)",
            EnumSet.of(LeiauteDps.FEVEREIRO_2026)),

    BENS_MOVEIS("IBSCBS/bensMoveis", "bens móveis do IBS/CBS (locação, NT 009 item 2.7)",
            EnumSet.of(LeiauteDps.FEVEREIRO_2026)),

    CONDOMINIOS("IBSCBS/condominios", "cobrança de condomínio do IBS/CBS",
            EnumSet.of(LeiauteDps.FEVEREIRO_2026)),

    DESTINATARIO_SEM_IBSCBS("dest", "destinatário distinto do tomador sem o grupo IBS/CBS",
            EnumSet.of(LeiauteDps.FEVEREIRO_2026));

    private final String grupo;
    private final String descricao;
    private final Set<LeiauteDps> ausenteEm;

    CampoSemSuporte(String grupo, String descricao, Set<LeiauteDps> ausenteEm) {
        this.grupo = grupo;
        this.descricao = descricao;
        this.ausenteEm = ausenteEm;
    }

    /** Caminho do grupo na DPS, a partir da {@code infDPS}. */
    public String grupo() {
        return grupo;
    }

    public String descricao() {
        return descricao;
    }

    /** {@code true} se o leiaute comporta o grupo. */
    public boolean suportadoEm(LeiauteDps leiaute) {
        return !ausenteEm.contains(leiaute);
    }

    /** O que a biblioteca faz quando a aplicação não configura. */
    public TratamentoSemSuporte padrao() {
        return TratamentoSemSuporte.RECUSAR;
    }
}
