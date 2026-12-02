package it.govpay.stampe.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import it.govpay.stampe.Application;
import it.govpay.stampe.beans.PaymentNotice;
import it.govpay.stampe.config.LabelAvvisiConfiguration.LabelAvvisiProperties;
import it.govpay.stampe.mapper.AvvisoPagamentoBilingueMapper;
import it.govpay.stampe.model.v2.AvvisoPagamentoInput;
import it.govpay.stampe.model.v2.PaginaAvvisoDoppia;
import it.govpay.stampe.model.v2.PaginaAvvisoSingola;
import it.govpay.stampe.model.v2.RataAvviso;
import it.govpay.stampe.test.utils.AvvisiPagamentoFactory;

/**
 * Soglie nell'avviso bilingue: il testo della soglia ("Entro 30 giorni", "Oltre 60 giorni") e' nelle etichette e la
 * rata non ha la data, perche' i layout bilingue la preferiscono e stamperebbero "Entro il <data>" in entrambe le
 * lingue. {@code due_date} e' ammessa nella richiesta, ma per le soglie non cambia il testo.
 */
@SpringBootTest(classes = Application.class)
@DisplayName("Test Soglie nell'avviso bilingue")
@ActiveProfiles("test")
class SoglieBilingueTest {

	@Autowired
	AvvisiPagamentoFactory avvisiPagamentoFactory;

	@Autowired
	AvvisoPagamentoBilingueMapper bilingueMapper;

	@Autowired
	@Qualifier("labelAvvisiProperties")
	LabelAvvisiProperties labelAvvisiProperties;

	/**
	 * Le rate delle soglie: stanno nelle pagine doppie; la pagina singola e' la rata unica o, senza, la prima soglia
	 * (che nel numero pari e' ripetuta anche nelle doppie).
	 */
	private List<RataAvviso> rateDelleSoglie(PaymentNotice avviso) {
		AvvisoPagamentoInput input = this.bilingueMapper.toPaymentNoticeAvvisoPagamentoInput(
				LoggerFactory.getLogger(SoglieBilingueTest.class), avviso, this.labelAvvisiProperties);
		List<RataAvviso> rate = new ArrayList<>();
		for (Object pagina : input.getPagine().getSingolaOrDoppia()) {
			if (pagina instanceof PaginaAvvisoDoppia p) {
				rate.addAll(p.getRata());
			} else if (pagina instanceof PaginaAvvisoSingola s && avviso.getFull() == null
					&& avviso.getReducedPayments().size() % 2 == 1) {
				rate.add(s.getRata());
			}
		}
		return rate;
	}

	@ParameterizedTest(name = "{0} soglie, rata unica={1}, postale={2}")
	@CsvSource({ "1,false,false", "2,false,false", "3,false,false", "2,true,false", "2,false,true", "3,true,true" })
	void leSoglieConDataNonHannoLaDataNellaRata(int soglie, boolean rataUnica, boolean postale) {
		PaymentNotice avviso = this.avvisiPagamentoFactory.creaPaymentNoticeConSoglie(soglie, rataUnica, postale, true);
		avviso.getReducedPayments().forEach(s -> assertNotNull(s.getDueDate()));

		List<RataAvviso> rate = rateDelleSoglie(avviso);

		assertEquals(soglie, rate.size());
		rate.forEach(r -> assertNull(r.getData()));
	}

	@ParameterizedTest(name = "postale={0}")
	@CsvSource({ "false", "true" })
	void ilTestoDellaSogliaConDataEQuelloDeiGiorni(boolean postale) {
		PaymentNotice avviso = this.avvisiPagamentoFactory.creaPaymentNoticeConSoglie(2, false, postale, true);

		List<RataAvviso> rate = rateDelleSoglie(avviso);

		assertEquals("Entro 30 giorni", rate.get(0).getScadenza());
		assertEquals("v 30 dneh", rate.get(0).getScadenzaTra());
		assertEquals("Oltre 60 giorni", rate.get(1).getScadenza());
		assertEquals("po 60 dneh", rate.get(1).getScadenzaTra());
	}

	@ParameterizedTest(name = "postale={0}")
	@CsvSource({ "false", "true" })
	void ilTestoDellaSogliaSenzaDataEQuelloDeiGiorni(boolean postale) {
		PaymentNotice avviso = this.avvisiPagamentoFactory.creaPaymentNoticeConSoglie(2, false, postale, true);
		avviso.getReducedPayments().forEach(s -> s.setDueDate(null));

		List<RataAvviso> rate = rateDelleSoglie(avviso);

		assertEquals("Entro 30 giorni", rate.get(0).getScadenza());
		assertEquals("Oltre 60 giorni", rate.get(1).getScadenza());
		rate.forEach(r -> assertNull(r.getData()));
	}

	private AvvisoPagamentoInput input(PaymentNotice avviso) {
		return this.bilingueMapper.toPaymentNoticeAvvisoPagamentoInput(
				LoggerFactory.getLogger(SoglieBilingueTest.class), avviso, this.labelAvvisiProperties);
	}

	/** Struttura delle pagine come "S" (singola) o "D<n>" (doppia con n rate). */
	private String struttura(AvvisoPagamentoInput input) {
		StringBuilder sb = new StringBuilder();
		for (Object pagina : input.getPagine().getSingolaOrDoppia()) {
			if (sb.length() > 0) {
				sb.append(' ');
			}
			sb.append(pagina instanceof PaginaAvvisoDoppia d ? "D" + d.getRata().size() : "S");
		}
		return sb.toString();
	}

	@ParameterizedTest(name = "{0} soglie senza rata unica, postale={1}: {2}")
	@CsvSource({ "1,false,S", "2,false,S D2", "3,false,S D2", "4,false,S D4", "1,true,S", "2,true,S D2", "3,true,S D2" })
	void senzaRataUnicaLaPaginaPrincipaleRiportaLaPrimaSoglia(int soglie, boolean postale, String attesa) {
		PaymentNotice avviso = this.avvisiPagamentoFactory.creaPaymentNoticeConSoglie(soglie, false, postale, true);
		String primoCodice = avviso.getReducedPayments().get(0).getNoticeNumber();

		AvvisoPagamentoInput input = input(avviso);

		assertEquals(attesa.replace("D4", "D2 D2"), struttura(input));
		PaginaAvvisoSingola principale = (PaginaAvvisoSingola) input.getPagine().getSingolaOrDoppia().get(0);
		assertEquals("Entro 30 giorni", principale.getRata().getScadenza());
		assertNull(principale.getRata().getData());
		assertNotNull(principale.getRata().getCodiceAvviso());
		assertEquals(primoCodice.replaceAll("(.{4})", "$1 ").trim(), principale.getRata().getCodiceAvviso());
	}

	@ParameterizedTest(name = "{0} soglie con rata unica")
	@CsvSource({ "1", "2", "3" })
	void conRataUnicaLaPaginaPrincipaleResta(int soglie) {
		PaymentNotice avviso = this.avvisiPagamentoFactory.creaPaymentNoticeConSoglie(soglie, true, false, true);

		AvvisoPagamentoInput input = input(avviso);

		String attesa = soglie == 1 ? "S D1" : soglie == 2 ? "S D2" : "S D2 D1";
		assertEquals(attesa, struttura(input));
	}

	@ParameterizedTest(name = "{0} soglie")
	@CsvSource({ "1", "2", "3" })
	void senzaRataUnicaLaNotaSullImportoEInNota1(int soglie) {
		PaymentNotice avviso = this.avvisiPagamentoFactory.creaPaymentNoticeConSoglie(soglie, false, false, true);

		AvvisoPagamentoInput input = input(avviso);

		assertNotNull(input.getEtichette().getItaliano().getNota1());
		assertNotNull(input.getEtichette().getTraduzione().getNota1());
		assertNull(input.getEtichette().getItaliano().getNota2());
	}
}
