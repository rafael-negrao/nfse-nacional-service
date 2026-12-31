package br.com.adelfo.nfse.nacional.service;

/**
 * Grupo que saiu da DPS porque o leiaute escolhido não o comporta e a aplicação configurou
 * {@link TratamentoSemSuporte#OMITIR_COM_ALERTA}. Registre-o junto da nota: o documento fiscal não
 * declara o que foi omitido.
 */
public record AlertaLeiaute(CampoSemSuporte campo, LeiauteDps leiaute, String mensagem) {
}
