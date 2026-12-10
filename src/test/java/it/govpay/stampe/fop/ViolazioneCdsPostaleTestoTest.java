package it.govpay.stampe.fop;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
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
 * Testo delle pagine della violazione del codice della strada con il bollettino postale: due pagine, una per
 * importo, con le diciture e i termini dell'avviso non postale e senza i testi dell'avviso a rate e con l'informativa sulla variazione dell'importo.
 * Il testo viene dall'area tree di FOP, la pagina impaginata.
 */
@DisplayName("Test testo della violazione CdS con bollettino postale")
class ViolazioneCdsPostaleTestoTest {

	private static final String FOGLIO = "violazione-cds.xsl";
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

	/** Il testo di ogni pagina, parole separate da uno spazio. */
	private static List<String> paginePostali() throws Exception {
		String xml = Files.readString(Path.of("src", "test", "resources", "regressione-layout", "violazione-cds", "cds-postale.xml"))
				.replace(">" + RegressioneLayoutTest.SEGNAPOSTO_LOGO + "<", ">" + logo + "<");
		JAXBContext contesto = InputStampa.contesto(FOGLIO);
		JAXBElement<?> elemento = InputStampa.leggi(FOGLIO, contesto, new StreamSource(new StringReader(xml)));
		String areaTree = new String(motore.genera(FOGLIO, contesto, elemento, MimeConstants.MIME_FOP_AREA_TREE, 0), StandardCharsets.UTF_8);
		List<String> pagine = new ArrayList<>();
		for (String pagina : areaTree.split("<pageViewport")) {
			Matcher m = PAROLA.matcher(pagina);
			StringBuilder sb = new StringBuilder();
			while (m.find()) {
				sb.append(m.group(1)).append(' ');
			}
			if (sb.length() > 0) {
				pagine.add(sb.toString().replace(' ', ' ').replaceAll("\\s+", " ").trim());
			}
		}
		return pagine;
	}

	@Test
	void sonoDuePaginePerImporto() throws Exception {
		assertEquals(2, paginePostali().size());
	}

	@Test
	void laPrimaPaginaEQuellaDelRidotto() throws Exception {
		String pagina = paginePostali().get(0);
		assertTrue(pagina.contains("IMPORTO RIDOTTO"), pagina);
		assertTrue(pagina.contains("Importo ridotto"), pagina);
		assertTrue(pagina.contains("dal 6º al 60º giorno dalla notifica del verbale"), pagina);
		// ogni pagina riporta entrambi gli importi con i rispettivi termini
		assertTrue(pagina.contains("Importo scontato del 30% 150,00 Euro"), pagina);
		assertTrue(pagina.contains("entro 5 giorni dalla notifica del verbale"), pagina);
		assertTrue(pagina.contains("Importo ridotto 50,00 Euro"), pagina);
		assertTrue(pagina.contains("BOLLETTINO POSTALE PA"), pagina);
		assertFalse(pagina.contains("IMPORTO SCONTATO"), pagina);
	}

	@Test
	void laSecondaPaginaEQuellaDelloScontato() throws Exception {
		String pagina = paginePostali().get(1);
		assertTrue(pagina.contains("IMPORTO SCONTATO DEL 30%"), pagina);
		assertTrue(pagina.contains("Importo scontato del 30%"), pagina);
		assertTrue(pagina.contains("entro 5 giorni dalla notifica del verbale"), pagina);
		assertTrue(pagina.contains("Importo scontato del 30% 150,00 Euro"), pagina);
		assertTrue(pagina.contains("Importo ridotto 50,00 Euro"), pagina);
		assertTrue(pagina.contains("dal 6º al 60º giorno dalla notifica del verbale"), pagina);
		assertTrue(pagina.contains("BOLLETTINO POSTALE PA"), pagina);
		assertFalse(pagina.contains("IMPORTO RIDOTTO"), pagina);
	}

	@Test
	void nonCiSonoITestiDelloAvvisoARate() throws Exception {
		for (String pagina : paginePostali()) {
			assertFalse(pagina.contains("Rata unica"), pagina);
			assertFalse(pagina.contains("Puoi pagare"), pagina);
			assertTrue(pagina.contains("Scegli l'importo corretto per i termini previsti"), pagina);
			assertTrue(pagina.contains("l’importo potrebbe subire aumenti (per sanzioni, interessi, costi di notifica o altri fattori) o riduzioni"), pagina);
		}
	}
}
