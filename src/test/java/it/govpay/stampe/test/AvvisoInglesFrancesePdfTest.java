package it.govpay.stampe.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import it.govpay.stampe.Application;
import it.govpay.stampe.beans.Languages;
import it.govpay.stampe.beans.PaymentNotice;
import it.govpay.stampe.test.costanti.Costanti;
import it.govpay.stampe.test.serializer.ObjectMapperUtils;
import it.govpay.stampe.test.utils.AvvisiPagamentoFactory;
import tools.jackson.databind.ObjectMapper;

/**
 * Avviso bilingue con inglese o francese come seconda lingua: il PDF viene prodotto per rata unica, rate, soglie e
 * bollettino postale; l'inglese e il francese come lingua principale sono accettati come le altre lingue.
 */
@SpringBootTest(classes = Application.class)
@AutoConfigureMockMvc
@DisplayName("Test Avviso con inglese e francese")
@ActiveProfiles("test")
class AvvisoInglesFrancesePdfTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	AvvisiPagamentoFactory avvisiPagamentoFactory;

	private final ObjectMapper mapper = ObjectMapperUtils.createObjectMapper();

	private void verificaPdf(PaymentNotice avviso) throws Exception {
		MvcResult result = this.mockMvc.perform(post(Costanti.STANDARD_PATH)
				.content(this.mapper.writeValueAsString(avviso))
				.contentType(MediaType.APPLICATION_JSON))
				.andExpect(status().isCreated())
				.andReturn();

		assertEquals(MediaType.APPLICATION_PDF_VALUE, result.getResponse().getHeader("Content-Type"));
		byte[] pdf = result.getResponse().getContentAsByteArray();
		assertTrue(pdf.length > 1000);
		assertEquals("%PDF", new String(pdf, 0, 4, StandardCharsets.US_ASCII));
	}

	private PaymentNotice conSecondaLingua(PaymentNotice avviso, Languages lingua) {
		avviso.getSecondLanguage().setLanguage(lingua);
		return avviso;
	}

	@ParameterizedTest
	@EnumSource(value = Languages.class, names = { "EN", "FR" })
	void rataUnica(Languages lingua) throws Exception {
		verificaPdf(conSecondaLingua(this.avvisiPagamentoFactory.creaPaymentNoticeFull(), lingua));
	}

	@ParameterizedTest
	@EnumSource(value = Languages.class, names = { "EN", "FR" })
	void rate(Languages lingua) throws Exception {
		verificaPdf(conSecondaLingua(this.avvisiPagamentoFactory.creaPaymentNoticeConRate(3, true), lingua));
	}

	@ParameterizedTest
	@EnumSource(value = Languages.class, names = { "EN", "FR" })
	void soglie(Languages lingua) throws Exception {
		verificaPdf(conSecondaLingua(this.avvisiPagamentoFactory.creaPaymentNoticeConSoglie(2, true, false, true), lingua));
	}

	@ParameterizedTest
	@EnumSource(value = Languages.class, names = { "EN", "FR" })
	void bollettinoPostale(Languages lingua) throws Exception {
		verificaPdf(conSecondaLingua(this.avvisiPagamentoFactory.creaPaymentNoticeConSoglie(2, true, true, true), lingua));
	}

	@Test
	void ingleseComeLinguaPrincipale() throws Exception {
		PaymentNotice avviso = this.avvisiPagamentoFactory.creaPaymentNoticeFull();
		avviso.setLanguage(Languages.EN);
		verificaPdf(avviso);
	}
}
