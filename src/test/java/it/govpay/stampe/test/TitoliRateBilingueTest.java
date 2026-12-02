package it.govpay.stampe.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import it.govpay.stampe.Application;
import it.govpay.stampe.beans.Languages;
import it.govpay.stampe.beans.PaymentNotice;
import it.govpay.stampe.config.LabelAvvisiConfiguration.LabelAvvisiProperties;
import it.govpay.stampe.costanti.LabelAvvisiCostanti;
import it.govpay.stampe.mapper.AvvisoPagamentoBilingueMapper;
import it.govpay.stampe.model.v2.AvvisoPagamentoInput;
import it.govpay.stampe.model.v2.PaginaAvvisoDoppia;
import it.govpay.stampe.model.v2.RataAvviso;
import it.govpay.stampe.test.utils.AvvisiPagamentoFactory;

/**
 * Titoli delle pagine delle rate nell'avviso bilingue: l'elenco dei numeri di rata nella lingua secondaria usa la
 * congiunzione di quella lingua, non quella italiana, e le parole delle sue etichette.
 */
@SpringBootTest(classes = Application.class)
@DisplayName("Test Titoli delle pagine delle rate nell'avviso bilingue")
@ActiveProfiles("test")
class TitoliRateBilingueTest {

	@Autowired
	AvvisiPagamentoFactory avvisiPagamentoFactory;

	@Autowired
	AvvisoPagamentoBilingueMapper bilingueMapper;

	@Autowired
	@Qualifier("labelAvvisiProperties")
	LabelAvvisiProperties labelAvvisiProperties;

	private String etichetta(Languages lingua, String nome, Object... numeri) {
		Map<String, String> label = this.bilingueMapper.getLabelLingua(lingua, this.labelAvvisiProperties);
		return this.bilingueMapper.getLabel(label, nome, numeri);
	}

	@Test
	void titoliInTedesco() {
		assertEquals("Rate 4", etichetta(Languages.DE, LabelAvvisiCostanti.LABEL_ELENCO_RATE_1, 4));
		assertEquals("Rate 2 und 3", etichetta(Languages.DE, LabelAvvisiCostanti.LABEL_ELENCO_RATE_2, 2, 3));
	}

	@Test
	void titoliInSloveno() {
		assertEquals("Obrok št. 4", etichetta(Languages.SL, LabelAvvisiCostanti.LABEL_ELENCO_RATE_1, 4));
		assertEquals("Obroka 2 in 3", etichetta(Languages.SL, LabelAvvisiCostanti.LABEL_ELENCO_RATE_2, 2, 3));
	}

	@Test
	void titoliInItaliano() {
		assertEquals("Rata 4", etichetta(Languages.IT, LabelAvvisiCostanti.LABEL_ELENCO_RATE_1, 4));
		assertEquals("Rate 2 e 3", etichetta(Languages.IT, LabelAvvisiCostanti.LABEL_ELENCO_RATE_2, 2, 3));
	}

	@ParameterizedTest
	@EnumSource(value = Languages.class, names = { "DE", "SL" })
	void titoliDelleCoppieDiRateDiUnAvvisoBilingue(Languages lingua) {
		PaymentNotice avviso = this.avvisiPagamentoFactory.creaPaymentNoticeConRate(5, false);
		avviso.getSecondLanguage().setLanguage(lingua);
		AvvisoPagamentoInput input = this.bilingueMapper.toPaymentNoticeAvvisoPagamentoInput(
				LoggerFactory.getLogger(TitoliRateBilingueTest.class), avviso, this.labelAvvisiProperties);

		List<String> titoli = new ArrayList<>();
		for (Object pagina : input.getPagine().getSingolaOrDoppia()) {
			if (pagina instanceof PaginaAvvisoDoppia p) {
				for (RataAvviso rata : p.getRata()) {
					if (rata.getElencoRateTra() != null) {
						titoli.add(rata.getElencoRateTra());
					}
				}
			}
		}

		assertFalse(titoli.isEmpty());
		String congiunzione = lingua == Languages.DE ? " und " : " in ";
		String parola = lingua == Languages.DE ? "Rate " : "Obrok";
		titoli.forEach(t -> {
			assertTrue(t.startsWith(parola), t);
			assertFalse(t.contains(" e "), t);
			assertFalse(t.contains("Bewerten"), t);
		});
		assertTrue(titoli.stream().anyMatch(t -> t.contains(congiunzione)), titoli.toString());
	}
}
