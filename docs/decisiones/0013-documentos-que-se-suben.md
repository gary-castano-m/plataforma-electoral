# 0013. Cómo se guardan los documentos que se suben

- Fecha: 2026-12-27
- Estado: propuesta (se aprueba al unir su pull request)

## Contexto

La [decisión 0005](0005-carga-de-documentos.md) dice que los documentos entran por la web, eligiendo campaña y líder. Falta fijar qué se guarda de cada uno, dónde queda el archivo y qué pasa con los que llegan dos veces.

## Decisión

- **La ficha va en la base de datos y el archivo en un almacén aparte.** La ficha dice de quién es, cuándo se entregó, cómo se llama y cuánto pesa. El almacén es un puerto: en desarrollo es una carpeta y en la nube será Cloud Storage, sin cambiar el resto.
- **Cada archivo tiene una huella** (SHA-256), que sale de su contenido. Dos archivos iguales tienen la misma aunque cambien de nombre. Si el mismo líder entrega otra vez el mismo archivo, queda anotado como repetido y no se lee de nuevo. Si lo entrega otro líder, sí se lee.
- **Se guarda la fecha de entrega, no solo la de subida,** porque decide a quién le cuenta una persona repetida ([decisión 0012](0012-explicar-lo-que-no-cuenta.md)).
- **Lo que se sube por error se retira, no se borra.** Hay que escribir el motivo.
- **Se revisa que el archivo sea lo que dice ser,** mirando sus primeros bytes y no solo la extensión.
- **Máximo 30 MB por archivo,** porque Cloud Run no recibe peticiones de más de 32 MiB por HTTP/1.

## Consecuencias

- La huella reconoce copias exactas. Otra foto de la misma hoja es otro archivo: esa se reconoce después de leerla, por sus personas ([decisión 0009](0009-hojas-y-registros-repetidos.md)).
- Subir un documento todavía no saca sus registros. La lectura y su paso a la base de datos son el siguiente paso.
- El archivo de un documento retirado sigue guardado. Hay que definir cuándo se borran de verdad, para cumplir con la protección de datos personales.
- La carpeta de desarrollo no tiene copia de seguridad ni cifrado: solo sirve para archivos inventados.
