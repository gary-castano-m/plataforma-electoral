package co.plataformaelectoral.dominio;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Los archivos que el extractor sabe leer.
 *
 * <p>La extensión la puede cambiar cualquiera, así que además se miran los primeros bytes: cada formato empieza
 * siempre igual. Un programa renombrado como "lista.pdf" no pasa.
 */
public enum TipoDocumento {
    PDF("application/pdf", List.of("pdf"), "%PDF-"),
    JPEG("image/jpeg", List.of("jpg", "jpeg"), "\u00FF\u00D8\u00FF"),
    PNG("image/png", List.of("png"), "\u0089PNG\r\n\u001A\n"),
    WEBP("image/webp", List.of("webp"), "RIFF"),
    BMP("image/bmp", List.of("bmp"), "BM"),
    TIFF("image/tiff", List.of("tif", "tiff"), "II*\0", "MM\0*"),
    WORD("application/vnd.openxmlformats-officedocument.wordprocessingml.document", List.of("docx"), "PK\3\4"),
    EXCEL("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", List.of("xlsx"), "PK\3\4"),
    /** No tiene un comienzo fijo que se pueda comprobar. */
    TEXTO("text/plain", List.of("csv", "txt"), "");

    private final String mime;
    private final List<String> extensiones;
    private final List<byte[]> comienzos;

    TipoDocumento(String mime, List<String> extensiones, String... comienzos) {
        this.mime = mime;
        this.extensiones = extensiones;
        this.comienzos = Arrays.stream(comienzos).map(c -> c.getBytes(StandardCharsets.ISO_8859_1)).toList();
    }

    public static TipoDocumento de(String nombre, byte[] contenido) {
        String extension = nombre.substring(nombre.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        TipoDocumento tipo = Arrays.stream(values())
                .filter(t -> t.extensiones.contains(extension))
                .findFirst()
                .orElseThrow(() -> ReglaIncumplida.datoInvalido(
                        "Ese formato no se puede leer. Sirven PDF, fotos (JPG, PNG), Word (.docx), Excel (.xlsx) y texto (CSV, TXT)."));
        if (tipo.comienzos.stream().noneMatch(comienzo -> empiezaPor(contenido, comienzo))) {
            throw ReglaIncumplida.datoInvalido(
                    "El archivo dice ser ." + extension + ", pero por dentro no lo es. Ábrelo y guárdalo otra vez.");
        }
        return tipo;
    }

    public String mime() {
        return mime;
    }

    /** Un PDF cuenta como foto: casi siempre es una hoja escaneada, y desde aquí no se sabe si trae texto. */
    Origen origen() {
        return this == WORD || this == EXCEL || this == TEXTO ? Origen.ARCHIVO : Origen.FOTO;
    }

    /** Si el navegador lo puede mostrar sin descargarlo. */
    public boolean seVeEnElNavegador() {
        return this == PDF || this == JPEG || this == PNG || this == WEBP;
    }

    private static boolean empiezaPor(byte[] contenido, byte[] comienzo) {
        return contenido.length >= comienzo.length
                && Arrays.equals(contenido, 0, comienzo.length, comienzo, 0, comienzo.length);
    }
}
