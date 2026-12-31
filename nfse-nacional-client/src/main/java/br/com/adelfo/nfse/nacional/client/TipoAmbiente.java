package br.com.adelfo.nfse.nacional.client;

import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Ambientes do Sistema Nacional NFS-e.
 *
 * <p>Carrega tanto o código {@code tpAmb} usado dentro do XML (DPS / evento) quanto as URLs base
 * das duas APIs distintas do sistema:
 * <ul>
 *   <li><b>Sefin Nacional</b> — emissão, consulta e eventos (o que esta biblioteca consome);</li>
 *   <li><b>ADN</b> (Ambiente de Dados Nacional) — distribuição/compartilhamento de DF-e e DANFSE.</li>
 * </ul>
 *
 * <p><b>A rota da Sefin depende da versão do leiaute.</b> Desde 08/12/2026 produção tem duas ao
 * mesmo tempo: {@code /SefinNacional}, que só aceita a 1.01 (NT 004, leiaute de fevereiro/2026), e
 * {@code /v2}, que aceita a 1.02 (NT 009). Mandar a versão para a rota errada volta {@code E1235}.
 * Produção restrita tem uma rota só, e ela já está na 1.02. Por isso a URL sai de
 * {@link #getUrlSefinNacional(String)}, com a versão que o documento declara.
 *
 * <p>Manter as URLs aqui evita que endpoint fique espalhado pelo código — o mesmo padrão adotado
 * em {@code nfe-sefaz-sp}.
 */
public enum TipoAmbiente {

    /** tpAmb=1 — produção. */
    PRODUCAO("1",
            "https://sefin.nfse.gov.br/SefinNacional",
            Map.of(VersaoLeiaute.V1_01, "https://sefin.nfse.gov.br/SefinNacional",
                    VersaoLeiaute.V1_02, "https://sefin.nfse.gov.br/v2"),
            "https://adn.nfse.gov.br"),

    /** tpAmb=2 — produção restrita (equivalente à homologação da NF-e). */
    PRODUCAO_RESTRITA("2",
            "https://sefin.producaorestrita.nfse.gov.br/API/SefinNacional",
            Map.of(VersaoLeiaute.V1_02, "https://sefin.producaorestrita.nfse.gov.br/API/SefinNacional"),
            "https://adn.producaorestrita.nfse.gov.br");

    private final String codigo;
    private final String urlSefinNacional;
    private final Map<String, String> urlSefinPorVersao;
    private final String urlAdn;

    TipoAmbiente(String codigo, String urlSefinNacional, Map<String, String> urlSefinPorVersao, String urlAdn) {
        this.codigo = codigo;
        this.urlSefinNacional = urlSefinNacional;
        this.urlSefinPorVersao = urlSefinPorVersao;
        this.urlAdn = urlAdn;
    }

    /** Valor do campo {@code tpAmb} no XML da DPS e do evento. */
    public String getCodigo() {
        return codigo;
    }

    /**
     * URL base da rota original da Sefin Nacional ({@code /SefinNacional}), sem barra final. Em
     * produção ela só aceita a versão 1.01 — para emitir e registrar evento use
     * {@link #getUrlSefinNacional(String)}.
     */
    public String getUrlSefinNacional() {
        return urlSefinNacional;
    }

    /**
     * URL base da Sefin Nacional que aceita a versão de leiaute informada, sem barra final.
     *
     * @param versaoLeiaute o atributo {@code versao} do documento — {@code "1.01"} ou {@code "1.02"}
     * @throws IllegalArgumentException se o ambiente não tem rota para essa versão
     */
    public String getUrlSefinNacional(String versaoLeiaute) {
        String url = urlSefinPorVersao.get(versaoLeiaute);
        if (url == null) {
            throw new IllegalArgumentException(this + " não tem rota da Sefin para o leiaute versão "
                    + versaoLeiaute + "; aceita " + versoesAceitas());
        }
        return url;
    }

    /** Versões de leiaute que alguma rota da Sefin deste ambiente aceita. */
    public Set<String> versoesAceitas() {
        return new TreeSet<>(urlSefinPorVersao.keySet());
    }

    /** URL base da API do ADN, sem barra final. */
    public String getUrlAdn() {
        return urlAdn;
    }

    /** Os valores do {@code TVerNFSe} que as rotas conhecem. */
    private static final class VersaoLeiaute {
        static final String V1_01 = "1.01";
        static final String V1_02 = "1.02";
    }
}
