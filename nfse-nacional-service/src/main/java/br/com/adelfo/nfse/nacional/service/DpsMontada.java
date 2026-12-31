package br.com.adelfo.nfse.nacional.service;

import java.util.List;

/**
 * Resultado de {@link DpsBuilder#montar(ConfiguracaoLeiaute)}: o XML não assinado, o leiaute em que
 * saiu — guarde-o com a nota, é a rota de cancelamento e consulta dela — e os grupos omitidos.
 */
public record DpsMontada(String xml, LeiauteDps leiaute, List<AlertaLeiaute> alertas) {

    public DpsMontada {
        alertas = List.copyOf(alertas);
    }
}
