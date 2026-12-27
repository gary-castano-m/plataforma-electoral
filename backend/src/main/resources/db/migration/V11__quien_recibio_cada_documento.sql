-- Quien recibio el listado de manos del lider. Hoy es un nombre escrito; con usuarios, lo pondra el sistema.
alter table documento add column recibido_por text check (recibido_por <> '');
