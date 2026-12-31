package br.com.adelfo.nfse.nacional.service;

import br.com.adelfo.nfse.nacional.client.TipoAmbiente;

import java.time.LocalDate;

/**
 * Leiaute em que a DPS é gerada — escolhido em {@link DpsBuilder#build(LeiauteDps)}.
 *
 * <p><b>Os dois pacotes se chamam {@code v1.01}</b>, e a DPS declara {@code versao="1.01"} nos dois:
 * o número não distingue um do outro. O que distingue é a posição de elementos, e a Sefin recusa o
 * leiaute errado com {@code E1235}.
 *
 * <p><b>Produção não trocou de leiaute na mesma rota.</b> A biblioteca supunha que, em 01/12/2026,
 * {@code /SefinNacional} passaria a exigir a NT 009. Não passou: desde 08/12/2026 produção tem duas
 * rotas ao mesmo tempo — {@code /SefinNacional}, que segue aceitando só a 1.01 de fevereiro, e
 * {@code /v2}, com a NT 009 já na versão 1.02 (pacote de 08/12, diferente do de 20/10 compilado
 * aqui). A data de desligar a 1.01 virá "em nova NT". A biblioteca só conhece {@code /SefinNacional}
 * ({@code TipoAmbiente}), então em produção o leiaute certo é {@link #FEVEREIRO_2026}.
 */
public enum LeiauteDps {

    /**
     * Pacote {@code NFSe-ESQUEMAS_XSD-v1.01-20260209} (NT 004 v2.0) — o que {@code /SefinNacional}
     * aceita em produção, sem data de desligamento anunciada. Gerado por conversão da DPS da NT 009;
     * o que não tem equivalente é recusado no {@code build}. Ver {@code ConversorLeiauteFevereiro2026}.
     */
    FEVEREIRO_2026,

    /**
     * Pacote {@code NFSe-ESQUEMAS_XSD-PRODREST-v1.01-20261020} (NT 009/2026, release 1) — o compilado
     * pelo JAXB. Validado em produção restrita até 04/11/2026; desde então a produção restrita recebeu
     * as releases 2 e 3 da NT 009, e este pacote pode já não passar lá. <b>Não serve para produção</b>:
     * {@code /SefinNacional} recusa com {@code E1235} (MCamas, 01 e 03/12/2026).
     */
    NT009_OUTUBRO_2026;

    /**
     * Data em que a biblioteca supunha que produção passaria à NT 009 — não aconteceu. Ver a
     * documentação da classe. {@link #vigente} não a usa mais.
     *
     * @deprecated produção seguiu no leiaute de fevereiro na rota {@code /SefinNacional}; a NT 009
     *             foi para outra rota. Mantida só por compatibilidade; sai na próxima versão MAJOR.
     */
    @Deprecated(since = "1.1.1", forRemoval = true)
    public static final LocalDate INICIO_NT009_EM_PRODUCAO = LocalDate.of(2026, 12, 1);

    /**
     * Leiaute que a rota usada pela biblioteca aceita no ambiente: {@link #FEVEREIRO_2026} em
     * produção, em qualquer data, e {@link #NT009_OUTUBRO_2026} em produção restrita.
     *
     * <p>Até a 1.1.0, produção trocava para a NT 009 em 01/12/2026 — e o {@code POST} ia para a rota
     * que só aceita fevereiro, com {@code E1235}. A {@code data} segue na assinatura por
     * compatibilidade e para quando a 1.01 tiver data de desligamento.
     */
    public static LeiauteDps vigente(TipoAmbiente ambiente, LocalDate data) {
        if (ambiente == null) throw new IllegalArgumentException("ambiente é obrigatório");
        if (data == null) throw new IllegalArgumentException("data é obrigatória");
        return ambiente == TipoAmbiente.PRODUCAO ? FEVEREIRO_2026 : NT009_OUTUBRO_2026;
    }
}
