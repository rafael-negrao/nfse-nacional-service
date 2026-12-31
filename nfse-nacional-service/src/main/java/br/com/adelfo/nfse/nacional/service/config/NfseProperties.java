package br.com.adelfo.nfse.nacional.service.config;

import br.com.adelfo.nfse.nacional.service.DataHoraFiscal;
import br.com.adelfo.nfse.nacional.service.CampoSemSuporte;
import br.com.adelfo.nfse.nacional.service.LeiauteDps;
import br.com.adelfo.nfse.nacional.service.RegraVigencia;
import br.com.adelfo.nfse.nacional.service.TratamentoSemSuporte;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.Map;

/**
 * Propriedades de configuração do cliente NFS-e Nacional.
 * Prefixo: {@code nfse.nacional}
 *
 * <p>Exemplo em application.properties:
 * <pre>
 *   nfse.nacional.connection-timeout-ms=10000
 *   nfse.nacional.read-timeout-ms=30000
 *   nfse.nacional.atraso-emissao=60s
 *   nfse.nacional.leiaute-producao=FEVEREIRO_2026
 *   nfse.nacional.leiaute-producao-restrita=NT009_DEZEMBRO_2026
 *   nfse.nacional.sem-suporte.IMOVEL=OMITIR_COM_ALERTA
 *   nfse.nacional.vigencia.IBSCBS_OBRIGATORIO_SIMPLES=2027-07-01
 * </pre>
 *
 * <p>Properties só mudam com restart. Para trocar em tempo de execução, exponha um
 * {@code @Bean ConfiguracaoLeiaute} que leia de onde a aplicação guarda a escolha.
 */
@ConfigurationProperties(prefix = "nfse.nacional")
public class NfseProperties {

    /** Timeout de conexão TCP em milissegundos (padrão: 10000). */
    private int connectionTimeoutMs = 10_000;

    /** Timeout de leitura/resposta em milissegundos (padrão: 30000). */
    private int readTimeoutMs = 30_000;

    /** Quanto a dhEmi da DPS fica atrás do relógio do servidor (padrão: 60s) — ver {@link DataHoraFiscal#ATRASO_EMISSAO_PADRAO}. */
    private Duration atrasoEmissao = DataHoraFiscal.ATRASO_EMISSAO_PADRAO;

    /**
     * Leiaute de produção. <b>Sem padrão</b>: sem ele, toda operação em produção falha com a
     * instrução de configurar — ver {@link br.com.adelfo.nfse.nacional.service.ConfiguracaoLeiaute#de}.
     */
    private LeiauteDps leiauteProducao;

    /** Leiaute de produção restrita (padrão: {@link LeiauteDps#maisRecente()}). */
    private LeiauteDps leiauteProducaoRestrita;

    /** Tratamento por grupo sem suporte no leiaute (padrão: o de cada {@link CampoSemSuporte}). */
    private Map<CampoSemSuporte, TratamentoSemSuporte> semSuporte = new EnumMap<>(CampoSemSuporte.class);

    /** Início de vigência por regra (padrão: a data da norma de cada {@link RegraVigencia}). */
    private Map<RegraVigencia, LocalDate> vigencia = new EnumMap<>(RegraVigencia.class);

    public int getConnectionTimeoutMs() {
        return connectionTimeoutMs;
    }

    public void setConnectionTimeoutMs(int connectionTimeoutMs) {
        this.connectionTimeoutMs = connectionTimeoutMs;
    }

    public int getReadTimeoutMs() {
        return readTimeoutMs;
    }

    public void setReadTimeoutMs(int readTimeoutMs) {
        this.readTimeoutMs = readTimeoutMs;
    }

    public Duration getAtrasoEmissao() {
        return atrasoEmissao;
    }

    public void setAtrasoEmissao(Duration atrasoEmissao) {
        this.atrasoEmissao = atrasoEmissao;
    }

    public LeiauteDps getLeiauteProducao() {
        return leiauteProducao;
    }

    public void setLeiauteProducao(LeiauteDps leiauteProducao) {
        this.leiauteProducao = leiauteProducao;
    }

    public LeiauteDps getLeiauteProducaoRestrita() {
        return leiauteProducaoRestrita;
    }

    public void setLeiauteProducaoRestrita(LeiauteDps leiauteProducaoRestrita) {
        this.leiauteProducaoRestrita = leiauteProducaoRestrita;
    }

    public Map<CampoSemSuporte, TratamentoSemSuporte> getSemSuporte() {
        return semSuporte;
    }

    public void setSemSuporte(Map<CampoSemSuporte, TratamentoSemSuporte> semSuporte) {
        this.semSuporte = semSuporte;
    }

    public Map<RegraVigencia, LocalDate> getVigencia() {
        return vigencia;
    }

    public void setVigencia(Map<RegraVigencia, LocalDate> vigencia) {
        this.vigencia = vigencia;
    }
}
