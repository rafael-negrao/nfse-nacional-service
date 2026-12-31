package br.com.adelfo.nfse.nacional.service;

import java.time.LocalDate;

/**
 * Regras da norma que passam a valer numa data, conferidas pelo {@link DpsBuilder} contra a
 * competência da DPS ({@code dCompet}). Cada uma traz a data da norma como padrão; a aplicação pode
 * trocar a data — o governo adia com frequência —, mas não desligar a regra:
 * {@link ConfiguracaoLeiaute#inicioVigencia(RegraVigencia)}.
 */
public enum RegraVigencia {

    /**
     * Optante do Simples Nacional (MEI ou ME/EPP) informa o grupo {@code IBSCBS} na DPS. Anexo I 1.02
     * (10/12/2026), aba {@code LEIAUTE DPS_NFS-e 1.02}, linha 366: "Para optantes dos Simples
     * Nacional, os grupos IBSCBS só serão obrigatórios a partir de 2027".
     */
    IBSCBS_OBRIGATORIO_SIMPLES(LocalDate.of(2027, 1, 1),
            "grupo IBS/CBS obrigatório para optante do Simples Nacional",
            "Anexo I 1.02, LEIAUTE DPS_NFS-e, linha 366");

    private final LocalDate dataDaNorma;
    private final String descricao;
    private final String fonte;

    RegraVigencia(LocalDate dataDaNorma, String descricao, String fonte) {
        this.dataDaNorma = dataDaNorma;
        this.descricao = descricao;
        this.fonte = fonte;
    }

    /** Início de vigência segundo a norma — o padrão quando a aplicação não configura. */
    public LocalDate dataDaNorma() {
        return dataDaNorma;
    }

    public String descricao() {
        return descricao;
    }

    /** Onde a regra está escrita. */
    public String fonte() {
        return fonte;
    }
}
