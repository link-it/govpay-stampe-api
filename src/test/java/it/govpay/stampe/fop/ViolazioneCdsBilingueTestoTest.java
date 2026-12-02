package it.govpay.stampe.fop;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.xml.transform.stream.StreamSource;

import org.apache.fop.apps.MimeConstants;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import jakarta.xml.bind.JAXBContext;
import jakarta.xml.bind.JAXBElement;

/**
 * Testo della violazione del codice della strada bilingue (italiano e tedesco): una pagina con le due bande di
 * pagamento, ciascuna con il proprio importo, e ogni dicitura prima in tedesco e poi in italiano.
 * Il testo viene dall'area tree di FOP, la pagina impaginata.
 */
@DisplayName("Test testo della violazione CdS bilingue")
class ViolazioneCdsBilingueTestoTest {

	private static final String FOGLIO = "violazione-cds-bilingue.xsl";
	private static final Pattern PAROLA = Pattern.compile("<word[^>]*>([^<]*)</word>");

	private static MotoreFop motore;
	private static String logo;

	@BeforeAll
	static void prepara() throws Exception {
		motore = new MotoreFop();
		try (InputStream is = MotoreFop.apri("logo_encoded.txt")) {
			logo = new String(Base64.getMimeDecoder().decode(is.readAllBytes()), StandardCharsets.UTF_8).trim();
		}
	}

	private static String areaTree(String caso) throws Exception {
		String xml = Files.readString(Path.of("src", "test", "resources", "regressione-layout", "violazione-cds-bilingue", caso + ".xml"))
				.replace(">" + RegressioneLayoutTest.SEGNAPOSTO_LOGO + "<", ">" + logo + "<");
		JAXBContext contesto = InputStampa.contesto(FOGLIO);
		JAXBElement<?> elemento = InputStampa.leggi(FOGLIO, contesto, new StreamSource(new StringReader(xml)));
		return new String(motore.genera(FOGLIO, contesto, elemento, MimeConstants.MIME_FOP_AREA_TREE, 0), StandardCharsets.UTF_8);
	}

	private static String testo(String areaTree) {
		Matcher m = PAROLA.matcher(areaTree);
		StringBuilder sb = new StringBuilder();
		while (m.find()) {
			sb.append(m.group(1)).append(' ');
		}
		return sb.toString().replaceAll("\\s+", " ").trim();
	}

	@Test
	void unaSolaPagina() throws Exception {
		assertEquals(1, areaTree("cds-bilingue").split("<pageViewport").length - 1);
		assertEquals(1, areaTree("cds-bilingue-due-loghi-testi-lunghi").split("<pageViewport").length - 1);
	}

	@Test
	void ogniDiciturasInTedescoEInItaliano() throws Exception {
		String t = testo(areaTree("cds-bilingue"));
		assertTrue(t.contains("ZAHLUNGSMITTEILUNG · AVVISO DI PAGAMENTO"), t);
		assertTrue(t.contains("WIEVIEL UND WANN BEZAHLEN? · QUANTO E QUANDO PAGARE?"), t);
		assertTrue(t.contains("WO BEZAHLEN? · DOVE PAGARE?"), t);
		assertTrue(t.contains("Um 30% reduzierter Betrag Importo scontato del 30%"), t);
		assertTrue(t.contains("Reduzierter Betrag Importo ridotto"), t);
		assertTrue(t.contains("Innerhalb von 5 Tagen nach Zustellung des Berichts entro 5 giorni dalla notifica del verbale"), t);
		assertTrue(t.contains("vom 6ten bis 60ten Tag ab Zustellungsdatum dal 6º al 60º giorno dalla notifica del verbale"), t);
		assertTrue(t.contains("Wie werden die Fristen berechnet?"), t);
		assertTrue(t.contains("Come si calcolano le scadenze?"), t);
		assertTrue(t.contains("Come si calcolano le scadenze?"), t);
		assertTrue(t.contains("Come succede in caso di giacenza?") || t.contains("Cosa succede in caso di giacenza?"), t);
		assertTrue(t.contains("Den zur eigenen Frist passenden Bereich auswählen. · Scegli l'importo corretto per i termini previsti"), t);
	}

	@Test
	void leDueBandeHannoCiascunaIlProprioImporto() throws Exception {
		String t = testo(areaTree("cds-bilingue"));
		assertTrue(t.contains("UM 30% REDUZIERTER BETRAG · IMPORTO SCONTATO DEL 30%"), t);
		assertTrue(t.contains("REDUZIERTER BETRAG · IMPORTO RIDOTTO"), t);
		assertEquals(2, occorrenze(t, "Empfänger · Destinatario"), t);
		assertEquals(2, occorrenze(t, "Zahlungsgrund · Oggetto del pagamento"), t);
		assertEquals(2, occorrenze(t, "CBILL-Kodex Cod. CBILL"), t);
		assertEquals(2, occorrenze(t, "Zahlungskodex Cod. Avviso"), t);
		assertTrue(t.contains("Euro 150,00") || t.contains("150,00 Euro"), t);
		assertTrue(t.contains("Euro 50,00") || t.contains("50,00 Euro"), t);
	}

	@Test
	void nonCiSonoITestiDelBollettinoPostale() throws Exception {
		String t = testo(areaTree("cds-bilingue"));
		assertFalse(t.contains("BOLLETTINO"), t);
		assertFalse(t.contains("POSTALE"), t);
	}

	@Test
	void conTestiLunghiLaCausaleDelleDueLingueEPerIntera() throws Exception {
		String t = testo(areaTree("cds-bilingue-due-loghi-testi-lunghi"));
		assertTrue(t.contains("Art. 142 Abs. 8 Straßenverkehrsordnung: Geschwindigkeitsüberschreitung, Romstraße Nr. 118, Gemeinde Bozen"), t);
		assertTrue(t.contains("Art. 142 comma 8 codice della strada: velocita' superiore ai limiti, via Roma civico 118, comune di Bolzano"), t);
	}

	private static int occorrenze(String t, String parte) {
		int n = 0;
		for (int i = t.indexOf(parte); i >= 0; i = t.indexOf(parte, i + 1)) {
			n++;
		}
		return n;
	}
}
