package br.com.adelfo.nfse.nacional.service;

import br.com.adelfo.nfse.nacional.client.TipoAmbiente;

import java.time.LocalDate;

/**
 * Qual leiaute ({@link LeiauteDps}) a aplicação usa em cada ambiente — a decisão que sai do código
 * da biblioteca e passa a quem configura a aplicação.
 *
 * <p>Por quê: o governo publica o leiaute em releases, adia datas com frequência e, em 08/12/2026,
 * abriu uma rota nova em produção em vez de trocar o leiaute da antiga. Enquanto a escolha era uma
 * data no código, cada mudança exigia versão nova da biblioteca; e a data de 01/12/2026 que estava
 * lá deu {@code E1235} em produção.
 *
 * <p>A fachada consulta a configuração <b>a cada operação</b>, então uma implementação que leia de
 * banco ou de uma tela de administração troca o leiaute sem reiniciar. Exponha um {@code @Bean}
 * desta interface para isso; sem ele, a autoconfiguration usa as propriedades
 * {@code nfse.nacional.leiaute-producao} e {@code nfse.nacional.leiaute-producao-restrita}.
 *
 * <pre>
 * LeiauteDps leiaute = configuracao.leiaute(ambiente);
 * nfse.emitir(new EmissaoRequest(ambiente, dps.build(leiaute)));
 * </pre>
 */
@FunctionalInterface
public interface ConfiguracaoLeiaute {

    /**
     * Leiaute a usar no ambiente.
     *
     * @throws IllegalStateException se o ambiente não foi configurado e não tem padrão
     */
    LeiauteDps leiaute(TipoAmbiente ambiente);

    /**
     * Configuração explícita, conferida na criação: um leiaute que nenhuma rota do ambiente aceita é
     * recusado aqui, e não pela Sefin.
     *
     * <p><b>Produção não tem padrão</b>: sem leiaute informado, toda operação de produção falha com
     * a instrução de como configurar. O padrão silencioso é o que dava errado — quando o governo
     * mudava, a biblioteca seguia mandando o leiaute antigo. Produção restrita, que é ambiente de
     * teste, usa o {@link LeiauteDps#maisRecente()} quando não informada.
     *
     * @param producao         leiaute de produção; {@code null} = exige configuração
     * @param producaoRestrita leiaute de produção restrita; {@code null} = o mais recente
     */
    static ConfiguracaoLeiaute de(LeiauteDps producao, LeiauteDps producaoRestrita) {
        conferir(producao, TipoAmbiente.PRODUCAO);
        conferir(producaoRestrita, TipoAmbiente.PRODUCAO_RESTRITA);
        return ambiente -> {
            if (ambiente == TipoAmbiente.PRODUCAO) {
                if (producao == null) {
                    throw new IllegalStateException("leiaute de produção não configurado: informe"
                            + " nfse.nacional.leiaute-producao (FEVEREIRO_2026 vai para /SefinNacional,"
                            + " NT009_DEZEMBRO_2026 para /v2) ou exponha um @Bean ConfiguracaoLeiaute");
                }
                return producao;
            }
            return producaoRestrita != null ? producaoRestrita : LeiauteDps.maisRecente();
        };
    }

    /**
     * O padrão da biblioteca, sem exigir nada — {@link LeiauteDps#vigente}: fevereiro em produção, o
     * mais recente em produção restrita. É o que usa quem instancia {@code NfseServiceImpl} sem
     * Spring.
     */
    static ConfiguracaoLeiaute padrao() {
        return ambiente -> LeiauteDps.vigente(ambiente, LocalDate.now());
    }

    private static void conferir(LeiauteDps leiaute, TipoAmbiente ambiente) {
        if (leiaute != null && !leiaute.aceitoEm(ambiente)) {
            throw new IllegalArgumentException("o leiaute " + leiaute + " (versão " + leiaute.versao()
                    + ") não é aceito em " + ambiente + ", que aceita as versões "
                    + ambiente.versoesAceitas());
        }
    }
}
