-- Para saber si un lider de otra campana es la misma persona o solo se llama igual. Opcional.
alter table lider add column cedula text check (cedula ~ '^([1-9][0-9]{5,7}|1[0-9]{9})$');

-- "José  Pérez" y "JOSE PEREZ" son el mismo nombre.
create function clave_nombre(texto text) returns text language sql immutable parallel safe as $$
    select btrim(regexp_replace(translate(lower(texto), 'áéíóúüñ', 'aeiouun'), '[^a-z0-9]+', ' ', 'g'))
$$;

-- Cada par de lideres que pueden ser la misma persona y entregaron registros en campanas que compiten entre si:
-- mismo cargo y mismo territorio. Una campana cerrada ya no compite.
create view lider_en_campanas_rivales as
with lideres as (
    select l.id, l.nombre, l.cedula, k.id as campana_id, k.nombre as campana,
           k.cargo, k.departamento, k.municipio, k.localidad,
           concat_ws('|', k.cargo, clave_lugar(k.departamento), clave_lugar(k.municipio), clave_lugar(k.localidad))
               as eleccion,
           r.registros
    from lider l
    join campana k on k.id = l.campana_id and k.cargo is not null and k.estado <> 'CERRADA'
    join lateral (
        select count(*) as registros from apoyo a
        where a.campana_id = l.campana_id and a.lider_id = l.id and a.estado <> 'DESCARTADO'
    ) r on r.registros > 0
)
select una.cargo, una.departamento, una.municipio, una.localidad,
       una.cedula is not null and otra.cedula is not null as misma_cedula,
       una.campana_id as una_campana_id, una.campana as una_campana, una.id as un_lider_id,
       una.nombre as un_nombre, una.registros as unos_registros,
       otra.campana_id as otra_campana_id, otra.campana as otra_campana, otra.id as otro_lider_id,
       otra.nombre as otro_nombre, otra.registros as otros_registros
from lideres una
join lideres otra
    on otra.eleccion = una.eleccion and otra.campana_id > una.campana_id
   -- Con las dos cedulas, deciden ellas: dos que se llaman igual son personas distintas. Si falta una, el nombre.
   and case when una.cedula is not null and otra.cedula is not null then una.cedula = otra.cedula
            else clave_nombre(una.nombre) = clave_nombre(otra.nombre) end;
