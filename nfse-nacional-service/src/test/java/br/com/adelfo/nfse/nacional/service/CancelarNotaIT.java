package br.com.adelfo.nfse.nacional.service;

import br.com.adelfo.nfse.nacional.client.CertificadoDigital;
import br.com.adelfo.nfse.nacional.client.NfseHttpClient;
import br.com.adelfo.nfse.nacional.client.TipoAmbiente;
import br.com.adelfo.nfse.nacional.service.dto.request.CancelamentoRequest;
import br.com.adelfo.nfse.nacional.service.dto.response.CancelamentoResponse;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Cancela uma nota pela chave — para a que um IT emitiu e não conseguiu cancelar (o
 * {@code ComahoEmiteParaMcamasIT} imprime "NOTA EMITIDA E NÃO CANCELADA" com a chave).
 *
 * <pre>
 * mvn test -pl nfse-nacional-service -DfailIfNoTests=false -Dsurefire.failIfNoSpecifiedTests=false \
 *     -Dtest=CancelarNotaIT -Dnfse.chave=&lt;chave&gt; -Dnfse.prestador=comaho
 * </pre>
 *
 * Em produção só roda com {@code -Dnfse.producao.cancelar=sim}. O leiaute do pedido é o padrão da
 * biblioteca ({@link ConfiguracaoLeiaute#padrao()}), salvo {@code -Dnfse.leiaute=<LeiauteDps>}.
 */
class CancelarNotaIT {

    private static final String MOTIVO_OUTROS = "9";
    private static final String JUSTIFICATIVA = "Nota de teste da biblioteca nfse-nacional, emitida sem prestação de serviço";

    @Test
    void cancelar() throws Exception {
        String chave = System.getProperty("nfse.chave");
        assumeTrue(chave != null && !chave.isBlank(), "informe -Dnfse.chave");
        TipoAmbiente ambiente = CertificadoDeTeste.ambiente();
        assumeTrue(ambiente != TipoAmbiente.PRODUCAO || "sim".equals(System.getProperty("nfse.producao.cancelar")),
                "em produção, confirme com -Dnfse.producao.cancelar=sim");

        CertificadoDigital certificado = CertificadoDeTeste.carregarDaEmpresa(ambiente,
                System.getProperty("nfse.prestador", "comaho"));
        String leiaute = System.getProperty("nfse.leiaute");
        ConfiguracaoLeiaute configuracao = leiaute == null
                ? ConfiguracaoLeiaute.padrao()
                : amb -> LeiauteDps.valueOf(leiaute);
        NfseServiceImpl service = new NfseServiceImpl(certificado,
                new NfseHttpClient(certificado, Duration.ofSeconds(15), Duration.ofSeconds(60)), configuracao);

        System.out.println("[cancelar] " + ambiente + " · " + configuracao.leiaute(ambiente) + " · " + chave);
        CancelamentoResponse resposta = service.cancelar(
                CancelamentoRequest.de(ambiente, chave, MOTIVO_OUTROS, JUSTIFICATIVA));
        assertNotNull(resposta.xmlEvento());
        System.out.println(resposta.xmlEvento());
    }
}
