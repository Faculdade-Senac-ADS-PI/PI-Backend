package br.com.chamaserv.core;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

/** Formatação dos valores devolvidos pela API, igual à do Django REST Framework. */
public final class Fmt {

    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    private Fmt() {
    }

    /** Data e hora no fuso de São Paulo, ex.: 2026-12-03T10:00:00.123456-03:00. */
    public static String dataHora(Instant instante) {
        if (instante == null) {
            return null;
        }
        return instante.atZone(FUSO)
                .toOffsetDateTime()
                .truncatedTo(ChronoUnit.MICROS)
                .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
    }

    /** Data e hora em UTC com "Z", usada em alguns campos calculados (ex.: avaliação dentro de contratação). */
    public static String dataHoraUtc(Instant instante) {
        if (instante == null) {
            return null;
        }
        String texto = instante.atOffset(ZoneOffset.UTC)
                .truncatedTo(ChronoUnit.MILLIS)
                .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
        return texto.endsWith("+00:00") ? texto.substring(0, texto.length() - 6) + "Z" : texto;
    }

    public static String data(LocalDate data) {
        return data == null ? null : data.toString();
    }

    /** Decimal como texto com 2 casas, ex.: "80.00" (o DRF devolve DecimalField como string). */
    public static String decimal(BigDecimal valor) {
        return valor == null ? null : valor.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    /** Preço em reais, ex.: "R$ 2.500,00", ou "A combinar" quando não há preço. */
    public static String preco(BigDecimal valor) {
        if (valor == null) {
            return "A combinar";
        }
        DecimalFormat formato = new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.of("pt", "BR")));
        return "R$ " + formato.format(valor);
    }
}
