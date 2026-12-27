package co.plataformaelectoral.aplicacion;

/** "¿Es el mismo?" La respuesta la da una persona: que se llamen igual no alcanza para unirlos. */
public record PosibleMismoLider(Parecido motivo, LiderEnCampana uno, LiderEnCampana otro) {

    public String pregunta() {
        String unNombre = uno.lider().nombre();
        String otroNombre = otro.lider().nombre();
        return "¿" + unNombre + " (\"" + uno.campana() + "\") y " + otroNombre + " (\"" + otro.campana()
                + "\") son la misma persona? " + motivo.explicacion(unNombre, otroNombre);
    }
}
