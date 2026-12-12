package it.govpay.stampe.validator;

import java.util.List;
import java.util.Objects;

import jakarta.validation.constraints.NotNull;

import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import it.govpay.stampe.beans.Amount;
import it.govpay.stampe.beans.CdsViolation;
import it.govpay.stampe.beans.Creditor;
import it.govpay.stampe.beans.Iban;
import it.govpay.stampe.beans.Languages;
import it.govpay.stampe.beans.NoticeMetadataSecondLanguage;
import it.govpay.stampe.beans.Instalment;
import it.govpay.stampe.beans.PaymentNotice;
import it.govpay.stampe.beans.ThresholdPayment;
import it.govpay.stampe.exception.UnprocessableEntityException;

@Component
public class SemanticValidator {

	/** Caratteri della causale, per lingua, che l'avviso di violazione bilingue stampa per intero. */
	static final int LUNGHEZZA_MASSIMA_CAUSALE_BILINGUE = 110;

	private static int lunghezza(String testo) {
		return testo == null ? 0 : testo.length();
	}

	public void validazioneSemanticaViolazioneCds(CdsViolation cdsViolation) {
		this.validazioneSemanticaAmount(cdsViolation.getDiscountedAmount(), cdsViolation.getPostal());
		this.validazioneSemanticaAmount(cdsViolation.getReducedAmount(), cdsViolation.getPostal());
		NoticeMetadataSecondLanguage secondaLingua = cdsViolation.getSecondLanguage();
		if(secondaLingua != null) {
			// l'unico modello bilingue della violazione e' quello senza bollettino postale, in italiano e tedesco
			if(Boolean.TRUE.equals(cdsViolation.getPostal())) {
				throw new UnprocessableEntityException("L'avviso di violazione del codice della strada bilingue non e' disponibile con il bollettino postale");
			}
			if(cdsViolation.getLanguage() != Languages.IT || secondaLingua.getLanguage() != Languages.DE) {
				throw new UnprocessableEntityException("L'avviso di violazione del codice della strada bilingue e' disponibile solo in italiano e tedesco");
			}
			if(lunghezza(cdsViolation.getTitle()) > LUNGHEZZA_MASSIMA_CAUSALE_BILINGUE || lunghezza(secondaLingua.getTitle()) > LUNGHEZZA_MASSIMA_CAUSALE_BILINGUE) {
				throw new UnprocessableEntityException("Nell'avviso di violazione del codice della strada bilingue la causale, in ciascuna lingua, non puo' superare " + LUNGHEZZA_MASSIMA_CAUSALE_BILINGUE + " caratteri");
			}
		}
		if(Boolean.TRUE.equals(cdsViolation.getPostal())) {
			List<Iban> ibanPerPagina = List.of(cdsViolation.getReducedAmount().getIban(),
					cdsViolation.getDiscountedAmount().getIban());
			this.validazioneSemanticaIntestatarioPostaleUnico(ibanPerPagina, cdsViolation.getCreditor());
		}
	}

	public void validazioneSemanticaPaymentNotice(PaymentNotice paymentNotice) {
		// rata unica o rate o soglie obbligatorie
		List<Instalment> instalments = paymentNotice.getInstalments();
		Amount full = paymentNotice.getFull();
		List<ThresholdPayment> reducedPayments = paymentNotice.getReducedPayments();

		boolean hasInstalments = instalments != null && !instalments.isEmpty();
		boolean hasReducedPayments = reducedPayments != null && !reducedPayments.isEmpty();

		if(full == null && !hasInstalments && !hasReducedPayments) {
			throw new UnprocessableEntityException("Indicare la rata unica, almeno una rata o almeno un pagamento in forma ridotta");
		}

		// mutua esclusivita' tra rate e soglie
		if(hasInstalments && hasReducedPayments) {
			throw new UnprocessableEntityException("Non e' possibile indicare sia rate che pagamenti in forma ridotta");
		}

		// validazione semantica coppia iban/postale
		if(full != null) {
			this.validazioneSemanticaAmount(full, paymentNotice.getPostal());
		}

		if(hasInstalments) {
			for (Instalment instalment : instalments) {
				this.validazioneSemanticaInstalment(instalment, paymentNotice.getPostal());
			}
		}

		if(hasReducedPayments) {
			for (ThresholdPayment thresholdPayment : reducedPayments) {
				this.validazioneSemanticaThresholdPayment(thresholdPayment, paymentNotice.getPostal());
			}
			if(Boolean.TRUE.equals(paymentNotice.getPostal())) {
				List<Iban> ibanPerSoglia = reducedPayments.stream().map(ThresholdPayment::getIban).toList();
				this.validazioneSemanticaIntestatarioPostaleUnico(ibanPerSoglia, paymentNotice.getCreditor());
			}
		}
	}


	/**
	 * {@code AvvisoPagamentoInput.intestatarioContoCorrentePostale} e' un campo UNICO per tutto
	 * il documento ({@code BaseAvvisoMapper#impostaDatiPostaliNellaRata} lo sovrascrive a ogni
	 * importo processato, mai un dato per pagina/rata): con piu' pagine che risolvono IBAN con
	 * intestatari diversi, le pagine precedenti mostrerebbero in stampa l'intestatario
	 * dell'ultima pagina processata, non il proprio. Soluzione temporanea (non il dato per
	 * pagina/rata, che richiederebbe toccare l'XSD e i layout FOP): rifiutare
	 * esplicitamente intestatari diversi tra le pagine, invece di stampare in silenzio quello
	 * sbagliato. Si applica a {@code reducedPayments} (un IBAN per soglia) e alla violazione
	 * del Codice della Strada: il documento finale ha piu' pagine che condividono quel campo unico.
	 */
	private void validazioneSemanticaIntestatarioPostaleUnico(List<Iban> ibanPerPagina, Creditor creditor) {
		String intestatarioEnte = creditor != null ? creditor.getBusinessName() : null;
		List<String> intestatari = ibanPerPagina.stream()
				.map(iban -> this.risolviIntestatarioPostale(iban, intestatarioEnte))
				.toList();

		String primoIntestatario = intestatari.isEmpty() ? null : intestatari.get(0);
		for (String intestatario : intestatari) {
			if(!Objects.equals(primoIntestatario, intestatario)) {
				throw new UnprocessableEntityException("Con piu' pagine e avviso postale, tutti gli IBAN "
						+ "devono risolvere allo stesso intestatario di conto corrente: la stampa usa un solo "
						+ "campo per l'intero documento, non uno per pagina");
			}
		}
	}

	private String risolviIntestatarioPostale(Iban iban, String intestatarioEnte) {
		if(iban == null || StringUtils.isBlank(iban.getOwnerBusinessName())) {
			return intestatarioEnte;
		}
		return iban.getOwnerBusinessName();
	}

	private void validazioneSemanticaInstalment(Instalment instalment, @NotNull Boolean postal) {
		if(postal.booleanValue() && (instalment.getIban() == null))
			throw new UnprocessableEntityException("Iban obbligatorio in caso di avviso postale");
	}

	private void validazioneSemanticaAmount(Amount amount, Boolean postal) {
		if(postal.booleanValue() && (amount.getIban() == null))
			throw new UnprocessableEntityException("Iban obbligatorio in caso di avviso postale");
	}

	private void validazioneSemanticaThresholdPayment(ThresholdPayment thresholdPayment, @NotNull Boolean postal) {
		if(postal.booleanValue() && (thresholdPayment.getIban() == null))
			throw new UnprocessableEntityException("Iban obbligatorio in caso di avviso postale");
	}
}
