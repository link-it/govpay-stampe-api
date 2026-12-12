package it.govpay.stampe.mapper;

import java.math.BigDecimal;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.apache.commons.lang3.StringUtils;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.slf4j.Logger;

import it.govpay.stampe.beans.Amount;
import it.govpay.stampe.beans.CdsViolation;
import it.govpay.stampe.beans.Creditor;
import it.govpay.stampe.beans.Iban;
import it.govpay.stampe.beans.Instalment;
import it.govpay.stampe.beans.NoticeMetadataSecondLanguage;
import it.govpay.stampe.beans.PaymentNotice;
import it.govpay.stampe.beans.ThresholdPayment;
import it.govpay.stampe.beans.ThresholdType;
import it.govpay.stampe.config.LabelAvvisiConfiguration.LabelAvvisiProperties;
import it.govpay.stampe.costanti.LabelAvvisiCostanti;
import it.govpay.stampe.model.v2.AvvisoPagamentoInput;
import it.govpay.stampe.model.v2.Etichette;
import it.govpay.stampe.model.v2.PaginaAvvisoDoppia;
import it.govpay.stampe.model.v2.PaginaAvvisoSingola;
import it.govpay.stampe.model.v2.PagineAvviso;
import it.govpay.stampe.model.v2.RataAvviso;
import it.govpay.stampe.utils.AvvisoPagamentoUtils;

@Mapper(componentModel = "spring")
public interface AvvisoPagamentoBilingueMapper extends BaseAvvisoMapper{

	public default String nomePdf(PaymentNotice paymentNotice) {
		String noticeNumber = null;

		if(paymentNotice.getFull() != null) {
			noticeNumber = paymentNotice.getFull().getNoticeNumber();
		} else if(paymentNotice.getInstalments() != null && !paymentNotice.getInstalments().isEmpty()) {
			noticeNumber = paymentNotice.getInstalments().get(0).getNoticeNumber();
		} else if(paymentNotice.getReducedPayments() != null && !paymentNotice.getReducedPayments().isEmpty()) {
			noticeNumber = paymentNotice.getReducedPayments().get(0).getNoticeNumber();
		}

		return paymentNotice.getCreditor().getFiscalCode() + "_" + noticeNumber + ".pdf";
	}

	public default AvvisoPagamentoInput toPaymentNoticeAvvisoPagamentoInput(Logger logger, PaymentNotice paymentNotice, LabelAvvisiProperties labelAvvisiProperties) {
		Map<String, String> labelLinguaPrincipale = getLabelLingua(paymentNotice.getLanguage(), labelAvvisiProperties);

		AvvisoPagamentoInput avvisoPagamentoInput = toPaymentNoticeAvvisoPagamentoInput(paymentNotice);

		if(avvisoPagamentoInput == null) {
			return null;
		}

		Etichette etichette = getEtichette(labelLinguaPrincipale);

		// titolo avviso si imposta nelle etichette
		etichette.setOggettoDelPagamento(paymentNotice.getTitle());

		// le label della lingua secondaria sono valorizzate solo per gli avvisi bilingue
		Map<String, String> labelLinguaSecondaria = null;
		NoticeMetadataSecondLanguage secondaLingua = paymentNotice.getSecondLanguage();
		if(secondaLingua != null) {
			labelLinguaSecondaria = getLabelLingua(secondaLingua.getLanguage(), labelAvvisiProperties);
		}

		Etichette etichetteLinguaSecondaria = creaEtichetteLinguaSecondaria(paymentNotice, labelLinguaSecondaria);

		// informazioni postali
		impostaLabelsCanaliDiPagamento(paymentNotice.getCreditor(), etichette, labelLinguaPrincipale, etichetteLinguaSecondaria, labelLinguaSecondaria);

		// come in AvvisoPagamentoV2Utils (v1): 'poste' si valorizza a true solo per l'avviso
		// postale, altrimenti resta assente (letto da tutti i template V2 per decidere se
		// mostrare il bollettino)
		if(Boolean.TRUE.equals(paymentNotice.getPostal())) {
			avvisoPagamentoInput.setPoste(Boolean.TRUE);
		}

		it.govpay.stampe.model.v2.AvvisoPagamentoInput.Etichette etichetteAvviso = new it.govpay.stampe.model.v2.AvvisoPagamentoInput.Etichette();
		etichetteAvviso.setItaliano(etichette);
		etichetteAvviso.setTraduzione(etichetteLinguaSecondaria);
		avvisoPagamentoInput.setEtichette(etichetteAvviso );

		avvisoPagamentoInput.setPagine(new PagineAvviso());

		List<ThresholdPayment> reducedPayments = paymentNotice.getReducedPayments();
		boolean hasReducedPayments = reducedPayments != null && !reducedPayments.isEmpty();

		if(hasReducedPayments) {
			creaRateRidottePerAvvisoBilingue(logger, paymentNotice, avvisoPagamentoInput, labelLinguaPrincipale, labelLinguaSecondaria);
		} else {
			creaRatePerAvvisoBilingue(logger, paymentNotice, avvisoPagamentoInput, labelLinguaPrincipale, labelLinguaSecondaria);
		}

		return avvisoPagamentoInput;
	}

	/***
	 * Crea le etichette della lingua secondaria: servono sia la seconda lingua dell'avviso sia
	 * le label configurate per quella lingua, altrimenti non c'e' traduzione e viene
	 * restituito null.
	 *
	 */
	public default Etichette creaEtichetteLinguaSecondaria(PaymentNotice paymentNotice, Map<String, String> labelLinguaSecondaria) {
		NoticeMetadataSecondLanguage secondaLingua = paymentNotice.getSecondLanguage();
		if(secondaLingua == null || labelLinguaSecondaria == null) {
			return null;
		}

		Etichette etichetteLinguaSecondaria = getEtichette(labelLinguaSecondaria);

		// titolo avviso si imposta nelle etichette
		etichetteLinguaSecondaria.setOggettoDelPagamento(secondaLingua.getTitle());

		return etichetteLinguaSecondaria;
	}

	/***
	 * Imposta le label dei canali di pagamento ("Dove pagare"), con i testi della specifica pagoPA 3.5 (#56).
	 * Canali digitali: la variante "Paga con l'app IO" ("oppure dal tuo Home Banking, ...") se la seconda lingua
	 * ne ha la traduzione (sloveno), altrimenti "Paga online" ("con l'app IO, dal tuo Home Banking, ..."), l'unica
	 * tradotta in tedesco: italiano e traduzione dicono cosi' la stessa cosa. Con {@code pay_on_website} il testo
	 * nomina il sito dell'ente. Il testo sul territorio e' uno solo, con o senza bollettino.
	 *
	 */
	public default void impostaLabelsCanaliDiPagamento(Creditor creditor, Etichette etichette, Map<String, String> labelLinguaPrincipale,
			Etichette etichetteLinguaSecondaria, Map<String, String> labelLinguaSecondaria) {
		boolean app = labelLinguaSecondaria == null || labelLinguaSecondaria.containsKey(LabelAvvisiCostanti.LABEL_PAGA_APP_TESTO);
		String sito = creditor != null && Boolean.TRUE.equals(creditor.getPayOnWebsite()) && StringUtils.isNotBlank(creditor.getBusinessName())
				? creditor.getBusinessName().trim() : null;
		String titolo = app ? LabelAvvisiCostanti.LABEL_PAGA_APP : LabelAvvisiCostanti.LABEL_PAGA_ONLINE;
		String testo;
		if (app) {
			testo = sito != null ? LabelAvvisiCostanti.LABEL_PAGA_APP_TESTO_SITO : LabelAvvisiCostanti.LABEL_PAGA_APP_TESTO;
		} else {
			testo = sito != null ? LabelAvvisiCostanti.LABEL_PAGA_ONLINE_TESTO_SITO : LabelAvvisiCostanti.LABEL_PAGA_ONLINE_TESTO;
		}

		etichette.setPagaApp(getLabel(labelLinguaPrincipale, titolo));
		etichette.setPagaApp2(sito != null ? getLabel(labelLinguaPrincipale, testo, sito) : getLabel(labelLinguaPrincipale, testo));
		etichette.setPagaTerritorio2(getLabel(labelLinguaPrincipale, LabelAvvisiCostanti.LABEL_PAGA_TERRITORIO_TESTO));

		if(etichetteLinguaSecondaria != null) {
			etichetteLinguaSecondaria.setPagaApp(getLabel(labelLinguaSecondaria, titolo));
			etichetteLinguaSecondaria.setPagaApp2(sito != null ? getLabel(labelLinguaSecondaria, testo, sito) : getLabel(labelLinguaSecondaria, testo));
			etichetteLinguaSecondaria.setPagaTerritorio2(getLabel(labelLinguaSecondaria, LabelAvvisiCostanti.LABEL_PAGA_TERRITORIO_TESTO));
		}
	}

	public default void creaRatePerAvvisoBilingue(Logger logger, PaymentNotice paymentNotice, AvvisoPagamentoInput avvisoPagamentoInput, Map<String, String> labelLinguaPrincipale, Map<String, String> labelLinguaSecondaria) {
		// rata unica
		RataAvviso rataUnica = creaPaginaRataUnica(logger, paymentNotice, avvisoPagamentoInput, labelLinguaPrincipale, labelLinguaSecondaria);

		// Per la rata unica si utilizza la nota 1, per le rate la nota 2
		boolean addNota1 = rataUnica != null;

		// rate
		List<Instalment> instalments = paymentNotice.getInstalments();

		if(instalments != null) {
			// calcolo il numero delle rate
			int numeroRate = contaRate(instalments);

			// controllo se sono tutte rate
			boolean soloRate = rataUnica == null && numeroRate == instalments.size();

			if(!instalments.isEmpty() && soloRate) {
				creaPaginaPrincipaleConSoleRate(logger, paymentNotice, avvisoPagamentoInput, labelLinguaPrincipale, labelLinguaSecondaria);
			}

			if(numeroRate > 0) {
				impostaNotaPrimaRata(avvisoPagamentoInput, labelLinguaPrincipale, labelLinguaSecondaria, numeroRate, rataUnica != null);
				addNota1 = false;
			}

			creaPagineRate(logger, paymentNotice, avvisoPagamentoInput, labelLinguaPrincipale, labelLinguaSecondaria);
		}

		risolviEImpostaNotaImporto(paymentNotice, avvisoPagamentoInput, labelLinguaPrincipale, labelLinguaSecondaria, addNota1);
	}

	/***
	 * Calcola ed imposta la nota sull'importo, applicando l'eventuale personalizzazione da
	 * {@code PaymentNotice.informativaImporto}/{@code secondLanguage.informativaImporto} —
	 * stesso meccanismo di {@code AvvisoPagamentoV2Utils.impostaInformativaImportoAvviso} (v2
	 * legacy):
	 * <ul>
	 * <li>{@code null} (non configurato): si usa la label statica di default, per entrambe le
	 * lingue;</li>
	 * <li>stringa vuota: la nota viene nascosta del tutto, IT e traduzione insieme (non solo
	 * IT) — stesso comportamento del legacy quando l'override e' valorizzato vuoto;</li>
	 * <li>stringa non vuota: sostituisce il testo italiano, e la traduzione prende
	 * {@code secondLanguage.informativaImporto} se presente (altrimenti resta assente — nessun
	 * fallback sulla label di default). Letta SOLO in questo ramo: se l'italiano non e' stato
	 * personalizzato, non si legge/applica la traduzione a prescindere dalla sua
	 * valorizzazione — stesso identico vincolo del legacy ("Se non viene impostata la dicitura
	 * sostitutiva della lingua principale, non viene modificata neanche quella della lingua
	 * secondaria indipendentemente dalla valorizzazione").</li>
	 * </ul>
	 *
	 */
	public default void risolviEImpostaNotaImporto(PaymentNotice paymentNotice, AvvisoPagamentoInput avvisoPagamentoInput,
			Map<String, String> labelLinguaPrincipale, Map<String, String> labelLinguaSecondaria, boolean addNota1) {
		String informativaImporto = paymentNotice.getInformativaImporto();
		String labelNotaImporto = null;
		String labelNotaImportoTra = null;

		if(informativaImporto != null) {
			if(!informativaImporto.isEmpty()) {
				labelNotaImporto = informativaImporto;
				NoticeMetadataSecondLanguage secondaLingua = paymentNotice.getSecondLanguage();
				if(secondaLingua != null) {
					labelNotaImportoTra = secondaLingua.getInformativaImporto();
				}
			}
			// stringa vuota: labelNotaImporto/labelNotaImportoTra restano null, nota nascosta
		} else {
			labelNotaImporto = labelLinguaPrincipale.get(LabelAvvisiCostanti.LABEL_NOTA_IMPORTO);
			if(labelLinguaSecondaria != null) {
				labelNotaImportoTra = labelLinguaSecondaria.get(LabelAvvisiCostanti.LABEL_NOTA_IMPORTO);
			}
		}

		impostaNotaImporto(avvisoPagamentoInput, labelLinguaSecondaria, labelNotaImporto, labelNotaImportoTra, addNota1);
	}

	/***
	 * Crea la pagina principale con la rata unica, se presente, e restituisce la rata creata.
	 *
	 */
	public default RataAvviso creaPaginaRataUnica(Logger logger, PaymentNotice paymentNotice, AvvisoPagamentoInput avvisoPagamentoInput,
			Map<String, String> labelLinguaPrincipale, Map<String, String> labelLinguaSecondaria) {
		Amount rataUnicaRichiesta = paymentNotice.getFull();
		if(rataUnicaRichiesta == null) {
			return null;
		}

		RataAvviso rataUnica = amountToRataWithLabels(logger, rataUnicaRichiesta, paymentNotice.getPostal(), labelLinguaPrincipale, labelLinguaSecondaria, avvisoPagamentoInput, paymentNotice.getCreditor());

		PaginaAvvisoSingola pagina = new PaginaAvvisoSingola();
		pagina.setRata(rataUnica);

		avvisoPagamentoInput.getPagine().getSingolaOrDoppia().add(pagina);

		return rataUnica;
	}

	/***
	 * Restituisce il numero di versamenti che sono rate di un piano rateale.
	 *
	 */
	public default int contaRate(List<Instalment> instalments) {
		int numeroRate = 0;

		for (Instalment instalment : instalments) {
			if(instalment.getInstalmentNumber() != null) {
				numeroRate ++;
			}
		}

		return numeroRate;
	}

	/***
	 * Crea la pagina principale quando l'avviso contiene solo rate: con un numero di rate pari
	 * la pagina principale riporta i dati della prima rata e l'importo totale, con un numero
	 * dispari la pagina principale coincide con la prima rata.
	 *
	 */
	public default void creaPaginaPrincipaleConSoleRate(Logger logger, PaymentNotice paymentNotice, AvvisoPagamentoInput avvisoPagamentoInput,
			Map<String, String> labelLinguaPrincipale, Map<String, String> labelLinguaSecondaria) {
		List<Instalment> instalments = paymentNotice.getInstalments();

		if(instalments.size() % 2 == 0) {
			// numero di versamenti pari devo creare la pagina principale con i dati della prima rata
			logger.debug("Numero di versamenti con rate e' pari, riporto i dati della prima rata anche nella pagina principale.");
			creaPaginaPrincipaleConImportoTotale(logger, paymentNotice, avvisoPagamentoInput, labelLinguaPrincipale, labelLinguaSecondaria, instalments);
		} else {
			// versamenti dispari la prima pagina e la prima rata coincidono
			logger.debug("Numero di versamenti con rate e' dispari, la prima pagina coincide con la prima rata.");
			creaPaginaPrincipaleConPrimaRata(logger, paymentNotice, avvisoPagamentoInput, labelLinguaPrincipale, labelLinguaSecondaria);
		}
	}

	public default void creaPaginaPrincipaleConImportoTotale(Logger logger, PaymentNotice paymentNotice, AvvisoPagamentoInput avvisoPagamentoInput,
			Map<String, String> labelLinguaPrincipale, Map<String, String> labelLinguaSecondaria, List<Instalment> instalments) {
		PaginaAvvisoSingola pagina = new PaginaAvvisoSingola();
		Instalment versamento = instalments.get(0); // leggo alcuni dati dalla prima rata

		avvisoPagamentoInput.getEtichette().getItaliano().setNota1(getLabel(labelLinguaPrincipale, LabelAvvisiCostanti.LABEL_PRIMA_RATA));

		if(labelLinguaSecondaria != null ) {
			avvisoPagamentoInput.getEtichette().getTraduzione().setNota1(getLabel(labelLinguaSecondaria, LabelAvvisiCostanti.LABEL_PRIMA_RATA));
		}

		// la rata 1, completa come le altre (etichette e, con il bollettino, i dati postali): la banda di pagamento
		// e il bollettino riportano il suo importo, coerente con il suo QR code e il suo DataMatrix; il totale del
		// piano rateale va solo in "Quanto e quando pagare" (#59). Prima la rata aveva il totale, nessuna scadenza
		// e, con il bollettino, nessun conto ne' DataMatrix
		RataAvviso rata = instalmentToRataWithLabels(logger, versamento, paymentNotice.getPostal(), labelLinguaPrincipale, labelLinguaSecondaria, avvisoPagamentoInput, paymentNotice.getCreditor());
		rata.setImportoTotale(calcolaImportoTotale(instalments));
		// senza data resta il nome della rata impostato da impostaLabelsNellaRataAvviso (#71)
		if(rata.getData() != null) {
			rata.setScadenza(getLabel(labelLinguaPrincipale, LabelAvvisiCostanti.LABEL_PRIMA_RATA));
			if(labelLinguaSecondaria != null)
				rata.setScadenzaTra(getLabel(labelLinguaSecondaria, LabelAvvisiCostanti.LABEL_PRIMA_RATA));
		}

		pagina.setRata(rata);

		avvisoPagamentoInput.getPagine().getSingolaOrDoppia().add(pagina);
	}

	/***
	 * Calcola l'importo totale del piano rateale.
	 *
	 */
	public default double calcolaImportoTotale(List<Instalment> instalments) {
		BigDecimal importoTotale = BigDecimal.ZERO;

		for (Instalment instalment : instalments) {
			importoTotale = importoTotale.add(BigDecimal.valueOf(instalment.getAmount()));
		}

		return importoTotale.doubleValue();
	}

	public default void creaPaginaPrincipaleConPrimaRata(Logger logger, PaymentNotice paymentNotice, AvvisoPagamentoInput avvisoPagamentoInput,
			Map<String, String> labelLinguaPrincipale, Map<String, String> labelLinguaSecondaria) {
		Instalment instalment = paymentNotice.getInstalments().remove(0);
		PaginaAvvisoSingola pagina = new PaginaAvvisoSingola();

		RataAvviso rata = instalmentToRataWithLabels(logger, instalment, paymentNotice.getPostal(), labelLinguaPrincipale, labelLinguaSecondaria, avvisoPagamentoInput, paymentNotice.getCreditor());

		// senza data resta il nome della rata impostato da impostaLabelsNellaRataAvviso (#71)
		if(rata.getData() != null) {
			rata.setScadenza(getLabel(labelLinguaPrincipale, LabelAvvisiCostanti.LABEL_PRIMA_RATA));
			if(labelLinguaSecondaria != null)
				rata.setScadenzaTra(getLabel(labelLinguaSecondaria, LabelAvvisiCostanti.LABEL_PRIMA_RATA));
		}

		avvisoPagamentoInput.getEtichette().getItaliano().setEntro(getLabel(labelLinguaPrincipale, LabelAvvisiCostanti.LABEL_ENTRO_IL));

		if(labelLinguaSecondaria != null ) {
			avvisoPagamentoInput.getEtichette().getTraduzione().setEntro(getLabel(labelLinguaSecondaria, LabelAvvisiCostanti.LABEL_ENTRO_IL));
		}

		pagina.setRata(rata);
		avvisoPagamentoInput.getPagine().getSingolaOrDoppia().add(pagina);
	}

	/***
	 * Nota sulle rate (specifica 3.5): "Puoi pagare in N rate", oppure "Puoi pagare per intero o in N rate" se c'e'
	 * anche la rata unica (#56).
	 *
	 */
	public default void impostaNotaPrimaRata(AvvisoPagamentoInput avvisoPagamentoInput, Map<String, String> labelLinguaPrincipale,
			Map<String, String> labelLinguaSecondaria, int numeroRate, boolean conRataUnica) {
		String nota = conRataUnica ? LabelAvvisiCostanti.LABEL_NOTA_PRIMA_RATA_CON_UNICA : LabelAvvisiCostanti.LABEL_NOTA_PRIMA_RATA;
		avvisoPagamentoInput.getEtichette().getItaliano().setNota1(getLabel(labelLinguaPrincipale, nota, numeroRate));

		if(labelLinguaSecondaria != null ) {
			avvisoPagamentoInput.getEtichette().getTraduzione().setNota1(getLabel(labelLinguaSecondaria, nota, numeroRate));
		}
	}

	/***
	 * Crea le pagine delle rate: due rate per pagina e l'eventuale rata residua in una pagina.
	 *
	 */
	public default void creaPagineRate(Logger logger, PaymentNotice paymentNotice, AvvisoPagamentoInput avvisoPagamentoInput,
			Map<String, String> labelLinguaPrincipale, Map<String, String> labelLinguaSecondaria) {
		List<Instalment> instalments = paymentNotice.getInstalments();

		logger.debug("Inserisco i versamenti due per pagina");
		// 2 rate per pagina
		while(instalments.size() > 1) {
			creaPaginaConDueRate(logger, paymentNotice, avvisoPagamentoInput, labelLinguaPrincipale, labelLinguaSecondaria);
		}

		logger.debug("Inserisco i versamenti residui uno per pagina");
		// rata rimasta
		if(instalments.size() == 1) {
			creaPaginaConUnaRata(logger, paymentNotice, avvisoPagamentoInput, labelLinguaPrincipale, labelLinguaSecondaria);
		}
	}

	public default void creaPaginaConDueRate(Logger logger, PaymentNotice paymentNotice, AvvisoPagamentoInput avvisoPagamentoInput,
			Map<String, String> labelLinguaPrincipale, Map<String, String> labelLinguaSecondaria) {
		List<Instalment> instalments = paymentNotice.getInstalments();

		Instalment v1 = instalments.remove(0);
		Instalment v2 = instalments.remove(0);
		PaginaAvvisoDoppia pagina = new PaginaAvvisoDoppia();
		RataAvviso rataSx = instalmentToRataWithLabels(logger, v1, paymentNotice.getPostal(), labelLinguaPrincipale, labelLinguaSecondaria, avvisoPagamentoInput, paymentNotice.getCreditor());
		RataAvviso rataDx = instalmentToRataWithLabels(logger, v2, paymentNotice.getPostal(), labelLinguaPrincipale, labelLinguaSecondaria, avvisoPagamentoInput, paymentNotice.getCreditor());
		rimuoviLabelsScadenzaSenzaData(rataSx);
		rimuoviLabelsScadenzaSenzaData(rataDx);

		if(v1.getInstalmentNumber() != null && v2.getInstalmentNumber() != null) {
			// Titolo della pagina con 2 Rate
			String titoloRateIta = getLabel(labelLinguaPrincipale, LabelAvvisiCostanti.LABEL_ELENCO_RATE_2, v1.getInstalmentNumber(), v2.getInstalmentNumber());
			rataSx.setElencoRate(titoloRateIta);
			rataDx.setElencoRate(titoloRateIta);
			if(labelLinguaSecondaria != null) {
				String titoloRateSL = getLabel(labelLinguaSecondaria, LabelAvvisiCostanti.LABEL_ELENCO_RATE_2, v1.getInstalmentNumber(), v2.getInstalmentNumber());
				rataSx.setElencoRateTra(titoloRateSL);
				rataDx.setElencoRateTra(titoloRateSL);
			}
		}

		pagina.getRata().add(rataSx);
		pagina.getRata().add(rataDx);
		avvisoPagamentoInput.getPagine().getSingolaOrDoppia().add(pagina);
	}

	public default void creaPaginaConUnaRata(Logger logger, PaymentNotice paymentNotice, AvvisoPagamentoInput avvisoPagamentoInput,
			Map<String, String> labelLinguaPrincipale, Map<String, String> labelLinguaSecondaria) {
		Instalment v1 = paymentNotice.getInstalments().remove(0);
		PaginaAvvisoDoppia pagina = new PaginaAvvisoDoppia();
		RataAvviso rataSx = instalmentToRataWithLabels(logger, v1, paymentNotice.getPostal(), labelLinguaPrincipale, labelLinguaSecondaria, avvisoPagamentoInput, paymentNotice.getCreditor());
		rimuoviLabelsScadenzaSenzaData(rataSx);

		if(v1.getInstalmentNumber() != null) {
			// Titolo della pagina con 1 Rata
			String titoloRateIta = getLabel(labelLinguaPrincipale, LabelAvvisiCostanti.LABEL_ELENCO_RATE_1, v1.getInstalmentNumber());
			rataSx.setElencoRate(titoloRateIta);
			if(labelLinguaSecondaria != null) {
				String titoloRateSL = getLabel(labelLinguaSecondaria, LabelAvvisiCostanti.LABEL_ELENCO_RATE_1, v1.getInstalmentNumber());
				rataSx.setElencoRateTra(titoloRateSL);
			}
		}

		pagina.getRata().add(rataSx);

		avvisoPagamentoInput.getPagine().getSingolaOrDoppia().add(pagina);
	}

	/***
	 * Imposta la nota sull'importo: per la rata unica si utilizza la nota 1, per le rate la nota 2.
	 *
	 */
	public default void impostaNotaImporto(AvvisoPagamentoInput avvisoPagamentoInput, Map<String, String> labelLinguaSecondaria,
			String labelNotaImporto, String labelNotaImportoTra, boolean addNota1) {
		if(addNota1) {
			avvisoPagamentoInput.getEtichette().getItaliano().setNota1(labelNotaImporto);

			if(labelLinguaSecondaria != null) {
				avvisoPagamentoInput.getEtichette().getTraduzione().setNota1(labelNotaImportoTra);
			}
		} else {
			avvisoPagamentoInput.getEtichette().getItaliano().setNota2(labelNotaImporto);

			if(labelLinguaSecondaria != null) {
				avvisoPagamentoInput.getEtichette().getTraduzione().setNota2(labelNotaImportoTra);
			}
		}
	}

	@Mapping(target = "importo", source="amount")
	@Mapping(target = "data", ignore = true)
	@Mapping(target = "codiceAvviso", source="noticeNumber", qualifiedByName = "mapNumeroAvviso")
	@Mapping(target = "qrCode", source="qrcode")
	public RataAvviso thresholdPaymentToRataV2(ThresholdPayment thresholdPayment);

	public default RataAvviso thresholdPaymentToRataWithLabels(Logger logger, ThresholdPayment thresholdPayment, Boolean postale,
			Map<String, String> labelLinguaPrincipale, Map<String, String> labelLinguaSecondaria,
			AvvisoPagamentoInput avvisoPagamentoInput, Creditor creditor) {
		RataAvviso rataAvviso = thresholdPaymentToRataV2(thresholdPayment);

		impostaLabelsSogliaNellaRataAvviso(rataAvviso, thresholdPayment, labelLinguaPrincipale, labelLinguaSecondaria);

		// NON impostare il campo data: la label contiene gia' l'informazione temporale

		impostaLabelsPostaliNellaRataAvviso(rataAvviso, postale, thresholdPayment.getNoticeNumber(), thresholdPayment.getIban(),
				thresholdPayment.getAmount(), avvisoPagamentoInput, creditor);

		return rataAvviso;
	}

	/***
	 * Imposta nella rata le label della soglia: entro/oltre il numero di giorni indicato.
	 *
	 */
	public default void impostaLabelsSogliaNellaRataAvviso(RataAvviso rataAvviso, ThresholdPayment thresholdPayment,
			Map<String, String> labelLinguaPrincipale, Map<String, String> labelLinguaSecondaria) {
		int giorni = thresholdPayment.getThresholdDays();

		String labelScadenza = LabelAvvisiCostanti.LABEL_OLTRE;
		String labelScadenzaUnica = LabelAvvisiCostanti.LABEL_SOLUZIONE_UNICA_OLTRE_GIORNI;

		if(thresholdPayment.getThresholdType() == ThresholdType.ENTRO) {
			labelScadenza = LabelAvvisiCostanti.LABEL_ENTRO;
			labelScadenzaUnica = LabelAvvisiCostanti.LABEL_SOLUZIONE_UNICA_ENTRO_GIORNI;
		}

		rataAvviso.setScadenza(getLabel(labelLinguaPrincipale, labelScadenza, giorni));
		rataAvviso.setScadenzaUnica(getLabel(labelLinguaPrincipale, labelScadenzaUnica, giorni));

		if(labelLinguaSecondaria != null) {
			rataAvviso.setScadenzaTra(getLabel(labelLinguaSecondaria, labelScadenza, giorni));
			rataAvviso.setScadenzaUnicaTra(getLabel(labelLinguaSecondaria, labelScadenzaUnica, giorni));
		}
	}

	public default void creaRateRidottePerAvvisoBilingue(Logger logger, PaymentNotice paymentNotice, AvvisoPagamentoInput avvisoPagamentoInput,
			Map<String, String> labelLinguaPrincipale, Map<String, String> labelLinguaSecondaria) {

		// rata unica
		RataAvviso rataUnica = creaPaginaRataUnica(logger, paymentNotice, avvisoPagamentoInput, labelLinguaPrincipale, labelLinguaSecondaria);

		// soglie ridotte: 2 per pagina (PaginaAvvisoDoppia)
		List<ThresholdPayment> reducedPayments = new ArrayList<>(paymentNotice.getReducedPayments());

		// senza rata unica la pagina principale, con i riquadri dell'avviso, e' quella della prima soglia: se le soglie
		// sono in numero dispari non si ripete, se pari resta anche nelle pagine a due soglie, che cosi' sono sempre piene
		boolean paginaPrincipaleConSoglia = rataUnica == null;
		if(paginaPrincipaleConSoglia) {
			logger.debug("Senza rata unica la pagina principale riporta la prima soglia");
			PaginaAvvisoSingola paginaPrincipale = new PaginaAvvisoSingola();
			ThresholdPayment prima = reducedPayments.size() % 2 == 0 ? reducedPayments.get(0) : reducedPayments.remove(0);
			paginaPrincipale.setRata(thresholdPaymentToRataWithLabels(logger, prima, paymentNotice.getPostal(), labelLinguaPrincipale, labelLinguaSecondaria, avvisoPagamentoInput, paymentNotice.getCreditor()));
			avvisoPagamentoInput.getPagine().getSingolaOrDoppia().add(paginaPrincipale);
		}

		logger.debug("Inserisco le soglie ridotte due per pagina");
		while(reducedPayments.size() > 1) {
			ThresholdPayment v1 = reducedPayments.remove(0);
			ThresholdPayment v2 = reducedPayments.remove(0);
			PaginaAvvisoDoppia pagina = new PaginaAvvisoDoppia();
			RataAvviso rataSx = thresholdPaymentToRataWithLabels(logger, v1, paymentNotice.getPostal(), labelLinguaPrincipale, labelLinguaSecondaria, avvisoPagamentoInput, paymentNotice.getCreditor());
			RataAvviso rataDx = thresholdPaymentToRataWithLabels(logger, v2, paymentNotice.getPostal(), labelLinguaPrincipale, labelLinguaSecondaria, avvisoPagamentoInput, paymentNotice.getCreditor());

			pagina.getRata().add(rataSx);
			pagina.getRata().add(rataDx);
			avvisoPagamentoInput.getPagine().getSingolaOrDoppia().add(pagina);
		}

		// soglia rimasta
		if(reducedPayments.size() == 1) {
			ThresholdPayment v1 = reducedPayments.remove(0);
			PaginaAvvisoDoppia pagina = new PaginaAvvisoDoppia();
			RataAvviso rataSx = thresholdPaymentToRataWithLabels(logger, v1, paymentNotice.getPostal(), labelLinguaPrincipale, labelLinguaSecondaria, avvisoPagamentoInput, paymentNotice.getCreditor());
			pagina.getRata().add(rataSx);
			avvisoPagamentoInput.getPagine().getSingolaOrDoppia().add(pagina);
		}

		risolviEImpostaNotaImporto(paymentNotice, avvisoPagamentoInput, labelLinguaPrincipale, labelLinguaSecondaria, true);
	}

	@Mapping(target = "logoEnte", source="firstLogo", qualifiedByName = "mapFirstLogo")
	@Mapping(target = "logoEnteSecondario", source="secondLogo", qualifiedByName = "mapSecondLogo")
	@Mapping(target = "cfEnte", source="paymentNotice.creditor.fiscalCode")
	@Mapping(target = "enteCreditore", source="paymentNotice.creditor.businessName")
	@Mapping(target = "settoreEnte", source="paymentNotice.creditor.departmentName")
	@Mapping(target = "infoEnte", source="paymentNotice.creditor", qualifiedByName = "mapInfoEnte")
	@Mapping(target = "cbill", source="paymentNotice.creditor.cbillCode")
	@Mapping(target = "cfDestinatario", source="paymentNotice.debtor.fiscalCode")
	@Mapping(target = "nomeCognomeDestinatario", source="paymentNotice.debtor.fullName")
	@Mapping(target = "indirizzoDestinatario1", source="paymentNotice.debtor.addressLine1")
	@Mapping(target = "indirizzoDestinatario2", source="paymentNotice.debtor.addressLine2")
	public AvvisoPagamentoInput toPaymentNoticeAvvisoPagamentoInput(PaymentNotice paymentNotice);

	/***
	 * Avviso di violazione del codice della strada bilingue, senza bollettino postale: una pagina con due rate,
	 * prima l'importo scontato e poi il ridotto. Il layout non e' quello dell'avviso a rate, quindi le
	 * etichette della scadenza hanno qui il loro significato: {@code scadenza} e {@code scadenza_tra} il termine nel
	 * riquadro "Quanto e quando pagare", {@code scadenza_unica} e {@code scadenza_unica_tra} quello breve della banda
	 * di pagamento.
	 *
	 */
	public default AvvisoPagamentoInput toViolazioneBilingueInput(CdsViolation cdsViolation, LabelAvvisiProperties labelAvvisiProperties) {
		Map<String, String> labelLinguaPrincipale = getLabelLingua(cdsViolation.getLanguage(), labelAvvisiProperties);
		Map<String, String> labelLinguaSecondaria = getLabelLingua(cdsViolation.getSecondLanguage().getLanguage(), labelAvvisiProperties);

		AvvisoPagamentoInput avvisoPagamentoInput = toViolazioneBilingueBase(cdsViolation);

		Etichette etichette = getEtichette(labelLinguaPrincipale);
		etichette.setOggettoDelPagamento(cdsViolation.getTitle());
		impostaEtichetteViolazione(etichette, labelLinguaPrincipale);

		Etichette etichetteLinguaSecondaria = getEtichette(labelLinguaSecondaria);
		etichetteLinguaSecondaria.setOggettoDelPagamento(cdsViolation.getSecondLanguage().getTitle());
		impostaEtichetteViolazione(etichetteLinguaSecondaria, labelLinguaSecondaria);

		impostaLabelsCanaliDiPagamento(cdsViolation.getCreditor(), etichette, labelLinguaPrincipale, etichetteLinguaSecondaria, labelLinguaSecondaria);

		AvvisoPagamentoInput.Etichette etichetteAvviso = new AvvisoPagamentoInput.Etichette();
		etichetteAvviso.setItaliano(etichette);
		etichetteAvviso.setTraduzione(etichetteLinguaSecondaria);
		avvisoPagamentoInput.setEtichette(etichetteAvviso);

		RataAvviso rataScontato = amountToRataV2(cdsViolation.getDiscountedAmount());
		impostaScadenzeViolazione(rataScontato, LabelAvvisiCostanti.LABEL_VIOLAZIONE_CDS_SCADENZA_SCONTATO,
				LabelAvvisiCostanti.LABEL_VIOLAZIONE_CDS_SCADENZA_SCONTATO_BANDA, labelLinguaPrincipale, labelLinguaSecondaria);
		RataAvviso rataRidotto = amountToRataV2(cdsViolation.getReducedAmount());
		impostaScadenzeViolazione(rataRidotto, LabelAvvisiCostanti.LABEL_VIOLAZIONE_CDS_SCADENZA_RIDOTTO,
				LabelAvvisiCostanti.LABEL_VIOLAZIONE_CDS_SCADENZA_RIDOTTO_BANDA, labelLinguaPrincipale, labelLinguaSecondaria);

		PaginaAvvisoDoppia pagina = new PaginaAvvisoDoppia();
		pagina.getRata().add(rataScontato);
		pagina.getRata().add(rataRidotto);

		avvisoPagamentoInput.setPagine(new PagineAvviso());
		avvisoPagamentoInput.getPagine().getSingolaOrDoppia().add(pagina);

		return avvisoPagamentoInput;
	}

	public default void impostaEtichetteViolazione(Etichette etichette, Map<String, String> labelsLingua) {
		etichette.setCdsImportoScontato(labelsLingua.get(LabelAvvisiCostanti.LABEL_VIOLAZIONE_CDS_IMPORTO_SCONTATO));
		etichette.setCdsImportoRidotto(labelsLingua.get(LabelAvvisiCostanti.LABEL_VIOLAZIONE_CDS_IMPORTO_RIDOTTO));
		etichette.setCdsCalcoloScadenzeTitolo(labelsLingua.get(LabelAvvisiCostanti.LABEL_VIOLAZIONE_CDS_CALCOLO_SCADENZE_TITOLO));
		etichette.setCdsCalcoloScadenze(labelsLingua.get(LabelAvvisiCostanti.LABEL_VIOLAZIONE_CDS_CALCOLO_SCADENZE));
		etichette.setCdsGiacenzaTitolo(labelsLingua.get(LabelAvvisiCostanti.LABEL_VIOLAZIONE_CDS_GIACENZA_TITOLO));
		etichette.setCdsGiacenza(labelsLingua.get(LabelAvvisiCostanti.LABEL_VIOLAZIONE_CDS_GIACENZA));
		etichette.setCdsScegliImporto(labelsLingua.get(LabelAvvisiCostanti.LABEL_VIOLAZIONE_CDS_SCEGLI_IMPORTO));
		etichette.setCdsNotaImporto(labelsLingua.get(LabelAvvisiCostanti.LABEL_NOTA_IMPORTO));
	}

	public default void impostaScadenzeViolazione(RataAvviso rata, String labelScadenza, String labelScadenzaBanda,
			Map<String, String> labelLinguaPrincipale, Map<String, String> labelLinguaSecondaria) {
		rata.setScadenza(labelLinguaPrincipale.get(labelScadenza));
		rata.setScadenzaTra(labelLinguaSecondaria.get(labelScadenza));
		rata.setScadenzaUnica(labelLinguaPrincipale.get(labelScadenzaBanda));
		rata.setScadenzaUnicaTra(labelLinguaSecondaria.get(labelScadenzaBanda));
	}

	@Mapping(target = "logoEnte", source="firstLogo", qualifiedByName = "mapFirstLogo")
	@Mapping(target = "logoEnteSecondario", source="secondLogo", qualifiedByName = "mapSecondLogo")
	@Mapping(target = "cfEnte", source="cdsViolation.creditor.fiscalCode")
	@Mapping(target = "enteCreditore", source="cdsViolation.creditor.businessName")
	@Mapping(target = "settoreEnte", source="cdsViolation.creditor.departmentName")
	@Mapping(target = "infoEnte", source="cdsViolation.creditor", qualifiedByName = "mapInfoEnte")
	@Mapping(target = "cbill", source="cdsViolation.creditor.cbillCode")
	@Mapping(target = "cfDestinatario", source="cdsViolation.debtor.fiscalCode")
	@Mapping(target = "nomeCognomeDestinatario", source="cdsViolation.debtor.fullName")
	@Mapping(target = "indirizzoDestinatario1", source="cdsViolation.debtor.addressLine1")
	@Mapping(target = "indirizzoDestinatario2", source="cdsViolation.debtor.addressLine2")
	public AvvisoPagamentoInput toViolazioneBilingueBase(CdsViolation cdsViolation);

	@Mapping(target = "importo", source="amount")
	@Mapping(target = "data", source="dueDate", qualifiedByName = "mapData")
	@Mapping(target = "codiceAvviso", source="noticeNumber", qualifiedByName = "mapNumeroAvviso")
	@Mapping(target = "qrCode", source="qrcode")
	@Mapping(target = "numeroRata", source="instalmentNumber")
	public RataAvviso instalmentToRata(Instalment instalment);

	public default RataAvviso instalmentToRataWithLabels(Logger logger, Instalment instalment, Boolean postale,  Map<String, String> labelLinguaPrincipale, Map<String, String> labelLinguaSecondaria,  AvvisoPagamentoInput avvisoPagamentoInput, Creditor creditor) {
		RataAvviso rataAvviso = instalmentToRata(instalment);

		impostaLabelsNellaRataAvviso(rataAvviso, labelLinguaPrincipale, labelLinguaSecondaria);

		impostaLabelsPostaliNellaRataAvviso(rataAvviso, postale, instalment.getNoticeNumber(), instalment.getIban(), instalment.getAmount(), avvisoPagamentoInput, creditor);

		return rataAvviso;
	}

	@Mapping(target = "importo", source="amount")
	@Mapping(target = "data", source="dueDate", qualifiedByName = "mapData")
	@Mapping(target = "codiceAvviso", source="noticeNumber", qualifiedByName = "mapNumeroAvviso")
	@Mapping(target = "qrCode", source="qrcode")
	public RataAvviso amountToRataV2(Amount amount);

	public default RataAvviso amountToRataWithLabels(Logger logger, Amount amount, Boolean postale,  Map<String, String> labelLinguaPrincipale, Map<String, String> labelLinguaSecondaria, AvvisoPagamentoInput avvisoPagamentoInput, Creditor creditor) {
		RataAvviso rataAvviso = amountToRataV2(amount);

		impostaLabelsNellaRataAvviso(rataAvviso, labelLinguaPrincipale, labelLinguaSecondaria);

		impostaLabelsPostaliNellaRataAvviso(rataAvviso, postale, amount.getNoticeNumber(), amount.getIban(), amount.getAmount(), avvisoPagamentoInput, creditor);

		return rataAvviso;

	}

	public default void impostaLabelsNellaRataAvviso(RataAvviso rata, Map<String, String> labelLinguaPrincipale, Map<String, String> labelLinguaSecondaria) {
		rata.setScadenza(getLabel(labelLinguaPrincipale, LabelAvvisiCostanti.LABEL_RATA_UNICA_ENTRO_IL));
		if(labelLinguaSecondaria != null)
			rata.setScadenzaTra(getLabel(labelLinguaSecondaria, LabelAvvisiCostanti.LABEL_RATA_UNICA_ENTRO_IL));


		if(rata.getNumeroRata() != null) {
			// il numero della rata, prima di sostituirlo con l'etichetta ("Rata 2"): le altre etichette
			// e la traduzione lo usano come parametro, altrimenti stampano "Obrok Rata 2" (#55)
			String numero = rata.getNumeroRata();
			rata.setNumeroRata(getLabel(labelLinguaPrincipale, LabelAvvisiCostanti.LABEL_NUMERO_RATA, numero));
			if(labelLinguaSecondaria != null)
				rata.setNumeroRataTra(getLabel(labelLinguaSecondaria, LabelAvvisiCostanti.LABEL_NUMERO_RATA, numero));

			rata.setScadenza(getLabel(labelLinguaPrincipale, LabelAvvisiCostanti.LABEL_RATA_ENTRO_IL, numero));
			if(labelLinguaSecondaria != null)
				rata.setScadenzaTra(getLabel(labelLinguaSecondaria, LabelAvvisiCostanti.LABEL_RATA_ENTRO_IL, numero));

			rata.setScadenzaUnica(getLabel(labelLinguaPrincipale, LabelAvvisiCostanti.LABEL_RATA_UNICA_ENTRO_IL));
			if(labelLinguaSecondaria != null)
				rata.setScadenzaUnicaTra(getLabel(labelLinguaSecondaria, LabelAvvisiCostanti.LABEL_RATA_UNICA_ENTRO_IL));
		}

		// senza data le etichette "... entro il" resterebbero sospese: si stampa solo il nome
		// della rata, come nell'avviso solo italiano (#71)
		if(rata.getData() == null) {
			String rataUnica = getLabel(labelLinguaPrincipale, LabelAvvisiCostanti.LABEL_RATA_UNICA);
			String rataUnicaTra = labelLinguaSecondaria != null ? getLabel(labelLinguaSecondaria, LabelAvvisiCostanti.LABEL_RATA_UNICA) : null;

			if(rata.getNumeroRata() != null) {
				rata.setScadenza(rata.getNumeroRata());
				rata.setScadenzaTra(rata.getNumeroRataTra());
				rata.setScadenzaUnica(rataUnica);
				rata.setScadenzaUnicaTra(rataUnicaTra);
			} else {
				rata.setScadenza(rataUnica);
				rata.setScadenzaTra(rataUnicaTra);
			}
		}
	}

	/***
	 * Nella pagina con due rate il template stampa gia' il numero della rata:
	 * senza data l'etichetta della scadenza resta vuota (#71).
	 */
	public default void rimuoviLabelsScadenzaSenzaData(RataAvviso rata) {
		if(rata.getData() == null) {
			rata.setScadenza(null);
			rata.setScadenzaTra(null);
		}
	}

	public default void impostaLabelsPostaliNellaRataAvviso(RataAvviso rataAvviso, Boolean postale,
			String noticeNumber, Iban iban, Double importo, AvvisoPagamentoInput avvisoPagamentoInput, Creditor creditor) {
		if(Boolean.TRUE.equals(postale)) {

			String numeroCC = AvvisoPagamentoUtils.getNumeroCCDaIban(iban.getIbanCode());
			rataAvviso.setDataMatrix(AvvisoPagamentoUtils.creaDataMatrix(noticeNumber, numeroCC, importo,
					avvisoPagamentoInput.getCfEnte(),
					avvisoPagamentoInput.getCfDestinatario(),
					avvisoPagamentoInput.getNomeCognomeDestinatario(),
					avvisoPagamentoInput.getEtichette().getItaliano().getOggettoDelPagamento()));
			rataAvviso.setNumeroCcPostale(numeroCC);
			// codice avviso gia' diviso in gruppi di 4
			rataAvviso.setCodiceAvvisoPostale(rataAvviso.getCodiceAvviso());
			rataAvviso.setAutorizzazione(getAutorizzazionePostale(creditor, iban));
			if(StringUtils.isBlank(iban.getOwnerBusinessName()))
				avvisoPagamentoInput.setIntestatarioContoCorrentePostale(avvisoPagamentoInput.getEnteCreditore());
			else 
				avvisoPagamentoInput.setIntestatarioContoCorrentePostale(iban.getOwnerBusinessName());
		}
	}

	public default Etichette getEtichette(Map<String, String> labelsLingua) {
		if(labelsLingua == null) {
			return null;
		}

		Etichette etichette = new Etichette();

		etichette.setAvvisoPagamento(labelsLingua.get(LabelAvvisiCostanti.LABEL_AVVISO_PAGAMENTO));
		etichette.setCanali(labelsLingua.get(LabelAvvisiCostanti.LABEL_CANALI));
		etichette.setCodiceAvviso(labelsLingua.get(LabelAvvisiCostanti.LABEL_CODICE_AVVISO));
		etichette.setCodiceCbill(labelsLingua.get(LabelAvvisiCostanti.LABEL_CODICE_CBILL));
		etichette.setCodiceFiscaleEnte(labelsLingua.get(LabelAvvisiCostanti.LABEL_CODICE_FISCALE_ENTE));
		etichette.setCome(labelsLingua.get(LabelAvvisiCostanti.LABEL_COME));
		etichette.setDove(labelsLingua.get(LabelAvvisiCostanti.LABEL_DOVE));
		etichette.setDescrizione(labelsLingua.get(LabelAvvisiCostanti.LABEL_DESCRIZIONE));
		etichette.setDestinatario(labelsLingua.get(LabelAvvisiCostanti.LABEL_DESTINATARIO));
		etichette.setDestinatarioAvviso(labelsLingua.get(LabelAvvisiCostanti.LABEL_DESTINATARIO_AVVISO));
		etichette.setEnteCreditore(labelsLingua.get(LabelAvvisiCostanti.LABEL_ENTE_CREDITORE));
		etichette.setEntro(labelsLingua.get(LabelAvvisiCostanti.LABEL_ENTRO_IL));
		etichette.setImporto(labelsLingua.get(LabelAvvisiCostanti.LABEL_IMPORTO));
		etichette.setIntestatario(labelsLingua.get(LabelAvvisiCostanti.LABEL_INTESTATARIO));
		etichette.setNota(labelsLingua.get(LabelAvvisiCostanti.LABEL_NOTA));
		etichette.setOggetto(labelsLingua.get(LabelAvvisiCostanti.LABEL_OGGETTO));
		etichette.setPagaApp(labelsLingua.get(LabelAvvisiCostanti.LABEL_PAGA_APP));
		etichette.setPagaTerritorio(labelsLingua.get(LabelAvvisiCostanti.LABEL_PAGA_TERRITORIO));
		etichette.setPrimaRata(labelsLingua.get(LabelAvvisiCostanti.LABEL_PRIMA_RATA));
		etichette.setQuantoQuando(labelsLingua.get(LabelAvvisiCostanti.LABEL_QUANTO_QUANDO));
		etichette.setTipo(labelsLingua.get(LabelAvvisiCostanti.LABEL_TIPO));

		return etichette;
	}

	public default String getLabel(Map<String, String> labelsLingua, String nomeLabel, Object ... parameter) {
		String propertyValue = labelsLingua.get(nomeLabel);

		if(parameter != null && parameter.length > 0) {
			return MessageFormat.format(propertyValue, parameter);
		}

		return propertyValue;
	}
}
