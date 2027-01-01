package br.com.adelfo.nfse.nacional.service;

/**
 * Bem móvel objeto de locação — um item do grupo {@code IBSCBS/bensMoveis} da DPS (NT 009/2026,
 * item 2.7). Entra por {@link IbsCbsBuilder#bemMovel(BemMovel)}.
 *
 * <p>O grupo existe <b>se e somente se</b> o {@code cTribNac} é {@code 99.04.01} (locação de bens
 * móveis): {@code E0963} o exige nesse código e {@code E0967} o proíbe nos demais. O
 * {@link DpsBuilder} confere as duas, porque é ele que conhece o código de serviço.
 *
 * <p>Regras do Anexo I 1.02 (10/12/2026) conferidas aqui: o NCM tem 8 dígitos ({@code TSNCM}) e a
 * quantidade vai de 1 a 999 ({@code E0974}, {@code TSNum3Dig}). <b>Não se confere se o NCM existe</b>
 * ({@code E0973}): a biblioteca não embute a tabela NCM, que muda por resolução da Camex.
 *
 * @param ncm        código NCM do bem ({@code cNCMBemMovel}); a pontuação ({@code 9018.90.99}) é removida
 * @param descricao  descrição do bem ({@code xNCMBemMovel}), 1 a 150 caracteres
 * @param quantidade quantidade de bens deste NCM ({@code qtdNCMBemMovel}), 1 a 999
 */
public record BemMovel(String ncm, String descricao, int quantidade) {

    public BemMovel {
        ncm = Documentos.apenasDigitos(ncm);
        if (ncm == null || !ncm.matches("[0-9]{8}")) {
            throw new IllegalArgumentException("o NCM do bem móvel tem 8 dígitos (BemMovel.ncm); recebido: " + ncm);
        }
        if (descricao == null || descricao.isBlank()) {
            throw new IllegalArgumentException("a descrição do bem móvel é obrigatória (BemMovel.descricao)");
        }
        descricao = descricao.strip();
        if (descricao.length() > 150) {
            throw new IllegalArgumentException("a descrição do bem móvel tem no máximo 150 caracteres "
                    + "(BemMovel.descricao); recebidos: " + descricao.length());
        }
        if (quantidade < 1 || quantidade > 999) {
            throw new IllegalArgumentException(
                    "a quantidade do bem móvel vai de 1 a 999 (E0974); recebida: " + quantidade);
        }
    }
}
