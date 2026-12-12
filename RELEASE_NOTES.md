# Release notes

## v2.0.1

Rilascio del 2026-12-12, per la linea GovPay 3.10.

Le stampe passano da JasperReports ad Apache FOP con lo stesso aspetto, i testi
seguono la specifica pagoPA 3.5 e l'avviso bilingue è corretto in più punti.
Attenzione ai loghi della ricevuta, che cambiano formato (vedi sotto).

### 🖨️ Stampa con Apache FOP

- I PDF di avvisi semplici, postali e bilingui, violazioni del codice della strada
  e ricevute sono generati con **Apache FOP** (XSLT + XSL-FO) al posto di
  JasperReports (issue #37). L'API REST è invariata; la ricevuta accetta importi
  pari a 0.
- Aspetto delle stampe invariato, verificato su 71 casi di riferimento confrontati
  con i PDF Jasper. I layout sono in `src/main/resources/fop` e si modificano a
  mano; guida in `script/fop/README.md`, regressione con `RegressioneLayoutTest`.
- **QR code e DataMatrix** a norma della specifica pagoPA 3.5 e del manuale Poste
  per la stampa in proprio: QR versione 4 con correzione M, DataMatrix 52x52, entrambi
  di 25 mm con almeno 3 mm di bianco attorno; DataMatrix a 13 mm dal bordo destro;
  autorizzazione Poste in grigio al 70%. Contenuto dei codici invariato.
- Rimossi JasperReports, dynamicreports e i template `.jrxml`/`.jasper`, con le
  dipendenze collegate. FOP usa PDFBox per i font: `fontbox` e `pdfbox-io` sono
  forzati alla 3.0.8.

### ⚠️ Loghi come byte dell'immagine (modifica incompatibile)

- I loghi di avviso e ricevuta sono campi binari: il JSON porta il base64 dei byte
  dell'immagine (PNG, JPEG, GIF, SVG, BMP o TIFF), e il servizio ne riconosce il
  tipo dal contenuto (issue #38).
- Un logo che non si può stampare non blocca più il documento, che esce senza quel
  logo e con un `WARN` nel log (campo, codice fiscale dell'ente, causa): formato
  non riconosciuto, immagine troncata o danneggiata, SVG malformato o con risorse
  esterne, che per sicurezza non vengono caricate. Prima un formato non
  riconosciuto rispondeva `400` e un PNG troncato `503`; gli SVG rotti uscivano
  già senza logo, ma con l'errore di FOP nel log, URI data compresa (issue #67,
  come link-it/govpay#902 nel core).
- **Ricevuta:** `creditor_logo` e `pagopa_logo` passano da stringa con la URI data
  (`data:image/png;base64,...`) a `format: binary`. I client devono mandare il
  base64 dell'immagine senza il prefisso `data:`: la forma precedente risponde
  `400`.
- **Avviso:** `first_logo` e `second_logo` accettano i byte dell'immagine e, per
  compatibilità, anche la forma usata finora (la URI data codificata in base64).

### 🚦 Violazione del Codice della Strada

- **Avviso bilingue** italiano e tedesco: con `second_language` l'avviso ha una
  pagina con le due bande di pagamento, importo scontato e ridotto. `language` deve
  essere `it` e `second_language.language` `de`; non è disponibile con il bollettino
  postale e la causale non può superare 110 caratteri per lingua: negli altri casi la
  richiesta risponde `422` (issue #76).
- **Avviso postale:** due pagine, ciascuna con importo scontato e ridotto e le
  diciture della violazione. Prima le due pagine erano stampate come rate uniche,
  senza diciture, con "Puoi pagare per intero oppure in 1 rate." (issue #73).

### 📮 Avviso postale con più pagine

- Con soglie o violazione del Codice della Strada gli IBAN devono avere tutti lo
  stesso intestatario, perché la stampa ne usa uno solo per il documento. Prima
  l'avviso veniva stampato con l'intestatario dell'ultimo IBAN su tutte le pagine;
  ora la richiesta risponde `422`.

### 📝 Testi e grafica della specifica pagoPA 3.5

- Disclaimer sull'importo con il testo della specifica 3.5: "In fase di
  pagamento l'importo potrebbe subire aumenti (per sanzioni, interessi, costi
  di notifica o altri fattori) o riduzioni (per sgravi o note di credito)."
  Nel bilingue, traduzioni ufficiali in tedesco e sloveno. Il testo
  personalizzato con `informativa_importo` resta invariato (issue #45).
- Violazione del codice della strada: disclaimer sull'importo sopra le
  scadenze, come nel modello 3.5; il testo sulla giacenza è quello breve del
  modello (issue #45).
- Canali digitali ("Paga con l'app IO"): nuovo campo opzionale
  `creditor.pay_on_website` (default `false`). Se `true` la stampa riporta
  "oppure sul sito di <business_name>, dal tuo Home Banking, ...", altrimenti
  "oppure dal tuo Home Banking, ...", come nella specifica 3.5 (issue #47).
  **Cambia il comportamento degli avvisi postali**, che finora riportavano
  sempre "oppure sul sito del tuo Ente Creditore": senza `pay_on_website` la
  frase sul sito non compare più.
- Avviso bilingue a rate: niente più "null" nella scadenza della pagina
  principale e numero di rata tradotto corretto ("Obrok 2" invece di "Obrok
  Rata 2") (issue #55).
- Avviso bilingue con un numero pari di rate: la banda di pagamento della prima
  pagina riporta l'importo della rata 1, coerente con il suo QR code (prima
  riportava il totale del piano rateale); con il bollettino, il bollettino della
  prima pagina ha ora conto e DataMatrix. Il totale resta in "Quanto e quando
  pagare" (issue #59).
- Avviso bilingue secondo il modello 3.5 "Avviso con seconda lingua": titoli
  ("Dove pagare?", "Dati per il pagamento"), canali digitali e sul territorio, nota
  del QR code, note sulle rate e etichette dei dati con le stringhe ufficiali in
  tedesco e sloveno; `creditor.pay_on_website` anche nel bilingue. La sezione
  "Dove pagare" ha una riga in più e la parte sotto della prima pagina scende di
  12 pt (issue #56).
- Avviso bilingue con soglie in giorni (senza `due_date`): scadenze tradotte
  correttamente, "Innerhalb von 30 Tagen" / "Nach 60 Tagen" in tedesco (prima
  "Innerhalb von 30 tagen" / "Über 60 tage") e "v 30 dneh" / "po 60 dneh" in
  sloveno (prima "v 30 dnevi" / "po 60 dnevi") (issue #66).
- Avviso bilingue: i testi della seconda lingua sono in grigio `#7C7C7B`, il
  grigio della specifica, al posto di `#999999` (issue #46).
- Avviso bilingue con soglie e `due_date`: la soglia resta "entro / oltre N giorni"
  in entrambe le lingue; prima diventava "Entro il <data>", anche per una soglia
  OLTRE. Con soglie e senza rata unica l'avviso ha la pagina principale e la nota
  sull'importo (issue #76).
- Avviso bilingue con seconda lingua inglese o francese: etichette `en` e `fr`.
  Prima la richiesta, ammessa dal contratto, rispondeva `400` («Label non
  disponibili per la lingua») (issue #76).
- Avviso bilingue a rate: titoli delle pagine delle rate corretti in tedesco
  ("Rate 2 und 3" invece di "Bewerten sie 2 und 3") e sloveno ("Obroka 1 in 2"
  invece di "Obroka 1 e 2") (issue #76).
- Avviso bilingue senza `due_date` su una rata o sulla rata unica: si stampa solo
  il nome della rata ("Rata 1 · Obrok st. 1", "Rata unica · Enkratni obrok"),
  come nell'avviso solo italiano. Prima restavano etichette come "Rata 1 entro il"
  senza data e nel bollettino il numero della rata compariva due volte (issue #71).
- Avviso bilingue: bollettino postale, nota 3, scadenze delle rate e nota
  sull'importo valorizzati correttamente nelle due lingue. Nuovo campo opzionale
  `informativa_importo` in `NoticeMetadata`: se valorizzato sostituisce il testo
  standard della nota sull'importo, con la stringa vuota la nota non si stampa
  (issue #34).

### 🔌 API

- Errori del client in formato `application/problem+json`: un path inesistente
  risponde `404`, un metodo non supportato `405` con l'header `Allow`, un
  `Content-Type` non supportato `415` invece di `400`.
- Ogni risposta porta un transaction id generato dal servizio e un correlation id
  letto da `X-Correlation-ID` o `X-Request-ID` (generato se assente). Entrambi
  compaiono nel log, così una stampa si collega alla richiesta del componente
  chiamante.

### 🔒 Sicurezza

- Rimossa la suppression OWASP di **CVE-2026-6009** (JasperReports): la libreria
  non è più tra le dipendenze, e la scansione dell'immagine non ha più eccezioni.
- Swagger UI alla versione di govpay-bom (5.36.0), con le correzioni di DOMPurify
  (issue #51).
- Pipeline: scansione dell'immagine Docker con Trivy e Grype (issue #40) e
  caricamento dell'SBOM su Dependency-Track.

### 🐳 Docker

- Runtime delle immagini Docker portato a **JDK 25** (solo runtime; il target di
  compilazione resta Java 21, build e CI invariati). Base image aggiornata da
  `eclipse-temurin:21-jre-alpine` a `eclipse-temurin:25-jre-alpine` in
  `docker/govpay-stampe/Dockerfile.github` e `Dockerfile.daFile`.
- Rimosso `container/Dockerfile` (base rockylinux), che la pipeline non costruiva
  né distribuiva.
- Tolte dai Dockerfile `LOGGING_DIRECTORYPATH` e `LOGGING_FILEPREFIX`, che nessun
  componente leggeva: il file di log resta definito da `LOGGING_FILE_NAME`.
  L'entrypoint non scrive più tracing e stderr della JVM in
  `/tmp/entrypoint_debug.log`: lo stderr torna in `docker logs`.
- `docker-compose.yml` pubblica la porta 10003 del servizio invece della 8080.

### 📈 Osservabilità

- Aggiunta la dipendenza `micrometer-registry-prometheus`: esposto l'endpoint di
  scrape Prometheus `/actuator/prometheus`.
- Esposti via web solo gli endpoint actuator `health` e `prometheus`, configurabili
  con `MANAGEMENT_ENDPOINTS`; istogrammi e bucket espliciti (100 ms - 5 s) per le
  latenze delle richieste e tag comune `application=govpay-stampe-api`.

### ⚙️ Configurazione

- Tolta `spring.jackson.default-property-inclusion=non_null` da
  `application.properties`: era senza effetto, il JSON prodotto non cambia.

### 📋 Artefatti rilasciati

- `govpay-stampe-api-2.0.1.jar`
- `govpay-stampe-api-2.0.1.war`
- `release-reports-2.0.1.zip` (OWASP, JaCoCo, OSV SARIF, SBOM CycloneDX, licenses)
- Docker image: `linkitaly/govpay-stampe-api:2.0.1`

### 🔧 Compatibilità

- Runtime Docker: JDK 25 (LTS) — target di compilazione: JDK 21
- Spring Boot 4.1.3 / Spring Framework 7.0.11 / Jackson 3
- Parent BOM: `org.gov4j.govpay:govpay-bom:2.0.6`
- `govpay-common` 2.0.5

---

## v2.0.0

Rilascio del 2026-07-07.

Release maggiore: migrazione dell'intero stack a **Spring Boot 4.x / Spring
Framework 7.x / Jackson 3**. Il salto di major version riflette il cambio di
baseline delle dipendenze (nuovo parent BOM 2.0.0) e le modifiche non
retrocompatibili a livello di API Jackson e Spring.

### 🚀 Migrazione a Spring Boot 4 / Spring Framework 7 / Jackson 3

- **Jackson 2 → Jackson 3** (package `tools.jackson`): l'`ObjectMapper` è ora
  immutabile e configurato tramite builder. La personalizzazione del mapper
  primario (timezone + deserializer custom per i campi `Resource` via
  `SimpleModule`) è migrata da `Jackson2ObjectMapperBuilderCustomizer` al nuovo
  `JsonMapperBuilderCustomizer` in `Application`. Ripristinata l'inclusione dei
  campi `null` nelle risposte (`ALWAYS`), che Jackson 3 omette per default. Il
  supporto a `java.time` è ora integrato in `jackson-databind` (rimossi il modulo
  `JavaTimeModule` e la dipendenza `jackson-datatype-jsr310`). Le API di
  lettura/scrittura sollevano l'unchecked `JacksonException`; i (de)serializer
  custom (`ResourceDeserializer`, `ResourceSerializer`) non possono più ricevere
  un tipo gestito `null` (passata la classe esplicita).
- **Spring Framework 7**: `javax.annotation.Nullable` → JSpecify
  `org.jspecify.annotations.Nullable`; `javax.annotation.PostConstruct` →
  `jakarta.annotation.PostConstruct` nei service.
- **Dipendenze**: rimosso `spring-boot-starter-hateoas` (non utilizzato); rimossa
  `javax.annotation-api`; `swagger-annotations` v1 (`io.swagger`) →
  `io.swagger.core.v3` (versioni gestite dal BOM); aggiunto
  `spring-boot-webmvc-test` per lo slice `@AutoConfigureMockMvc` (in Spring Boot 4
  è in un modulo dedicato).
- **Test**: allineati a Jackson 3 e al nuovo import di `@AutoConfigureMockMvc`;
  helper di test (`ObjectMapperUtils`, `ResourceSerializer`) migrati a Jackson 3.

### 🔒 Sicurezza

Aggiunte due suppression OWASP Dependency-Check (falsi positivi / non applicabili
nel contesto di stampe-api):

- **CVE-2026-6009** (JasperReports, deserializzazione Java → RCE, CVSS 8.7):
  non applicabile. L'applicazione usa esclusivamente template `.jasper` bundlati
  nel JAR e l'API REST accetta solo dati JSON, senza caricamento di template o
  oggetti serializzati esterni (stesso vettore già analizzato per CVE-2025-10492).
  Nessun fix disponibile nella serie 6.x (ultima 6.21.5); il fix è solo nella 7.x,
  incompatibile con `dynamicreports-core 6.20.1` e i template attuali.
- **CVE-2026-54515** (jackson-databind, CVSS 6.9): falso positivo. L'advisory
  ufficiale (GHSA-5jmj-h7xm-6q6v) circoscrive la vulnerabilità a Jackson 3
  `>= 3.1.0, < 3.1.4` (corretta in 3.1.4, versione già in uso via BOM); OSS Index
  la associa erroneamente all'artefatto Jackson 2 transitivo (`jackson-databind
  2.21.4`, presente solo per la generazione della doc OpenAPI), non interessato.

### 🛠️ Pipeline CI

- Cache OWASP Dependency-Check **version-aware**: la chiave include
  `owasp.plugin.version` letta dal pom, così il bump del plugin invalida la cache
  evitando incompatibilità di schema del DB NVD (allineamento a `govpay-common`).
- `refresh-owasp-db.yml`: versione della CLI dependency-check derivata dal pom
  (non più hardcoded) e URL di download aggiornato a `github.com/dependency-check`.

### 📋 Artefatti rilasciati

- `govpay-stampe-api-2.0.0.jar`
- `govpay-stampe-api-2.0.0.war`
- `release-reports-2.0.0.zip` (OWASP, JaCoCo, OSV SARIF, SBOM CycloneDX, licenses)
- Docker image: `linkitaly/govpay-stampe-api:2.0.0`

### 🔧 Compatibilità

- JDK 21
- Spring Boot 4.1.0 / Spring Framework 7.0.8 / Jackson 3
- Parent BOM: `org.gov4j.govpay:govpay-bom:2.0.0`

---

## v1.2.4

Rilascio del 2026-05-12.

### 🔒 Sicurezza / Qualità del codice

Risoluzione segnalazioni SonarCloud `java:S4507` ("Debug features should be
disabled in production"):

- **`BaseAvvisoMapper.java`**: sostituita la chiamata `e.printStackTrace()` nel
  catch del metodo `mapLogo` con `logger.error("Errore durante la lettura del
  logo", e)` via SLF4J, coerente con il pattern già adottato negli altri
  service del progetto (es. `AvvisoPagamentoService`). Dichiarato il `Logger`
  nell'interfaccia, aggiunti i relativi import e rimossi i commenti di debug
  residui.
- **`RestResponseEntityExceptionHandler.java`**: rimossa la chiamata
  `ex.printStackTrace()` nel metodo `handleAllInternalExceptions`. Era
  ridondante perché la riga precedente già esegue `restLogger.error("...", ex)`
  che logga lo stack trace via SLF4J.

### 📋 Artefatti rilasciati

- `govpay-stampe-api-1.2.4.jar`
- `govpay-stampe-api-1.2.4.war`
- `release-reports-1.2.4.zip` (OWASP, JaCoCo, OSV SARIF, SBOM CycloneDX, licenses)
- Docker image: `linkitaly/govpay-stampe-api:1.2.4`

### 🔧 Compatibilità

- JDK 21
- Spring Boot 3.2.5
- Parent BOM: `org.gov4j.govpay:govpay-bom:1.1.3`

---

## v1.2.3

Rilascio del 2026-05-06.

### 🔒 Sicurezza

- **Risoluzione vulnerabilità GHSA-2rwm-xv5j-777p**: sostituita la dipendenza di test
  `org.glassfish:javax.json:1.1.4` (non più mantenuta, segnalata da OSV Scanner tramite
  alias CPE come `org.eclipse.parsson:parsson:1.0.0`) con `org.eclipse.parsson:parsson:1.1.7`.
  Allineati gli import dei test (`UC_1_ViolazioneCdsFailTest`, `UC_3_AvvisoStandardFailTest`,
  `UC_7_RicevutaFailTest`, `UC_11_AvvisoRidottoFailTest`) da `javax.json.*` a `jakarta.json.*`.
- **GHSA-7c3f-cg9x-f3gr** (jasperreports 6.21.5, deserializzazione Java RCE,
  CVSS 9.8): classificata come falso positivo nel contesto di stampe-api perché
  i template `.jasper` sono bundlati nel JAR e l'input proviene da REST API
  validata via `SemanticValidator`, non da fonti esterne non fidate. Eccezione
  registrata in `src/main/resources/osv/falsePositives/osv-scanner.toml` e
  caricata dal job `osv-scan` tramite il flag `--config` (path corretto
  ripristinato).

### 📦 Aggiornamento dipendenze

- Aggiornato parent POM `org.gov4j.govpay:govpay-bom` da **1.1.2** a **1.1.3**.

### 🛠️ Pipeline CI

#### Nuove integrazioni
- **OSV Scanner**: aggiunto job `osv-scan` basato sul reusable workflow
  `google/osv-scanner-action@v2.3.5` per la scansione delle vulnerabilità sulle
  dipendenze dichiarate in `pom.xml`. Esecuzione su push a `main` e tag (override
  via `FORCE_OSV_JOB`); il job blocca `release`.
- **SBOM CycloneDX**: nuovo job `sbom` che genera la SBOM (json + xml) tramite
  `cyclonedx-maven-plugin` (schema 1.6) e pubblica l'artifact `sbom-report`.
  Gated su push a `main` / tag, con override `FORCE_SBOM_JOB` e disabilitazione
  via `DISABLE_SBOM_JOB`.
- **Refresh DB OWASP**: nuovo workflow `refresh-owasp-db.yml` che aggiorna il
  DB NVD ogni notte alle 03:00 UTC (o on-demand) per garantire una cache calda
  alla pipeline principale.

#### Ottimizzazioni e refactoring
- Cache DB OWASP Dependency-Check basata sulla data corrente (invece che su
  `github.sha`), `actions/cache@v5`, flag `-DautoUpdate=false` su cache-hit
  giornaliero per evitare il download completo del DB NVD.
- GitHub Actions allineate a `govpay-bom`: `actions/checkout@v6`,
  `actions/setup-java@v5`, `actions/upload-artifact@v7`,
  `actions/download-artifact@v7`.
- Job `release` ristrutturato: tutti i report (OWASP, JaCoCo, OSV SARIF, SBOM,
  third-party-licenses) raccolti nell'unico archivio `release-reports-<tag>.zip`
  insieme al file `<tag>_actions_run.txt` con il link alla pipeline run. La
  GitHub release allega WAR, JAR e questo ZIP.
- Pipeline allineata strutturalmente a `govpay-fdr-batch`: cleanup header e
  commenti inline, banner di sezione, formattazione uniforme con righe vuote tra
  step, log NVD_API_KEY semplificato.
- Rimosso dal job `osv-scan` il flag `--allow-no-lockfiles` (non necessario
  con `--lockfile` esplicito); corretto il path di `--config` per puntare al
  file effettivo `./src/main/resources/osv/falsePositives/osv-scanner.toml`.

#### Analisi licenze
- Aggiornato `analyze_licenses.py` (allineato a `govpay-fdr-batch`).
- Ripristinate le voci LICENSE_DB necessarie alle dipendenze di stampe-api:
  `BSD License 2.0` (jaxen), `BSD 3-clause License w/nuclear disclaimer`
  (jai-imageio-core), `GNU Lesser General Public Licence` UK spelling
  (jfree jcommon). Reintegrato `net.sourceforge.barbecue:barbecue` nel dict
  di artifact noti.

### 📋 Artefatti rilasciati

- `govpay-stampe-api-1.2.3.jar`
- `govpay-stampe-api-1.2.3.war`
- `release-reports-1.2.3.zip` (OWASP, JaCoCo, OSV SARIF, SBOM CycloneDX, licenses)
- Docker image: `linkitaly/govpay-stampe-api:1.2.3`

### 🔧 Compatibilità

- JDK 21
- Spring Boot 3.2.5
- Parent BOM: `org.gov4j.govpay:govpay-bom:1.1.3`
