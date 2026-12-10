<?xml version="1.0" encoding="UTF-8"?>
<!--
	Layout XSL-FO ViolazioneBilingue: pagina dell'avviso di violazione del codice della strada bilingue, senza
	bollettino postale (da violazione-cds-bilingue.xsl). Segue il modello pagoPA "Avviso violazioni del Codice della
	Strada" bilingue: ogni testo e' in coppia, prima la traduzione e poi l'italiano.
	Non deriva da un template Jasper: nel legacy la violazione bilingue non esiste.
	Posizioni in punti dal bordo della pagina, come negli altri layout: vedi script/fop/README.md.
	Contesto dei percorsi relativi: l'elemento pagine/doppia, con due rate: la prima e' l'importo scontato e la seconda
	il ridotto; i dati comuni sono sotto /AvvisoPagamentoInput.
-->
<xsl:stylesheet version="1.0" xmlns:xsl="http://www.w3.org/1999/XSL/Transform"
	xmlns:fo="http://www.w3.org/1999/XSL/Format" xmlns:svg="http://www.w3.org/2000/svg"
	xmlns:tj="http://xml.apache.org/xalan/java/it.govpay.stampe.fop.TestoFop" exclude-result-prefixes="tj">

	<xsl:variable name="it" select="/AvvisoPagamentoInput/etichette/italiano"/>
	<xsl:variable name="de" select="/AvvisoPagamentoInput/etichette/traduzione"/>

	<!-- Testo variabile in un riquadro: il blocco e il testo che va a capo -->
	<xsl:template name="riquadro">
		<xsl:param name="sinistra"/>
		<xsl:param name="alto"/>
		<xsl:param name="larghezza"/>
		<xsl:param name="altezza"/>
		<xsl:param name="testo"/>
		<xsl:param name="font" select="'TitilliumWeb'"/>
		<xsl:param name="corpo" select="8"/>
		<xsl:param name="interlinea" select="0"/>
		<xsl:param name="maxRighe" select="1"/>
		<xsl:param name="markup" select="'none'"/>
		<xsl:param name="allineamento" select="'start'"/>
		<xsl:param name="passo" select="$corpo * 1.25"/>
		<fo:block-container absolute-position="absolute" left="{$sinistra}pt" top="{$alto}pt" width="{$larghezza}pt" height="{$altezza}pt">
			<xsl:choose>
				<!-- testo semplice: interlinea fissa, il numero di righe e' quello di tj:righe -->
				<xsl:when test="$markup = 'none'">
					<fo:block font-family="{$font}" font-size="{$corpo}pt" line-height="{$passo}pt" text-align="{$allineamento}" linefeed-treatment="preserve" wrap-option="no-wrap"><xsl:value-of select="tj:righe(string($testo), $font, false(), false(), $corpo, $larghezza, $maxRighe, false())"/></fo:block>
				</xsl:when>
				<xsl:otherwise>
					<fo:block font-family="{$font}" font-size="{$corpo}pt" text-align="{$allineamento}" linefeed-treatment="preserve" wrap-option="no-wrap">
						<xsl:call-template name="testo-a-capo">
							<xsl:with-param name="testo" select="$testo"/>
							<xsl:with-param name="markup" select="$markup"/>
							<xsl:with-param name="font" select="$font"/>
							<xsl:with-param name="corpo" select="$corpo"/>
							<xsl:with-param name="interlinea" select="$interlinea"/>
							<xsl:with-param name="larghezza" select="$larghezza"/>
							<xsl:with-param name="altezza" select="$altezza"/>
							<xsl:with-param name="maxRighe" select="$maxRighe"/>
						</xsl:call-template>
					</fo:block>
				</xsl:otherwise>
			</xsl:choose>
		</fo:block-container>
	</xsl:template>

	<!-- Banda grigia con il titolo a sinistra e, se c'e', un testo a destra -->
	<xsl:template name="banda">
		<xsl:param name="sinistra" select="0"/>
		<xsl:param name="alto"/>
		<xsl:param name="larghezza"/>
		<xsl:param name="titolo"/>
		<xsl:param name="corpo" select="9"/>
		<fo:block-container absolute-position="absolute" left="{$sinistra}pt" top="{$alto}pt" width="{$larghezza}pt" height="18pt" background-color="#EBEBEB">
			<fo:block font-family="TitilliumWeb-Bold" font-size="{$corpo}pt" start-indent="20pt" line-height="15.21pt" padding-top="2.65pt" wrap-option="no-wrap"><xsl:value-of select="$titolo"/></fo:block>
		</fo:block-container>
	</xsl:template>

	<xsl:template name="maiuscolo">
		<xsl:param name="testo"/>
		<xsl:value-of select="translate($testo, 'abcdefghijklmnopqrstuvwxyz&#224;&#232;&#233;&#236;&#242;&#249;&#228;&#246;&#252;&#269;&#353;&#382;', 'ABCDEFGHIJKLMNOPQRSTUVWXYZ&#192;&#200;&#201;&#204;&#210;&#217;&#196;&#214;&#220;&#268;&#352;&#381;')"/>
	</xsl:template>

	<!-- "traduzione · italiano" -->
	<xsl:template name="coppia">
		<xsl:param name="de"/>
		<xsl:param name="it"/>
		<xsl:value-of select="$de"/> · <xsl:value-of select="$it"/>
	</xsl:template>

	<!-- Un termine "*parte in grassetto*resto" su due righe: la parte in grassetto e poi il resto -->
	<xsl:template name="termine">
		<xsl:param name="etichetta"/>
		<fo:inline font-family="TitilliumWeb-Bold"><xsl:call-template name="parte-etichetta"><xsl:with-param name="etichetta" select="$etichetta"/><xsl:with-param name="n" select="1"/></xsl:call-template></fo:inline><fo:block/><xsl:call-template name="parte-etichetta"><xsl:with-param name="etichetta" select="$etichetta"/><xsl:with-param name="n" select="2"/></xsl:call-template>
	</xsl:template>

	<!-- Un termine "*parte in grassetto*resto" su una riga -->
	<xsl:template name="termine-riga">
		<xsl:param name="etichetta"/>
		<fo:inline font-family="TitilliumWeb-Bold"><xsl:call-template name="parte-etichetta"><xsl:with-param name="etichetta" select="$etichetta"/><xsl:with-param name="n" select="1"/></xsl:call-template></fo:inline><xsl:text> </xsl:text><xsl:call-template name="parte-etichetta"><xsl:with-param name="etichetta" select="$etichetta"/><xsl:with-param name="n" select="2"/></xsl:call-template>
	</xsl:template>

	<!-- Colonna di "Quanto e quando pagare": titolo, importo e termine, prima la traduzione e poi l'italiano -->
	<xsl:template name="colonna-importo">
		<xsl:param name="sinistra"/>
		<xsl:param name="alto"/>
		<xsl:param name="rata"/>
		<xsl:param name="titolo-de"/>
		<xsl:param name="titolo-it"/>
		<fo:block-container absolute-position="absolute" left="{$sinistra}pt" top="{$alto}pt" width="136pt" height="22pt">
			<fo:block font-family="TitilliumWeb-Bold" font-size="8pt" line-height="10pt" wrap-option="no-wrap"><xsl:value-of select="$titolo-de"/><fo:block/><xsl:value-of select="$titolo-it"/></fo:block>
		</fo:block-container>
		<fo:block-container absolute-position="absolute" left="{$sinistra}pt" top="{$alto + 24}pt" width="136pt" height="20pt">
			<fo:block font-family="TitilliumWeb-Bold" font-size="15pt" line-height="19pt" wrap-option="no-wrap"><xsl:call-template name="importo"><xsl:with-param name="valore" select="$rata/importo"/></xsl:call-template> Euro</fo:block>
		</fo:block-container>
		<fo:block-container absolute-position="absolute" left="{$sinistra}pt" top="{$alto + 46}pt" width="136pt" height="22pt">
			<fo:block font-family="TitilliumWeb" font-size="8pt" line-height="10pt" wrap-option="no-wrap"><xsl:call-template name="termine"><xsl:with-param name="etichetta" select="$rata/scadenza_tra"/></xsl:call-template></fo:block>
		</fo:block-container>
		<fo:block-container absolute-position="absolute" left="{$sinistra}pt" top="{$alto + 70}pt" width="136pt" height="22pt">
			<fo:block font-family="TitilliumWeb" font-size="8pt" line-height="10pt" wrap-option="no-wrap"><xsl:call-template name="termine"><xsl:with-param name="etichetta" select="$rata/scadenza"/></xsl:call-template></fo:block>
		</fo:block-container>
	</xsl:template>

	<!-- Titolo e testo, prima la traduzione e poi l'italiano, con l'icona a sinistra -->
	<xsl:template name="sezione-testo">
		<xsl:param name="alto"/>
		<xsl:param name="icona"/>
		<xsl:param name="titolo-de"/>
		<xsl:param name="testo-de"/>
		<xsl:param name="righe-de"/>
		<xsl:param name="titolo-it"/>
		<xsl:param name="testo-it"/>
		<xsl:param name="righe-it"/>
		<fo:block-container absolute-position="absolute" left="20pt" top="{$alto}pt" width="11pt" height="11pt">
			<fo:block font-size="0pt" line-height="0pt"><fo:external-graphic content-width="11pt" content-height="11pt" scaling="uniform" src="url(classpath:/fop/icone/{$icona})"/></fo:block>
		</fo:block-container>
		<xsl:call-template name="riquadro">
			<xsl:with-param name="sinistra" select="40"/><xsl:with-param name="alto" select="$alto"/><xsl:with-param name="larghezza" select="254"/><xsl:with-param name="altezza" select="11"/>
			<xsl:with-param name="testo" select="$titolo-de"/><xsl:with-param name="font" select="'TitilliumWeb-Bold'"/>
		</xsl:call-template>
		<xsl:call-template name="riquadro">
			<xsl:with-param name="sinistra" select="40"/><xsl:with-param name="alto" select="$alto + 11"/><xsl:with-param name="larghezza" select="254"/><xsl:with-param name="altezza" select="$righe-de * 10"/>
			<xsl:with-param name="testo" select="$testo-de"/><xsl:with-param name="maxRighe" select="$righe-de"/>
		</xsl:call-template>
		<xsl:call-template name="riquadro">
			<xsl:with-param name="sinistra" select="40"/><xsl:with-param name="alto" select="$alto + 13 + $righe-de * 10"/><xsl:with-param name="larghezza" select="254"/><xsl:with-param name="altezza" select="11"/>
			<xsl:with-param name="testo" select="$titolo-it"/><xsl:with-param name="font" select="'TitilliumWeb-Bold'"/>
		</xsl:call-template>
		<xsl:call-template name="riquadro">
			<xsl:with-param name="sinistra" select="40"/><xsl:with-param name="alto" select="$alto + 24 + $righe-de * 10"/><xsl:with-param name="larghezza" select="254"/><xsl:with-param name="altezza" select="$righe-it * 10"/>
			<xsl:with-param name="testo" select="$testo-it"/><xsl:with-param name="maxRighe" select="$righe-it"/>
		</xsl:call-template>
	</xsl:template>

	<!-- Un dato della banda di pagamento: etichetta in due lingue e valore -->
	<xsl:template name="dato">
		<xsl:param name="sinistra"/>
		<xsl:param name="alto"/>
		<xsl:param name="larghezza"/>
		<xsl:param name="etichetta-de"/>
		<xsl:param name="etichetta-it"/>
		<xsl:param name="valore"/>
		<xsl:param name="righe" select="1"/>
		<xsl:param name="font" select="'TitilliumWeb-Bold'"/>
		<xsl:param name="corpo" select="9"/>
		<xsl:param name="allineamento" select="'start'"/>
		<xsl:call-template name="riquadro">
			<xsl:with-param name="sinistra" select="$sinistra"/><xsl:with-param name="alto" select="$alto"/><xsl:with-param name="larghezza" select="$larghezza"/><xsl:with-param name="altezza" select="10"/>
			<xsl:with-param name="testo" select="$etichetta-de"/><xsl:with-param name="allineamento" select="$allineamento"/>
		</xsl:call-template>
		<xsl:call-template name="riquadro">
			<xsl:with-param name="sinistra" select="$sinistra"/><xsl:with-param name="alto" select="$alto + 10"/><xsl:with-param name="larghezza" select="$larghezza"/><xsl:with-param name="altezza" select="10"/>
			<xsl:with-param name="testo" select="$etichetta-it"/><xsl:with-param name="allineamento" select="$allineamento"/>
		</xsl:call-template>
		<xsl:call-template name="riquadro">
			<xsl:with-param name="sinistra" select="$sinistra"/><xsl:with-param name="alto" select="$alto + 22"/><xsl:with-param name="larghezza" select="$larghezza"/><xsl:with-param name="altezza" select="$righe * ($corpo + 3)"/>
			<xsl:with-param name="testo" select="$valore"/><xsl:with-param name="font" select="$font"/><xsl:with-param name="corpo" select="$corpo"/><xsl:with-param name="maxRighe" select="$righe"/><xsl:with-param name="allineamento" select="$allineamento"/>
		</xsl:call-template>
	</xsl:template>

	<!-- Righe che occupa un testo nella larghezza data -->
	<xsl:template name="righe">
		<xsl:param name="testo"/>
		<xsl:param name="larghezza"/>
		<xsl:param name="font" select="'TitilliumWeb'"/>
		<xsl:param name="corpo" select="8"/>
		<xsl:value-of select="tj:numeroRighe(tj:righe(string($testo), $font, false(), false(), $corpo, $larghezza, 0, false()))"/>
	</xsl:template>

	<!-- Un dato della banda di pagamento: etichetta in due lingue su una riga e valore, fino a due righe -->
	<xsl:template name="dato-banda">
		<xsl:param name="alto"/>
		<xsl:param name="etichetta"/>
		<xsl:param name="valore"/>
		<xsl:param name="righe"/>
		<xsl:param name="larghezza" select="255"/>
		<xsl:call-template name="riquadro">
			<xsl:with-param name="sinistra" select="190"/><xsl:with-param name="alto" select="$alto"/><xsl:with-param name="larghezza" select="$larghezza"/><xsl:with-param name="altezza" select="10"/>
			<xsl:with-param name="testo" select="$etichetta"/>
		</xsl:call-template>
		<xsl:call-template name="riquadro">
			<xsl:with-param name="sinistra" select="190"/><xsl:with-param name="alto" select="$alto + 11"/><xsl:with-param name="larghezza" select="$larghezza"/><xsl:with-param name="altezza" select="12 * $righe"/>
			<xsl:with-param name="testo" select="$valore"/><xsl:with-param name="font" select="'TitilliumWeb-Bold'"/><xsl:with-param name="corpo" select="9"/><xsl:with-param name="maxRighe" select="$righe"/>
		</xsl:call-template>
	</xsl:template>

	<!-- Un dato della riga in fondo alla banda: etichetta su due righe (traduzione e italiano) e valore -->
	<xsl:template name="dato-fondo">
		<xsl:param name="sinistra"/>
		<xsl:param name="alto"/>
		<xsl:param name="larghezza"/>
		<xsl:param name="de"/>
		<xsl:param name="it"/>
		<xsl:param name="valore"/>
		<xsl:param name="font" select="'TitilliumWeb-Bold'"/>
		<xsl:param name="allineamento" select="'start'"/>
		<xsl:call-template name="riquadro">
			<xsl:with-param name="sinistra" select="$sinistra"/><xsl:with-param name="alto" select="$alto"/><xsl:with-param name="larghezza" select="$larghezza"/><xsl:with-param name="altezza" select="10"/>
			<xsl:with-param name="testo" select="$de"/><xsl:with-param name="allineamento" select="$allineamento"/>
		</xsl:call-template>
		<xsl:call-template name="riquadro">
			<xsl:with-param name="sinistra" select="$sinistra"/><xsl:with-param name="alto" select="$alto + 10"/><xsl:with-param name="larghezza" select="$larghezza"/><xsl:with-param name="altezza" select="10"/>
			<xsl:with-param name="testo" select="$it"/><xsl:with-param name="allineamento" select="$allineamento"/>
		</xsl:call-template>
		<xsl:call-template name="riquadro">
			<xsl:with-param name="sinistra" select="$sinistra"/><xsl:with-param name="alto" select="$alto + 21"/><xsl:with-param name="larghezza" select="$larghezza"/><xsl:with-param name="altezza" select="13"/>
			<xsl:with-param name="testo" select="$valore"/><xsl:with-param name="font" select="$font"/><xsl:with-param name="corpo" select="10"/><xsl:with-param name="allineamento" select="$allineamento"/>
		</xsl:call-template>
	</xsl:template>

	<!-- Banda di pagamento di una rata: titolo e termine, QR code e dati -->
	<xsl:template name="banda-pagamento">
		<xsl:param name="alto"/>
		<xsl:param name="rata"/>
		<xsl:param name="titolo-de"/>
		<xsl:param name="titolo-it"/>
		<xsl:variable name="destinatario" select="/AvvisoPagamentoInput/nome_cognome_destinatario"/>
		<xsl:variable name="ente" select="/AvvisoPagamentoInput/ente_creditore"/>
		<xsl:variable name="oggetto"><xsl:value-of select="$de/oggetto_del_pagamento"/> · <xsl:value-of select="$it/oggetto_del_pagamento"/></xsl:variable>
		<xsl:variable name="r-destinatario"><xsl:call-template name="righe"><xsl:with-param name="testo" select="$destinatario"/><xsl:with-param name="larghezza" select="255"/><xsl:with-param name="font" select="'TitilliumWeb-Bold'"/><xsl:with-param name="corpo" select="9"/></xsl:call-template></xsl:variable>
		<xsl:variable name="r-ente"><xsl:call-template name="righe"><xsl:with-param name="testo" select="$ente"/><xsl:with-param name="larghezza" select="255"/><xsl:with-param name="font" select="'TitilliumWeb-Bold'"/><xsl:with-param name="corpo" select="9"/></xsl:call-template></xsl:variable>
		<xsl:variable name="r-oggetto-pieno"><xsl:call-template name="righe"><xsl:with-param name="testo" select="string($oggetto)"/><xsl:with-param name="larghezza" select="385"/><xsl:with-param name="font" select="'TitilliumWeb-Bold'"/><xsl:with-param name="corpo" select="9"/></xsl:call-template></xsl:variable>
		<xsl:variable name="budget" select="floor((121 - 61 - 11 * (number($r-destinatario) + number($r-ente))) div 11.25)"/>
		<xsl:variable name="r-oggetto" select="number($r-oggetto-pieno) * number(number($r-oggetto-pieno) &lt;= $budget) + $budget * number(number($r-oggetto-pieno) &gt; $budget)"/>
		<xsl:variable name="y-ente" select="$alto + 22 + 14 + 11 * number($r-destinatario)"/>
		<xsl:variable name="y-oggetto" select="$y-ente + 14 + 11 * number($r-ente)"/>
		<fo:block-container absolute-position="absolute" left="0pt" top="{$alto}pt" width="595pt" height="18pt" background-color="#EBEBEB"><fo:block/></fo:block-container>
		<xsl:call-template name="riquadro">
			<xsl:with-param name="sinistra" select="20"/><xsl:with-param name="alto" select="$alto + 3"/><xsl:with-param name="larghezza" select="250"/><xsl:with-param name="altezza" select="12"/>
			<xsl:with-param name="font" select="'TitilliumWeb-Bold'"/><xsl:with-param name="corpo" select="8"/>
			<xsl:with-param name="testo"><xsl:call-template name="maiuscolo"><xsl:with-param name="testo" select="$titolo-de"/></xsl:call-template> · <xsl:call-template name="maiuscolo"><xsl:with-param name="testo" select="$titolo-it"/></xsl:call-template></xsl:with-param>
		</xsl:call-template>
		<fo:block-container absolute-position="absolute" left="270pt" top="{$alto + 3}pt" width="305pt" height="14pt">
			<fo:block font-family="TitilliumWeb" font-size="8pt" text-align="end" line-height="12pt" wrap-option="no-wrap"><xsl:call-template name="termine-riga"><xsl:with-param name="etichetta" select="$rata/scadenza_unica_tra"/></xsl:call-template> · <xsl:call-template name="termine-riga"><xsl:with-param name="etichetta" select="$rata/scadenza_unica"/></xsl:call-template></fo:block>
		</fo:block-container>
		<fo:block-container absolute-position="absolute" left="20pt" top="{$alto + 22}pt" width="88pt" height="88pt">
			<xsl:call-template name="codice"><xsl:with-param name="svg" select="$rata/qr_code_svg"/><xsl:with-param name="riquadro" select="88"/><xsl:with-param name="sinistra" select="0"/></xsl:call-template>
		</fo:block-container>
		<xsl:call-template name="riquadro">
			<xsl:with-param name="sinistra" select="20"/><xsl:with-param name="alto" select="$alto + 111"/><xsl:with-param name="larghezza" select="150"/><xsl:with-param name="altezza" select="22"/>
			<xsl:with-param name="testo" select="$de/nota"/><xsl:with-param name="maxRighe" select="2"/>
		</xsl:call-template>
		<xsl:call-template name="riquadro">
			<xsl:with-param name="sinistra" select="20"/><xsl:with-param name="alto" select="$alto + 131"/><xsl:with-param name="larghezza" select="150"/><xsl:with-param name="altezza" select="22"/>
			<xsl:with-param name="testo" select="$it/nota"/><xsl:with-param name="maxRighe" select="2"/>
		</xsl:call-template>
		<fo:block-container absolute-position="absolute" left="440pt" top="{$alto + 22}pt" width="135pt" height="22pt">
			<fo:block font-family="TitilliumWeb" font-size="12pt" text-align="end" line-height="20pt" wrap-option="no-wrap">Euro <fo:inline font-family="RobotoMono" font-weight="bold"><xsl:call-template name="importo"><xsl:with-param name="valore" select="$rata/importo"/></xsl:call-template></fo:inline></fo:block>
		</fo:block-container>
		<xsl:call-template name="dato-banda">
			<xsl:with-param name="alto" select="$alto + 22"/><xsl:with-param name="righe" select="number($r-destinatario)"/>
			<xsl:with-param name="etichetta"><xsl:value-of select="$de/destinatario"/> · <xsl:value-of select="$it/destinatario"/></xsl:with-param>
			<xsl:with-param name="valore" select="$destinatario"/>
		</xsl:call-template>
		<xsl:call-template name="dato-banda">
			<xsl:with-param name="alto" select="$y-ente"/><xsl:with-param name="righe" select="number($r-ente)"/>
			<xsl:with-param name="etichetta"><xsl:value-of select="$de/ente_creditore"/> · <xsl:value-of select="$it/ente_creditore"/></xsl:with-param>
			<xsl:with-param name="valore" select="$ente"/>
		</xsl:call-template>
		<xsl:call-template name="dato-banda">
			<xsl:with-param name="alto" select="$y-oggetto"/><xsl:with-param name="righe" select="number($r-oggetto)"/><xsl:with-param name="larghezza" select="385"/>
			<xsl:with-param name="etichetta"><xsl:value-of select="$de/oggetto"/> · <xsl:value-of select="$it/oggetto"/></xsl:with-param>
			<xsl:with-param name="valore" select="string($oggetto)"/>
		</xsl:call-template>
		<xsl:call-template name="dato-fondo">
			<xsl:with-param name="sinistra" select="190"/><xsl:with-param name="alto" select="$alto + 123"/><xsl:with-param name="larghezza" select="100"/>
			<xsl:with-param name="de" select="$de/codice_cbill"/><xsl:with-param name="it" select="$it/codice_cbill"/>
			<xsl:with-param name="valore" select="/AvvisoPagamentoInput/cbill"/>
		</xsl:call-template>
		<xsl:call-template name="dato-fondo">
			<xsl:with-param name="sinistra" select="300"/><xsl:with-param name="alto" select="$alto + 123"/><xsl:with-param name="larghezza" select="140"/>
			<xsl:with-param name="de" select="$de/codice_avviso"/><xsl:with-param name="it" select="$it/codice_avviso"/>
			<xsl:with-param name="valore" select="$rata/codice_avviso"/><xsl:with-param name="font" select="'RobotoMono'"/>
		</xsl:call-template>
		<xsl:call-template name="dato-fondo">
			<xsl:with-param name="sinistra" select="445"/><xsl:with-param name="alto" select="$alto + 123"/><xsl:with-param name="larghezza" select="130"/><xsl:with-param name="allineamento" select="'end'"/>
			<xsl:with-param name="de" select="$de/codice_fiscale_ente"/><xsl:with-param name="it" select="$it/codice_fiscale_ente"/>
			<xsl:with-param name="valore" select="/AvvisoPagamentoInput/cf_ente"/><xsl:with-param name="font" select="'RobotoMono'"/>
		</xsl:call-template>
	</xsl:template>

	<xsl:template name="ViolazioneBilingue">
		<xsl:variable name="scontato" select="rata[1]"/>
		<xsl:variable name="ridotto" select="rata[2]"/>
		<xsl:variable name="logo-secondario" select="normalize-space(/AvvisoPagamentoInput/logo_ente_secondario)"/>
		<!-- righe dei testi lunghi, nella colonna di sinistra (251 pt) -->
		<xsl:variable name="n-calc-de"><xsl:call-template name="righe"><xsl:with-param name="testo" select="$de/cds_calcolo_scadenze"/><xsl:with-param name="larghezza" select="254"/></xsl:call-template></xsl:variable>
		<xsl:variable name="n-calc-it"><xsl:call-template name="righe"><xsl:with-param name="testo" select="$it/cds_calcolo_scadenze"/><xsl:with-param name="larghezza" select="254"/></xsl:call-template></xsl:variable>
		<xsl:variable name="n-giac-de"><xsl:call-template name="righe"><xsl:with-param name="testo" select="$de/cds_giacenza"/><xsl:with-param name="larghezza" select="254"/></xsl:call-template></xsl:variable>
		<xsl:variable name="n-giac-it"><xsl:call-template name="righe"><xsl:with-param name="testo" select="$it/cds_giacenza"/><xsl:with-param name="larghezza" select="254"/></xsl:call-template></xsl:variable>
		<!-- zona ente creditore e destinatario: la quota della banda sotto dipende dalle righe dei testi -->
		<xsl:variable name="n-ente"><xsl:call-template name="righe"><xsl:with-param name="testo" select="/AvvisoPagamentoInput/ente_creditore"/><xsl:with-param name="larghezza" select="270"/><xsl:with-param name="font" select="'TitilliumWeb-Bold'"/><xsl:with-param name="corpo" select="11"/></xsl:call-template></xsl:variable>
		<xsl:variable name="n-dest"><xsl:call-template name="righe"><xsl:with-param name="testo" select="/AvvisoPagamentoInput/nome_cognome_destinatario"/><xsl:with-param name="larghezza" select="270"/><xsl:with-param name="font" select="'TitilliumWeb-Bold'"/><xsl:with-param name="corpo" select="11"/></xsl:call-template></xsl:variable>
		<xsl:variable name="n-ind1"><xsl:call-template name="righe"><xsl:with-param name="testo" select="/AvvisoPagamentoInput/indirizzo_destinatario_1"/><xsl:with-param name="larghezza" select="270"/><xsl:with-param name="corpo" select="9"/></xsl:call-template></xsl:variable>
		<xsl:variable name="n-ind2"><xsl:call-template name="righe"><xsl:with-param name="testo" select="/AvvisoPagamentoInput/indirizzo_destinatario_2"/><xsl:with-param name="larghezza" select="270"/><xsl:with-param name="corpo" select="9"/></xsl:call-template></xsl:variable>
		<xsl:variable name="y-settore" select="128 + 13.75 * number($n-ente)"/>
		<xsl:variable name="y-info" select="$y-settore + 11.25 * number(normalize-space(/AvvisoPagamentoInput/settore_ente) != '')"/>
		<xsl:variable name="fine-ente" select="$y-info + 22.5 * number(normalize-space(/AvvisoPagamentoInput/info_ente) != '')"/>
		<xsl:variable name="y-ind1" select="128 + 13.75 * number($n-dest)"/>
		<xsl:variable name="y-ind2" select="$y-ind1 + 11.25 * number($n-ind1)"/>
		<xsl:variable name="fine-dest" select="$y-ind2 + 11.25 * number($n-ind2)"/>
		<xsl:variable name="yb" select="10 + ($fine-ente * number($fine-ente &gt; $fine-dest) + $fine-dest * number($fine-ente &lt;= $fine-dest))"/>
		<xsl:variable name="dy" select="$yb - 210"/>
		<xsl:variable name="y-calc" select="334 + $dy"/>
		<xsl:variable name="y-giac" select="$y-calc + 26 + 10 * (number($n-calc-de) + number($n-calc-it))"/>
		<xsl:variable name="y-scegli" select="$y-giac + 26 + 10 * (number($n-giac-de) + number($n-giac-it))"/>
		<!-- intestazione -->
		<fo:block-container absolute-position="absolute" left="20pt" top="21pt" width="34pt" height="34pt">
			<fo:block font-size="0pt" line-height="0pt"><fo:external-graphic content-width="34pt" content-height="34pt" scaling="non-uniform" src="url(classpath:/fop/icone/logo-pagopa.svg)"/></fo:block>
		</fo:block-container>
		<xsl:call-template name="riquadro">
			<xsl:with-param name="sinistra" select="59"/><xsl:with-param name="alto" select="25"/><xsl:with-param name="larghezza" select="311"/><xsl:with-param name="altezza" select="16"/>
			<xsl:with-param name="font" select="'TitilliumWeb-Bold'"/><xsl:with-param name="corpo" select="10"/>
			<xsl:with-param name="testo"><xsl:call-template name="maiuscolo"><xsl:with-param name="testo" select="$de/avviso_pagamento"/></xsl:call-template> · <xsl:call-template name="maiuscolo"><xsl:with-param name="testo" select="$it/avviso_pagamento"/></xsl:call-template></xsl:with-param>
		</xsl:call-template>
		<fo:block-container absolute-position="absolute" left="490pt" top="21pt" width="85pt" height="85pt">
			<xsl:call-template name="logo">
				<xsl:with-param name="logo" select="/AvvisoPagamentoInput/logo_ente"/>
				<xsl:with-param name="px" select="/AvvisoPagamentoInput/logo_ente_px"/>
				<xsl:with-param name="larghezza" select="85"/>
				<xsl:with-param name="altezza" select="85"/>
				<xsl:with-param name="orizzontale" select="'Right'"/>
			</xsl:call-template>
		</fo:block-container>
		<xsl:if test="$logo-secondario">
			<fo:block-container absolute-position="absolute" left="394pt" top="20pt" width="85pt" height="85pt">
				<xsl:call-template name="logo">
					<xsl:with-param name="logo" select="/AvvisoPagamentoInput/logo_ente_secondario"/>
					<xsl:with-param name="px" select="/AvvisoPagamentoInput/logo_ente_secondario_px"/>
					<xsl:with-param name="larghezza" select="85"/>
					<xsl:with-param name="altezza" select="85"/>
					<xsl:with-param name="orizzontale" select="'Right'"/>
				</xsl:call-template>
			</fo:block-container>
		</xsl:if>
		<xsl:variable name="l-titolo" select="366 + 98 * number(not($logo-secondario))"/>
		<xsl:variable name="n-titolo-de"><xsl:call-template name="righe"><xsl:with-param name="testo" select="$de/oggetto_del_pagamento"/><xsl:with-param name="larghezza" select="$l-titolo"/><xsl:with-param name="font" select="'TitilliumWeb-Bold'"/><xsl:with-param name="corpo" select="10"/></xsl:call-template></xsl:variable>
		<xsl:call-template name="riquadro">
			<xsl:with-param name="sinistra" select="20"/><xsl:with-param name="alto" select="50"/>
			<xsl:with-param name="larghezza" select="$l-titolo"/><xsl:with-param name="altezza" select="26"/>
			<xsl:with-param name="font" select="'TitilliumWeb-Bold'"/><xsl:with-param name="corpo" select="10"/><xsl:with-param name="maxRighe" select="2"/>
			<xsl:with-param name="testo" select="$de/oggetto_del_pagamento"/>
		</xsl:call-template>
		<xsl:call-template name="riquadro">
			<xsl:with-param name="sinistra" select="20"/><xsl:with-param name="alto" select="50 + 12.5 * (number($n-titolo-de) * number($n-titolo-de &lt;= 2) + 2 * number($n-titolo-de &gt; 2))"/>
			<xsl:with-param name="larghezza" select="$l-titolo"/><xsl:with-param name="altezza" select="26"/>
			<xsl:with-param name="font" select="'TitilliumWeb-Bold'"/><xsl:with-param name="corpo" select="10"/><xsl:with-param name="maxRighe" select="2"/>
			<xsl:with-param name="testo" select="$it/oggetto_del_pagamento"/>
		</xsl:call-template>

		<!-- ente creditore e destinatario -->
		<xsl:call-template name="banda">
			<xsl:with-param name="alto" select="104"/><xsl:with-param name="larghezza" select="296"/><xsl:with-param name="corpo" select="8"/>
			<xsl:with-param name="titolo"><xsl:call-template name="maiuscolo"><xsl:with-param name="testo" select="$de/ente_creditore"/></xsl:call-template> · <xsl:call-template name="maiuscolo"><xsl:with-param name="testo" select="$it/ente_creditore"/></xsl:call-template></xsl:with-param>
		</xsl:call-template>
		<xsl:call-template name="banda">
			<xsl:with-param name="sinistra" select="299"/><xsl:with-param name="alto" select="104"/><xsl:with-param name="larghezza" select="296"/><xsl:with-param name="corpo" select="8"/>
			<xsl:with-param name="titolo"><xsl:call-template name="maiuscolo"><xsl:with-param name="testo" select="$de/destinatario_avviso"/></xsl:call-template> · <xsl:call-template name="maiuscolo"><xsl:with-param name="testo" select="$it/destinatario_avviso"/></xsl:call-template></xsl:with-param>
		</xsl:call-template>
		<xsl:call-template name="riquadro">
			<xsl:with-param name="sinistra" select="215"/><xsl:with-param name="alto" select="107"/><xsl:with-param name="larghezza" select="75"/><xsl:with-param name="altezza" select="14"/>
			<xsl:with-param name="font" select="'RobotoMono'"/><xsl:with-param name="corpo" select="8"/><xsl:with-param name="allineamento" select="'end'"/>
			<xsl:with-param name="testo" select="/AvvisoPagamentoInput/cf_ente"/>
		</xsl:call-template>
		<xsl:call-template name="riquadro">
			<xsl:with-param name="sinistra" select="470"/><xsl:with-param name="alto" select="107"/><xsl:with-param name="larghezza" select="105"/><xsl:with-param name="altezza" select="14"/>
			<xsl:with-param name="font" select="'RobotoMono'"/><xsl:with-param name="corpo" select="8"/><xsl:with-param name="allineamento" select="'end'"/>
			<xsl:with-param name="testo" select="/AvvisoPagamentoInput/cf_destinatario"/>
		</xsl:call-template>
		<xsl:call-template name="riquadro">
			<xsl:with-param name="sinistra" select="20"/><xsl:with-param name="alto" select="128"/><xsl:with-param name="larghezza" select="270"/><xsl:with-param name="altezza" select="30"/>
			<xsl:with-param name="font" select="'TitilliumWeb-Bold'"/><xsl:with-param name="corpo" select="11"/><xsl:with-param name="maxRighe" select="2"/>
			<xsl:with-param name="testo" select="/AvvisoPagamentoInput/ente_creditore"/>
		</xsl:call-template>
		<xsl:call-template name="riquadro">
			<xsl:with-param name="sinistra" select="20"/><xsl:with-param name="alto" select="$y-settore"/><xsl:with-param name="larghezza" select="270"/><xsl:with-param name="altezza" select="12"/>
			<xsl:with-param name="corpo" select="9"/>
			<xsl:with-param name="testo" select="/AvvisoPagamentoInput/settore_ente"/>
		</xsl:call-template>
		<xsl:call-template name="riquadro">
			<xsl:with-param name="sinistra" select="20"/><xsl:with-param name="alto" select="$y-info"/><xsl:with-param name="larghezza" select="270"/><xsl:with-param name="altezza" select="24"/>
			<xsl:with-param name="corpo" select="8"/><xsl:with-param name="maxRighe" select="2"/><xsl:with-param name="markup" select="'html'"/>
			<xsl:with-param name="testo" select="/AvvisoPagamentoInput/info_ente"/>
		</xsl:call-template>
		<xsl:call-template name="riquadro">
			<xsl:with-param name="sinistra" select="306"/><xsl:with-param name="alto" select="128"/><xsl:with-param name="larghezza" select="270"/><xsl:with-param name="altezza" select="30"/>
			<xsl:with-param name="font" select="'TitilliumWeb-Bold'"/><xsl:with-param name="corpo" select="11"/><xsl:with-param name="maxRighe" select="2"/>
			<xsl:with-param name="testo" select="/AvvisoPagamentoInput/nome_cognome_destinatario"/>
		</xsl:call-template>
		<xsl:call-template name="riquadro">
			<xsl:with-param name="sinistra" select="306"/><xsl:with-param name="alto" select="$y-ind1"/><xsl:with-param name="larghezza" select="270"/><xsl:with-param name="altezza" select="24"/>
			<xsl:with-param name="corpo" select="9"/><xsl:with-param name="maxRighe" select="2"/>
			<xsl:with-param name="testo" select="/AvvisoPagamentoInput/indirizzo_destinatario_1"/>
		</xsl:call-template>
		<xsl:call-template name="riquadro">
			<xsl:with-param name="sinistra" select="306"/><xsl:with-param name="alto" select="$y-ind2"/><xsl:with-param name="larghezza" select="270"/><xsl:with-param name="altezza" select="24"/>
			<xsl:with-param name="corpo" select="9"/><xsl:with-param name="maxRighe" select="2"/>
			<xsl:with-param name="testo" select="/AvvisoPagamentoInput/indirizzo_destinatario_2"/>
		</xsl:call-template>

		<!-- quanto e quando pagare / dove pagare -->
		<xsl:call-template name="banda">
			<xsl:with-param name="alto" select="$yb"/><xsl:with-param name="larghezza" select="296"/><xsl:with-param name="corpo" select="8"/>
			<xsl:with-param name="titolo"><xsl:call-template name="maiuscolo"><xsl:with-param name="testo" select="$de/quanto_quando"/></xsl:call-template> · <xsl:call-template name="maiuscolo"><xsl:with-param name="testo" select="$it/quanto_quando"/></xsl:call-template></xsl:with-param>
		</xsl:call-template>
		<xsl:call-template name="banda">
			<xsl:with-param name="sinistra" select="299"/><xsl:with-param name="alto" select="$yb"/><xsl:with-param name="larghezza" select="296"/><xsl:with-param name="corpo" select="8"/>
			<xsl:with-param name="titolo"><xsl:call-template name="maiuscolo"><xsl:with-param name="testo" select="$de/come"/></xsl:call-template> · <xsl:call-template name="maiuscolo"><xsl:with-param name="testo" select="$it/come"/></xsl:call-template></xsl:with-param>
		</xsl:call-template>
		<xsl:call-template name="colonna-importo">
			<xsl:with-param name="sinistra" select="20"/><xsl:with-param name="alto" select="232 + $dy"/><xsl:with-param name="rata" select="$scontato"/>
			<xsl:with-param name="titolo-de" select="$de/cds_importo_scontato"/><xsl:with-param name="titolo-it" select="$it/cds_importo_scontato"/>
		</xsl:call-template>
		<xsl:call-template name="colonna-importo">
			<xsl:with-param name="sinistra" select="157"/><xsl:with-param name="alto" select="232 + $dy"/><xsl:with-param name="rata" select="$ridotto"/>
			<xsl:with-param name="titolo-de" select="$de/cds_importo_ridotto"/><xsl:with-param name="titolo-it" select="$it/cds_importo_ridotto"/>
		</xsl:call-template>
		<xsl:call-template name="sezione-testo">
			<xsl:with-param name="alto" select="$y-calc"/><xsl:with-param name="icona" select="'calendario.svg'"/>
			<xsl:with-param name="titolo-de" select="$de/cds_calcolo_scadenze_titolo"/><xsl:with-param name="testo-de" select="$de/cds_calcolo_scadenze"/><xsl:with-param name="righe-de" select="number($n-calc-de)"/>
			<xsl:with-param name="titolo-it" select="$it/cds_calcolo_scadenze_titolo"/><xsl:with-param name="testo-it" select="$it/cds_calcolo_scadenze"/><xsl:with-param name="righe-it" select="number($n-calc-it)"/>
		</xsl:call-template>
		<xsl:call-template name="sezione-testo">
			<xsl:with-param name="alto" select="$y-giac"/><xsl:with-param name="icona" select="'nota.svg'"/>
			<xsl:with-param name="titolo-de" select="$de/cds_giacenza_titolo"/><xsl:with-param name="testo-de" select="$de/cds_giacenza"/><xsl:with-param name="righe-de" select="number($n-giac-de)"/>
			<xsl:with-param name="titolo-it" select="$it/cds_giacenza_titolo"/><xsl:with-param name="testo-it" select="$it/cds_giacenza"/><xsl:with-param name="righe-it" select="number($n-giac-it)"/>
		</xsl:call-template>

		<!-- dove pagare -->
		<xsl:call-template name="riquadro">
			<xsl:with-param name="sinistra" select="306"/><xsl:with-param name="alto" select="232 + $dy"/><xsl:with-param name="larghezza" select="225"/><xsl:with-param name="altezza" select="11"/>
			<xsl:with-param name="font" select="'TitilliumWeb-Bold'"/><xsl:with-param name="corpo" select="9"/>
			<xsl:with-param name="testo"><xsl:call-template name="maiuscolo"><xsl:with-param name="testo" select="$de/paga_app"/></xsl:call-template></xsl:with-param>
		</xsl:call-template>
		<xsl:call-template name="riquadro">
			<xsl:with-param name="sinistra" select="306"/><xsl:with-param name="alto" select="244 + $dy"/><xsl:with-param name="larghezza" select="225"/><xsl:with-param name="altezza" select="40"/>
			<xsl:with-param name="maxRighe" select="4"/>
			<xsl:with-param name="testo" select="$de/paga_app2"/>
		</xsl:call-template>
		<xsl:call-template name="riquadro">
			<xsl:with-param name="sinistra" select="306"/><xsl:with-param name="alto" select="278 + $dy"/><xsl:with-param name="larghezza" select="225"/><xsl:with-param name="altezza" select="40"/>
			<xsl:with-param name="maxRighe" select="4"/>
			<xsl:with-param name="testo" select="$it/paga_app2"/>
		</xsl:call-template>
		<xsl:call-template name="riquadro">
			<xsl:with-param name="sinistra" select="306"/><xsl:with-param name="alto" select="322 + $dy"/><xsl:with-param name="larghezza" select="225"/><xsl:with-param name="altezza" select="11"/>
			<xsl:with-param name="font" select="'TitilliumWeb-Bold'"/><xsl:with-param name="corpo" select="9"/>
			<xsl:with-param name="testo"><xsl:call-template name="maiuscolo"><xsl:with-param name="testo" select="$de/paga_territorio"/></xsl:call-template> · <xsl:call-template name="maiuscolo"><xsl:with-param name="testo" select="$it/paga_territorio"/></xsl:call-template></xsl:with-param>
		</xsl:call-template>
		<xsl:call-template name="riquadro">
			<xsl:with-param name="sinistra" select="306"/><xsl:with-param name="alto" select="334 + $dy"/><xsl:with-param name="larghezza" select="225"/><xsl:with-param name="altezza" select="40"/>
			<xsl:with-param name="maxRighe" select="4"/>
			<xsl:with-param name="testo" select="$de/paga_territorio2"/>
		</xsl:call-template>
		<xsl:call-template name="riquadro">
			<xsl:with-param name="sinistra" select="306"/><xsl:with-param name="alto" select="370 + $dy"/><xsl:with-param name="larghezza" select="225"/><xsl:with-param name="altezza" select="50"/>
			<xsl:with-param name="maxRighe" select="5"/>
			<xsl:with-param name="testo" select="$it/paga_territorio2"/>
		</xsl:call-template>
		<fo:block-container absolute-position="absolute" left="540pt" top="{236 + $dy}pt" width="35pt" height="35pt">
			<fo:block font-size="0pt" line-height="0pt"><fo:external-graphic content-width="35pt" content-height="35pt" scaling="non-uniform" src="url(classpath:/fop/icone/canali-digitali.svg)"/></fo:block>
		</fo:block-container>
		<fo:block-container absolute-position="absolute" left="540pt" top="{322 + $dy}pt" width="35pt" height="35pt">
			<fo:block font-size="0pt" line-height="0pt"><fo:external-graphic content-width="35pt" content-height="35pt" scaling="non-uniform" src="url(classpath:/fop/icone/canali-fisici.svg)"/></fo:block>
		</fo:block-container>

		<!-- l'importo puo' variare, e va scelto quello giusto -->
		<fo:block-container absolute-position="absolute" left="306pt" top="{428 + $dy}pt" width="11pt" height="11pt">
			<fo:block font-size="0pt" line-height="0pt"><fo:external-graphic content-width="11pt" content-height="11pt" scaling="uniform" src="url(classpath:/fop/icone/nota.svg)"/></fo:block>
		</fo:block-container>
		<xsl:call-template name="riquadro">
			<xsl:with-param name="sinistra" select="329"/><xsl:with-param name="alto" select="427 + $dy"/><xsl:with-param name="larghezza" select="246"/><xsl:with-param name="altezza" select="32"/>
			<xsl:with-param name="maxRighe" select="3"/>
			<xsl:with-param name="testo" select="$de/cds_nota_importo"/>
		</xsl:call-template>
		<xsl:call-template name="riquadro">
			<xsl:with-param name="sinistra" select="329"/><xsl:with-param name="alto" select="461 + $dy"/><xsl:with-param name="larghezza" select="246"/><xsl:with-param name="altezza" select="32"/>
			<xsl:with-param name="maxRighe" select="3"/>
			<xsl:with-param name="testo" select="$it/cds_nota_importo"/>
		</xsl:call-template>
		<xsl:call-template name="riquadro">
			<xsl:with-param name="sinistra" select="20"/><xsl:with-param name="alto" select="$y-scegli"/><xsl:with-param name="larghezza" select="555"/><xsl:with-param name="altezza" select="12"/>
			<xsl:with-param name="allineamento" select="'center'"/>
			<xsl:with-param name="testo"><xsl:value-of select="$de/cds_scegli_importo"/> · <xsl:value-of select="$it/cds_scegli_importo"/></xsl:with-param>
		</xsl:call-template>

		<!-- le due bande di pagamento, scontato e ridotto -->
		<xsl:call-template name="banda-pagamento">
			<xsl:with-param name="alto" select="$y-scegli + 16"/><xsl:with-param name="rata" select="$scontato"/>
			<xsl:with-param name="titolo-de" select="$de/cds_importo_scontato"/><xsl:with-param name="titolo-it" select="$it/cds_importo_scontato"/>
		</xsl:call-template>
		<xsl:call-template name="banda-pagamento">
			<xsl:with-param name="alto" select="$y-scegli + 16 + 166"/><xsl:with-param name="rata" select="$ridotto"/>
			<xsl:with-param name="titolo-de" select="$de/cds_importo_ridotto"/><xsl:with-param name="titolo-it" select="$it/cds_importo_ridotto"/>
		</xsl:call-template>
	</xsl:template>

</xsl:stylesheet>
