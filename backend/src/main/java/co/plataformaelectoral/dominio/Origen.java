package co.plataformaelectoral.dominio;

/** Por dónde entró un apoyo. */
public enum Origen {
    /** Una persona lo escribió en la plataforma. */
    DIGITACION(true),
    /** Venía como texto en un Word, un Excel o un PDF: leerlo es copiarlo. */
    ARCHIVO(true),
    /** Lo leyó un OCR, que puede equivocarse estando seguro. */
    FOTO(false),
    /** Lo entendió un reconocedor de voz, que también adivina. */
    VOZ(false);

    private final boolean lecturaExacta;

    Origen(boolean lecturaExacta) {
        this.lecturaExacta = lecturaExacta;
    }

    public boolean esLecturaExacta() {
        return lecturaExacta;
    }
}
