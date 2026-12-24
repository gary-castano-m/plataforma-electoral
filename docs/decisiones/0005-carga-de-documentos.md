# 0005. Cómo entran los documentos al sistema

Fecha: 2026-12-24
Estado: aprobada (todavía no se construye)

## Contexto
En el prototipo del extractor los archivos de los líderes se dejan en una carpeta del PC y el extractor genera los CSV. Eso sirve para probar, pero no para operar: solo quien tiene el PC ve la carpeta, la carpeta no sabe de qué campaña ni de qué líder es cada archivo, y si el PC se daña se pierde todo.

## Decisión
En el sistema final los documentos entran por la plataforma web:

1. El operador entra a la plataforma web, elige la **campaña** y el **líder**, y arrastra el PDF o la foto de la planilla.
2. El archivo se guarda en **Cloud Storage**, en un almacenamiento privado separado por campaña. Cada archivo queda asociado a su campaña y a su líder desde que entra.
3. La llegada del archivo dispara el **extractor**, que saca nombres y cédulas.
4. Lo dudoso (cédulas con dígitos de menos, nombres vacíos, correcciones propuestas como un 7 inicial que debería ser 1) aparece en una **pantalla de revisión** para que una persona lo confirme.
5. Lo confirmado se guarda en la **base de datos** (Cloud SQL para PostgreSQL).

## Consecuencias
- La lógica de extracción del prototipo se conserva. Lo único que cambia es de dónde viene el archivo: la carpeta local se reemplaza por Cloud Storage.
- El aislamiento entre campañas empieza desde el almacenamiento: una campaña nunca ve los archivos de otra.
- Los documentos tienen datos personales de terceros. No se suben al repositorio y solo se envían a servicios externos de OCR cuando se cuente con la autorización de tratamiento de datos.
