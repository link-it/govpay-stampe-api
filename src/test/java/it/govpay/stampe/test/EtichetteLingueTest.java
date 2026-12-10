package it.govpay.stampe.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import it.govpay.stampe.Application;
import it.govpay.stampe.config.LabelAvvisiConfiguration.LabelAvvisiProperties;

/**
 * Etichette di tutte le lingue: ognuna ha le stesse chiavi dell'italiano (per il tedesco manca solo la variante
 * "Paga con l'app IO", sostituita da "Paga online"), con gli stessi segnaposto, e quelle di inglese e francese,
 * che corrispondono alle stringhe ufficiali pagoPA, non sono vuote.
 */
@SpringBootTest(classes = Application.class)
@DisplayName("Test Etichette di tutte le lingue")
@ActiveProfiles("test")
class EtichetteLingueTest {

	private static final Pattern SEGNAPOSTO = Pattern.compile("\\{\\d+\\}");

	/** Chiavi che il tedesco non ha: usa "Paga online" al posto di "Paga con l'app IO". */
	private static final Set<String> SENZA_TEDESCO = Set.of("paga_app_testo", "paga_app_testo_sito");

	/** Chiavi dell'avviso di violazione bilingue, disponibile solo in italiano e tedesco. */
	private static final Set<String> SOLO_ITALIANO_E_TEDESCO = Set.of("violazione_cds_scadenza_scontato_banda", "violazione_cds_scadenza_ridotto_banda",
			"violazione_cds_importo_scontato", "violazione_cds_importo_ridotto", "violazione_cds_calcolo_scadenze_titolo", "violazione_cds_calcolo_scadenze",
			"violazione_cds_giacenza_titolo", "violazione_cds_giacenza", "violazione_cds_scegli_importo");

	/** Etichette vuote per scelta: nel layout bilingue compare solo il sito. */
	private static final Set<String> VUOTE_PER_SCELTA = Set.of("dove");

	@Autowired
	@Qualifier("labelAvvisiProperties")
	LabelAvvisiProperties labelAvvisiProperties;

	private Map<String, String> lingua(String codice) {
		Map<String, String> etichette = switch (codice) {
			case "it" -> this.labelAvvisiProperties.getIt();
			case "sl" -> this.labelAvvisiProperties.getSl();
			case "de" -> this.labelAvvisiProperties.getDe();
			case "en" -> this.labelAvvisiProperties.getEn();
			case "fr" -> this.labelAvvisiProperties.getFr();
			default -> throw new IllegalArgumentException(codice);
		};
		assertNotNull(etichette, "etichette non configurate per " + codice);
		return etichette;
	}

	private static Set<String> segnaposto(String testo) {
		Set<String> trovati = new TreeSet<>();
		Matcher matcher = SEGNAPOSTO.matcher(testo);
		while (matcher.find()) {
			trovati.add(matcher.group());
		}
		return trovati;
	}

	@ParameterizedTest
	@ValueSource(strings = { "sl", "de", "en", "fr" })
	void stesseChiaviDellItaliano(String codice) {
		Set<String> attese = new TreeSet<>(lingua("it").keySet());
		if (codice.equals("de")) {
			attese.removeAll(SENZA_TEDESCO);
		} else {
			attese.removeAll(SOLO_ITALIANO_E_TEDESCO);
		}
		assertEquals(attese, new TreeSet<>(lingua(codice).keySet()));
	}

	@ParameterizedTest
	@ValueSource(strings = { "sl", "de", "en", "fr" })
	void stessiSegnapostoDellItaliano(String codice) {
		Map<String, String> differenze = new TreeMap<>();
		lingua(codice).forEach((chiave, testo) -> {
			Set<String> attesi = segnaposto(lingua("it").get(chiave));
			if (!attesi.equals(segnaposto(testo))) {
				differenze.put(chiave, testo + " (attesi " + attesi + ")");
			}
		});
		assertTrue(differenze.isEmpty(), differenze.toString());
	}

	@ParameterizedTest
	@ValueSource(strings = { "en", "fr" })
	void nessunaEtichettaVuotaInInglese(String codice) {
		lingua(codice).forEach((chiave, testo) -> {
			if (!VUOTE_PER_SCELTA.contains(chiave)) {
				assertFalse(testo.isBlank(), codice + "." + chiave + " vuota");
			}
		});
	}

	@ParameterizedTest
	@ValueSource(strings = { "it", "sl", "de", "en", "fr" })
	void nessunApostrofoNelleEtichetteConSegnaposto(String codice) {
		// le etichette con segnaposto passano da MessageFormat, per cui l'apostrofo ASCII e' un carattere di escape
		lingua(codice).forEach((chiave, testo) -> assertFalse(!segnaposto(testo).isEmpty() && testo.contains("'"),
				codice + "." + chiave + ": " + testo));
	}

	@Test
	void sogliaInGiorniInInglese() {
		assertEquals("Within {0} days", lingua("en").get("entro"));
		assertEquals("After {0} days", lingua("en").get("oltre"));
	}
}
