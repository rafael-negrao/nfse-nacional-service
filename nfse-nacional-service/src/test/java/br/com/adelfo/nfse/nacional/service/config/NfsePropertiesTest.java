package br.com.adelfo.nfse.nacional.service.config;

import br.com.adelfo.nfse.nacional.service.CampoSemSuporte;
import br.com.adelfo.nfse.nacional.service.LeiauteDps;
import br.com.adelfo.nfse.nacional.service.RegraVigencia;
import br.com.adelfo.nfse.nacional.service.TratamentoSemSuporte;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

import java.time.LocalDate;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** As properties do leiaute chegam tipadas — enum nas chaves dos mapas, data ISO no valor. */
class NfsePropertiesTest {

    @Test
    void leiauteTratamentoEVigencia_saoLidosDasProperties() {
        Map<String, String> arquivo = Map.of(
                "nfse.nacional.leiaute-producao", "FEVEREIRO_2026",
                "nfse.nacional.leiaute-producao-restrita", "NT009_DEZEMBRO_2026",
                "nfse.nacional.sem-suporte.IMOVEL", "OMITIR_COM_ALERTA",
                "nfse.nacional.vigencia.IBSCBS_OBRIGATORIO_SIMPLES", "2027-07-01");

        NfseProperties p = new Binder(new MapConfigurationPropertySource(arquivo))
                .bind("nfse.nacional", NfseProperties.class).get();

        assertEquals(LeiauteDps.FEVEREIRO_2026, p.getLeiauteProducao());
        assertEquals(LeiauteDps.NT009_DEZEMBRO_2026, p.getLeiauteProducaoRestrita());
        assertEquals(TratamentoSemSuporte.OMITIR_COM_ALERTA, p.getSemSuporte().get(CampoSemSuporte.IMOVEL));
        assertEquals(LocalDate.of(2027, 7, 1), p.getVigencia().get(RegraVigencia.IBSCBS_OBRIGATORIO_SIMPLES));
    }
}
