package it.govpay.stampe.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayInputStream;

import jakarta.json.Json;
import jakarta.json.JsonObject;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import tools.jackson.databind.ObjectMapper;

import it.govpay.stampe.Application;
import it.govpay.stampe.beans.CdsViolation;
import it.govpay.stampe.beans.Languages;
import it.govpay.stampe.beans.NoticeMetadataSecondLanguage;
import it.govpay.stampe.test.costanti.Costanti;
import it.govpay.stampe.test.serializer.ObjectMapperUtils;
import it.govpay.stampe.test.utils.AvvisiPagamentoFactory;

@SpringBootTest(classes = Application.class)
@AutoConfigureMockMvc
@DisplayName("Test avviso di violazione CdS bilingue")
@ActiveProfiles("test")
class UC_14_ViolazioneCdsBilingueTest {

	@Autowired
	private MockMvc mockMvc;

	private ObjectMapper mapper = ObjectMapperUtils.createObjectMapper();

	@Autowired
	AvvisiPagamentoFactory avvisiPagamentoFactory;

	private CdsViolation bilingue(Languages seconda, String titolo) {
		CdsViolation v = this.avvisiPagamentoFactory.creaCdsViolation();
		NoticeMetadataSecondLanguage s = new NoticeMetadataSecondLanguage();
		s.setBilinguism(true);
		s.setLanguage(seconda);
		s.setTitle(titolo);
		v.setSecondLanguage(s);
		return v;
	}

	private JsonObject rifiutata(CdsViolation v) throws Exception {
		MvcResult result = this.mockMvc.perform(post(Costanti.CDS_VIOLATION_PATH)
				.content(this.mapper.writeValueAsString(v))
				.contentType(MediaType.APPLICATION_JSON))
				.andExpect(status().isUnprocessableEntity())
				.andReturn();
		JsonObject problem = Json.createReader(new ByteArrayInputStream(result.getResponse().getContentAsByteArray())).readObject();
		assertEquals(422, problem.getInt("status"));
		return problem;
	}

	@Test
	void UC_14_01_TedescoOk() throws Exception {
		MvcResult result = this.mockMvc.perform(post(Costanti.CDS_VIOLATION_PATH)
				.content(this.mapper.writeValueAsString(bilingue(Languages.DE, "Zahlungsgrund Beispiel")))
				.contentType(MediaType.APPLICATION_JSON))
				.andExpect(status().isCreated())
				.andReturn();
		assertEquals(MediaType.APPLICATION_PDF_VALUE, result.getResponse().getHeader(HttpHeaders.CONTENT_TYPE));
		assertNotNull(result.getResponse().getHeader(HttpHeaders.CONTENT_DISPOSITION));
		assertTrue(result.getResponse().getContentAsByteArray().length > 1000);
	}

	@Test
	void UC_14_02_ConBollettinoPostaleRifiutata() throws Exception {
		CdsViolation v = bilingue(Languages.DE, "Zahlungsgrund Beispiel");
		v.setPostal(true);
		assertTrue(rifiutata(v).getString("detail").contains("bollettino postale"));
	}

	@Test
	void UC_14_03_SecondaLinguaDiversaDalTedescoRifiutata() throws Exception {
		for (Languages lingua : new Languages[] { Languages.EN, Languages.FR, Languages.SL }) {
			assertTrue(rifiutata(bilingue(lingua, "Titel")).getString("detail").contains("solo in italiano e tedesco"), lingua.name());
		}
	}

	@Test
	void UC_14_04_PrimaLinguaDiversaDallItalianoRifiutata() throws Exception {
		CdsViolation v = bilingue(Languages.DE, "Zahlungsgrund Beispiel");
		v.setLanguage(Languages.EN);
		assertTrue(rifiutata(v).getString("detail").contains("solo in italiano e tedesco"));
	}

	@Test
	void UC_14_05_CausaleTroppoLungaRifiutata() throws Exception {
		String lunga = "x".repeat(111);
		CdsViolation v = bilingue(Languages.DE, lunga);
		assertTrue(rifiutata(v).getString("detail").contains("110 caratteri"));
		CdsViolation w = bilingue(Languages.DE, "Zahlungsgrund Beispiel");
		w.setTitle(lunga);
		assertTrue(rifiutata(w).getString("detail").contains("110 caratteri"));
	}

	@Test
	void UC_14_06_CausaleAlLimiteOk() throws Exception {
		String limite = "x".repeat(110);
		CdsViolation v = bilingue(Languages.DE, limite);
		v.setTitle(limite);
		this.mockMvc.perform(post(Costanti.CDS_VIOLATION_PATH)
				.content(this.mapper.writeValueAsString(v))
				.contentType(MediaType.APPLICATION_JSON))
				.andExpect(status().isCreated());
	}
}
