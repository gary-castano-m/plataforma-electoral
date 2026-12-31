package co.plataformaelectoral.dominio;

/**
 * Cuándo conviene reevaluar a un líder. Los dos números se cambian en application.yaml.
 *
 * @param minima            de 0 a 100; por debajo de esta calidad se propone reevaluarlo
 * @param minimoConsultados con menos registros consultados en la Registraduría no se juzga a nadie
 */
public record UmbralCalidad(double minima, int minimoConsultados) {

    public UmbralCalidad {
        if (minima < 0 || minima > 100 || minimoConsultados < 1) {
            throw new IllegalArgumentException("La calidad mínima va de 0 a 100 y el mínimo de consultados es al menos 1.");
        }
    }
}
