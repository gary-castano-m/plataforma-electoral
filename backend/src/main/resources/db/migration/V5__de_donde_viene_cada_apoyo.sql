-- De que entrega, archivo y hoja salio cada apoyo, para poder explicar por que cuenta o no cuenta.
alter table apoyo
    add column entregado_el date,
    add column archivo text check (archivo <> ''),
    add column hoja integer check (hoja > 0),
    add column renglon integer check (renglon > 0),
    add column motivo_descarte text check (motivo_descarte <> '');

-- Lo que ya estaba registrado se toma como entregado el dia en que se registro.
update apoyo set entregado_el = (creado_en at time zone 'America/Bogota')::date;
alter table apoyo alter column entregado_el set not null;

-- "El primero" es el que lo entrego antes, no el que se registro antes. En el mismo dia, decide el registro.
drop index apoyo_por_cedula;
drop index apoyo_por_llegada;
create index apoyo_por_cedula on apoyo (campana_id, cedula, entregado_el, creado_en, id) where estado = 'CONFIRMADO';
create index apoyo_por_llegada on apoyo (campana_id, entregado_el, creado_en, id);
