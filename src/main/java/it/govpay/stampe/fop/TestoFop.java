package it.govpay.stampe.fop;

import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.font.FontRenderContext;
import java.awt.font.LineBreakMeasurer;
import java.awt.font.TextAttribute;
import java.awt.font.TextLayout;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.AttributedCharacterIterator;
import java.text.AttributedString;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * A capo dei testi variabili come JasperReports (issue #37), per i layout XSL-FO: richiamata dai fogli
 * XSLT come funzione di estensione, restituisce le righe del testo separate da '\n'.
 * <p>
 * Le righe sono calcolate come in Jasper (e come gli a capo dei testi fissi dei layout):
 * {@link LineBreakMeasurer} con il FontRenderContext di Jasper (antialiasing e metriche frazionarie), gli
 * stessi file di font e la larghezza utile del riquadro. Un riquadro che non si allunga mostra al massimo
 * {@code maxRighe} righe: le altre sono scartate e, con {@code net.sf.jasperreports.text.truncate.at.char},
 * l'ultima riga visibile e' riempita carattere per carattere con il testo rimanente.
 * <p>
 * {@link #stile} fa lo stesso per i testi con markup {@code styled} o {@code html} composti a runtime, per
 * esempio l'etichetta italiana seguita dalla traduzione in grigio e in un corpo minore degli avvisi
 * bilingue: interpreta i tag come Jasper e spezza le righe sul testo con i font di ogni tratto.
 */
public final class TestoFop {

	private static final FontRenderContext FRC = new FontRenderContext(null, true, true);
	private static final Map<String, Font> FONT = new ConcurrentHashMap<>();
	private static final String NS_FO = "http://www.w3.org/1999/XSL/Format";
	private static final String TITILLIUM = "TitilliumWeb";
	private static final String COLOR = "color";

	/**
	 * File delle famiglie di font, come nell'estensione dei font dei template Jasper: normale, grassetto,
	 * corsivo, grassetto corsivo. Una famiglia senza la variante usa la normale, e Jasper simula grassetto e
	 * corsivo senza cambiare la larghezza.
	 */
	private static final Map<String, String[]> FAMIGLIE = Map.of(
			TITILLIUM, new String[] { "TitilliumWeb-Regular.ttf", "TitilliumWeb-SemiBold.ttf", "TitilliumWeb-Italic.ttf", "TitilliumWeb-SemiBoldItalic.ttf" },
			"TitilliumWeb-Bold", new String[] { "TitilliumWeb-Bold.ttf", null, null, null },
			"TitilliumWeb-Black", new String[] { "TitilliumWeb-Black.ttf", null, null, null },
			"RobotoMono", new String[] { "RobotoMono-Regular.ttf", "RobotoMono-Bold.ttf", "RobotoMono-Italic.ttf", "RobotoMono-BoldItalic.ttf" },
			"Roboto", new String[] { "Roboto-Regular.ttf", null, null, null },
			"Roboto-Bold", new String[] { "Roboto-Bold.ttf", null, null, null });

	/**
	 * Geometria del testo per famiglia di font: ascendente e discendente delle metriche AWT usate da Jasper,
	 * per unita' di corpo, e K di FOP, la distanza tra la prima riga e il bordo del blocco
	 * ({@link #paddingTesto}). Uguali per tutte le varianti della famiglia.
	 */
	private static final Map<String, double[]> METRICHE = Map.of(
			TITILLIUM, new double[] { 1.133, 0.388, 1.772 },
			"RobotoMono", new double[] { 1.0479, 0.2711, 1.551 });

	/** Tag: chiusura, nome e attributi; un tag autochiuso ha gli attributi che finiscono con '/'. */
	private static final Pattern TAG = Pattern.compile("<(/?+)([a-zA-Z]++)([^>]*+)>");
	private static final Pattern ENTITA = Pattern.compile("&(#\\d+|#x[0-9a-fA-F]+|amp|lt|gt|quot|apos|nbsp);");

	/** Stile di un tratto di testo. */
	private record Stile(String famiglia, boolean grassetto, boolean corsivo, double corpo, String colore) {

		Font font() {
			String[] file = FAMIGLIE.getOrDefault(this.famiglia, FAMIGLIE.get(TITILLIUM));
			int variante = (this.grassetto ? 1 : 0) + (this.corsivo ? 2 : 0);
			String scelto = file[variante];
			if (scelto == null) {
				int ripiego = this.grassetto ? 1 : 0;
				scelto = file[file[ripiego] != null ? ripiego : 0];
			}
			return FONT.computeIfAbsent(scelto, TestoFop::carica).deriveFont((float) this.corpo);
		}
	}

	/** Tratto di testo con il suo stile. */
	private record Tratto(String testo, Stile stile) {
	}

	private TestoFop() {
	}

	/**
	 * @param testo testo da spezzare (le righe gia' presenti, separate da '\n', restano)
	 * @param famiglia famiglia di font del riquadro, per esempio {@code TitilliumWeb-Bold}
	 * @param grassetto se il riquadro e' in grassetto
	 * @param corsivo se il riquadro e' in corsivo
	 * @param corpo corpo in punti
	 * @param larghezza larghezza utile del riquadro in punti
	 * @param maxRighe righe che stanno nel riquadro, 0 senza limite
	 * @param troncaCarattere se l'ultima riga visibile va riempita carattere per carattere
	 */
	public static String righe(String testo, String famiglia, boolean grassetto, boolean corsivo, double corpo, double larghezza,
			double maxRighe, boolean troncaCarattere) {
		if (testo == null || testo.isEmpty()) {
			return "";
		}
		Font font = new Stile(famiglia, grassetto, corsivo, corpo, "").font();
		float w = (float) larghezza;
		int limite = (int) maxRighe;
		List<String> righe = new ArrayList<>();
		String[] paragrafi = testo.split("\n", -1);
		for (int p = 0; p < paragrafi.length; p++) {
			String paragrafo = paragrafi[p];
			if (paragrafo.isEmpty()) {
				righe.add("");
				continue;
			}
			AttributedString as = new AttributedString(paragrafo);
			as.addAttribute(TextAttribute.FONT, font);
			LineBreakMeasurer lbm = new LineBreakMeasurer(as.getIterator(), FRC);
			while (lbm.getPosition() < paragrafo.length()) {
				int inizio = lbm.getPosition();
				if (limite > 0 && righe.size() == limite - 1) {
					// ultima riga visibile: il resto del testo, se non ci sta, si tronca
					StringBuilder resto = new StringBuilder(paragrafo.substring(inizio));
					for (int q = p + 1; q < paragrafi.length; q++) {
						resto.append('\n').append(paragrafi[q]);
					}
					righe.add(ultimaRiga(resto.toString().stripLeading(), font, w, troncaCarattere));
					return String.join("\n", righe);
				}
				lbm.nextLayout(w);
				righe.add(paragrafo.substring(inizio, lbm.getPosition()).stripTrailing());
			}
		}
		return String.join("\n", righe);
	}

	/** Numero di righe di un testo con gli a capo gia' calcolati, separate da '\n'. */
	public static double numeroRighe(String testo) {
		return 1 + (double) testo.chars().filter(c -> c == '\n').count();
	}

	/**
	 * Distanza tra le righe di un testo di Jasper, come line-height di FOP: con interlinea Single
	 * (A + D) x corpo, con Fixed F + D x corpo + (A x corpo - F) / n, con A e D ascendente e discendente
	 * AWT del font e n il numero di righe.
	 *
	 * @param righe numero di righe del testo
	 * @param limiteRighe righe oltre le quali la geometria resta quella di {@code limiteRighe} righe
	 * @param font font del riquadro, per esempio {@code TitilliumWeb-Bold}
	 * @param corpo corpo in punti
	 * @param interlineaFissa lineSpacingSize di Jasper con interlinea Fixed, 0 con Single
	 * @return la distanza in punti, al millesimo, per esempio {@code 20.772pt}
	 */
	public static String interlinea(double righe, double limiteRighe, String font, double corpo, double interlineaFissa) {
		return punti(passo(Math.min(righe, limiteRighe), font, corpo, interlineaFissa));
	}

	/**
	 * Padding superiore del blocco che porta in FOP le righe di un testo dove le mette Jasper: Jasper parte dal
	 * bordo superiore del riquadro (o centra, o allinea in fondo, l'altezza T = (A + D) x corpo + (n - 1) x
	 * passo), FOP mette la prima riga a (passo - K x corpo) / 2 dal bordo del blocco, con K misurato
	 * sull'inchiostro dei PDF ({@code pdf-riferimento/taratura}). Mai negativo, perche' FO non lo ammette.
	 *
	 * @param righe numero di righe del testo
	 * @param limiteRighe righe oltre le quali la geometria resta quella di {@code limiteRighe} righe
	 * @param font font del riquadro, per esempio {@code TitilliumWeb-Bold}
	 * @param corpo corpo in punti
	 * @param interlineaFissa lineSpacingSize di Jasper con interlinea Fixed, 0 con Single
	 * @param allineamento allineamento verticale di Jasper: {@code Top}, {@code Middle} o {@code Bottom}
	 * @param altezza altezza utile del riquadro in punti, senza i padding verticali
	 * @param paddingSopra padding superiore del riquadro in punti
	 * @return il padding in punti, al millesimo
	 */
	public static String paddingTesto(double righe, double limiteRighe, String font, double corpo, double interlineaFissa,
			String allineamento, double altezza, double paddingSopra) {
		double n = Math.min(righe, limiteRighe);
		double[] m = metriche(font);
		double a = m[0] * corpo;
		double d = m[1] * corpo;
		double passo = passo(n, font, corpo, interlineaFissa);
		double totale = a + d + (n - 1) * passo;
		double scarto = switch (allineamento) {
			case "Middle" -> (altezza - totale) / 2;
			case "Bottom" -> altezza - totale;
			default -> 0.0;
		};
		double padding = millesimi(Math.max(scarto + (m[2] * corpo - passo) / 2, 0));
		return punti(paddingSopra != 0 ? padding + paddingSopra : padding);
	}

	/**
	 * Punti di cui Jasper allunga un riquadro che si allunga con il testo (isStretchWithOverflow): l'altezza
	 * del testo, (A + D) x corpo per la prima riga e lo stesso, o F + D x corpo con interlinea Fixed, per le
	 * successive, arrotondata per eccesso, piu' i padding verticali, meno l'altezza del riquadro. 0 se il testo
	 * ci sta. Misurato sui PDF della ricevuta: oggetto 14 pt Fixed 12 su 2 righe, 39 pt (+17).
	 *
	 * @param testo testo con gli a capo gia' calcolati, separati da '\n'
	 * @param font font del riquadro, per esempio {@code TitilliumWeb-Bold}
	 * @param corpo corpo in punti
	 * @param interlineaFissa lineSpacingSize di Jasper con interlinea Fixed, 0 con Single
	 * @param paddingVerticale somma dei padding superiore e inferiore del riquadro in punti
	 * @param altezza altezza del riquadro in punti
	 */
	public static double allungamento(String testo, String font, double corpo, double interlineaFissa, double paddingVerticale, double altezza) {
		double[] m = metriche(font);
		double prima = (m[0] + m[1]) * corpo;
		double successive = interlineaFissa > 0 ? interlineaFissa + m[1] * corpo : prima;
		double d = Math.ceil(prima + (numeroRighe(testo) - 1) * successive) + paddingVerticale - altezza;
		return d > 0 ? d : 0;
	}

	private static double passo(double righe, String font, double corpo, double interlineaFissa) {
		double[] m = metriche(font);
		double a = m[0] * corpo;
		double d = m[1] * corpo;
		return interlineaFissa > 0 ? interlineaFissa + d + (a - interlineaFissa) / righe : a + d;
	}

	/** Ascendente e discendente AWT per unita' di corpo, come li usa Jasper, e K di FOP della famiglia del font. */
	private static double[] metriche(String font) {
		double[] m = METRICHE.get(font.split("-")[0]);
		if (m == null) {
			throw new IllegalArgumentException("Geometria del testo non tarata per il font " + font);
		}
		return m;
	}

	/** Arrotondamento al millesimo di punto, la precisione di FOP (millipunti), sul valore binario esatto. */
	@SuppressWarnings("java:S2111") // voluto: BigDecimal.valueOf arrotonderebbe la rappresentazione decimale abbreviata
	private static double millesimi(double v) {
		return new BigDecimal(v).setScale(3, RoundingMode.HALF_EVEN).doubleValue();
	}

	private static String punti(double v) {
		return BigDecimal.valueOf(millesimi(v)).stripTrailingZeros().toPlainString() + "pt";
	}

	/**
	 * A capo di un testo con markup composto a runtime, come Jasper: restituisce le righe come nodi XSL-FO,
	 * testo e {@code fo:inline} per i tratti con uno stile diverso da quello del riquadro, separate da '\n'.
	 *
	 * @param testo testo con il markup
	 * @param markup {@code styled} o {@code html}
	 * @param famiglia famiglia di font del riquadro, per esempio {@code TitilliumWeb}
	 * @param grassetto se il riquadro e' in grassetto
	 * @param corsivo se il riquadro e' in corsivo
	 * @param corpo corpo del riquadro in punti
	 * @param colore colore del riquadro, per esempio {@code #000000}, vuoto se non indicato
	 * @param larghezza larghezza utile del riquadro in punti
	 * @param maxRighe righe che stanno nel riquadro, 0 senza limite
	 * @param troncaCarattere se l'ultima riga visibile va riempita carattere per carattere
	 */
	public static NodeList stile(String testo, String markup, String famiglia, boolean grassetto, boolean corsivo, double corpo,
			String colore, double larghezza, double maxRighe, boolean troncaCarattere) {
		Stile base = new Stile(famiglia, grassetto, corsivo, corpo, colore == null ? "" : colore);
		List<List<Tratto>> righe = spezza(tratti(testo == null ? "" : testo, "html".equals(markup), base), (float) larghezza, (int) maxRighe, troncaCarattere);
		return nodi(righe, stileBlocco(base));
	}

	/**
	 * Stile del blocco XSL-FO che contiene le righe: per Titillium e' sempre TitilliumWeb normale. FOP allarga
	 * una riga quando un fo:inline usa un file di font con capHeight maggiore di quello del blocco (Regular 692,
	 * Bold 680): la traduzione in TitilliumWeb dentro un riquadro TitilliumWeb-Bold abbassava la riga di 0,24 pt
	 * e la successiva di 0,48 pt. Con il blocco in Regular, che ha la capHeight maggiore, i tratti nelle altre
	 * varianti non spostano la riga, e la posizione e' la stessa del blocco nel font del riquadro. Il blocco del
	 * layout usa lo stesso font.
	 */
	private static Stile stileBlocco(Stile base) {
		if (!base.famiglia().startsWith(TITILLIUM)) {
			return base;
		}
		return new Stile(TITILLIUM, false, false, base.corpo(), base.colore());
	}

	/** Tratti del testo con il markup di Jasper: style, font, b, i, span, br e le entita'. */
	private static List<Tratto> tratti(String testo, boolean html, Stile base) {
		List<Tratto> tratti = new ArrayList<>();
		Deque<Stile> pila = new ArrayDeque<>();
		pila.push(base);
		Matcher m = TAG.matcher(testo);
		int pos = 0;
		while (m.find()) {
			aggiungi(tratti, testo.substring(pos, m.start()), pila.peek(), html);
			pos = m.end();
			String nome = m.group(2).toLowerCase(Locale.ROOT);
			if (nome.equals("br")) {
				tratti.add(new Tratto("\n", pila.peek()));
			} else if (!m.group(1).isEmpty()) {
				if (pila.size() > 1) {
					pila.pop();
				}
			} else if (!m.group(3).endsWith("/")) {
				pila.push(apri(pila.peek(), nome, m.group(3)));
			}
		}
		aggiungi(tratti, testo.substring(pos), pila.peek(), html);
		return tratti;
	}

	private static void aggiungi(List<Tratto> tratti, String testo, Stile stile, boolean html) {
		String t = entita(html ? testo.replaceAll("\\s+", " ") : testo);
		if (!t.isEmpty()) {
			tratti.add(new Tratto(t, stile));
		}
	}

	/** Stile dentro un tag: i tag sconosciuti mantengono lo stile corrente. */
	private static Stile apri(Stile s, String nome, String attributi) {
		Map<String, String> a = attributi(attributi);
		String famiglia = s.famiglia();
		boolean grassetto = s.grassetto();
		boolean corsivo = s.corsivo();
		double corpo = s.corpo();
		String colore = s.colore();
		switch (nome) {
		case "b", "strong" -> grassetto = true;
		case "i", "em" -> corsivo = true;
		case "style" -> {
			famiglia = a.getOrDefault("fontName", famiglia);
			corpo = a.containsKey("size") ? Double.parseDouble(a.get("size")) : corpo;
			grassetto = a.containsKey("isBold") ? Boolean.parseBoolean(a.get("isBold")) : grassetto;
			corsivo = a.containsKey("isItalic") ? Boolean.parseBoolean(a.get("isItalic")) : corsivo;
			colore = a.getOrDefault("forecolor", colore);
		}
		case "font" -> {
			famiglia = a.getOrDefault("face", famiglia);
			corpo = a.containsKey("size") ? Double.parseDouble(a.get("size")) : corpo;
			colore = a.getOrDefault(COLOR, colore);
		}
		case "span" -> colore = coloreStile(a.getOrDefault("style", ""), colore);
		default -> {
			// tag senza effetto sullo stile
		}
		}
		return new Stile(famiglia, grassetto, corsivo, corpo, colore);
	}

	/** Il colore di un attributo style CSS ("color: #RRGGBB"), l'ultimo indicato; altrimenti quello corrente. */
	private static String coloreStile(String style, String colore) {
		String risultato = colore;
		for (String regola : style.split(";")) {
			String[] kv = regola.split(":", 2);
			if (kv.length == 2 && kv[0].trim().equalsIgnoreCase(COLOR)) {
				risultato = kv[1].trim();
			}
		}
		return risultato;
	}

	/**
	 * Attributi di un tag nella forma nome="valore", con spazi ammessi attorno a '='. Il nome e' fatto di
	 * lettere e '-' e comincia dopo un carattere che non puo' farne parte. Scansione lineare al posto di
	 * un'espressione regolare (java:S8786).
	 */
	static Map<String, String> attributi(String testo) {
		Map<String, String> a = new java.util.HashMap<>();
		int i = 0;
		while (i < testo.length()) {
			if (!carattereNome(testo.charAt(i))) {
				i++;
				continue;
			}
			int inizio = i;
			while (i < testo.length() && carattereNome(testo.charAt(i))) {
				i++;
			}
			int fine = fineValore(testo, i);
			if (fine > 0) {
				a.put(testo.substring(inizio, i), testo.substring(testo.indexOf('"', i) + 1, fine));
				i = fine + 1;
			}
		}
		return a;
	}

	/** Dopo il nome di un attributo: la posizione delle virgolette di chiusura del valore, -1 se non c'e' un valore. */
	private static int fineValore(String testo, int dopoNome) {
		int i = spazi(testo, dopoNome);
		if (i >= testo.length() || testo.charAt(i) != '=') {
			return -1;
		}
		i = spazi(testo, i + 1);
		if (i >= testo.length() || testo.charAt(i) != '"') {
			return -1;
		}
		return testo.indexOf('"', i + 1);
	}

	private static int spazi(String testo, int da) {
		int i = da;
		while (i < testo.length() && " \t\n\u000B\f\r".indexOf(testo.charAt(i)) >= 0) {
			i++;
		}
		return i;
	}

	private static boolean carattereNome(char c) {
		return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || c == '-';
	}

	private static String entita(String testo) {
		Matcher m = ENTITA.matcher(testo);
		StringBuilder sb = new StringBuilder();
		while (m.find()) {
			String e = m.group(1);
			String c = switch (e) {
			case "amp" -> "&";
			case "lt" -> "<";
			case "gt" -> ">";
			case "quot" -> "\"";
			case "apos" -> "'";
			case "nbsp" -> "\u00a0";
			default -> new String(Character.toChars(e.startsWith("#x") ? Integer.parseInt(e.substring(2), 16) : Integer.parseInt(e.substring(1))));
			};
			m.appendReplacement(sb, Matcher.quoteReplacement(c));
		}
		m.appendTail(sb);
		return sb.toString();
	}

	/** Righe dei tratti, spezzate con LineBreakMeasurer sul testo di ogni paragrafo con i font dei tratti. */
	private static List<List<Tratto>> spezza(List<Tratto> tratti, float larghezza, int limite, boolean troncaCarattere) {
		List<List<Tratto>> paragrafi = paragrafi(tratti);
		List<List<Tratto>> righe = new ArrayList<>();
		for (int p = 0; p < paragrafi.size(); p++) {
			List<Tratto> paragrafo = paragrafi.get(p);
			String testo = paragrafo.stream().map(Tratto::testo).reduce("", String::concat);
			if (testo.isEmpty()) {
				righe.add(new ArrayList<>());
				continue;
			}
			AttributedString as = attribuito(paragrafo, testo);
			LineBreakMeasurer lbm = new LineBreakMeasurer(as.getIterator(), FRC);
			while (lbm.getPosition() < testo.length()) {
				int inizio = lbm.getPosition();
				boolean resta = p < paragrafi.size() - 1;
				if (limite > 0 && righe.size() == limite - 1) {
					// ultima riga visibile: il resto del paragrafo, se non ci sta, si tronca
					int fine = fineUltimaRiga(as, testo, inizio, larghezza, troncaCarattere, resta);
					righe.add(sottotratti(paragrafo, inizio, fine, true));
					return righe;
				}
				lbm.nextLayout(larghezza);
				righe.add(sottotratti(paragrafo, inizio, lbm.getPosition(), true));
			}
		}
		return righe;
	}

	/** I tratti divisi nei paragrafi separati dagli a capo; un paragrafo vuoto resta come lista vuota. */
	private static List<List<Tratto>> paragrafi(List<Tratto> tratti) {
		List<List<Tratto>> paragrafi = new ArrayList<>();
		paragrafi.add(new ArrayList<>());
		for (Tratto t : tratti) {
			String[] parti = t.testo().split("\n", -1);
			for (int i = 0; i < parti.length; i++) {
				if (i > 0) {
					paragrafi.add(new ArrayList<>());
				}
				if (!parti[i].isEmpty()) {
					paragrafi.get(paragrafi.size() - 1).add(new Tratto(parti[i], t.stile()));
				}
			}
		}
		return paragrafi;
	}

	private static AttributedString attribuito(List<Tratto> paragrafo, String testo) {
		AttributedString as = new AttributedString(testo);
		int pos = 0;
		for (Tratto t : paragrafo) {
			as.addAttribute(TextAttribute.FONT, t.stile().font(), pos, pos + t.testo().length());
			pos += t.testo().length();
		}
		return as;
	}

	private static int fineUltimaRiga(AttributedString as, String testo, int inizio, float larghezza, boolean troncaCarattere, boolean altriParagrafi) {
		if (!altriParagrafi && avanzamento(as, testo, inizio, testo.length()) <= larghezza) {
			return testo.length();
		}
		if (!troncaCarattere) {
			LineBreakMeasurer m = new LineBreakMeasurer(as.getIterator(null, inizio, testo.length()), FRC);
			m.setPosition(inizio);
			m.nextLayout(larghezza);
			return m.getPosition();
		}
		int basso = inizio;
		int alto = testo.length();
		while (basso < alto) {
			int medio = (basso + alto + 1) / 2;
			if (avanzamento(as, testo, inizio, medio) <= larghezza) {
				basso = medio;
			} else {
				alto = medio - 1;
			}
		}
		return basso;
	}

	private static float avanzamento(AttributedString as, String testo, int inizio, int fine) {
		int f = fine;
		while (f > inizio && Character.isWhitespace(testo.charAt(f - 1))) {
			f--;
		}
		if (f == inizio) {
			return 0;
		}
		AttributedCharacterIterator it = as.getIterator(null, inizio, f);
		return new TextLayout(it, FRC).getVisibleAdvance();
	}

	/** I tratti del paragrafo tra inizio e fine; gli spazi in fondo alla riga si tolgono, come per i testi semplici. */
	private static List<Tratto> sottotratti(List<Tratto> paragrafo, int inizio, int fine, boolean togliSpazi) {
		List<Tratto> riga = new ArrayList<>();
		int pos = 0;
		for (Tratto t : paragrafo) {
			int da = Math.max(inizio, pos);
			int a = Math.min(fine, pos + t.testo().length());
			if (da < a) {
				riga.add(new Tratto(t.testo().substring(da - pos, a - pos), t.stile()));
			}
			pos += t.testo().length();
		}
		while (togliSpazi && !riga.isEmpty()) {
			Tratto ultimo = riga.get(riga.size() - 1);
			String t = ultimo.testo().stripTrailing();
			if (!t.isEmpty()) {
				riga.set(riga.size() - 1, new Tratto(t, ultimo.stile()));
				break;
			}
			riga.remove(riga.size() - 1);
		}
		return riga;
	}

	private static NodeList nodi(List<List<Tratto>> righe, Stile base) {
		Document doc = nuovoDocumento();
		Element contenitore = doc.createElementNS(NS_FO, "fo:wrapper");
		doc.appendChild(contenitore);
		for (int r = 0; r < righe.size(); r++) {
			if (r > 0) {
				contenitore.appendChild(doc.createTextNode("\n"));
			}
			for (Tratto t : righe.get(r)) {
				contenitore.appendChild(nodo(doc, t, base));
			}
		}
		return contenitore.getChildNodes();
	}

	private static Document nuovoDocumento() {
		try {
			DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
			f.setNamespaceAware(true);
			return f.newDocumentBuilder().newDocument();
		} catch (ParserConfigurationException e) {
			throw new IllegalStateException(e);
		}
	}

	/** Un tratto: testo semplice con lo stile del blocco, altrimenti un fo:inline con le sole differenze. */
	private static Node nodo(Document doc, Tratto t, Stile base) {
		Stile s = t.stile();
		if (s.equals(base)) {
			return doc.createTextNode(t.testo());
		}
		Element inline = doc.createElementNS(NS_FO, "fo:inline");
		if (!s.famiglia().equals(base.famiglia())) {
			inline.setAttribute("font-family", s.famiglia());
		}
		if (s.grassetto() != base.grassetto()) {
			inline.setAttribute("font-weight", s.grassetto() ? "bold" : "normal");
		}
		if (s.corsivo() != base.corsivo()) {
			inline.setAttribute("font-style", s.corsivo() ? "italic" : "normal");
		}
		if (s.corpo() != base.corpo()) {
			inline.setAttribute("font-size", s.corpo() + "pt");
		}
		if (!Objects.equals(s.colore(), base.colore()) && !s.colore().isEmpty()) {
			inline.setAttribute(COLOR, s.colore());
		}
		inline.appendChild(doc.createTextNode(t.testo()));
		return inline;
	}

	private static String ultimaRiga(String resto, Font font, float larghezza, boolean troncaCarattere) {
		String paragrafo = resto.contains("\n") ? resto.substring(0, resto.indexOf('\n')) : resto;
		if (!resto.contains("\n") && avanzamento(paragrafo, font) <= larghezza) {
			return paragrafo;
		}
		if (!troncaCarattere) {
			// troncamento a parola: la riga che Jasper avrebbe comunque spezzato
			AttributedString as = new AttributedString(paragrafo);
			as.addAttribute(TextAttribute.FONT, font);
			LineBreakMeasurer m = new LineBreakMeasurer(as.getIterator(), FRC);
			m.nextLayout(larghezza);
			return paragrafo.substring(0, m.getPosition()).stripTrailing();
		}
		// troncamento a carattere: il prefisso piu' lungo che sta nella larghezza
		int basso = 0;
		int alto = paragrafo.length();
		while (basso < alto) {
			int medio = (basso + alto + 1) / 2;
			if (avanzamento(paragrafo.substring(0, medio), font) <= larghezza) {
				basso = medio;
			} else {
				alto = medio - 1;
			}
		}
		return paragrafo.substring(0, basso).stripTrailing();
	}

	private static float avanzamento(String testo, Font font) {
		String visibile = testo.stripTrailing();
		return visibile.isEmpty() ? 0 : new TextLayout(visibile, font, FRC).getVisibleAdvance();
	}

	private static Font carica(String fileFont) {
		try (InputStream is = MotoreFop.apri("fonts/" + fileFont)) {
			return Font.createFont(Font.TRUETYPE_FONT, is);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		} catch (FontFormatException e) {
			throw new IllegalStateException("Font non valido: " + fileFont, e);
		}
	}
}
