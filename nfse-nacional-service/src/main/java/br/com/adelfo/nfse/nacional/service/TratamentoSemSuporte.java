package br.com.adelfo.nfse.nacional.service;

/** O que fazer com um grupo que o leiaute escolhido não comporta — ver {@link CampoSemSuporte}. */
public enum TratamentoSemSuporte {

    /** {@code IllegalStateException} no {@code build}: a nota não sai. */
    RECUSAR,

    /** O grupo sai do XML e a montagem devolve um {@link AlertaLeiaute}; a nota sai sem ele. */
    OMITIR_COM_ALERTA
}
