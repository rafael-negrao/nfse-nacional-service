package br.com.adelfo.nfse.nacional.service.config;

import br.com.adelfo.nfse.nacional.service.DataHoraFiscal;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Propriedades de configuração do cliente NFS-e Nacional.
 * Prefixo: {@code nfse.nacional}
 *
 * <p>Exemplo em application.properties:
 * <pre>
 *   nfse.nacional.connection-timeout-ms=10000
 *   nfse.nacional.read-timeout-ms=30000
 *   nfse.nacional.atraso-emissao=60s
 * </pre>
 */
@ConfigurationProperties(prefix = "nfse.nacional")
public class NfseProperties {

    /** Timeout de conexão TCP em milissegundos (padrão: 10000). */
    private int connectionTimeoutMs = 10_000;

    /** Timeout de leitura/resposta em milissegundos (padrão: 30000). */
    private int readTimeoutMs = 30_000;

    /** Quanto a dhEmi da DPS fica atrás do relógio do servidor (padrão: 60s) — ver {@link DataHoraFiscal#ATRASO_EMISSAO_PADRAO}. */
    private Duration atrasoEmissao = DataHoraFiscal.ATRASO_EMISSAO_PADRAO;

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
}
