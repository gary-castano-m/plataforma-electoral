package co.plataformaelectoral.infraestructura.pdf;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

import org.openpdf.text.Chunk;
import org.openpdf.text.Document;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.BaseFont;
import org.openpdf.text.pdf.ColumnText;
import org.openpdf.text.pdf.PdfContentByte;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfPageEventHelper;
import org.openpdf.text.pdf.PdfTemplate;
import org.openpdf.text.pdf.PdfWriter;
import org.springframework.stereotype.Component;

import co.plataformaelectoral.aplicacion.Calidad;
import co.plataformaelectoral.aplicacion.Explicacion;
import co.plataformaelectoral.aplicacion.MotivoResta;
import co.plataformaelectoral.aplicacion.Reporte;
import co.plataformaelectoral.aplicacion.ReporteDeLider;
import co.plataformaelectoral.aplicacion.Situacion;
import co.plataformaelectoral.aplicacion.Totales;
import co.plataformaelectoral.aplicacion.puertos.Imprenta;
import co.plataformaelectoral.dominio.Aval;
import co.plataformaelectoral.dominio.Campana;
import co.plataformaelectoral.dominio.Procedencia;

/**
 * Dibuja el reporte en hojas carta. La letra es Helvetica, que todo lector de PDF ya trae: tiene las tildes y la ñ, y el
 * archivo queda liviano para mandarlo por el celular.
 */
@Component
class ReportePdf implements Imprenta {

    private static final Locale COLOMBIA = Locale.of("es", "CO");
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", COLOMBIA);
    private static final DateTimeFormatter DIA_Y_HORA = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy, h:mm a", COLOMBIA);

    private static final DateTimeFormatter DIA_CORTO = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private static final Color TINTA = new Color(0x1B2430);
    private static final Color SUAVE = new Color(0x55606E);
    private static final Color LINEA = new Color(0xDCE1E7);
    private static final Color FONDO = new Color(0xF3F5F8);
    private static final Color NEUTRO = new Color(0x1F4E79);

    // Los mismos de web/lib/comun/situaciones.dart: quien mira la pantalla y el papel debe reconocerlos.
    private static final Color VALIDADO = new Color(0x12A150);
    private static final Color SIN_VALIDAR = new Color(0x7D8794);
    private static final Color REPETIDO_PRIMERO = new Color(0xE0A100);

    private static final float MARGEN = 48;

    /** En el resumen no caben cientos de renglones de motivos; completos van en el detalle de cada líder. */
    private static final int MOTIVOS_EN_EL_RESUMEN = 6;

    @Override
    public byte[] imprimir(Reporte reporte) {
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        Document hoja = new Document(PageSize.LETTER, MARGEN, MARGEN, 40, 54);
        PdfWriter escritor = PdfWriter.getInstance(hoja, salida);
        // La que abre cualquier lector, también los viejos.
        escritor.setPdfVersion(PdfWriter.VERSION_1_7);
        escritor.setPageEvent(new PieDePagina(limpio(reporte.campana().nombre())));
        hoja.addTitle("Reporte de apoyos - " + limpio(reporte.campana().nombre()));
        hoja.open();
        hoja.add(encabezado(reporte));
        if (reporte.totales().entregados() == 0) {
            hoja.add(parrafo("Todavía no hay registros entregados.", 11, TINTA, 20));
        } else {
            cuenta(hoja, reporte.totales(), reporte.calidad(), reporte.explicacion(), reporte.provisionalHasta());
        }
        archivosRepetidos(hoja, reporte.explicacion(), MOTIVOS_EN_EL_RESUMEN);
        if (reporte.renglones().size() > 1) {
            // Que el título no se quede solo al final de una hoja.
            if (escritor.getVerticalPosition(true) - hoja.bottom() < 120) {
                hoja.newPage();
            }
            hoja.add(titulo("Por líder"));
            hoja.add(porLider(reporte));
            hoja.add(parrafo("Calidad: qué parte de sus registros está bien, voten donde voten. Aprovechamiento: de los que "
                    + "están bien, cuántos votan donde esta campaña los necesita. Quien trae gente de varias zonas puede tener "
                    + "calidad alta y aprovechamiento bajo: sus registros están bien, pero votan en otra parte."
                    + (reporte.renglones().stream().anyMatch(r -> r.calidad().esEstimada())
                            ? " Con *, es una estimación hasta consultar los que faltan." : ""), 9, SUAVE, 8));
            // Con una sola persona, la cuenta de arriba ya es la suya.
            detalles(hoja, reporte);
        }
        hoja.close();
        return salida.toByteArray();
    }

    @Override
    public byte[] imprimir(ReporteDeLider reporte) {
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        Document hoja = new Document(PageSize.LETTER, MARGEN, MARGEN, 40, 54);
        PdfWriter escritor = PdfWriter.getInstance(hoja, salida);
        escritor.setPdfVersion(PdfWriter.VERSION_1_7);
        // En cada hoja, porque se pueden separar.
        escritor.setPageEvent(new PieDePagina(limpio(reporte.lider()) + ". Lleva nombres y cédulas: no lo publiques ni lo reenvíes."));
        hoja.addTitle("Detalle de " + limpio(reporte.lider()));
        hoja.open();
        hoja.add(encabezado(reporte.campana(), "Resultado de cada registro", reporte.lider(), List.of(
                reporte.campana().nombre(),
                "Solo lo que entregó directamente. Datos del " + reporte.generado().format(DIA_Y_HORA))));
        hoja.add(parrafo("Este papel lleva nombres y cédulas de otras personas. Úsalo solo para revisar con "
                + reporte.lider() + " lo que entregó.", 9.5f, TINTA, 10));
        if (reporte.totales().entregados() == 0) {
            hoja.add(parrafo("Todavía no hay registros entregados.", 11, TINTA, 20));
        } else {
            cuenta(hoja, reporte.totales(), reporte.calidad(), reporte.explicacion(), reporte.provisionalHasta());
        }
        archivosRepetidos(hoja, reporte.explicacion(), Integer.MAX_VALUE);
        for (ReporteDeLider.Seccion seccion : reporte.secciones()) {
            // Que el título no se quede solo al final de una hoja.
            if (escritor.getVerticalPosition(true) - hoja.bottom() < 130) {
                hoja.newPage();
            }
            hoja.add(registros(seccion));
        }
        hoja.close();
        return salida.toByteArray();
    }

    private static PdfPTable registros(ReporteDeLider.Seccion seccion) {
        PdfPTable tabla = tabla(5, 5, 14, 24, 35, 22);
        tabla.setSpacingBefore(20);
        PdfPCell titulo = motivo(color(seccion.situacion()), nombre(seccion.situacion()) + " ("
                + cifra(seccion.registros().size()) + ")", siCuentan(seccion.situacion()), List.of());
        titulo.setColspan(5);
        titulo.setPaddingBottom(6);
        tabla.addCell(titulo);
        for (String columna : List.of("N.º", "Cédula", "Nombre", "Resultado", "Dónde está")) {
            PdfPCell celda = celda(new Phrase(11, columna, letra(9, Font.BOLD, SUAVE)));
            linea(celda, TINTA);
            tabla.addCell(celda);
        }
        // Si la tabla pasa a otra hoja, se repite de qué resultado son.
        tabla.setHeaderRows(2);
        int numero = 1;
        for (ReporteDeLider.Registro r : seccion.registros()) {
            for (String texto : List.of(cifra(numero++), r.cedula(), r.nombre(), r.resultado(), lugar(r.lugar()))) {
                PdfPCell celda = celda(new Phrase(11.5f, limpio(texto), letra(9, Font.NORMAL, TINTA)));
                celda.setPaddingBottom(6);
                linea(celda, LINEA);
                tabla.addCell(celda);
            }
        }
        return tabla;
    }

    private static String lugar(Procedencia p) {
        return p.entregadoEl().format(DIA_CORTO)
                + (p.archivo() == null ? "" : ", " + p.archivo())
                + (p.hoja() == null ? "" : ", hoja " + p.hoja())
                + (p.renglon() == null ? "" : ", renglón " + p.renglon());
    }

    private static String siCuentan(Situacion situacion) {
        return switch (situacion) {
            case VALIDADO, SIN_VALIDAR, REPETIDO_PRIMERO -> "Cuentan.";
            case FUERA_DEL_TERRITORIO -> "No cuentan en esta campaña, pero están bien: no bajan la calidad.";
            default -> "No cuentan.";
        };
    }

    private static PdfPTable encabezado(Reporte reporte) {
        Campana campana = reporte.campana();
        return encabezado(campana, "Reporte de apoyos", campana.nombre(), Stream.of(
                        campana.territorio() == null ? null : "Aspira " + aspira(campana),
                        campana.aval() == null ? null : aval(campana.aval()),
                        reporte.alcance() + ". Datos del " + reporte.generado().format(DIA_Y_HORA))
                .filter(linea -> linea != null)
                .toList());
    }

    private static PdfPTable encabezado(Campana campana, String que, String deQuien, List<String> lineas) {
        Color fondo = colorDe(campana);
        Color encima = encimaDe(fondo);
        PdfPCell celda = celda(new Phrase());
        celda.setBackgroundColor(fondo);
        celda.setPadding(16);
        celda.addElement(new Paragraph(16, que, letra(11, Font.NORMAL, encima)));
        celda.addElement(new Paragraph(25, limpio(deQuien), letra(19, Font.BOLD, encima)));
        lineas.forEach(linea -> celda.addElement(new Paragraph(14, limpio(linea), letra(10, Font.NORMAL, encima))));
        PdfPTable tabla = tabla(1);
        tabla.addCell(celda);
        return tabla;
    }

    private static String aspira(Campana campana) {
        String cargo = campana.territorio().enPalabras();
        return cargo.startsWith("de ") ? "a ser " + cargo.substring(3) : cargo;
    }

    private static String aval(Aval aval) {
        return switch (aval.tipo()) {
            case PARTIDO -> aval.partido().nombre();
            case COALICION -> "Coalición " + aval.agrupacion();
            case FIRMAS -> aval.agrupacion() + ", por firmas";
        };
    }

    private static void cuenta(
            Document hoja, Totales t, Calidad calidad, Explicacion explicacion, LocalDate provisionalHasta) {
        Paragraph grande = new Paragraph(42);
        grande.add(new Chunk(cifra(t.cuentan()), letra(34, Font.BOLD, TINTA)));
        grande.add(new Chunk(
                "   " + (t.cuentan() == 1 ? "cuenta" : "cuentan") + " de " + cifra(t.entregados())
                        + (t.entregados() == 1 ? " entregado" : " entregados") + " (" + porcentaje(t, t.cuentan()) + ")",
                letra(13, Font.BOLD, TINTA)));
        grande.setSpacingBefore(4);
        grande.setSpacingAfter(12);
        hoja.add(grande);
        hoja.add(barra(t, explicacion));
        if (provisionalHasta != null) {
            hoja.add(parrafo("El total puede cambiar: hasta el " + provisionalHasta.minusDays(1).format(DIA)
                    + ", lo que responde la Registraduría es provisional, porque la gente todavía puede cambiar de puesto.",
                    9, SUAVE, 8));
        }

        hoja.add(medidas(calidad));

        PdfPTable tabla = tabla(3, 72, 14, 14);
        tabla.setSpacingBefore(10);
        total(tabla, "Entregados", t.entregados(), t);
        for (Explicacion.Resta resta : explicacion.restas()) {
            parte(tabla, color(resta.motivo()), nombre(resta.motivo()), resta.explicacion(),
                    cortar(resta.detalle(), MOTIVOS_EN_EL_RESUMEN), -resta.cantidad(), t);
        }
        total(tabla, "Cuentan", t.cuentan(), t);
        if (t.validados() > 0) {
            parte(tabla, VALIDADO, "Validados",
                    "No se repiten y la Registraduría confirma que votan en el territorio de la campaña.",
                    List.of(), t.validados(), t);
        }
        if (t.sinValidar() > 0) {
            parte(tabla, SIN_VALIDAR, "Sin validar",
                    "No están en ningún otro listado. Falta consultarlos en la Registraduría.",
                    List.of(), t.sinValidar(), t);
        }
        if (t.repetidosPrimero() > 0) {
            parte(tabla, REPETIDO_PRIMERO, "Repetidos, llegaron primero",
                    "Otro líder también los entregó, pero después.", List.of(), t.repetidosPrimero(), t);
        }
        hoja.add(tabla);
    }

    /** El porcentaje que cuenta mezcla si los registros están bien con dónde vota la gente. Aquí van aparte. */
    private static PdfPTable medidas(Calidad calidad) {
        PdfPTable tabla = tabla(2, 50, 50);
        tabla.setSpacingBefore(14);
        tabla.addCell(medida(calidad.esEstimada() ? "Calidad (estimada)" : "Calidad",
                "¿Los registros están bien, voten donde voten?", calidad.porcentaje(), calidad.explicacion()));
        tabla.addCell(medida("Aprovechamiento", "¿Cuántos de los que están bien votan donde esta campaña los necesita?",
                calidad.aprovechamiento(), calidad.explicacionDelAprovechamiento()));
        return tabla;
    }

    private static PdfPCell medida(String nombre, String pregunta, Double porcentaje, String explicacion) {
        PdfPCell celda = celda(new Phrase());
        celda.setBackgroundColor(FONDO);
        celda.setBorder(Rectangle.BOX);
        celda.setBorderColor(Color.WHITE);
        celda.setBorderWidth(3);
        celda.setPadding(10);
        celda.addElement(new Paragraph(13, nombre, letra(11, Font.BOLD, TINTA)));
        celda.addElement(new Paragraph(12, pregunta, letra(9, Font.NORMAL, SUAVE)));
        celda.addElement(new Paragraph(24, porcentaje == null ? "Aún no se sabe" : Calidad.enPorcentaje(porcentaje),
                letra(porcentaje == null ? 13 : 18, Font.BOLD, TINTA)));
        celda.addElement(new Paragraph(13, explicacion, letra(9, Font.NORMAL, SUAVE)));
        return celda;
    }

    /** Todo lo entregado, partido por situación: el ancho de cada tramo es su parte del total. */
    private static PdfPTable barra(Totales t, Explicacion explicacion) {
        record Tramo(Color color, long cantidad) {
        }
        List<Tramo> tramos = Stream.concat(
                        Stream.of(new Tramo(VALIDADO, t.validados()), new Tramo(SIN_VALIDAR, t.sinValidar()),
                                new Tramo(REPETIDO_PRIMERO, t.repetidosPrimero())),
                        explicacion.restas().stream().map(r -> new Tramo(color(r.motivo()), r.cantidad())))
                .filter(tramo -> tramo.cantidad() > 0)
                .toList();
        float[] anchos = new float[tramos.size()];
        for (int i = 0; i < anchos.length; i++) {
            anchos[i] = tramos.get(i).cantidad();
        }
        PdfPTable tabla = tabla(anchos.length, anchos);
        for (Tramo tramo : tramos) {
            PdfPCell celda = celda(new Phrase());
            celda.setFixedHeight(14);
            celda.setBackgroundColor(tramo.color());
            tabla.addCell(celda);
        }
        return tabla;
    }

    private static PdfPTable porLider(Reporte reporte) {
        PdfPTable tabla = tabla(8, 28, 10, 11, 10.5f, 9.5f, 10, 11, 10);
        for (String columna : List.of("Líder o sublíder", "Entregó", "No cuentan", "Cuentan", "%", "Calidad", "Aprove-\nchamiento",
                "Cuentan\ncon su\ngente")) {
            PdfPCell celda = celda(new Phrase(11, limpio(columna), letra(8.5f, Font.BOLD, SUAVE)));
            celda.setHorizontalAlignment(columna.startsWith("Líder") ? Element.ALIGN_LEFT : Element.ALIGN_RIGHT);
            celda.setVerticalAlignment(Element.ALIGN_BOTTOM);
            celda.setPaddingBottom(6);
            linea(celda, TINTA);
            tabla.addCell(celda);
        }
        // Si la tabla pasa a otra hoja, los títulos de las columnas van con ella.
        tabla.setHeaderRows(1);
        for (Reporte.Renglon r : reporte.renglones()) {
            Totales t = r.esGrupo() ? r.conSuGente() : r.propio();
            renglon(tabla, r.nivel(), r.nombre(), r.esGrupo() ? "Grupo" : null, t, r.calidad(),
                    r.esGrupo() || r.conSuGente() == null ? "" : cifra(r.conSuGente().cuentan()), r.esGrupo());
        }
        renglon(tabla, 0, "Total", null, reporte.totales(), reporte.calidad(), "", true);
        return tabla;
    }

    private static void renglon(
            PdfPTable tabla, int nivel, String nombre, String nota, Totales t, Calidad calidad, String conSuGente,
            boolean resaltado) {
        int estilo = resaltado ? Font.BOLD : Font.NORMAL;
        Phrase quien = new Phrase(13, limpio(nombre), letra(10, estilo, TINTA));
        if (nota != null) {
            quien.add(new Chunk("  " + nota, letra(8.5f, Font.NORMAL, SUAVE)));
        }
        PdfPCell primera = celda(quien);
        // Los niveles no tienen límite, pero la hoja sí: desde el sexto se quedan en el mismo margen.
        primera.setPaddingLeft(4 + 13f * Math.min(nivel, 6));
        List<PdfPCell> celdas = Stream.concat(Stream.of(primera),
                Stream.of(cifra(t.entregados()), cifra(t.entregados() - t.cuentan()), cifra(t.cuentan()),
                                t.entregados() == 0 ? "" : porcentaje(t, t.cuentan()),
                                enCorto(calidad.porcentaje()) + (calidad.esEstimada() ? "*" : ""),
                                enCorto(calidad.aprovechamiento()), conSuGente)
                        .map(texto -> aLaDerecha(texto, letra(10, estilo, TINTA)))).toList();
        for (PdfPCell celda : celdas) {
            celda.setPaddingTop(5);
            celda.setPaddingBottom(6);
            if (resaltado) {
                celda.setBackgroundColor(FONDO);
            }
            linea(celda, LINEA);
            tabla.addCell(celda);
        }
    }

    private static String enCorto(Double porcentaje) {
        return porcentaje == null ? "–" : Calidad.enPorcentaje(porcentaje);
    }

    private static void detalles(Document hoja, Reporte reporte) {
        if (reporte.detalles().isEmpty()) {
            return;
        }
        // Va dentro de la primera tabla para que no se quede solo al final de una hoja.
        PdfPCell inicio = celda(new Phrase());
        inicio.setColspan(2);
        inicio.setPadding(0);
        inicio.setPaddingBottom(12);
        inicio.addElement(titulo("Por qué se le restó a cada uno"));
        inicio.addElement(parrafo(
                "Solo lo que cada quien entregó directamente. Quien no aparece aquí no tuvo restas.", 9.5f, SUAVE, 0));
        for (Reporte.Detalle detalle : reporte.detalles()) {
            Explicacion e = detalle.explicacion();
            boolean primero = detalle == reporte.detalles().getFirst();
            PdfPTable tabla = tabla(2, 88, 12);
            if (primero) {
                tabla.addCell(inicio);
            }
            tabla.setSpacingBefore(12);
            // Si cabe entero en una hoja, no se parte.
            tabla.setKeepTogether(true);
            PdfPCell nombre = celda(new Phrase(14, limpio(detalle.lider()), letra(11, Font.BOLD, TINTA)));
            PdfPCell cuenta = celda(new Phrase(13, "Entregó " + cifra(e.entregados()) + " y "
                    + (e.cuentan() == 1 ? "cuenta " : "cuentan ") + cifra(e.cuentan()) + ".", letra(10, Font.NORMAL, TINTA)));
            for (PdfPCell celda : List.of(nombre, cuenta)) {
                celda.setColspan(2);
                tabla.addCell(celda);
            }
            cuenta.setPaddingBottom(4);
            // Y si no cabe, la otra hoja repite de quién es.
            tabla.setHeaderRows(primero ? 0 : 2);
            for (Explicacion.Resta resta : e.restas()) {
                tabla.addCell(motivo(color(resta.motivo()), nombre(resta.motivo()), resta.explicacion(), resta.detalle()));
                tabla.addCell(aLaDerecha("–" + cifra(resta.cantidad()), letra(10, Font.BOLD, TINTA)));
            }
            for (String archivo : e.archivosRepetidos()) {
                PdfPCell celda = celda(new Phrase(12, limpio(archivo), letra(9, Font.NORMAL, SUAVE)));
                celda.setColspan(2);
                celda.setPaddingLeft(18);
                tabla.addCell(celda);
            }
            hoja.add(tabla);
        }
    }

    private static void archivosRepetidos(Document hoja, Explicacion explicacion, int cuantos) {
        if (explicacion.archivosRepetidos().isEmpty()) {
            return;
        }
        hoja.add(parrafo("Archivos que no se leyeron otra vez. Lo que traían no está sumado en los entregados.",
                10, TINTA, 12));
        cortar(explicacion.archivosRepetidos(), cuantos).forEach(archivo -> hoja.add(parrafo(archivo, 9, SUAVE, 2)));
    }

    private static List<String> cortar(List<String> lineas, int cuantas) {
        return lineas.size() <= cuantas ? lineas : Stream.concat(
                lineas.stream().limit(cuantas), Stream.of("Y " + cifra(lineas.size() - cuantas) + " más.")).toList();
    }

    private static void total(PdfPTable tabla, String nombre, long cantidad, Totales t) {
        for (PdfPCell celda : List.of(
                celda(new Phrase(14, nombre, letra(11.5f, Font.BOLD, TINTA))),
                aLaDerecha(cifra(cantidad), letra(11.5f, Font.BOLD, TINTA)),
                aLaDerecha(porcentaje(t, cantidad), letra(9.5f, Font.NORMAL, SUAVE)))) {
            celda.setPaddingTop(10);
            celda.setPaddingBottom(6);
            linea(celda, LINEA);
            tabla.addCell(celda);
        }
    }

    private static void parte(
            PdfPTable tabla, Color color, String nombre, String explicacion, List<String> detalle, long cantidad, Totales t) {
        tabla.addCell(motivo(color, nombre, explicacion, detalle));
        tabla.addCell(aLaDerecha((cantidad < 0 ? "–" : "") + cifra(Math.abs(cantidad)), letra(10, Font.BOLD, TINTA)));
        tabla.addCell(aLaDerecha(porcentaje(t, Math.abs(cantidad)), letra(9.5f, Font.NORMAL, SUAVE)));
    }

    /** El cuadrito de color, el nombre del motivo, su explicación y, debajo, un renglón por cada detalle. */
    private static PdfPCell motivo(Color color, String nombre, String explicacion, List<String> detalle) {
        PdfPCell celda = celda(new Phrase());
        celda.setPaddingLeft(18);
        // El párrafo va sin letra propia: si fuera negrilla, se la pasaría a la explicación.
        Paragraph primero = new Paragraph(13);
        primero.add(new Chunk(limpio(nombre) + ". ", letra(10, Font.BOLD, TINTA)));
        primero.add(new Chunk(limpio(explicacion), letra(9.5f, Font.NORMAL, SUAVE)));
        celda.addElement(primero);
        detalle.forEach(linea -> celda.addElement(new Paragraph(12, limpio(linea), letra(9, Font.NORMAL, SUAVE))));
        celda.setCellEvent((c, lugar, capas) -> {
            PdfContentByte dibujo = capas[PdfPTable.BACKGROUNDCANVAS];
            dibujo.saveState();
            dibujo.setColorFill(color);
            dibujo.rectangle(lugar.getLeft() + 4, lugar.getTop() - 15, 8, 8);
            dibujo.fill();
            dibujo.restoreState();
        });
        return celda;
    }

    private static String nombre(MotivoResta motivo) {
        return switch (motivo) {
            case HOJA_REPETIDA -> "Hojas repetidas";
            case REGISTRO_REPETIDO -> "Duplicados del mismo líder";
            case OTRO_LIDER_LO_ENTREGO_ANTES -> "Repetidos, llegaron después";
            case POR_REVISAR -> "Por revisar";
            case CEDULA_MAL_ESCRITA -> "Cédula mal escrita";
            case FUERA_DEL_CENSO -> "Fuera del censo";
            case FUERA_DEL_TERRITORIO -> "Votan en otra parte";
            case DESCARTADO -> "Descartados";
        };
    }

    private static Color color(MotivoResta motivo) {
        return new Color(switch (motivo) {
            case HOJA_REPETIDA, REGISTRO_REPETIDO -> 0x5B6FB5;
            case OTRO_LIDER_LO_ENTREGO_ANTES -> 0xC8372D;
            case POR_REVISAR -> 0xB4BCC6;
            case CEDULA_MAL_ESCRITA -> 0xA0499A;
            case FUERA_DEL_CENSO -> 0x1C8FA8;
            case FUERA_DEL_TERRITORIO -> 0x9A6234;
            case DESCARTADO -> 0x3E4651;
        });
    }

    private static String nombre(Situacion situacion) {
        return switch (situacion) {
            case VALIDADO -> "Validados";
            case SIN_VALIDAR -> "Sin validar";
            case REPETIDO_PRIMERO -> "Repetidos, llegaron primero";
            case REPETIDO_DESPUES -> nombre(MotivoResta.OTRO_LIDER_LO_ENTREGO_ANTES);
            case DUPLICADO_PROPIO -> nombre(MotivoResta.REGISTRO_REPETIDO);
            case POR_REVISAR -> nombre(MotivoResta.POR_REVISAR);
            case MAL_ESCRITA -> nombre(MotivoResta.CEDULA_MAL_ESCRITA);
            case FUERA_DEL_CENSO -> nombre(MotivoResta.FUERA_DEL_CENSO);
            case FUERA_DEL_TERRITORIO -> nombre(MotivoResta.FUERA_DEL_TERRITORIO);
            case DESCARTADO -> nombre(MotivoResta.DESCARTADO);
        };
    }

    private static Color color(Situacion situacion) {
        return switch (situacion) {
            case VALIDADO -> VALIDADO;
            case SIN_VALIDAR -> SIN_VALIDAR;
            case REPETIDO_PRIMERO -> REPETIDO_PRIMERO;
            case REPETIDO_DESPUES -> color(MotivoResta.OTRO_LIDER_LO_ENTREGO_ANTES);
            case DUPLICADO_PROPIO -> color(MotivoResta.REGISTRO_REPETIDO);
            case POR_REVISAR -> color(MotivoResta.POR_REVISAR);
            case MAL_ESCRITA -> color(MotivoResta.CEDULA_MAL_ESCRITA);
            case FUERA_DEL_CENSO -> color(MotivoResta.FUERA_DEL_CENSO);
            case FUERA_DEL_TERRITORIO -> color(MotivoResta.FUERA_DEL_TERRITORIO);
            case DESCARTADO -> color(MotivoResta.DESCARTADO);
        };
    }

    private static Color colorDe(Campana campana) {
        String color = campana.color() != null ? campana.color()
                : campana.aval() != null && campana.aval().partido() != null ? campana.aval().partido().color() : null;
        return color == null ? NEUTRO : Color.decode(color);
    }

    /** Blanco o negro, el que se lea mejor sobre ese color. */
    private static Color encimaDe(Color fondo) {
        double luz = .2126 * lineal(fondo.getRed()) + .7152 * lineal(fondo.getGreen()) + .0722 * lineal(fondo.getBlue());
        return 1.05 / (luz + .05) >= 4.5 ? Color.WHITE : Color.BLACK;
    }

    private static double lineal(int canal) {
        double c = canal / 255.0;
        return c <= .04045 ? c / 12.92 : Math.pow((c + .055) / 1.055, 2.4);
    }

    private static PdfPTable tabla(int columnas, float... anchos) {
        PdfPTable tabla = new PdfPTable(columnas);
        tabla.setWidthPercentage(100);
        if (anchos.length > 0) {
            tabla.setWidths(anchos);
        }
        return tabla;
    }

    private static PdfPCell celda(Phrase texto) {
        PdfPCell celda = new PdfPCell(texto);
        celda.setBorder(Rectangle.NO_BORDER);
        celda.setPadding(4);
        return celda;
    }

    private static PdfPCell aLaDerecha(String texto, Font letra) {
        PdfPCell celda = celda(new Phrase(13, texto, letra));
        celda.setHorizontalAlignment(Element.ALIGN_RIGHT);
        return celda;
    }

    private static void linea(PdfPCell celda, Color color) {
        celda.setBorder(Rectangle.BOTTOM);
        celda.setBorderColor(color);
        celda.setBorderWidth(.6f);
    }

    private static Paragraph titulo(String texto) {
        Paragraph titulo = new Paragraph(18, texto, letra(14, Font.BOLD, TINTA));
        titulo.setSpacingBefore(22);
        titulo.setSpacingAfter(8);
        titulo.setKeepTogether(true);
        return titulo;
    }

    private static Paragraph parrafo(String texto, float tamano, Color color, float antes) {
        Paragraph parrafo = new Paragraph(tamano * 1.35f, limpio(texto), letra(tamano, Font.NORMAL, color));
        parrafo.setSpacingBefore(antes);
        return parrafo;
    }

    private static Font letra(float tamano, int estilo, Color color) {
        return new Font(Font.HELVETICA, tamano, estilo, color);
    }

    /** Un archivo que viene de un Mac puede traer la tilde como una letra aparte, y así se perdería al dibujarla. */
    private static String limpio(String texto) {
        return Normalizer.normalize(texto, Normalizer.Form.NFC);
    }

    private static String cifra(long numero) {
        return String.format(COLOMBIA, "%,d", numero);
    }

    private static String porcentaje(Totales t, long cantidad) {
        return String.format(COLOMBIA, "%.1f %%", t.porcentaje(cantidad));
    }

    /** De quién es y qué hoja es de cuántas: si se imprime y se desordena, se puede volver a armar. */
    private static class PieDePagina extends PdfPageEventHelper {

        private final String texto;
        private PdfTemplate cuantas;

        PieDePagina(String texto) {
            this.texto = texto;
        }

        @Override
        public void onOpenDocument(PdfWriter escritor, Document hoja) {
            cuantas = escritor.getDirectContent().createTemplate(30, 12);
        }

        @Override
        public void onEndPage(PdfWriter escritor, Document hoja) {
            Font letra = letra(8.5f, Font.NORMAL, SUAVE);
            PdfContentByte dibujo = escritor.getDirectContent();
            String numero = "Hoja " + escritor.getPageNumber() + " de ";
            float ancho = letra.getCalculatedBaseFont(false).getWidthPoint(numero, 8.5f);
            float derecha = hoja.right() - 14;
            ColumnText.showTextAligned(dibujo, Element.ALIGN_LEFT, new Phrase(texto, letra), hoja.left(), 30, 0);
            ColumnText.showTextAligned(dibujo, Element.ALIGN_LEFT, new Phrase(numero, letra), derecha - ancho, 30, 0);
            dibujo.addTemplate(cuantas, derecha, 30);
        }

        /** Solo al final se sabe cuántas hojas son. */
        @Override
        public void onCloseDocument(PdfWriter escritor, Document hoja) {
            BaseFont letra = letra(8.5f, Font.NORMAL, SUAVE).getCalculatedBaseFont(false);
            cuantas.beginText();
            cuantas.setFontAndSize(letra, 8.5f);
            cuantas.setColorFill(SUAVE);
            cuantas.showText(String.valueOf(escritor.getPageNumber() - 1));
            cuantas.endText();
        }
    }
}
