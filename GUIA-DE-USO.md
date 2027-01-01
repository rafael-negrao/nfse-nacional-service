# Guia de uso — biblioteca `nfse-nacional`

Guia completo para **consumir** esta biblioteca a partir de outro projeto (por exemplo, o
`cms-root`). Foi escrito para ser lido por um desenvolvedor ou por um assistente de código que
não conhece este repositório: tudo o que é preciso para emitir, consultar, cancelar e imprimir
NFS-e está aqui, inclusive as armadilhas já pagas contra o ambiente real.

> **Para o assistente do projeto consumidor:** leia este arquivo inteiro antes de escrever código
> que use a biblioteca. As seções 4 (conceitos), 7 (emissão), 9 (tributação), 15 (impressão),
> 16 (erros) e 17 (tabelas de domínio) evitam os enganos mais caros. Em caso de dúvida sobre uma
> regra fiscal, o `CLAUDE.md` deste repositório tem o histórico
> de cada decisão; os XSDs e anexos oficiais estão em `doc/`.

Estado em **27/10/2026**.

---

## Sumário

1. [O que a biblioteca faz](#1-o-que-a-biblioteca-faz)
2. [O que funciona hoje, e onde](#2-o-que-funciona-hoje-e-onde)
3. [Instalação](#3-instalação)
4. [Conceitos que você precisa saber antes de codar](#4-conceitos-que-você-precisa-saber-antes-de-codar)
5. [Configuração — o certificado](#5-configuração--o-certificado)
6. [Uso sem Spring](#6-uso-sem-spring)
7. [Emitir uma NFS-e](#7-emitir-uma-nfs-e)
8. [Referência do `DpsBuilder`](#8-referência-do-dpsbuilder)
9. [Tributação — como escolher os parâmetros](#9-tributação--como-escolher-os-parâmetros)
10. [IBS/CBS, ajuste de base de cálculo e imóveis](#10-ibscbs-ajuste-de-base-de-cálculo-e-imóveis)
11. [Consultar](#11-consultar)
12. [Cancelar e substituir](#12-cancelar-e-substituir)
13. [Manifestar](#13-manifestar)
14. [Parâmetros municipais](#14-parâmetros-municipais)
15. [Imprimir — DANFSe](#15-imprimir--danfse)
16. [Erros](#16-erros)
17. [Tabelas de domínio e utilitários](#17-tabelas-de-domínio-e-utilitários)
18. [Emissão por decisão judicial (bypass)](#18-emissão-por-decisão-judicial-bypass)
19. [Testando o projeto consumidor](#19-testando-o-projeto-consumidor)
20. [Exemplo completo de serviço Spring](#20-exemplo-completo-de-serviço-spring)
21. [Checklist e armadilhas](#21-checklist-e-armadilhas)

---

## 1. O que a biblioteca faz

Integra uma aplicação Java com o **Sistema Nacional da NFS-e** (gov.br/nfse), que tem dois
servidores:

- **Sefin Nacional** — recebe a DPS e devolve a NFS-e; registra eventos (cancelamento,
  manifestação); consulta por chave e por DPS;
- **ADN** (Ambiente de Dados Nacional) — distribui documentos por NSU, lista os eventos de uma
  nota e publica parâmetros municipais.

A biblioteca cuida de tudo que é técnico: montagem do XML no leiaute oficial, validação contra o
XSD e contra as regras dos anexos, assinatura XMLDSig, GZip+Base64, JSON, mTLS com o certificado
A1, tradução das rejeições e geração do PDF (DANFSe).

### Módulos

| Artefato | Para quê | Declarar? |
|---|---|---|
| `nfse-nacional-schemas` | Classes JAXB geradas dos XSDs oficiais | não — vem por transitividade |
| `nfse-nacional-client` | `CertificadoDigital`, `TipoAmbiente`, cliente HTTP com mTLS | não — vem por transitividade |
| `nfse-nacional-service` | `NfseService`, builders, DTOs, autoconfiguration Spring | **sim** |
| `nfse-nacional-danfse` | `DanfseService` — PDF da nota, sem rede | só se for imprimir |

GroupId `br.com.adelfo.nfse.nacional`, versão `1.0.0`. Pacote-raiz idem.

---

## 2. O que funciona hoje, e onde

| Operação | Produção restrita | Produção |
|---|---|---|
| Consultas (chave, DPS, eventos, situação, DF-e) | validado | **validado** |
| Emissão | **validado** (27/10/2026) | bloqueado — ver abaixo |
| Cancelamento + consulta do evento | **validado** | depende da emissão |
| Manifestação | implementado, sem resposta da Sefin | idem |
| DANFSe | validado com notas reais | **validado** com 11 notas reais da Comaho |

**Emissão em produção dependia de duas coisas; a primeira a biblioteca já resolve:**

1. **Leiaute.** Produção tem **duas rotas** desde 08/12/2026: `/SefinNacional` (1.01, leiaute de
   fevereiro/2026) e `/v2` (1.02, NT 009); produção restrita tem uma só, na 1.02. **A aplicação
   escolhe** o leiaute de cada ambiente (`nfse.nacional.leiaute-producao` ou um
   `@Bean ConfiguracaoLeiaute`), e a biblioteca manda para a rota certa. Fevereiro foi aceito em
   produção em 04/11/2026; a 1.02, em produção restrita em 31/12/2026 (ver seção 7, "Leiaute").
2. **Cadastro em São Paulo.** Até outubro de 2026 São Paulo não tinha migrado os contribuintes
   para o Emissor Nacional em produção, e a emissão voltava `E0084`/`E0120`. **Em 04/11/2026 a
   Comaho emitiu e cancelou em produção pela biblioteca** — ver abaixo. As notas antigas, emitidas
   pelo sistema da Prefeitura e replicadas ao ADN, a biblioteca **consulta e imprime** normalmente.

**Optantes do Simples de São Paulo (Comaho, Adelfo) são obrigados a emitir pelo Emissor Nacional a
partir de 01/11/2026** — Resolução CGSN nº 191/2026, confirmada pela Prefeitura em 19/10/2026. O
sistema municipal fica só para consulta e para emissão retroativa de fatos geradores até
31/10/2026. Em 28/10 e em **04/11/2026** o convênio de SP em produção respondia situação `0` — e
mesmo assim, em 04/11, a Comaho emitiu em produção: **o convênio não acompanha a migração**.

> **Produção.** Desde 01/11/2026 a emissão é obrigatória pelo Emissor Nacional. Com
> `FEVEREIRO_2026` a DPS vai para `/SefinNacional`; não há ambiente de teste para esse leiaute —
> produção restrita está na NT 009. Em 04/11/2026 a receita da Comaho (seção 9)
> passou na Sefin de produção nesse leiaute (`nNFSe 2`, cancelada em seguida), **sem** IM do
> prestador, endereço do tomador nem `piscofins` — campos que o Emissor Web acrescenta.

Para saber se o município já aceita, consulte o convênio (seção 14).

---

## 3. Instalação

### Requisitos

| | |
|---|---|
| Java | **21** |
| Spring Boot | **3.x** (a biblioteca é construída com 3.3.5; usa `jakarta.*`) |
| Maven | 3.8+ |
| Certificado | A1, PKCS#12 (`.pfx`/`.p12`), com a chave privada |

### Build local

A biblioteca **não está em repositório Maven remoto**. Instale-a no `~/.m2`:

```bash
git clone git@github.com:rafael-negrao/nfse-nacional-service.git
cd nfse-nacional-service
mvn clean install            # 197 testes, ~10 s, sem rede
```

### Dependências no `pom.xml` do consumidor

```xml
<dependency>
    <groupId>br.com.adelfo.nfse.nacional</groupId>
    <artifactId>nfse-nacional-service</artifactId>
    <version>1.5.0</version>
</dependency>

<!-- só se for gerar o PDF; traz OpenPDF e ZXing -->
<dependency>
    <groupId>br.com.adelfo.nfse.nacional</groupId>
    <artifactId>nfse-nacional-danfse</artifactId>
    <version>1.5.0</version>
</dependency>
```

### Nos servidores

Os servidores (`prd_comaho`, `prd_mcamas`, `hml_comaho`) recebem a biblioteca pelo Ansible deste
repositório, que faz `git pull` + `mvn clean install` no `~/.m2` do usuário `ubuntu`:

```bash
cd infraestrutura/ansible/ubuntu
./03.ci.sh --ambiente prd_comaho prd_mcamas hml_comaho
```

**A biblioteca vai antes da aplicação.** Se o consumidor for construído primeiro, o build dele
usa a versão antiga do `~/.m2` (ou falha por dependência não resolvida). Como a versão é sempre
`1.0.0`, não há como o consumidor "pedir" a nova: ele usa o que estiver instalado.

---

## 4. Conceitos que você precisa saber antes de codar

**DPS × NFS-e.** O contribuinte envia uma **DPS** (Declaração de Prestação de Serviço), e a Sefin
devolve a **NFS-e**, que é a DPS embrulhada com o que a plataforma calculou (número da nota,
valores, alíquota, local de incidência) e assinada pela Receita. Você monta a DPS; a NFS-e você só
guarda.

**Síncrono.** Não existe recibo/lote como na NF-e: `emitir` responde na hora com a NFS-e ou com
a rejeição.

**Identificadores.**

| | Formato | Quem gera |
|---|---|---|
| **Chave de acesso** da NFS-e | 50 dígitos | Sefin; vem em `EmissaoResponse.chaveAcesso()` |
| **Id da DPS** | `"DPS"` + 42 dígitos = cMun(7) + tipo inscrição(1) + CNPJ/CPF(14) + série(5) + número(15) | você, via `DpsBuilder.id()` |
| **Número da NFS-e** (`nNFSe`) | sequencial por emitente | Sefin |
| **Série e número da DPS** | escolhidos por você | **você controla e não pode repetir** |

**Ambientes.** `TipoAmbiente.PRODUCAO` (tpAmb 1) e `TipoAmbiente.PRODUCAO_RESTRITA` (tpAmb 2).
**Não existe "homologação"** na NFS-e Nacional: o equivalente é a produção restrita, onde as
notas não têm validade jurídica. O ambiente do request precisa ser o mesmo do XML (`E0006`).

**Uma nota cancelada continua com `cStat 100`.** O XML da NFS-e não muda depois de emitido; o
cancelamento é um **evento** separado. Para saber se uma nota está cancelada, use
`consultarSituacao` — **nunca** o `cStat` da consulta por chave.

**O ADN atrasa — em produção restrita ~30 s; em produção, de minutos a horas** (em 04/11/2026
uma nota emitida e cancelada às 18:51 ainda não estava no ADN às 18:56 e constava `CANCELADA` às
19:43; o cancelamento de outra, às 19:41, ainda não tinha chegado às 19:44 e constava às 22:11). Notas e eventos chegam ao ADN
depois do processamento na Sefin. Logo após emitir ou cancelar, `consultarSituacao` pode responder
`NAO_ENCONTRADA` ou `VALIDA`. Para confirmar a operação que você acabou de fazer, use o retorno
dela; para conferir depois, `consultarEvento(ConsultaEventoRequest.cancelamento(...))` consulta a
**Sefin**. Em produção restrita o evento consta na hora; **em produção (04/11/2026) a consulta logo
após o cancelamento voltou vazia, e 4 min depois devolveu o evento** — repita antes de concluir.
Enquanto a nota não chega, o ADN de produção responde 404 com `E2241` ("não referencia o
Contribuinte solicitante"), que `consultarSituacao` entrega como `NAO_ENCONTRADA`. Não trate
`VALIDA` nem `NAO_ENCONTRADA` no ADN como prova de que o cancelamento falhou.

Em 28/10/2026 (produção restrita), duas notas da mesma empresa foram canceladas com minutos de
diferença:

| Nota | Serviço | Sefin | ADN |
|---|---|---|---|
| `…0126101339161070` | `140101`, ISSQN tributável em São Paulo | evento registrado | `CANCELADA` em menos de 45 s |
| `…0226108642141870` | `990101` (item 99), sem incidência de ISSQN | evento registrado às 09:08:04 | ainda `VALIDA` às 10:21 — só a nota; `CANCELADA` às 22:42 |

O evento chegou — entre 73 minutos e 13,5 horas depois. Se o atraso tem a ver com a nota não ter
município de incidência não dá para dizer com um caso só: na mesma noite, dois cancelamentos de
notas `140101` chegaram em ~35 s. Com qualquer serviço, não derive a situação recente só do ADN:
guarde o retorno do cancelamento e, na dúvida, consulte a Sefin.

**Não existe consulta por período.** Nenhuma rota aceita intervalo de datas. Para descobrir notas
sem conhecer a chave (por exemplo, notas recebidas de fornecedores), use a **distribuição por
NSU** (`consultarDFe`), guardando o último NSU processado — seção 11.

**Rate limit no ADN.** Distribuição, eventos e parametrização respondem **429** se chamados em
sequência rápida. Espace as chamadas (6–8 s funciona) e trate `isLimiteDeRequisicoes()`.

**Prestador emitente não informa nome nem endereço.** Com `emitidaPeloPrestador()` (o único modo
aceito hoje), a plataforma tira nome, endereço e NIF do cadastro. Informá-los é rejeição
(`E0121`, `E0128`, `E0112`); o builder já recusa.

**A biblioteca nunca lê o certificado de arquivo, banco ou variável de ambiente.** Quem decide de
onde vêm os bytes do `.pfx` e a senha é a aplicação.

---

## 5. Configuração — o certificado

A autoconfiguration (`NfseAutoConfiguration`, registrada em
`META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`) **ativa-se ao
encontrar um bean `CertificadoDigital`**. Não há property de habilitação. Sem esse bean, nenhum
bean da biblioteca é criado.

```java
import br.com.adelfo.nfse.nacional.client.CertificadoDigital;

@Configuration
public class NfseConfig {

    @Bean
    public CertificadoDigital certificadoDigital(/* seu repositório/cofre */) throws Exception {
        byte[] pfx = /* bytes do .pfx — banco, Secrets Manager, cofre */;
        char[] senha = /* senha do .pfx */;

        // Opção 1: baixa as ACs-raiz ICP-Brasil do ITI, em memória
        return CertificadoDigital.comTruststoreIcpBrasil(pfx, senha);
    }
}
```

**Escolha do truststore** (a cadeia em que o cliente confia para validar os servidores):

| Fábrica | Quando usar |
|---|---|
| `comTruststoreIcpBrasil(pfx, senha)` | Padrão. Baixa do `acraiz.icpbrasil.gov.br` — **que nem sempre responde**, e **não cobre o ADN** (o ADN usa Let's Encrypt) |
| `comTruststoreCapturaDosServidores(pfx, senha, hostSefin, hostAdn)` | **Recomendado na prática.** Captura a cadeia direto dos dois servidores |
| `comTruststoreCapturaDoServidor(pfx, senha, host, 443)` | Só um host — **não use**: derruba as chamadas ao outro |
| `new CertificadoDigital(pfx, senha, truststoreBytes, senhaTruststore)` | Truststore próprio (JKS) |

```java
TipoAmbiente amb = TipoAmbiente.PRODUCAO;
String sefin = URI.create(amb.getUrlSefinNacional()).getHost();   // sefin.nfse.gov.br
String adn   = URI.create(amb.getUrlAdn()).getHost();             // adn.nfse.gov.br
return CertificadoDigital.comTruststoreCapturaDosServidores(pfx, senha, sefin, adn);
```

Padrão robusto: tentar o ITI e cair para a captura, como faz o `CertificadoDeTeste` deste
repositório:

```java
try {
    return CertificadoDigital.comTruststoreIcpBrasil(pfx, senha);
} catch (Exception e) {
    return CertificadoDigital.comTruststoreCapturaDosServidores(pfx, senha, sefin, adn);
}
```

> Se for operar nos dois ambientes com o mesmo bean, capture os quatro hosts:
> `sefin.nfse.gov.br`, `adn.nfse.gov.br`, `sefin.producaorestrita.nfse.gov.br`,
> `adn.producaorestrita.nfse.gov.br`.

**O que o certificado informa.** `certificado.inscricaoFederal()` devolve o CNPJ (ou CPF) do
titular, lido do certificado. A biblioteca usa isso como autor dos eventos; você pode usá-lo para
preencher o prestador da DPS.

**Certificado renovado.** O A1 vence em 1 ano. Ao renovar, troque os bytes que o bean entrega e
reinicie a aplicação (o bean é criado uma vez). Confira a validade com
`keytool -list -v -storetype pkcs12 -keystore cert.pfx`.

### Beans criados

| Bean | Tipo | Substituível? |
|---|---|---|
| `nfseHttpClient` | `NfseHttpClient` | sim, `@ConditionalOnMissingBean` |
| `nfseService` | `NfseService` | sim |
| `configuracaoLeiaute` | `ConfiguracaoLeiaute` | sim — é assim que uma tela de configuração escolhe o leiaute (seção 7) |
| `parametrosMunicipaisService` | `ParametrosMunicipaisService` | sim |

`DanfseService` **não** é bean automático (o módulo danfse não tem autoconfiguration). Declare-o
se quiser injetá-lo:

```java
@Bean
public DanfseService danfseService() { return new DanfseService(); }   // thread-safe
```

### Properties (opcionais)

```properties
nfse.nacional.connection-timeout-ms=10000   # padrão 10000
nfse.nacional.read-timeout-ms=30000         # padrão 30000

# Leiaute por ambiente (seção 7). Produção NÃO tem padrão: sem esta linha, toda operação de
# produção falha com a instrução de configurar. Produção restrita usa o mais recente.
nfse.nacional.leiaute-producao=FEVEREIRO_2026            # ou NT009_DEZEMBRO_2026 → rota /v2
nfse.nacional.leiaute-producao-restrita=NT009_DEZEMBRO_2026

# Decisão 1 — grupo que o leiaute não comporta: RECUSAR (padrão) ou OMITIR_COM_ALERTA
nfse.nacional.sem-suporte.IMOVEL=OMITIR_COM_ALERTA
# Decisão 2 — início de vigência de regra da norma (padrão: a data da norma; não se desliga)
nfse.nacional.vigencia.IBSCBS_OBRIGATORIO_SIMPLES=2027-07-01
```

Properties só mudam com restart. Para trocar em tempo de execução, o `@Bean ConfiguracaoLeiaute`
da seção 7 cobre as três escolhas.

> **Ao subir para a 1.2.0:** acrescente `nfse.nacional.leiaute-producao` à configuração de produção.
> O SGA já lia esse mesmo nome com `@Value` para montar a DPS; agora a biblioteca também o lê, para
> escolher a rota e a versão do pedido de cancelamento.

---

## 6. Uso sem Spring

```java
CertificadoDigital cert = CertificadoDigital.comTruststoreCapturaDosServidores(pfx, senha,
        "sefin.nfse.gov.br", "adn.nfse.gov.br");
NfseHttpClient http = new NfseHttpClient(cert, Duration.ofSeconds(10), Duration.ofSeconds(30));
NfseService nfse = new NfseServiceImpl(cert, http,
        ConfiguracaoLeiaute.de(LeiauteDps.FEVEREIRO_2026, null));   // produção; restrita = mais recente
// new NfseServiceImpl(cert, http) usa ConfiguracaoLeiaute.padrao(): fevereiro em produção
ParametrosMunicipaisService parametros = new ParametrosMunicipaisServiceImpl(http);
DanfseService danfse = new DanfseService();
```

Todos são thread-safe e devem ser criados uma vez.

---

## 7. Emitir uma NFS-e

### Exemplo validado em produção restrita

Este é o formato que **passou** na Sefin em 27/10/2026 — empresa de São Paulo, optante do Simples
(ME/EPP), serviço de software, ISSQN pelo Simples sem retenção:

```java
DpsBuilder dps = DpsBuilder.novo()
        .ambiente(TipoAmbiente.PRODUCAO_RESTRITA)
        .municipioEmissor("3550308")                         // IBGE do município do prestador
        .identificacao("1", "238", LocalDate.now())          // série, número da DPS, competência
        .emitidaPeloPrestador()

        // prestador: SÓ o documento (e contato). Nome/endereço/NIF vêm do cadastro.
        .prestadorCnpj(certificado.inscricaoFederal())
        .prestadorContato(null, "fiscal@empresa.com.br")
        .optanteSimplesNacionalMeEpp("1")                    // apura federais e municipal pelo SN
        .semRegimeEspecial()

        // tomador
        .tomadorCnpj("54.559.893/0001-39", "CLIENTE LTDA")   // pontuação é normalizada
        .tomadorEndereco(DpsBuilder.Endereco.nacional(
                "3550308", "04316-070", "RUA EXEMPLO", "324", null, "VILA GUARANI"))
        .tomadorContato(null, "financeiro@cliente.com.br")

        // serviço
        .servicoPrestadoNoMunicipio("3550308")
        .servico("010401", "Elaboração de programa de computador (software). Contrato 12/2026.")
        .codigoTributacaoMunicipal("001")                    // 3 dígitos, não 6
        .codigoNbs("115021000")                              // NBS 2.0, 9 dígitos

        // valores
        .valorServico(new BigDecimal("1500.00"))
        .issqnTributavel()
        .issqnNaoRetido()
        // SEM .aliquota(...): ME/EPP no Simples sem retenção não informa (E0625)
        .totalTributos(new BigDecimal("0.00"), new BigDecimal("0.00"), new BigDecimal("0.00"));

String idDps  = dps.id();       // guarde ANTES de enviar — é a chave de idempotência
String xmlDps = dps.build();    // XML não assinado, NT 009; em produção até 30/11, ver "Leiaute" abaixo

EmissaoResponse resp = nfse.emitir(new EmissaoRequest(TipoAmbiente.PRODUCAO_RESTRITA, xmlDps));
String chave   = resp.chaveAcesso();   // 50 dígitos
String xmlNfse = resp.xmlNfse();       // GUARDE: é o documento fiscal
```

### Leiaute — qual versão de XML cada ambiente aceita

**Quem escolhe é a aplicação, por ambiente; a rota sai da versão.** O governo publica o leiaute em
releases, adia datas e, em 08/12/2026, abriu uma rota nova em produção em vez de trocar a antiga.
Por isso a escolha saiu do código da biblioteca:

```
 aplicação (properties ou tela)          biblioteca                          Sefin
 ─────────────────────────────           ──────────────────────────          ─────────────────────────
 produção          = FEVEREIRO_2026  ──► DPS versao="1.01"         ──►  /SefinNacional   (só 1.01)
                   = NT009_DEZEMBRO_2026 ► DPS versao="1.02"        ──►  /v2              (só 1.02)
 produção restrita = NT009_DEZEMBRO_2026 ► DPS versao="1.02"        ──►  /API/SefinNacional (só 1.02)
```

O catálogo (`LeiauteDps.catalogo()`):

| `LeiauteDps` | Versão | Pacote | Rotas |
|---|---|---|---|
| `FEVEREIRO_2026` | 1.01 | `NFSe-ESQUEMAS_XSD-v1.01-20260209` (NT 004 v2.0) | produção `/SefinNacional` — sem data de desligamento; emitido em 04/11/2026 |
| `NT009_DEZEMBRO_2026` | 1.02 | `NFSe-ESQUEMAS_XSD-PRODREST-v1.02-20261208` (NT 009 releases 1 a 3) | produção restrita (emitido em 31/12/2026) e produção `/v2` (**ainda não exercitado**) |
| ~~`NT009_OUTUBRO_2026`~~ | — | obsoleto: o pacote de 20/10 não é aceito em lugar nenhum; o nome gera o mesmo que `NT009_DEZEMBRO_2026` | — |

```java
@Autowired ConfiguracaoLeiaute configuracao;       // das properties, ou o seu @Bean

LeiauteDps leiaute = configuracao.leiaute(ambiente);
nfse.emitir(new EmissaoRequest(ambiente, dps.build(leiaute)));   // a rota sai do versao do XML
nfse.cancelar(CancelamentoRequest.de(ambiente, chave, "1", motivo)); // rota e versão do configurado
```

- **A emissão segue a versão do XML.** `emitir` lê o `versao` da DPS e manda para a rota que o
  aceita; DPS 1.01 em produção restrita é recusada antes do envio (`IllegalArgumentException`).
- **Eventos e consultas seguem a configuração**: o pedido de cancelamento sai na versão do leiaute
  configurado para o ambiente, e vai para a rota dele.
- **Configuração conferida ao subir:** `ConfiguracaoLeiaute.de(...)` recusa um leiaute que o
  ambiente não aceita (por exemplo, `FEVEREIRO_2026` em produção restrita).
- **Tela de configuração:** exponha um `@Bean ConfiguracaoLeiaute` que leia do banco. A fachada o
  consulta a cada operação, então a troca vale sem reiniciar. `LeiauteDps.catalogo()` lista as
  opções, com `versao()`, `pacote()`, `normas()` e `aceitoEm(ambiente)` para montar a tela.

```java
@Bean
ConfiguracaoLeiaute configuracaoLeiaute(ParametroRepository repo) {
    return ambiente -> LeiauteDps.valueOf(repo.valor("leiaute." + ambiente));  // lido a cada operação
}
```

`LeiauteDps.vigente(ambiente, data)` continua existindo: devolve `FEVEREIRO_2026` em produção e o
mais recente em produção restrita. É o padrão de quem instancia `NfseServiceImpl` sem configuração.

> **Histórico.** Até a 1.1.0, `vigente` trocava produção para a NT 009 em 01/12/2026, e a Sefin
> recusava com `E1235` (MCamas, 01 e 03/12/2026): a NT 009 não chegou a `/SefinNacional`, foi para
> a `/v2`. A 1.1.1 fixou fevereiro em produção; a 1.2.0 compila a 1.02 e passa a escolha à aplicação.

### O que a aplicação configura, e a biblioteca lê a cada DPS

Três escolhas, todas na mesma `ConfiguracaoLeiaute`. O SGA as guarda onde quiser (banco, tela), e
a biblioteca as consulta em cada `montar(...)` e em cada operação da fachada. **Trocar não exige
restart nem deploy.**

```
 ConfiguracaoLeiaute (o @Bean da aplicação)
 ├── leiaute(ambiente)          → qual release; com ela, a rota            (seção acima)
 ├── semSuporte(campo)          → decisão 1: RECUSAR | OMITIR_COM_ALERTA   (padrão: RECUSAR)
 └── inicioVigencia(regra)      → decisão 2: data em que a regra vale      (padrão: data da norma)
```

```java
@Bean
ConfiguracaoLeiaute configuracaoLeiaute(ParametroRepository repo) {
    return new ConfiguracaoLeiaute() {
        public LeiauteDps leiaute(TipoAmbiente amb) { return LeiauteDps.valueOf(repo.valor("leiaute." + amb)); }
        public TratamentoSemSuporte semSuporte(CampoSemSuporte c) { return repo.tratamento(c); }  // opcional
        public LocalDate inicioVigencia(RegraVigencia r) { return repo.inicio(r); }               // opcional
    };
}

DpsMontada dps = dpsBuilder.montar(configuracao);     // lê as três escolhas agora
nfse.emitir(new EmissaoRequest(ambiente, dps.xml()));
repo.salvarNota(chave, dps.leiaute(), dps.alertas());  // leiaute = rota da nota; alertas = o que saiu
```

**Decisão 1 — grupo que o leiaute escolhido não comporta.** `CampoSemSuporte` é a matriz campo ×
release (`suportadoEm(leiaute)`):

| `CampoSemSuporte` | Grupo | Falta em |
|---|---|---|
| `AJUSTE_BC` | `valores/vAjusteBC` | `FEVEREIRO_2026` |
| `IMOVEL` | `IBSCBS/imovel` | `FEVEREIRO_2026` |
| `BENS_MOVEIS` | `IBSCBS/bensMoveis` | `FEVEREIRO_2026` |
| `CONDOMINIOS` | `IBSCBS/condominios` | `FEVEREIRO_2026` |
| `DESTINATARIO_SEM_IBSCBS` | `dest` sem o grupo | `FEVEREIRO_2026` |

`RECUSAR` (padrão) lança `IllegalStateException` dizendo como liberar. `OMITIR_COM_ALERTA` tira o
grupo e devolve um `AlertaLeiaute` em `DpsMontada.alertas()`. **O padrão é recusar** porque todos os
grupos de hoje mudam o imposto ou a operação declarada: sem o `vAjusteBC`, a Sefin calcula o ISSQN
sobre a base cheia. Os campos da release 4 (`cAtvSN`, `regApIBSCBSSN`) entram aqui com padrão
`OMITIR_COM_ALERTA`, como decidido em 24/12.

**Decisão 2 — regra da norma com data.** `RegraVigencia` traz a data da norma; a aplicação pode
mudá-la (o governo adia), não desligá-la — `null` volta à data da norma. A comparação é com a
**competência** da DPS.

| `RegraVigencia` | Data da norma | Efeito | Fonte |
|---|---|---|---|
| `IBSCBS_OBRIGATORIO_SIMPLES` | 01/01/2027 | optante do Simples (MEI ou ME/EPP) sem `ibsCbs(...)` → `IllegalStateException` | Anexo I 1.02, LEIAUTE DPS_NFS-e, linha 366 |

> **A partir da competência de janeiro de 2027, a DPS de Comaho e MCamas precisa do grupo IBS/CBS.**
> A receita da seção 9 ainda não o tem. Em `FEVEREIRO_2026` o grupo exige `cIndOp`
> (`codigoIndicadorOperacao`), que a NT 009 tornou opcional. Os parâmetros (CST, `cClassTrib`,
> `cIndOp`) são da contabilidade.

`build()` e `build(leiaute)` continuam existindo e aplicam os padrões: recusam grupo sem suporte e
usam a data da norma.

**O que mudou da 1.01 para a 1.02** (para quem monta XML à mão; o `DpsBuilder` já cuida):
`indDest` é obrigatório **na raiz da `infDPS`, em toda DPS** — `0` quando não há grupo IBS/CBS —, e
`indDest`/`dest` saíram do `IBSCBS`; o `TVerNFSe` só aceita `1.02`; a chave de acesso pode ter letras
nas posições 46 a 49 (seção 17). Novos e opcionais: `condominios`, `emitRepres` (na NFS-e), no
comércio exterior `nFatura`/`vFatura`/`nDUIMP`/`nDUE`/`nContCambio` (saíram `vServMoeda`, `nDI` e
`nRE`). A interface do `IbsCbsBuilder` não mudou: o destinatário segue sendo informado nele.

**Como o leiaute de fevereiro é gerado.** A DPS é montada na NT 009 e convertida antes da
assinatura. Na DPS sem ajuste de base de cálculo e sem imóvel — o perfil da Comaho —, a diferença é
de posição: `finNFSe` sai da raiz (vai para dentro do `IBSCBS`, ou some se não houver o grupo),
`cNBS`/`cIntContrib` passam para depois de `xDescServ`, e `CST`/`cClassTrib` descem para
`IBSCBS/valores/trib/gIBSCBS`, `indDest`/`dest` voltam para dentro do `IBSCBS` (ou somem sem o
grupo), e `versao` vira `1.01`. O XML convertido é **validado contra o XSD de fevereiro** em todo
`build`; o que não couber lança `IllegalStateException` citando `E1235`, em vez de virar rejeição em
produção.

Recusado em `FEVEREIRO_2026`, por não ter equivalente direto:

| Na NT 009 | Em fevereiro |
|---|---|
| `documentoAjusteBC(...)`, `deducaoPercentual`/`deducaoValor` (`vAjusteBC`) | eram `vDedRed`/`gReeRepRes`, com outros códigos de tipo |
| `IbsCbsBuilder.imovel(...)` | estrutura refeita pela NT 009 |
| bens móveis e condomínios no IBS/CBS | grupos não existiam |
| destinatário distinto sem grupo IBS/CBS | o `dest` só existia dentro do `IBSCBS` |
| `IbsCbsBuilder` sem `codigoIndicadorOperacao` | `cIndOp` era obrigatório |
| `tomadorCpf(cpf, null)` / `tomadorCnpj(cnpj, null)` | `xNome` era obrigatório (o XSD barra) |
| CNPJ com letras | só dígitos (o XSD barra) |

**O que está e o que não está garantido.** `FEVEREIRO_2026` foi aceito pela Sefin de produção em
04/11/2026 (receita da Comaho, seção 9) e é o que o SGA emite desde 03/12. `NT009_DEZEMBRO_2026`
emitiu, cancelou e chegou ao ADN como `CANCELADA` em produção restrita em 31/12/2026. **Em produção
pela `/v2` ainda não houve emissão.** O pedido de cancelamento é igual nas duas versões; muda só o
atributo. A emissão por decisão judicial (`NfseDecisaoJudicialBuilder`) só gera a 1.02.

Não optante do Simples, com alíquota:

```java
.naoOptanteSimplesNacional()
.semRegimeEspecial()
...
.issqnTributavel()
.issqnNaoRetido()
.aliquota(new BigDecimal("2.00"))   // só quando o município de incidência não fornece
```

### O que fazer com a resposta

1. **Persista** `idDps`, `chaveAcesso` e `xmlNfse`. O XML é o documento fiscal; o PDF se gera dele
   a qualquer momento.
2. A NFS-e traz o número oficial em `<nNFSe>`, os valores calculados e o `<cStat>100</cStat>`.

### Numeração da DPS — sua responsabilidade

Série e número são do emitente e **não podem se repetir** para o mesmo CNPJ. Use uma sequência no
seu banco (com lock/transação), por série. Regras do leiaute:

- `serie`: 1 a 5 dígitos, sem zeros à esquerda (`"1"`, não `"00001"`);
- `nDPS`: 1 a 15 dígitos, sem zeros à esquerda;
- no **Id** eles entram zero-preenchidos — o builder faz isso.

### Timeout e idempotência

Se `emitir` lançar por timeout ou `IOException`, **a nota pode ter sido gerada**. Não reenvie às
cegas com outro número. Consulte pelo Id da DPS:

```java
ConsultaDpsResponse c = nfse.consultarPorIdDps(new ConsultaDpsRequest(ambiente, idDps));
if (c.gerada()) {
    // já existe: recupere pela chave (c.chaveAcesso()) e siga
} else {
    // não foi gerada: pode reenviar o MESMO xml (mesmo número de DPS)
}
```

`consultarPorIdDps` devolve `gerada=false` para DPS inexistente (não lança).
`chaveAcesso` pode vir `null` mesmo com `gerada=true` quando o certificado não é de um ator da
nota (sigilo fiscal).

### Datas

- `competencia` (em `identificacao`) é a data do fato gerador; **não pode ser posterior** à emissão
  (`E0015`);
- `dhEmi` é o instante da construção **menos 60 segundos** (1.1.0), no **horário de Brasília**,
  independente do fuso da JVM; sobrescreva com `.dataHoraEmissao(OffsetDateTime)` se precisar. Data
  futura é rejeitada (`E0008`) — e a Sefin a vê como futura quando o relógio dela está uma fração de
  segundo atrás do nosso e a DPS chega no mesmo segundo em que foi montada (MCamas, 30/11/2026, com o
  servidor em NTP). O recuo nunca passa da meia-noite: no primeiro minuto do dia, `dhEmi` fica em
  00:00:00, para a competência de hoje não ficar posterior à emissão (`E0015`). Ajuste com
  `-Dnfse.nacional.atraso-emissao=PT30S`, `nfse.nacional.atraso-emissao=30s` (autoconfiguração) ou
  `DataHoraFiscal.definirAtrasoEmissao(Duration)`; zero volta à hora exata.

### Valores

Passe `BigDecimal`. O builder arredonda para 2 casas (`HALF_UP`) e recusa negativos — o XSD exige
string com exatamente duas casas, e um `BigDecimal` de escala errada só seria recusado na Sefin.

---

## 8. Referência do `DpsBuilder`

`br.com.adelfo.nfse.nacional.service.DpsBuilder`. Os métodos devolvem o próprio builder. Erros de
preenchimento lançam `IllegalArgumentException`/`IllegalStateException` **em `build()` ou na
chamada**, com o nome do método e o código da regra.

### Identificação

| Método | Campo | Observação |
|---|---|---|
| `novo()` | — | ponto de entrada |
| `ambiente(TipoAmbiente)` | `tpAmb` | obrigatório |
| `municipioEmissor(ibge)` | `cLocEmi` | município **do cadastro do emitente**; compõe o Id (`E0004`) |
| `identificacao(serie, numero, competencia)` | `serie`, `nDPS`, `dCompet` | obrigatório |
| `dataHoraEmissao(OffsetDateTime)` | `dhEmi` | padrão: agora menos 60 s, em Brasília |
| `versaoAplicativo(String)` | `verAplic` | padrão `adelfo-nfse-1.0.0`; máx. 20 caracteres |
| `emitidaPeloPrestador()` | `tpEmit=1` | **o único aceito hoje** |
| `emitidaPeloTomador(motivo)` / `emitidaPeloIntermediario(motivo)` | `tpEmit=2/3` | existem no leiaute; **a Sefin recusa com `E9996`** |
| `substitui(chave, motivo, descricao)` | `subst` | ver seção 12 |
| `id()` | — | Id da DPS (45 posições); disponível antes de `build()` |
| `build()` | — | XML não assinado no leiaute mais recente (`NT009_DEZEMBRO_2026`, versão 1.02) — em produção prefira `build(configuracao.leiaute(ambiente))` |
| `build(LeiauteDps)` | — | XML não assinado no leiaute pedido; `FEVEREIRO_2026` é validado contra o XSD de fevereiro (seção 7) |
| `montar(ConfiguracaoLeiaute)` | — | `DpsMontada` (XML, leiaute, alertas) com o leiaute do ambiente, o tratamento dos grupos sem suporte e as datas configuradas — o caminho para configuração em tempo de execução (seção 7) |

`finNFSe` (finalidade) é preenchido automaticamente como `0` (NFS-e regular).

### Prestador

| Método | Observação |
|---|---|
| `prestadorCnpj(cnpj)` / `prestadorCpf(cpf)` | um dos dois; DV conferido; aceita pontuação e CNPJ alfanumérico |
| `prestadorInscricaoMunicipal(im)` | **não use em São Paulo** — `E0120` quando o CNC não tem dados complementares |
| `prestadorContato(telefone, email)` | permitido |
| `prestadorCaepf(caepf)` | pessoa física com CAEPF |
| `prestadorNome`, `prestadorEndereco`, `prestadorNif`, `prestadorSemNif` | **proibidos com `tpEmit=1`** (`E0121`, `E0128`, `E0112`) |

### Regime tributário (um de cada grupo)

| Método | Significado |
|---|---|
| `naoOptanteSimplesNacional()` | `opSimpNac=1` |
| `optanteSimplesNacionalMei()` | `opSimpNac=2` |
| `optanteSimplesNacionalMeEpp(regime)` | `opSimpNac=3`; regime `1` federais+municipal pelo SN, `2` federais pelo SN e ISSQN por fora, `3` tudo por fora |
| `semRegimeEspecial()` | `regEspTrib=0` |
| `regimeEspecial(codigo)` | `1` ato cooperado, `2` estimativa, `3` ME municipal, `4` notário, `5` autônomo, `6` sociedade de profissionais, `9` outros |

### Tomador e intermediário

| Método | Observação |
|---|---|
| `tomadorCnpj(cnpj, nome)` / `tomadorCpf(cpf, nome)` | nome opcional desde a NT 009 (passe `null`) |
| `tomadorNif(nif, nome)` / `tomadorSemNif(codigo, nome)` | tomador no exterior |
| `tomadorEndereco(Endereco)` | `Endereco.nacional(ibge, cep, logradouro, numero, complemento, bairro)` ou `Endereco.exterior(iso, codPostal, cidade, estado, logradouro, numero, complemento, bairro)` |
| `tomadorContato(telefone, email)` | |
| `tomadorInscricaoMunicipal(im)` | |
| `intermediarioCnpj/Cpf/Endereco/Contato` | só se houver intermediário |

Sem tomador, a nota sai sem tomador identificado (alguns municípios recusam o cancelamento dessas,
`E0824`).

### Serviço

| Método | Observação |
|---|---|
| `servicoPrestadoNoMunicipio(ibge)` / `servicoPrestadoNoPais(iso)` | local da prestação |
| `servico(cTribNac, descricao)` | `cTribNac` 6 dígitos, **conferido contra a lista nacional** (338 códigos); descrição livre até 2000 caracteres |
| `codigoTributacaoMunicipal(cTribMun)` | **3 dígitos** |
| `codigoNbs(cNBS)` | 9 dígitos, conferido contra a NBS 2.0 (nós de agrupamento são recusados); **obrigatório com `ibsCbs(...)`** (`E0322`, 1.5.0) |
| `codigoInterno(codigo)` | código do seu sistema |
| `documentoReferencia(docRef)`, `informacoesComplementares(texto)` | |
| `semValidacaoDeCatalogo()` | desliga a conferência do `cTribNac` se a Receita publicar código novo antes de a tabela ser atualizada |

Descubra o código e a descrição oficial com `ListaServicoNacional.buscar("010401")`.

### Valores e tributos

| Método | Observação |
|---|---|
| `valorServico(v)` | obrigatório |
| `valorRecebidoIntermediario(v)` | |
| `descontoIncondicionado(v)` / `descontoCondicionado(v)` | |
| `deducaoPercentual(p)` / `deducaoValor(v)` | ajuste da BC do ISSQN (exclusivos entre si); `E1297` barra alíquota efetiva < 2% |
| `documentoAjusteBC(DocumentoAjusteBC)` | documentos que justificam o ajuste; seção 10 |
| `issqnTributavel()` / `issqnImunidade(tipo)` / `issqnExportacao(paisIso)` / `issqnNaoIncidencia()` | `tribISSQN` 1–4; um deles |
| `issqnNaoRetido()` / `issqnRetidoPeloTomador()` / `issqnRetidoPeloIntermediario()` | `tpRetISSQN` 1–3; um deles |
| `aliquota(p)` | só quando o município de incidência não fornece; máx. 5% (`E1300`); **não informe para ME/EPP no SN sem retenção** (`E0625`) |
| `exigibilidadeSuspensa(tipo, processo)` | `1` judicial, `2` administrativo |
| `pisCofins(cst, bc, aliqPis, aliqCofins, vPis, vCofins)` / `pisCofinsCst(cst)` / `retencaoPisCofins(tipo)` | |
| `retencoesFederais(vRetCP, vRetIRRF, vRetCSLL)` | |
| `semTotalTributos()` / `totalTributos(fed, est, mun)` / `totalTributosPercentual(fed, est, mun)` / `totalTributosSimplesNacional(p)` | Lei 12.741; **um deles é obrigatório** |
| `ibsCbs(IbsCbsBuilder)` | grupo da Reforma Tributária; opcional; seção 10 |

---

## 9. Tributação — como escolher os parâmetros

A seção 8 diz **o que** cada método preenche; esta diz **qual** chamar. Os parâmetros tributários
parecem muitos porque o leiaute põe lado a lado coisas de naturezas diferentes: umas se decidem uma
vez por empresa, outras a cada nota, e algumas nem são do emitente.

> **Para o assistente:** parâmetro tributário é decisão do contador, não do programador. Codifique
> o perfil que o usuário (ou o histórico de notas) der; diante de um caso que o perfil não cobre —
> retenção, tomador órgão público, serviço novo, exportação — **pare e pergunte**. Não deduza
> alíquota ou retenção da legislação por conta própria.

### As seis perguntas

| # | Pergunta | Métodos | Quem decide | Muda a cada nota? |
|---|---|---|---|---|
| 1 | Qual o regime da empresa? | `optanteSimplesNacional…`/`naoOptanteSimplesNacional`, `semRegimeEspecial`/`regimeEspecial` | contador | não |
| 2 | O ISSQN incide? | `issqnTributavel` / `issqnImunidade` / `issqnExportacao` / `issqnNaoIncidencia` | o serviço; quase sempre tributável | raramente |
| 3 | **Quem recolhe** o ISSQN? | `issqnNaoRetido` / `issqnRetidoPeloTomador` / `issqnRetidoPeloIntermediario` | lei municipal + tomador | **sim** |
| 4 | Qual a alíquota? | `aliquota(p)` | **o município** — em geral não se informa | não |
| 5 | Há tributo federal destacado ou retido? | `pisCofins`, `retencaoPisCofins`, `retencoesFederais` | regime do prestador + do tomador | **sim** |
| 6 | Qual a carga aproximada (Lei 12.741)? | `totalTributos…` / `semTotalTributos` | informativo; **não altera valor algum** | percentual fixo |

E o IBS/CBS (seção 10), que na DPS é só declaratório: a plataforma calcula os valores.

### Destacar × reter — a distinção que destrava o resto

- **Destacar** é informar na nota quanto de tributo existe. Ninguém paga nada a mais nem a menos.
- **Reter** é o tomador descontar o tributo do pagamento e recolhê-lo ele mesmo. O prestador recebe
  menos.

**Só o que é retido sai do valor líquido** (`vLiq = vServ − descontos − retenções`).

Exemplo com números fictícios, modelado numa nota real de prestador do Lucro Real:

```
vServ            1.000,00
ISSQN   2,00%       20,00   tpRetISSQN=1 → não retido; o prestador recolhe
PIS     1,65%       16,50   ┐ CST 01, tpRetPisCofins=2 → não retidos;
COFINS  7,60%       76,00   ┘ só destacados
IRRF    1,50%       15,00   ← RETIDO: o tomador descontou
──────────────────────────
vTotalRet           15,00
vLiq               985,00   = 1.000,00 − 15,00
```

```java
.naoOptanteSimplesNacional().semRegimeEspecial()
.valorServico(new BigDecimal("1000.00"))
.issqnTributavel().issqnNaoRetido()                    // alíquota: o município fornece
.pisCofins("01", new BigDecimal("1000.00"), new BigDecimal("1.65"), new BigDecimal("7.60"),
           new BigDecimal("16.50"), new BigDecimal("76.00"))
.retencaoPisCofins("2")                                // 2 = PIS/COFINS não retidos
.retencoesFederais(null, new BigDecimal("15.00"), null) // CP, IRRF, CSLL — null = não informa
.totalTributos(new BigDecimal("107.50"), BigDecimal.ZERO, new BigDecimal("20.00"));
```

Na nota real, a plataforma ainda calculou a base do IBS/CBS como `vServ − ISSQN − PIS − COFINS`:
o emitente não manda nada disso.

`tpRetPisCofins`: `0` PIS/COFINS/CSLL não retidos · `1` PIS/COFINS retidos · `2` PIS/COFINS não
retidos · `3` PIS/COFINS/CSLL retidos · `4`–`9` combinações (ver `TSTipoRetPISCofins` no XSD).

### Optante do Simples (ME/EPP) — o caso mais simples

Com `optanteSimplesNacionalMeEpp("1")` o ISSQN e os federais são pagos na guia única (DAS). Por
isso a nota **não destaca nada**:

- `issqnTributavel()` + `issqnNaoRetido()`, **sem** `aliquota(...)` — informá-la, mesmo `0.00`, é
  `E0625`;
- **sem** `pisCofins` e sem `retencoesFederais` — o optante é dispensado da retenção de IRRF
  (IN RFB 765/2007, art. 1º) e não destaca PIS/COFINS;
- o **total aproximado de tributos (Lei 12.741) é obrigatório** para ME/EPP: `semTotalTributos()`
  (`indTotTrib`) é `E0712`. Sobram três formas — valores (`totalTributos`), percentuais
  (`totalTributosPercentual`) ou o percentual do Simples (`totalTributosSimplesNacional`). Para MEI
  esta última é `E0710`; para não optante, ela e `semTotalTributos()` são `E0713`.

As três formas do total de tributos, e o que o DANFSe imprime em "Informações Complementares":

| Método | Elemento | DANFSe |
|---|---|---|
| `totalTributos(fed, est, mun)` | `vTotTrib` — R$ por esfera | "Federais: R$ …; Estaduais: R$ …; Municipais: R$ …" |
| `totalTributosPercentual(fed, est, mun)` | `pTotTrib` — % por esfera | "Federais: …%; Estaduais: …%; Municipais: …%" |
| `totalTributosSimplesNacional(p)` | `pTotTribSN` — % único | "Simples Nacional: …%" (o DANFSe do Emissor Web mostra "-" nas três esferas) |

Os percentuais por esfera vêm da tabela do IBPT para o código do serviço; o percentual do Simples é
a alíquota efetiva do DAS. **São números diferentes** — não use um no lugar do outro.

Exceções que existem e que o perfil precisa declarar explicitamente: **retenção de ISSQN** exigida
por alguns tomadores (órgão público, por lei municipal) e **retenção de INSS** (`vRetCP`) em cessão
de mão de obra — esta apareceu em notas reais de prestadores do Simples.

### Perfil de emitente: Comaho

Levantado em 28/10/2026 a partir de **todas as 341 NFS-e que a Comaho emitiu** de janeiro a
outubro de 2026, lidas pela distribuição do ADN em produção. Foram geradas pelo sistema da
Prefeitura de São Paulo; a emissão por esta biblioteca deve reproduzir a mesma tributação.

**Todas as 341 têm exatamente a mesma configuração tributária:**

| Campo | Valor | Método |
|---|---|---|
| `opSimpNac` / `regApTribSN` / `regEspTrib` | `3` / `1` / `0` | `optanteSimplesNacionalMeEpp("1")`, `semRegimeEspecial()` |
| `cTribNac` | `140101` — manutenção e conservação de máquinas, aparelhos e equipamentos | `servico("140101", descricao)` |
| `cTribMun` | `009` | `codigoTributacaoMunicipal("009")` |
| `cNBS` | `999999999` (genérico); o Emissor Web usa `120018200` | `codigoNbs("120018200")` — ver decisão abaixo |
| `cLocPrestacao` / `cLocIncid` | `3550308` (São Paulo), **mesmo com tomador em outra cidade** | `servicoPrestadoNoMunicipio("3550308")` |
| `tribISSQN` / `tpRetISSQN` | `1` / `1` — tributável, não retido | `issqnTributavel()`, `issqnNaoRetido()` |
| `pAliq` | `0.00` no histórico | **omitir** (`E0625`) |
| Grupo federal | ausente | — |
| `totTrib` | `0.00` / `0.00` / `0.00` — e o IBPT só na descrição | `totalTributosPercentual(fed, est, mun)` do IBPT — ver decisão abaixo |
| IBS/CBS | ausente | não chamar `ibsCbs(...)` |
| Descontos, deduções, intermediário | nunca | — |
| `cIntContrib` | 13 dígitos (número interno) | `codigoInterno(...)` |
| Série | `1` | `identificacao("1", …)` — a faixa de aplicativo próprio é `1`–`49999` (`E0010`) |

No resultado, `vBC = vServ`, `vISSQN = 0.00` e `vLiq = vServ` em todas — nada sai do líquido.

**O que o sistema da Prefeitura mandava e esta biblioteca não manda:** a inscrição municipal do
prestador (`E0120` enquanto o CNC de SP não tiver os dados complementares), nome e endereço do
prestador (`E0121`/`E0128` — vêm do cadastro) e `pAliq 0.00` (`E0625`). A NFS-e resultante traz os
mesmos dados do prestador, preenchidos pela plataforma.

**Tomador:** CNPJ em ~80% das notas, CPF no resto; endereço sempre informado; e-mail quase sempre;
inscrição municipal do tomador às vezes (`tomadorInscricaoMunicipal`).

**Competência:** igual à data de emissão em 96% das notas; nas demais, anterior (mesmo mês ou o
mês anterior). Nunca posterior (`E0015`).

**A descrição termina com dois textos fixos, presentes nas 341.** A forma de 322 delas, literal:

```
VALOR APROXIMADO DOS TRIBUTOS (17.35%): R$ 107.57 FONTE: IBPT EMPRESA OPTANTE PELO SIMPLES NACIONAL, DISPENSADA DA RETENCAO DO IRRF, CONFORME ARTIGO 1.DA IN RB 745 2007
```

- O percentual foi **17,35% em todos os meses**; o valor é `vServ × 17,35%`, com ponto decimal.
  Era digitado à mão e diverge da conta em ~7% das notas — gere-o no código.
- **A citação está errada no histórico:** a dispensa de retenção de IRRF para optante do Simples é
  a **IN RFB 765/2007**, art. 1º; "IN RB 745 2007" é erro de digitação que se repetiu. Uma das 341
  já traz a forma correta. O exemplo abaixo usa a correta — confirme com o usuário antes de
  reproduzir o texto antigo. Os modelos de abertura mais comuns: `MANUTENÇÃO EM EQUIPAMENTO …`
(85%) e `CALIBRAÇÃO EM EQUIPAMENTO …` (13%), seguidos de OS, pedido, contrato/parcela e vencimento.

```java
// Tabela IBPT de SP, versão 26.2.B (vigência 20/09 a 31/10/2026), linha "1401" tipo 2 (LC 116).
// Muda a cada versão — leia do CSV vigente em vez de fixar no código. Duas casas (TSDec).
static final BigDecimal IBPT_FEDERAL   = new BigDecimal("13.45");   // coluna nacionalfederal
static final BigDecimal IBPT_ESTADUAL  = new BigDecimal("0.00");
static final BigDecimal IBPT_MUNICIPAL = new BigDecimal("3.90");
static final BigDecimal PERCENTUAL_IBPT = IBPT_FEDERAL.add(IBPT_ESTADUAL).add(IBPT_MUNICIPAL);  // 17.35

static String descricaoComaho(String servico, BigDecimal valor) {
    BigDecimal tributos = valor.multiply(PERCENTUAL_IBPT).movePointLeft(2).setScale(2, RoundingMode.HALF_UP);
    return servico
            + "\nVALOR APROXIMADO DOS TRIBUTOS (" + PERCENTUAL_IBPT + "%): R$ " + tributos + " FONTE: IBPT"
            + "\nEMPRESA OPTANTE PELO SIMPLES NACIONAL, DISPENSADA DA RETENÇÃO DO IRRF,"
            + " CONFORME ART. 1º DA IN RFB 765/2007";
}

DpsBuilder dps = DpsBuilder.novo()
        .ambiente(ambiente)
        .municipioEmissor("3550308")
        .identificacao("1", proximoNumero, LocalDate.now())   // competência = data de emissão
        .emitidaPeloPrestador()
        .prestadorCnpj(certificado.inscricaoFederal())
        .prestadorContato(null, emailFiscal)
        .optanteSimplesNacionalMeEpp("1")
        .semRegimeEspecial()
        .tomadorCnpj(cnpj, razaoSocial)                       // ou tomadorCpf(cpf, nome)
        .tomadorEndereco(enderecoDoTomador)
        .tomadorContato(null, emailDoTomador)
        .servicoPrestadoNoMunicipio("3550308")                // SP mesmo com tomador de fora
        .servico("140101", descricaoComaho("MANUTENÇÃO EM EQUIPAMENTO …", valor))
        .codigoTributacaoMunicipal("009")
        .codigoNbs("120018200")                               // o que o Emissor Web usa — ver abaixo
        .codigoInterno(numeroInterno)
        .valorServico(valor)
        .issqnTributavel()
        .issqnNaoRetido()
        .totalTributosPercentual(IBPT_FEDERAL, IBPT_ESTADUAL, IBPT_MUNICIPAL);  // ver abaixo
```

**Validada em produção restrita em 28/10/2026** com o certificado da Comaho: emitida na primeira
tentativa (nNFSe 1, chave `…0126101339161070`, R$ 1,00), cancelada e conferida como `CANCELADA` no
ADN. O que a nota mostrou:

- `cTribMun 009` é reconhecido por São Paulo — a NFS-e traz o `xTribMun` "Conserto, restauração,
  manutenção e conservação de máquinas, aparelhos, equipamentos…";
- tomador **pessoa física só com CPF e nome, sem endereço**, é aceito;
- o `emit` vem do cadastro com nome e endereço, **sem a IM** que o sistema da Prefeitura punha;
- `xNBS` vem vazio com o código genérico `999999999`;
- nos valores da NFS-e o optante recebe só `vLiq` — sem `vBC`, `pAliqAplic` e `vISSQN`, que o
  sistema da Prefeitura preenchia com zeros. O DANFSe mostra "-" nesses campos.

**A receita como está acima também foi validada**, no mesmo dia: NBS `120018200` e
`totalTributosPercentual(13.45, 0.00, 3.90)`. Emitida na primeira tentativa (nNFSe 4, DPS série 1
nº 902, chave `…0426100755887756`) e cancelada às 23:15. A NFS-e traz o `xNBS` "Serviços de
manutenção e reparação de instrumentos e equipamentos médico-hospitalares…" e o grupo
`pTotTrib` com os três percentuais; o DANFSe imprime em Informações Complementares *"Federais:
13,45%; Estaduais: 0,00%; Municipais: 3,90%"*. Com o texto do IBPT ainda na descrição, o total
aparece duas vezes na página.

**Comparada com o Emissor Nacional web (28/10/2026).** Comaho e Adelfo emitiram uma nota cada pela
interface gráfica, em produção restrita, com o mesmo serviço. A tributação saiu idêntica à desta
receita — regime, `140101`/`009`, tributável sem retenção, sem alíquota, sem federais e sem
IBS/CBS, competência = emissão, leiaute da NT 009. O que a tela fez diferente:

- **NBS `120018200`** em vez do `999999999` do histórico — a NFS-e traz o `xNBS` preenchido;
- **série `70000`**, a faixa do Emissor Web (`70000`–`79999`); a numeração da DPS é por série, e
  a web começou em `70000/1`. A biblioteca usa a faixa de aplicativo próprio (`1`–`49999`) — série
  da web aqui seria `E0010`;
- o **número da NFS-e é um só por CNPJ**, qualquer que seja o canal: a Comaho tinha as notas 1 e 2
  emitidas pela biblioteca, e a da web saiu com o 3. Alternar entre web e biblioteca não colide;
- a tela **exige** o total de tributos (`E0712`); nas duas notas foi preenchido `pTotTribSN 2.00`
  só para conseguir emitir — **não é a alíquota da empresa e não deve ser copiado**. O correto é
  informar federais, estaduais e municipais (decisão 2 abaixo);
- a DPS da web vai **sem assinatura** (`procEmi 2`, `verAplic EmissorWeb_…`); a da biblioteca é
  assinada pelo certificado (`procEmi 1`). Nos dois casos a Sefin assina a NFS-e com `rsa-sha256`;
- o prestador da Adelfo levou telefone e e-mail (`prestadorContato`); o da Comaho, nada.

**Decisões em aberto, para o usuário/contador:**

1. **NBS.** O histórico usa `999999999`, o código genérico — aceito pela Sefin em produção restrita.
   O específico, que o Emissor Web adotou, é `120018200`, *"Serviços de manutenção e reparação de
   instrumentos e equipamentos médico-hospitalares, odontológicos, óticos e de precisão"*. A NBS
   tende a pesar na classificação do IBS/CBS; a receita já usa o específico — confirme com o contador.
2. **Total de tributos por esfera — resolvido.** Preencha federais, estaduais e municipais com a
   tabela do IBPT (`totalTributosPercentual`), não zeros nem o `pTotTribSN`. Na tabela de SP, a
   linha do item 14.01 (`codigo 1401`, `tipo 2` = LC 116) dá **13,45% federal, 0,00% estadual e
   3,90% municipal — soma 17,35%**, exatamente o percentual do histórico. Com o campo preenchido, o
   DANFSe já imprime os três; o texto "VALOR APROXIMADO DOS TRIBUTOS" na descrição vira redundante —
   manter ou não é escolha do usuário.
3. **Versão do IBPT.** A tabela sai em versões com vigência de semanas (a 26.2.B vale de 20/09 a
   31/10/2026). Os valores do 14.01 não mudaram o ano todo, mas leia do CSV vigente em vez de fixar.
   O IBPT distribui um CSV por UF (`TabelaIBPTax<UF><versão>.csv`, `;`, ISO-8859-1, colunas
   `codigo;ex;tipo;descricao;nacionalfederal;importadosfederal;estadual;municipal;…`). Procure pelo
   código da LC 116 (`tipo 2`): as linhas de NBS (`tipo 1`) seguem a NBS 1.0, e nem `120018200` nem
   `111019000` estão lá. Use `nacionalfederal`; `importadosfederal` é de mercadoria importada.
4. **Valor zero.** Uma das 341 notas saiu com `vServ 0.00`; não repita — emita com o valor real.

Fora do perfil (nunca visto no histórico — **pergunte antes de implementar**): retenção de ISSQN,
qualquer retenção federal, desconto, dedução, intermediário, tomador no exterior, outro `cTribNac`.

### Perfil de emitente: MCamas

Levantado em 04/11/2026 a partir das **71 NFS-e que a MCamas emitiu** pelo sistema da Prefeitura
(27/05 a 30/10/2026, `tpEmis 2`), lidas pela distribuição do ADN em produção. Apesar da razão social
("locação de equipamentos"), todas são **"MANUTENÇÃO EM EQUIPAMENTO(S) HOSPITALAR(ES)"** — o mesmo
serviço da Comaho, e **a receita acima vale sem mudança**, trocando o CNPJ do prestador:

| Período | nNFSe | Regime | Alíquota |
|---|---|---|---|
| 27/05 a 07/07/2026 | 1–10 | `opSimpNac 1` — **não optante** | `5.00` |
| desde 15/07/2026 | 11–71 | `opSimpNac 3` / `regApTribSN 1` — Simples ME/EPP | `0.00` → omitir (`E0625`) |

Nas 71: `140101`/`009`, NBS `999999999`, tributável sem retenção, sem grupo federal, `totTrib`
zerado e o IBPT na descrição (17,35%, a mesma soma da Comaho). Tomadores: 54 pessoas físicas e 17
empresas, com endereço.

**Validada em produção em 04/11/2026**: emitida (nNFSe 1, DPS série 999 nº 1, chave
`…0126115680075753`, leiaute de fevereiro) para a Comaho e cancelada; antes, em produção restrita
(`…0226116605831076`). O `ComahoEmiteParaMcamasIT` com `-Dnfse.prestador=mcamas` repete o ciclo.

---

## 10. IBS/CBS, ajuste de base de cálculo e imóveis

### Grupo IBS/CBS (`IbsCbsBuilder`)

É **declaratório**: indicadores, destinatário e classificação tributária. Os valores de IBS/CBS
quem calcula é a plataforma, no nível da NFS-e — você não precisa da Calculadora oficial.

```java
dps.ibsCbs(IbsCbsBuilder.novo()
        .naoEhUsoOuConsumoPessoal()               // indFinal=0  (ou usoOuConsumoPessoal())
        .codigoIndicadorOperacao("100301")        // cIndOp; a tabela depende do leiaute; opcional desde a NT 009
        .destinatarioEhOProprioTomador()          // indDest=0
        .tributacao("000", "000001"));            // CST (3) + cClassTrib (6)
```

| Método | Observação |
|---|---|
| `codigoIndicadorOperacao(cIndOp)` | conferido contra a tabela **do leiaute em que a DPS sai** (`E0901`; ver abaixo); **proibido** quando não há tributação de IBS/CBS (`E0859`) |
| `tipoOperacao(tpOper)` | `1`–`5`; obrigatório com ente governamental ou serviço sobre imóvel |
| `enteGovernamental(tp)` | `1` União, `2` Estado, `3` DF, `4` Município |
| `referenciaNfse(chave)` | obrigatório com `tpOper` 2 ou 3; até 99 |
| `destinatarioEhOProprioTomador()` / `destinatarioDistintoDoTomador(Destinatario.porCnpj(cnpj, nome))` | `porCpf`, `porNif` também |
| `tributacao(cst, cClassTrib)` | obrigatório |
| `tributacaoRegular(cst, cClassTrib)`, `creditoPresumido(cod)` | só quando a classificação exigir |
| `imovel(ImovelIbsCbs)` | operações com imóveis |
| `bemMovel(new BemMovel(ncm, descricao, quantidade))` | bens locados; **obrigatório no `990401` e proibido nos demais** (1.5.0) — uma chamada por NCM, até 1000 |

**O `cIndOp` muda com o leiaute (1.4.0).** Fevereiro (`/SefinNacional`, 1.01) usa o ANEXO_C v1.01;
a NT 009 (`/v2`, 1.02) usa o **Anexo VII v1.03.00** da pasta RTC, para onde a regra `E0901` do
Anexo I 1.02 aponta. Nenhuma contém a outra:

| | Fevereiro (26) | NT 009 (29) |
|---|---|---|
| `010101`, `010102`, `010103`, `010106` — bem móvel material, **inclui a locação** (art. 3º §3º, LC 214) | recusado | aceito |
| `020102`, `020202`, `020401` — bem imóvel de características especiais (BICE) | recusado | aceito |
| `030103`, `030104`, `050103`, `050104` | aceito | recusado |
| `050102` | "endereço do adquirente" | "local da prestação **diverso do estabelecimento**" — **mudou de sentido** |

O `IbsCbsBuilder` recusa só o código que não existe em nenhuma das duas; o `DpsBuilder` confere o do
leiaute ao montar (`build(leiaute)` ou `montar(configuracao)`), com mensagem que cita o anexo e, em
fevereiro, sugere a `/v2`. Não é configurável como as decisões da seção 7: em fevereiro o `cIndOp`
é obrigatório, então não há o que omitir. Escolha o código pelo leiaute em que a nota sai.
`TabelaIndicadoresOperacao.existe(cIndOp, leiaute)` responde antes de montar.

**Locação de bem móvel (`990401`) ainda exige `semValidacaoDeCatalogo()`**: o código vem da NT 009
(§2.15), mas o ANEXO_B — de onde sai a lista de serviços — não foi republicado depois da v1.01.

**Locação de bens móveis (1.5.0).** Só sai na NT 009 (`/v2` em produção; produção restrita): o
grupo `bensMoveis` e os `cIndOp` `0101xx` não existem em fevereiro. Três regras do Anexo I 1.02 que
o `DpsBuilder` confere antes do envio:

| Código | Regra |
|---|---|
| `E0963` / `E0967` | `bensMoveis` é obrigatório no `990401` e proibido nos demais |
| `E0532` | item 99 é "sem incidência de ISSQN": `issqnNaoIncidencia()` |
| `E0974` | quantidade de 1 a 999 (`BemMovel` recusa o resto); NCM com 8 dígitos, pontuação removida |

**`E0322` — com o grupo IBS/CBS, a NBS é obrigatória** (Anexos I 1.01 e 1.02), em qualquer serviço,
não só na locação — inclusive na manutenção do Simples a partir de 2027. Foi a primeira recusa da
locação em produção restrita; desde a 1.5.0 o `DpsBuilder` a confere em `build`/`montar` (a emissão
por decisão judicial, que a Sefin não submete a ela, fica de fora). Para
equipamento hospitalar, `111019000` ("locação de máquinas e equipamentos, sem operador, não
classificado em subposições anteriores") passou — confirme o código com a contabilidade.

**Validado em produção restrita em 31/12/2026** (`LocacaoBensMoveisIT`): MCamas → Comaho, R$ 1,00,
NCM `90189099`, `cIndOp 010101`, NBS `111019000` — `cStat 100`, consultada e cancelada. A Sefin
devolveu `xTribNac` "Locação de Bens Móveis", `tribISSQN 4` e calculou IBS/CBS sobre `vBC 1.00`.

`E0973` (NCM inexistente) **não** é conferido: a biblioteca não embute a tabela NCM. Peça o NCM de
cada equipamento à contabilidade ou tire-o da nota fiscal de compra.

```java
DpsBuilder.novo()
        // … identificação, prestador ME/EPP, tomador …
        .semValidacaoDeCatalogo()                    // 990401 fora do ANEXO_B v1.01 embutido
        .servico("990401", "LOCAÇÃO DE MONITOR MULTIPARÂMETRO")
        .codigoNbs("111019000")                      // E0322: com IBS/CBS a NBS é obrigatória
        .valorServico(new BigDecimal("1500.00"))
        .issqnNaoIncidencia()                        // E0532
        .issqnNaoRetido()
        .semTotalTributos()
        .ibsCbs(IbsCbsBuilder.novo()
                .codigoIndicadorOperacao("010101")   // opcional na 1.02; escolha com a contabilidade
                .destinatarioEhOProprioTomador()
                .tributacao("000", "000001")
                .bemMovel(new BemMovel("9018.90.99", "Monitor multiparâmetro", 2)))
        .montar(configuracao);                       // leiaute NT009_DEZEMBRO_2026
```

O ME/EPP no `990401` é dispensado das checagens de convênio e de CNC (`E0016`, `E0037`, `E0038`,
IM do prestador) — o bloqueio do CNC de São Paulo não alcança esta nota.
`cAtvSN` e `regApIBSCBSSN`, que a contabilidade costuma informar junto, **ainda não existem em XSD
publicado** (release 4 da NT 009); mandá-los daria `E1235`.

> **Próxima mudança anunciada:** o release da NT 009 previsto para ~30/10/2026 move
> `indDest`/`dest` para a raiz da `infDPS`. Quando acontecer, a Sefin volta a responder `E1235`
> e a biblioteca precisa ser atualizada.

### Ajuste de base de cálculo (`DocumentoAjusteBC`)

Dedução do ISSQN e reembolso/repasse/ressarcimento do IBS/CBS, num só grupo:

```java
dps.deducaoValor(new BigDecimal("300.00"))
   .documentoAjusteBC(new DocumentoAjusteBC(
        "2", null,                                  // tipo 2 = materiais (só ISSQN)
        new BigDecimal("300.00"),                   // valor total do documento
        new BigDecimal("300.00"),                   // valor aplicado
        LocalDate.of(2026, 10, 1), null,
        new DocumentoAjusteBC.DFeNacional("2", null, "<chave NF-e de 44 dígitos>"),
        null));
```

Tipos: `2`, `5`–`9`, `99` ajustam só o ISSQN; `101`–`105`, `199` são reembolsos (ajustam ISSQN e
IBS/CBS). `descricaoTipo` só nos tipos `99`/`199`. Documento identificado por `DFeNacional`,
`OutroDocumentoFiscal` ou `DocumentoNaoFiscal`; fornecedor opcional (`Fornecedor`, com endereço).

### Imóveis (`ImovelIbsCbs`)

`ImovelIbsCbs.de(ibge, unidades...)` ou `ImovelIbsCbs.locacao(ibge, locacao, unidades...)`; cada
`UnidadeImobiliaria` tem CIB (8 caracteres) **ou** `EnderecoImovel`. Locação só no subitem 99.03.

---

## 11. Consultar

Todas as consultas **devolvem objetos**; quem lança são as operações de escrita. A exceção é
`consultarPorChave`, que lança `NfseException` com código `E2401` quando a chave não existe.

### Por chave — o XML da nota

```java
ConsultaNfseResponse r = nfse.consultarPorChave(new ConsultaNfseRequest(ambiente, chave));
String xml = r.xmlNfse();
```

Funciona para notas de qualquer origem que estejam no ambiente nacional — inclusive as emitidas
pelo sistema da Prefeitura de São Paulo.

### Por Id da DPS

```java
ConsultaDpsResponse r = nfse.consultarPorIdDps(new ConsultaDpsRequest(ambiente, idDps));
r.gerada();        // false se não existe NFS-e para a DPS
r.chaveAcesso();   // null se o certificado não for de um ator da nota
```

### Situação (válida, cancelada…)

```java
SituacaoNfse s = nfse.consultarSituacao(ambiente, chave);
```

| `SituacaoNfse` | Significado |
|---|---|
| `VALIDA` | sem evento de cancelamento |
| `CANCELADA` | cancelamento pelo emitente, por ofício ou deferido em análise fiscal |
| `SUBSTITUIDA` | cancelada por substituição (outra DPS a substituiu) |
| `CANCELAMENTO_EM_ANALISE` | pedido de análise fiscal pendente |
| `NAO_ENCONTRADA` | o ADN não conhece a chave (ou ainda não recebeu — ~30 s) |

`s.cancelada()` é `true` para `CANCELADA` e `SUBSTITUIDA`.

### Todos os documentos de uma nota

```java
ConsultaEventosResponse r = nfse.consultarEventos(new ConsultaEventosRequest(ambiente, chave));
r.nfse();                    // Optional<DocumentoDistribuido> — a própria NFS-e
r.eventos();                 // só os eventos
r.situacao();                // o mesmo que consultarSituacao
r.eventoDeCancelamento();    // Optional
```

Apesar do nome da rota, ela devolve **a NFS-e junto com os eventos**.

### Um evento específico

```java
ConsultaEventoResponse e = nfse.consultarEvento(ConsultaEventoRequest.cancelamento(ambiente, chave));
e.encontrado();   // false se não houver
e.xmlEvento();
// genérico: new ConsultaEventoRequest(ambiente, chave, "101101", 1)
```

### Distribuição por NSU — descobrir notas emitidas e recebidas

Devolve **todos** os documentos em que o CNPJ do certificado aparece — como prestador, tomador ou
intermediário —, NFS-e e eventos misturados, em ordem de NSU.

```java
long nsu = ultimoNsuSalvo();           // 0 na primeira vez
ConsultaDFeResponse lote;
do {
    lote = nfse.consultarDFe(ConsultaDFeRequest.aPartirDe(ambiente, nsu));
    for (DocumentoDistribuido d : lote.documentos()) {
        if (d.ehNfse()) {
            processarNota(d.chaveAcesso(), d.xml());
        } else {
            processarEvento(d.chaveAcesso(), d.tipoEvento(), d.xml());   // ex.: "CANCELAMENTO"
        }
    }
    nsu = lote.ultimoNsu().orElse(nsu);
    salvarUltimoNsu(nsu);                // persista a cada lote
    Thread.sleep(6_000);                 // rate limit do ADN
} while (lote.temMaisDocumentos());
```

- O ADN devolve os documentos **posteriores** ao NSU informado, sem sobreposição entre lotes;
- `lote.status()`: `DOCUMENTOS_LOCALIZADOS`, `NENHUM_DOCUMENTO_LOCALIZADO` (fim), `REJEICAO`;
- para separar emitidas de recebidas, compare o CNPJ do `<emit>` do XML com o do certificado;
- matriz consultando filial: `new ConsultaDFeRequest(ambiente, nsu, cnpjFilial, true)` — mesma
  raiz de CNPJ;
- sem `cnpjFilial`, a biblioteca manda o CNPJ do próprio certificado no `cnpjConsulta`. Sem o
  parâmetro, o ADN de produção recusou a MCamas com `REJEICAO` e **nenhum erro**
  (`"TipoConsulta":"InscricaoCertificado"`); até 04/11/2026 a biblioteca o omitia. Se vir esse
  `REJEICAO` vazio, confira se está numa versão anterior;
- referência: em 27/10/2026 a Comaho tinha ~800 NSUs em produção (341 NFS-e emitidas, 413
  recebidas), varridos em alguns minutos.

**Filtrar por data é com você**, sobre o que a varredura trouxer (`<dCompet>`, `<dhProc>`).

---

## 12. Cancelar e substituir

### Cancelar

```java
CancelamentoResponse r = nfse.cancelar(CancelamentoRequest.de(
        ambiente, chave,
        "1",                                        // 1 erro na emissão, 2 serviço não prestado, 9 outros
        "Erro na emissão da nota fiscal de serviço"));  // 15 a 255 caracteres — obrigatório
String xmlEvento = r.xmlEvento();
```

- O **autor** é o CNPJ do certificado. `CancelamentoRequest.comAutor(...)` só para outro
  estabelecimento do mesmo grupo (`E0812` compara só a raiz);
- vai ao ambiente que **gerou** a nota (`E0831`);
- rejeições prováveis, que dependem do município: prazo (`E0822`), valor (`E0823`), nota sem
  tomador (`E0824`), tributo já recolhido (`E0827`);
- notas emitidas pelo sistema da Prefeitura (ex.: São Paulo hoje) **se cancelam lá**, não por
  esta rota.

### Substituir

Emita uma nova DPS apontando a chave da nota a substituir. A Sefin cancela a original
(evento `e105102`) e devolve a substituta:

```java
DpsBuilder nova = DpsBuilder.novo()
        /* ... tudo como numa emissão normal, com NOVO número de DPS ... */
        .substitui(chaveOriginal, "99", "Correção do valor do serviço prestado");
nfse.emitir(new EmissaoRequest(ambiente, nova.build(configuracao.leiaute(ambiente))));
```

Motivos: `01` desenquadramento do SN, `02` enquadramento no SN, `03` inclusão retroativa de
imunidade/isenção, `04` exclusão retroativa, `05` rejeição pelo tomador/intermediário, `99` outros.

---

## 13. Manifestar

Confirmação ou rejeição da nota pelo prestador, tomador ou intermediário. **Implementado e
validado contra o XSD, mas ainda sem uma manifestação aceita pela Sefin** — trate como
experimental.

```java
nfse.manifestar(ManifestacaoRequest.confirmacao(ambiente, chave, TipoManifestacao.CONFIRMACAO_TOMADOR));

nfse.manifestar(ManifestacaoRequest.rejeicao(ambiente, chave, TipoManifestacao.REJEICAO_TOMADOR,
        "5", "Valor do serviço diverge do contratado"));
// motivos: 1 duplicidade, 2 já emitida pelo tomador, 3 fato gerador não ocorreu,
//          4 responsabilidade tributária, 5 valor/dedução/serviço/data, 9 outros (descrição obrigatória)
```

Uma manifestação por autor e por nota (`E1833`).

---

## 14. Parâmetros municipais

`ParametrosMunicipaisService` (bean próprio; outra API, no ADN).

### Convênio — o município aceita emissão pelo padrão nacional?

```java
ConvenioResponse c = parametros.consultarConvenio(ambiente, "3550308");
c.contribuintesEmitemPeloPadraoNacional();   // USE ESTE
c.aderenteEmissorNacional();                 // NÃO basta: SP responde true e recusa toda emissão
```

`contribuintesEmitemPeloPadraoNacional()` é uma indicação, **não use para bloquear a emissão**:
em 04/11/2026 São Paulo respondia `false` (situação `0`) em produção, e a Comaho emitiu. A
confirmação definitiva é a tentativa de emissão.

### Demais consultas

```java
String cod = ParametrosMunicipaisService.codigoServicoCompleto("010401", "001");   // 9 dígitos
parametros.consultarRetencoes(ambiente, "3550308", LocalDate.now());
parametros.consultarAliquota(ambiente, "3550308", cod, LocalDate.now());          // ver aviso
parametros.consultarHistoricoAliquotas(ambiente, "3550308", cod);                 // ver aviso
parametros.consultarRegimesEspeciais(ambiente, "3550308", cod, LocalDate.now());  // ver aviso
parametros.consultarBeneficio(ambiente, "3550308", nBM, LocalDate.now());
```

Retornam `ParametroMunicipalResponse(encontrado, mensagem, conteudo)` com o JSON bruto em
`conteudo`.

> **Aviso:** as três rotas com código de serviço (alíquota, histórico, regimes) respondem 400 para
> **qualquer** código nos dois ambientes — defeito do ADN. Não dependa delas.

---

## 15. Imprimir — DANFSe

O **DANFSe** (Documento Auxiliar da NFS-e) é o PDF que se entrega ao cliente. A API nacional que o
gerava foi **suspensa em 03/08/2026** pela NT 008/2026, e gerar o PDF passou a ser obrigação do
sistema emissor. O módulo `nfse-nacional-danfse` faz isso **localmente**, a partir do XML da
NFS-e, **sem rede e sem certificado**, no leiaute da NT 008 v1.02 (Anexo I).

### Dependência

```xml
<dependency>
    <groupId>br.com.adelfo.nfse.nacional</groupId>
    <artifactId>nfse-nacional-danfse</artifactId>
    <version>1.5.0</version>
</dependency>
```

Traz OpenPDF 1.3.43 e ZXing 3.5.3 (QR Code). **Não há autoconfiguration**: declare o bean se quiser
injetar.

```java
@Bean
public DanfseService danfseService() {
    return new DanfseService();   // carrega a logomarca uma vez; thread-safe
}
```

### API

| Classe | Membro | Para quê |
|---|---|---|
| `DanfseService` | `byte[] gerarPdf(DanfseRequest)` | PDF completo |
| | `byte[] gerarPdf(String xmlNfse)` | atalho: nota válida, com canhoto |
| | `void gerarPdf(DanfseRequest, Path)` | grava direto em arquivo |
| `DanfseRequest` | `de(String xmlNfse)` | request padrão: situação `VALIDA`, com canhoto |
| | `comSituacao(SituacaoNfse)` | marca d'água de cancelada/substituída |
| | `semCanhoto()` | omite o canhoto de recebimento (opcional na NT) |
| `DanfseException` | — | XML não é NFS-e, está malformado ou tem `DOCTYPE` |

O XML de entrada é **a NFS-e** (`<NFSe>…<infNFSe>…`), não a DPS. Ele vem de:

- `EmissaoResponse.xmlNfse()` — logo após emitir;
- `ConsultaNfseResponse.xmlNfse()` — consulta por chave;
- `DocumentoDistribuido.xml()` com `ehNfse()` — distribuição por NSU (notas emitidas **e**
  recebidas);
- o seu banco, se você guardou o XML (recomendado).

### Uso básico

```java
String xml = nfse.consultarPorChave(new ConsultaNfseRequest(ambiente, chave)).xmlNfse();
SituacaoNfse situacao = nfse.consultarSituacao(ambiente, chave);

byte[] pdf = danfse.gerarPdf(DanfseRequest.de(xml).comSituacao(situacao));
```

Variações:

```java
danfse.gerarPdf(xml);                                               // válida, com canhoto
danfse.gerarPdf(DanfseRequest.de(xml).semCanhoto());                // sem canhoto
danfse.gerarPdf(DanfseRequest.de(xml).comSituacao(SituacaoNfse.CANCELADA), Path.of("nota.pdf"));
```

### Logo após emitir

A nota acabou de nascer, então é válida — não consulte a situação (o ADN ainda nem a recebeu,
~30 s):

```java
EmissaoResponse r = nfse.emitir(new EmissaoRequest(ambiente, xmlDps));
byte[] pdf = danfse.gerarPdf(r.xmlNfse());
```

### Endpoint que devolve o PDF

```java
@GetMapping(value = "/notas/{chave}/danfse", produces = MediaType.APPLICATION_PDF_VALUE)
public ResponseEntity<byte[]> danfse(@PathVariable String chave) {
    Nota nota = repo.buscarPorChave(chave);                         // XML guardado na emissão
    SituacaoNfse situacao = nfse.consultarSituacao(ambiente, chave); // cancelada? substituída?
    byte[] pdf = danfse.gerarPdf(DanfseRequest.de(nota.xml()).comSituacao(situacao));
    return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION,
                    "inline; filename=\"nfse-" + nota.numero() + ".pdf\"")
            .body(pdf);
}
```

Se a consulta de situação falhar (ADN fora do ar, 429), prefira mostrar o PDF com a situação que
você tem registrada no banco a não mostrar nada — mas registre o cancelamento no seu banco quando
**você** cancela, para não depender do ADN nesse caso.

### Imprimir notas descobertas pela distribuição (NSU)

A varredura traz notas e eventos misturados. Os eventos dizem quais notas foram canceladas, então
dá para imprimir sem uma consulta de situação por nota — agrupe os documentos por chave e deixe a
biblioteca derivar a situação, com a mesma regra de `consultarSituacao`:

```java
Map<String, List<DocumentoDistribuido>> porChave = todosOsDocumentos.stream()
        .collect(Collectors.groupingBy(DocumentoDistribuido::chaveAcesso));

porChave.forEach((chave, docs) -> {
    ConsultaEventosResponse daNota = new ConsultaEventosResponse(chave, docs);
    daNota.nfse().ifPresent(nota -> {
        byte[] pdf = danfse.gerarPdf(DanfseRequest.de(nota.xml()).comSituacao(daNota.situacao()));
        // salvar / enviar
    });
});
```

Não compare `tipoEvento` à mão: há eventos cujo nome começa com `CANCELAMENTO` e que **não**
cancelam a nota (`CANCELAMENTO_INDEFERIDO_ANALISE_FISCAL` é a recusa do pedido).

Isso só vale se você varreu **todos** os NSUs desde a emissão da nota; senão, use
`consultarSituacao` (respeitando o rate limit).

### Envio por e-mail

O e-mail do tomador está no XML, em `infDPS/toma/email`. Anexe o PDF **e o XML** — o XML é o
documento fiscal, o PDF é auxiliar.

### Regras do leiaute que a biblioteca já aplica

| Situação | O que sai no PDF |
|---|---|
| Nota de produção restrita (`tpAmb=2`) | "NFS-e SEM VALIDADE JURÍDICA" no cabeçalho |
| `comSituacao(CANCELADA)` | marca d'água diagonal "CANCELADA" |
| `comSituacao(SUBSTITUIDA)` | marca d'água "SUBSTITUÍDA" |
| `VALIDA`, `NAO_ENCONTRADA`, `CANCELAMENTO_EM_ANALISE` | sem marca d'água |
| Sem destinatário / sem intermediário | uma linha "… NÃO IDENTIFICADO NA NFS-e" no lugar do bloco |
| Destinatário = tomador | "O DESTINATÁRIO É O PRÓPRIO TOMADOR/ADQUIRENTE DA OPERAÇÃO" |
| Prestador emitente (`tpEmit=1`) | nome e endereço do prestador vêm de `infNFSe/emit`, já que a DPS não os traz |
| Campo vazio no XML | "-" (Nota 12) |
| Texto maior que o campo | cortado com "..." no limite da NT (ex.: Simples Nacional em 37 caracteres) |
| Totais aproximados dos tributos | linha sempre presente; "-" se o emitente não informou (Nota 10) |
| Competência após 2026 | some a linha de PIS/COFINS próprios (Nota 6) |
| Descrição do serviço longa | sai **inteira** até 2.000 caracteres (máximo do XSD), sempre em uma página |
| QR Code | `https://www.nfse.gov.br/ConsultaPublica/?tpc=1&chave=<chave>` |

### O que o DANFSe aceita

- **qualquer versão do leiaute** (v1.00, v1.01, NT 009) e **qualquer origem**: Emissor Nacional,
  sistema da Prefeitura de São Paulo, outros municípios. O XML é lido por nome de elemento, não
  por JAXB;
- validado em 27/10/2026 com 11 notas reais de produção da Comaho — emitidas por ela (pelo sistema
  da Prefeitura), canceladas e recebidas de fornecedores de São Paulo, Barueri (com IBS/CBS
  preenchido) e Belo Horizonte (Emissor Nacional).

### Boas práticas

- **Guarde o XML, não o PDF.** O PDF se regenera a qualquer momento, e com a situação atualizada:
  um PDF salvo antes do cancelamento continua dizendo que a nota é válida;
- gere sob demanda; é rápido (dezenas de milissegundos) e não usa rede;
- uma instância de `DanfseService` para a aplicação inteira.

### Limitações conhecidas

- fonte Liberation Sans, embutida, no lugar de Arial/Microsoft Sans Serif (proprietárias; mesmas
  métricas da Arial). O PDF fica com ~85 KB;
- descrições formatadas com espaços para alinhar colunas (alguns sistemas fazem "tabela" de itens
  assim) perdem o alinhamento — sem quebras de linha no XML não há como reconstruí-lo. Quebras de
  linha reais são respeitadas;
- ainda não há leiaute para os novos fatos geradores do IBS/CBS — a NT 008 promete nota própria;
- XML inválido ou com `DOCTYPE` lança `DanfseException`, e o parser do JDK imprime uma linha
  `[Fatal Error]` no stderr — é ruído, não falha da geração.

---

## 16. Erros

### Tipos

| Exceção | Quando |
|---|---|
| `IllegalArgumentException` / `IllegalStateException` | validação local — builder ou construtor de DTO. **Nada foi enviado.** A mensagem diz o método e a regra |
| `NfseException` | rejeição do fisco nas operações de escrita, falha HTTP, 429, 5xx; também `consultarPorChave` com chave inexistente |
| `DanfseException` | XML não é NFS-e, está malformado ou tem `DOCTYPE` |

### `NfseException`

```java
try {
    nfse.emitir(req);
} catch (NfseException e) {
    e.getCodigo();               // "E0084", "E1235"… ou o status HTTP ("404") se não houver código fiscal
    e.getMensagem();             // descrição; com vários apontamentos, todos vêm juntos
    e.getCorpoResposta();        // corpo bruto, para log
    e.isLimiteDeRequisicoes();   // 429 → espere e repita
    e.isServicoIndisponivel();   // 5xx → repita depois; NÃO é rejeição do documento
}
```

Distinga **rejeição fiscal** (corrigir o documento) de **indisponibilidade** (repetir depois). A
Sefin valida tudo e devolve **todos** os apontamentos de uma vez — corrija todos antes de reenviar.

### Códigos já encontrados

| Código | Significado | O que fazer |
|---|---|---|
| `E1235` | XML fora do schema da Sefin | leiaute errado para a rota — use `build(configuracao.leiaute(ambiente))` (1.2.0+; a 1.1.0 errava em produção a partir de 01/12); se persistir, saiu release nova: atualizar a biblioteca e escolher o leiaute novo na configuração |
| `E0084` | CNPJ sem estabelecimento no CNC do município | município não migrou o contribuinte; não é código |
| `E0120` | IM informada sem dados complementares no CNC | retire `prestadorInscricaoMunicipal` |
| `E0121`, `E0128`, `E0112` | nome/endereço/NIF do prestador com `tpEmit=1` | o builder já recusa |
| `E0625` | alíquota informada para ME/EPP no SN sem retenção | retire `aliquota` |
| `E9996` | emissão pelo tomador/intermediário | use `emitidaPeloPrestador()` |
| `E0006` | `tpAmb` diferente do ambiente | mesmo `TipoAmbiente` no builder e no request |
| `E0008` / `E0015` | `dhEmi` futura / competência posterior à emissão | a 1.1.0 recua a `dhEmi` 60 s (relógio da Sefin atrás do nosso) |
| `E1300` / `E1297` | alíquota > 5% / alíquota efetiva < 2% | |
| `E0822`–`E0824`, `E0827` | prazo, valor, tomador ou tributo recolhido no cancelamento | regra do município |
| `E2401` | chave não encontrada | |
| `E2404` | DPS sem NFS-e gerada | |
| `E1228` | prefixo de namespace no XML | não acontece com o builder; só se você editar o XML |

As regras completas estão nos anexos (`doc/anexos/ANEXO_I-*.xlsx`, aba `RN DPS_NFS-e`;
`ANEXO_II-*`, aba `RN EVENTO_PED.REG.EVENTO`).

---

## 17. Tabelas de domínio e utilitários

### `Documentos` — normalização e dígito verificador

```java
Documentos.cnpj("54.559.893/0001-39", "cnpj");   // "54559893000139", ou IllegalArgumentException
Documentos.cpf(valor, "cpf");
Documentos.cpfOuCnpj(valor, "documento");
Documentos.cep("04316-070", "cep");
Documentos.municipio("3550308", "municipio");
Documentos.telefone(valor, "telefone");
Documentos.chaveAcesso(chave, "chave");          // confere o DV
Documentos.apenasDigitos(valor);
```

Recusa DV errado e todos-os-dígitos-iguais. CNPJ alfanumérico (julho/2026 em diante) é aceito.

**A chave de acesso pode ter letras em dois trechos** (`Documentos.PADRAO_CHAVE_ACESSO`): a
inscrição federal (posições 10 a 23) e o fim do código numérico (46 a 49). A Sefin já gera chaves
assim na 1.02 — `…0000011DUZ1`, produção restrita, 31/12/2026. **Guarde a chave como texto, nunca
como número.** As letras valem `ASCII − 48` no DV, conferido contra essa chave real.

### Tabelas de domínio (catálogos oficiais embutidos)

A biblioteca traz, **dentro do jar** do `nfse-nacional-service`, seis tabelas geradas dos anexos
oficiais da NFS-e. Elas servem a dois propósitos: o próprio builder as usa para barrar código
inválido **antes** do envio, e o projeto consumidor pode usá-las para montar cadastros, combos e
validações sem baixar planilha nenhuma.

| Arquivo (`src/main/resources/tabelas/`) | Classe Java | Registros | Campo do leiaute | Origem |
|---|---|---|---|---|
| `servicos-nacionais-v1.01.tsv` | `ListaServicoNacional` | 338 | `cTribNac` | ANEXO_B v1.01 (22/01/2026), aba `LISTA.SERV.NAC.` |
| `nbs-v2.0.tsv` | `TabelaNbs` | 918 | `cNBS` | ANEXO_B v1.01, aba `LISTA.NBS_v2.0` |
| `municipios-ibge-v1.00.tsv` | `TabelaMunicipios` | 5.571 | `cLocEmi`, `cLocPrestacao`, `cLocIncid`, `cMun` | ANEXO_A v1.00 (10/12/2025), abas `TAB.MUN_IBGE` e `TAB.LOC.GERAL` |
| `paises-iso2-v1.00.tsv` | `TabelaPaises` | 250 | `cPais`, `cPaisPrestacao`, `cPaisResult` | ANEXO_A v1.00, aba `TAB.PAÍS_ISO2` |
| `indicadores-operacao-ibscbs-v1.01.tsv` | `TabelaIndicadoresOperacao` (leiaute de fevereiro) | 26 | `cIndOp` (IBS/CBS) | ANEXO_C v1.01 (22/01/2026) |
| `indicadores-operacao-ibscbs-anexo-vii-v1.03.00.tsv` | `TabelaIndicadoresOperacao` (NT 009) | 29 | `cIndOp` (IBS/CBS) | Anexo VII IndOp v1.03.00 (01/10/2026), aba `cIndOp Public`, linhas com `indNFSe` ou `indNFSe Via` |

Cada classe expõe a versão do anexo em `VERSAO_ANEXO` (ex.: `ListaServicoNacional.VERSAO_ANEXO`
= `"ANEXO_B v1.01 (20260122)"`). As tabelas são carregadas uma vez, na primeira chamada, e são
imutáveis — pode chamar de qualquer thread.

#### Formato dos arquivos

Texto UTF-8, **separado por TAB**, uma linha por registro. Linhas iniciadas por `#` são
comentário (origem e regras de geração). Sem cabeçalho de colunas.

```text
# servicos-nacionais-v1.01.tsv — cTribNac<TAB>descrição
010101	Análise e desenvolvimento de sistemas.
010401	Elaboração de programas de computadores, inclusive de jogos eletrônicos, …

# nbs-v2.0.tsv — cNBS (9 dígitos, sem pontos)<TAB>descrição
115021000	Serviços de projeto, desenvolvimento e instalação de aplicativos e programas não personalizados …

# municipios-ibge-v1.00.tsv — código IBGE<TAB>UF<TAB>nome   (UF vazia = localidade geral)
0000000		ÁGUAS MARÍTIMAS
3550308	SP	São Paulo

# paises-iso2-v1.00.tsv — ISO 3166-1 alpha-2<TAB>nome
US	Estados Unidos

# indicadores-operacao-ibscbs-v1.01.tsv — cIndOp<TAB>característica<TAB>local a identificar
020101	Execução de operações com bem imóvel, …	Localidade do imóvel (1)
100301	Execução dos demais serviços …	…

# indicadores-operacao-ibscbs-anexo-vii-v1.03.00.tsv — … <TAB>indNFSe<TAB>indNFSe Via
010103	Bem Móvel Material — Não presencial, com entrega …	Endereço do destinatário …	S	N
```

`TabelaIndicadoresOperacao.VERSAO_ANEXO`, `existe(cIndOp)`, `buscar(cIndOp)` e `todos()` respondem
pela tabela do leiaute mais recente; as sobrecargas com `LeiauteDps` e `versaoAnexo(leiaute)`, pela
de cada leiaute.

**Prefira as classes aos arquivos.** Os arquivos estão no classpath (dá para lê-los com
`getResourceAsStream("/tabelas/…")`), mas o nome muda quando a versão do anexo muda; as classes
não.

#### API

```java
// Lista de serviços nacional (cTribNac — 6 dígitos: item + subitem LC 116 + desdobro nacional)
ListaServicoNacional.existe("010401");                    // true
ListaServicoNacional.buscar("010401");                    // Optional<ServicoNacional(codigo, descricao)>
ListaServicoNacional.descricao("010401");                 // Optional<String>
ListaServicoNacional.todos();                             // Collection<ServicoNacional>, 338

// NBS 2.0 (cNBS — 9 dígitos)
TabelaNbs.existe("115021000");
TabelaNbs.descricao("115021000");                         // Optional<String>; vazio para 999999999
TabelaNbs.codigos();                                      // Collection<String>, 918
TabelaNbs.formatar("115021000");                          // "1.1502.10.00" — só exibição

// Municípios IBGE
TabelaMunicipios.existe("3550308");
TabelaMunicipios.buscar("3550308");                       // Optional<Municipio(codigoIbge, uf, nome)>
TabelaMunicipios.nome("3550308");                         // Optional<"São Paulo">
TabelaMunicipios.todos();                                 // Collection<Municipio>, 5.571
municipio.ehLocalidadeGeral();                            // true para 0000000 (Águas Marítimas)

// Países ISO2
TabelaPaises.existe("US");
TabelaPaises.nome("US");                                  // Optional<String>
TabelaPaises.codigos();                                   // 250

// Indicadores de operação IBS/CBS (cIndOp — 6 dígitos)
TabelaIndicadoresOperacao.existe("100301");
TabelaIndicadoresOperacao.buscar("100301");               // Optional<IndicadorOperacao(codigo, caracteristica, localAIdentificar)>
TabelaIndicadoresOperacao.todos();                        // 26
```

`buscar`/`existe` recebem o código **só com dígitos** (sem pontos) e **não aceitam `null`** em
`TabelaMunicipios.buscar` — trate campos opcionais antes.

#### Onde a biblioteca as usa sozinha

| Tabela | Usada por | Efeito |
|---|---|---|
| `ListaServicoNacional` | `DpsBuilder.servico(...)` | `cTribNac` fora da lista → `IllegalArgumentException` no `build()` |
| `TabelaNbs` | `DpsBuilder.codigoNbs(...)` | código inexistente ou nó de agrupamento → exceção |
| `TabelaIndicadoresOperacao` | `IbsCbsBuilder.codigoIndicadorOperacao(...)` e `DpsBuilder` ao montar | `cIndOp` fora de todas as tabelas, ou fora da do leiaute escolhido → exceção (`E0901`) |
| `ListaServicoNacional`, `TabelaMunicipios` | `NfseDecisaoJudicialBuilder` | preenche `xTribNac`, `xLocEmi`, `xLocPrestacao`, `xLocIncid` quando você não informa |
| `TabelaMunicipios` | `DanfseService` | completa nome do município e UF quando o XML só traz o código |

**`TabelaMunicipios` e `TabelaPaises` não são conferidas pelo `DpsBuilder`.** Ele só confere o
formato (7 dígitos para município). Se quiser barrar código IBGE inexistente antes do envio,
confira com `TabelaMunicipios.existe(...)` no seu código — a Sefin recusaria depois (`E0037` para o
local de emissão).

#### Usos típicos no projeto consumidor

```java
// Combo de serviços no cadastro do produto/contrato
List<ServicoNacional> servicos = ListaServicoNacional.todos().stream()
        .sorted(Comparator.comparing(ServicoNacional::codigo))
        .toList();

// Validação de cadastro antes de salvar
if (!ListaServicoNacional.existe(contrato.cTribNac())) {
    throw new ValidacaoException("Código de serviço inválido: " + contrato.cTribNac());
}

// Exibir "01.04.01 - Elaboração de programas…" na tela
String rotulo = ListaServicoNacional.descricao(c).map(d -> c + " - " + d).orElse(c);

// Município: nome e UF a partir do código IBGE salvo no cliente
TabelaMunicipios.buscar(cliente.codigoIbge())
        .map(m -> m.nome() + " / " + m.uf())
        .orElse("-");

// Autocomplete de município por nome
TabelaMunicipios.todos().stream()
        .filter(m -> m.nome().toLowerCase().startsWith(termo.toLowerCase()))
        .limit(20)
        .toList();
```

Se o consumidor precisar das tabelas no próprio banco (para joins ou relatórios), **importe a
partir das classes** (`todos()`), não copiando o `.tsv`: assim a carga acompanha a versão da
biblioteca instalada.

#### Armadilhas dos códigos

- **`cTribNac` tem 6 dígitos, `cTribMun` tem 3** — e a API de parametrização municipal quer os
  dois concatenados (9), via `ParametrosMunicipaisService.codigoServicoCompleto`;
- **o código da lista não é o "subitem da LC 116"**: o subitem 01.04 vira `010401` (com o
  desdobro `01`). O subitem 15.02 se abre em oito códigos (`150201`–`150208`);
- **a descrição oficial do `cTribNac` não é a descrição do serviço da nota**: em
  `servico(cTribNac, descricao)` a descrição é o texto livre do que foi prestado; a oficial a
  plataforma grava sozinha em `xTribNac`;
- **NBS só nos 9 dígitos.** Os níveis de agrupamento (5–8 dígitos) existem no anexo mas o XSD os
  recusa — por isso não estão na tabela. `999999999` é o genérico, aceito e sem descrição;
- **item 99 (`990101`)** é o único código sem incidência de ISSQN nem ICMS;
- **`0000000` (Águas Marítimas)** é uma "localidade geral", sem UF.

#### As tabelas envelhecem

São dado versionado no jar. Quando a Receita publicar anexo novo (código de serviço novo, NBS
nova, município criado), a biblioteca passa a recusar um código legítimo até ser atualizada. A
mensagem de erro cita a versão do anexo embutida, para tornar isso óbvio. Enquanto isso:

```java
DpsBuilder.novo() /* … */ .semValidacaoDeCatalogo()   // desliga a conferência de cTribNac e cNBS
```

A correção definitiva é regenerar o `.tsv` neste repositório a partir do anexo novo
(`doc/anexos/`) e reinstalar a biblioteca — ver "Tabelas de domínio geradas dos anexos" no
`CLAUDE.md`.

### `DataHoraFiscal`

```java
DataHoraFiscal.agora();   // OffsetDateTime em America/Sao_Paulo
DataHoraFiscal.formatar(instante);   // "2026-10-27T17:29:52-03:00" — sem fração, como o XSD exige
DataHoraFiscal.hoje();    // LocalDate em Brasília — use para a competência
```

Use em vez de `LocalDate.now()` se o servidor roda em UTC: perto da meia-noite, "hoje" em UTC já é
amanhã em Brasília, e a competência sairia no futuro (`E0015`).

---

## 18. Emissão por decisão judicial (bypass)

Só quando o município cadastrou uma decisão administrativa/judicial e autorizou o contribuinte.
Envia-se a **NFS-e inteira** — a responsabilidade pelo conteúdo é do contribuinte.

```java
DpsBuilder dps = /* monte como no fluxo normal */;
NfseDecisaoJudicialBuilder nj = NfseDecisaoJudicialBuilder.sobre(dps)
        .numeroNfse("240")
        .codigoNumerico("123456789")
        .incidencia("3550308", "São Paulo")
        .emitente("EMPRESA LTDA", "12345678",
                new NfseDecisaoJudicialBuilder.EnderecoEmitente(
                        "RUA X", "100", null, "CENTRO", "3550308", "SP", "01000000"))
        .aliquota(new BigDecimal("2.00"))
        .valores(new BigDecimal("1000.00"), new BigDecimal("20.00"), new BigDecimal("980.00"));
String chave = nj.chaveAcesso();   // conhecida antes do envio
nfse.emitirPorDecisaoJudicial(new EmissaoDecisaoJudicialRequest(ambiente, nj.build()));
```

Nunca exercitado contra a Sefin.

---

## 19. Testando o projeto consumidor

- **Testes unitários:** mocke `NfseService` (é interface). Use `DpsBuilder` de verdade — ele é
  puro, sem rede, e pegar erro de leiaute no teste é o ponto. `DanfseService` também roda sem
  rede: gere o PDF de um XML de fixture e verifique que não lança;
- **Testes de integração:** sempre `PRODUCAO_RESTRITA`. Notas lá não têm validade jurídica, mas
  **consomem a numeração da DPS** e ficam registradas — cancele as de teste;
- **nunca** emita em produção a partir de teste automatizado;
- guarde o `.pfx` fora do repositório (este repositório usa `certificado/`, no `.gitignore`).

---

## 20. Exemplo completo de serviço Spring

```java
@Service
@RequiredArgsConstructor
public class NotaFiscalServicoService {

    private final NfseService nfse;
    private final DanfseService danfse;
    private final CertificadoDigital certificado;
    private final NotaRepository repo;           // seu repositório
    private final SequenciaDps sequencia;        // sua sequência, transacional

    @Value("${app.nfse.ambiente:PRODUCAO_RESTRITA}")
    private TipoAmbiente ambiente;

    public Nota emitir(Pedido p) throws Exception {
        String numero = sequencia.proximo("1");

        DpsBuilder dps = DpsBuilder.novo()
                .ambiente(ambiente)
                .municipioEmissor("3550308")
                .identificacao("1", numero, DataHoraFiscal.hoje())
                .emitidaPeloPrestador()
                .prestadorCnpj(certificado.inscricaoFederal())
                .optanteSimplesNacionalMeEpp("1")
                .semRegimeEspecial()
                .tomadorCnpj(p.cnpjCliente(), p.nomeCliente())
                .servicoPrestadoNoMunicipio("3550308")
                .servico(p.codigoServico(), p.descricao())
                .valorServico(p.valor())
                .issqnTributavel()
                .issqnNaoRetido()
                .semTotalTributos();

        Nota nota = repo.save(Nota.pendente(dps.id(), numero));   // grava ANTES de enviar
        try {
            String xml = dps.build(configuracao.leiaute(ambiente));   // ConfiguracaoLeiaute injetada
            EmissaoResponse r = nfse.emitir(new EmissaoRequest(ambiente, xml));
            return repo.save(nota.autorizada(r.chaveAcesso(), r.xmlNfse()));
        } catch (NfseException e) {
            if (e.isServicoIndisponivel() || e.isLimiteDeRequisicoes()) {
                return repo.save(nota.aReprocessar(e.getMensagem()));   // job confere por idDps
            }
            return repo.save(nota.rejeitada(e.getCodigo(), e.getMensagem()));
        }
    }

    public byte[] pdf(Nota nota) {
        SituacaoNfse situacao = nfse.consultarSituacao(ambiente, nota.chave());
        return danfse.gerarPdf(DanfseRequest.de(nota.xml()).comSituacao(situacao));
    }

    public void cancelar(Nota nota, String motivo) {
        CancelamentoResponse r = nfse.cancelar(CancelamentoRequest.de(ambiente, nota.chave(), "1", motivo));
        repo.save(nota.cancelada(r.xmlEvento()));
    }
}
```

Para o reprocessamento: `consultarPorIdDps(new ConsultaDpsRequest(ambiente, nota.idDps()))` — se
`gerada()`, recupere a nota pela chave; senão, reenvie o mesmo XML.

---

## 21. Checklist e armadilhas

Antes de emitir:

- [ ] Bean `CertificadoDigital` com truststore que cobre **Sefin e ADN**;
- [ ] `TipoAmbiente` igual no builder e no request;
- [ ] série/número de DPS de uma sequência própria, sem repetição, sem zeros à esquerda;
- [ ] `idDps` persistido **antes** do envio;
- [ ] prestador só com CNPJ/CPF e contato (sem nome, endereço, NIF, e sem IM em SP);
- [ ] `cTribNac` de 6 dígitos válido; `cTribMun` de **3**; NBS de 9;
- [ ] alíquota só quando cabe (nunca para ME/EPP no SN sem retenção);
- [ ] um dos `semTotalTributos`/`totalTributos*`;
- [ ] tributação conforme o perfil do emitente (seção 9) — caso fora do perfil, perguntar antes;
- [ ] competência ≤ hoje em Brasília (`DataHoraFiscal.hoje()`);
- [ ] leiaute da `ConfiguracaoLeiaute` (1.2.0+), com `nfse.nacional.leiaute-producao` definido;
- [ ] o convênio (`consultarConvenio`) só explica um `E0084`; não barra — SP responde `0` e emite.

Depois de emitir:

- [ ] guardar `chaveAcesso` e `xmlNfse`;
- [ ] situação por `consultarSituacao`, nunca pelo `cStat`;
- [ ] não confiar no ADN logo após a operação (em geral ~30 s; um cancelamento levou mais de 1 h) — confirme pela Sefin;
- [ ] PDF com `comSituacao(...)`.

Armadilhas que já custaram tempo:

- **HTTP/2:** a Sefin derruba conexões HTTP/2. O cliente da biblioteca fixa HTTP/1.1 — se
  substituir o `NfseHttpClient`, mantenha isso;
- **ADN de produção e o `.pfx` só com a folha:** o JDK não enviava o certificado, e o erro era
  `SSLException: Tag mismatch`. Já corrigido dentro da biblioteca (`KeyManagerDoEmitente`); se
  aparecer de novo, rode com `-Djavax.net.debug=ssl:handshake`;
- **`aderenteEmissorNacional = true` não significa que se pode emitir** — use
  `contribuintesEmitemPeloPadraoNacional()`;
- **leiaute muda sem mudar de versão:** os arquivos da NT 009 continuam chamando-se `v1.01`. O
  sinal de mudança é o `E1235`. Quando aparecer, atualize a biblioteca;
- **429 tem cara de erro de documento** se você logar só o corpo (vem HTML). Cheque
  `isLimiteDeRequisicoes()`;
- **fuso:** servidor em UTC gera competência "amanhã" depois das 21h de Brasília — use
  `DataHoraFiscal`.

### Datas a acompanhar

| Data | O quê |
|---|---|
| ~30/10/2026 | próximo release da NT 009 em produção restrita (move `indDest`/`dest`) |
| **01/11/2026** | optantes do Simples de São Paulo passam a emitir obrigatoriamente pelo Emissor Nacional (Resolução CGSN 191/2026) — produção no leiaute de fevereiro: `LeiauteDps.FEVEREIRO_2026` |
| ~~01/12/2026~~ | **não aconteceu:** produção não trocou de leiaute em `/SefinNacional`. Em 08/12/2026 abriu a rota `/v2` (NT 009 1.02) ao lado da antiga |
| a anunciar | desligamento da 1.01 em `/SefinNacional` — "será divulgada oportunamente em nova Nota Técnica"; adequação recomendada até 01/01/2027. Para migrar: `nfse.nacional.leiaute-producao=NT009_DEZEMBRO_2026` |
| prevista | release 4 da NT 009 (Simples: `cAtvSN`, `regApIBSCBSSN`) — entra no catálogo como leiaute novo |

