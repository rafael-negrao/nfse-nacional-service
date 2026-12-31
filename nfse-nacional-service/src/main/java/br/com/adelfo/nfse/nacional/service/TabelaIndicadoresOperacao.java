package br.com.adelfo.nfse.nacional.service;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;

/**
 * Indicadores de operação do IBS/CBS — o domínio de {@code cIndOp}, código de 6 dígitos. Cada um
 * combina a característica do fornecimento com o local que precisa ser identificado no DF-e — é o
 * indicador que diz, por exemplo, se o local relevante é o do imóvel, o do adquirente ou o do
 * destinatário.
 *
 * <p><b>A tabela depende do leiaute</b>, e as duas não se contêm uma na outra:
 *
 * <ul>
 *   <li>{@link LeiauteDps#FEVEREIRO_2026} (1.01): 26 códigos de
 *       {@code ANEXO_C-INDOP_IBSCBS-SNNFSe-v1.01-20260122};</li>
 *   <li>NT 009 (1.02): 29 códigos de {@code AnexoVII-IndOp_IBSCBS_v1.03.00-NT009} (01/10/2026), os
 *       marcados {@code indNFSe} ou {@code indNFSe Via}. Entram os de bem móvel material
 *       ({@code 0101xx} — a locação de bens móveis, art. 3º §3º da LC 214), {@code 020102},
 *       {@code 020202} e {@code 020401} (BICE); saem {@code 030103}, {@code 030104}, {@code 050103} e
 *       {@code 050104}.</li>
 * </ul>
 *
 * <p><b>O mesmo código mudou de sentido</b>: {@code 050102} era "endereço do adquirente" e passou a
 * "local da prestação diverso do estabelecimento do fornecedor". Escolha o código pelo leiaute em que
 * a nota sai.
 *
 * <p>A fonte da 1.02 é o Anexo VII porque é para lá que a regra {@code E0901} do Anexo I 1.02 aponta
 * ("conforme atualizações das tabelas referentes a cIndOp" da pasta RTC). A aba
 * {@code CÓDIGO_INDICADOR_OPERAÇÃO_IBS} do próprio Anexo I 1.02 diverge em dois códigos — marca
 * {@code 050201} como fora e não lista {@code 020102} —; aqui prevalece o Anexo VII. O {@code 080101}
 * o Anexo VII marca só para a NFS-e Via e o Anexo I mantém: fica, para não barrar no cliente o que a
 * Sefin pode aceitar.
 *
 * <p>{@code E0901} rejeita código fora da tabela. O {@link IbsCbsBuilder} recusa o que não consta em
 * nenhuma das duas; o {@link DpsBuilder}, ao montar, o que não consta na do leiaute escolhido.
 */
public final class TabelaIndicadoresOperacao {

    /** Versão do anexo do leiaute mais recente. */
    public static final String VERSAO_ANEXO = "Anexo VII IndOp IBS/CBS v1.03.00 (NT 009, 20261001)";

    private static final String VERSAO_ANEXO_FEVEREIRO_2026 = "ANEXO_C v1.01 (20260122)";

    private static final Map<String, IndicadorOperacao> FEVEREIRO_2026 = TabelaTsv.carregar(
            "/tabelas/indicadores-operacao-ibscbs-v1.01.tsv",
            c -> c[0],
            c -> new IndicadorOperacao(c[0], c[1], c[2]));

    private static final Map<String, IndicadorOperacao> NT009 = TabelaTsv.carregar(
            "/tabelas/indicadores-operacao-ibscbs-anexo-vii-v1.03.00.tsv",
            c -> c[0],
            c -> new IndicadorOperacao(c[0], c[1], c[2]));

    private TabelaIndicadoresOperacao() {
    }

    /** {@code true} se o código consta na tabela do leiaute mais recente. */
    public static boolean existe(String cIndOp) {
        return existe(cIndOp, LeiauteDps.maisRecente());
    }

    /** {@code true} se o código consta na tabela que vale para o leiaute. */
    public static boolean existe(String cIndOp, LeiauteDps leiaute) {
        return tabela(leiaute).containsKey(cIndOp);
    }

    /** {@code true} se o código consta em alguma das tabelas — serve para recusar o que nunca existiu. */
    static boolean existeEmAlgumLeiaute(String cIndOp) {
        return FEVEREIRO_2026.containsKey(cIndOp) || NT009.containsKey(cIndOp);
    }

    /** Indicador na tabela do leiaute mais recente. */
    public static Optional<IndicadorOperacao> buscar(String cIndOp) {
        return buscar(cIndOp, LeiauteDps.maisRecente());
    }

    public static Optional<IndicadorOperacao> buscar(String cIndOp, LeiauteDps leiaute) {
        return Optional.ofNullable(tabela(leiaute).get(cIndOp));
    }

    /** Tabela do leiaute mais recente. */
    public static Collection<IndicadorOperacao> todos() {
        return todos(LeiauteDps.maisRecente());
    }

    public static Collection<IndicadorOperacao> todos(LeiauteDps leiaute) {
        return tabela(leiaute).values();
    }

    /** Anexo de onde saiu a tabela do leiaute — para citar na mensagem de erro. */
    public static String versaoAnexo(LeiauteDps leiaute) {
        return leiaute == LeiauteDps.FEVEREIRO_2026 ? VERSAO_ANEXO_FEVEREIRO_2026 : VERSAO_ANEXO;
    }

    private static Map<String, IndicadorOperacao> tabela(LeiauteDps leiaute) {
        if (leiaute == null) throw new IllegalArgumentException("leiaute é obrigatório");
        return leiaute == LeiauteDps.FEVEREIRO_2026 ? FEVEREIRO_2026 : NT009;
    }

    /**
     * @param codigo           {@code cIndOp} de 6 dígitos
     * @param caracteristica   característica do fornecimento (na 1.02, "tipo de operação — característica")
     * @param localAIdentificar local que o DF-e precisa identificar para esta operação
     */
    public record IndicadorOperacao(String codigo, String caracteristica, String localAIdentificar) {
    }
}
