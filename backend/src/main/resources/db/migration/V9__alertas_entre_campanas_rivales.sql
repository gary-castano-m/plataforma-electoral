-- Para saber si un lider de otra campana es la misma persona o solo se llama igual. Opcional.
alter table lider add column cedula text check (cedula ~ '^([1-9][0-9]{5,7}|1[0-9]{9})$');

-- "José  Pérez" y "JOSE PEREZ" son el mismo nombre.
create function clave_nombre(texto text) returns text language sql immutable parallel safe as $$
    select btrim(regexp_replace(translate(lower(texto), 'áéíóúüñ', 'aeiouun'), '[^a-z0-9]+', ' ', 'g'))
$$;

-- Lo que ya se miro de una alerta. Si despues empeora, vuelve a salir: por eso se guarda como estaba.
create table alerta_atendida (
    un_lider_id   uuid not null references lider (id),
    otro_lider_id uuid not null references lider (id),
    tipo          text not null,
    personas      bigint not null,
    nota          text check (nota <> ''),
    atendida_en   timestamptz not null,
    primary key (un_lider_id, otro_lider_id)
);

-- Cada par de lideres de campanas que compiten entre si (mismo cargo y mismo territorio, o alguna no lo ha dicho) que son o pueden ser la misma
-- persona, o que entregaron a la misma gente. Una campana cerrada ya no compite. Se calcula al consultar: una alerta
-- existe desde el momento en que se registra lo que la causa.
create view alerta_entre_rivales as
with recursive rama as (
    select id as cabeza_id, id, campana_id from lider
    union all
    select rama.cabeza_id, hijo.id, hijo.campana_id
    from lider hijo join rama on hijo.lider_padre_id = rama.id and hijo.campana_id = rama.campana_id
), por_lider as (
    select campana_id, lider_id, count(*) as registros from apoyo where estado <> 'DESCARTADO' group by campana_id, lider_id
), por_rama as (
    -- Con los de su gente: el lider que solo trae sublideres tambien mueve registros.
    select rama.cabeza_id, sum(p.registros) as registros
    from rama join por_lider p on p.campana_id = rama.campana_id and p.lider_id = rama.id
    group by rama.cabeza_id
), lideres as (
    select l.id, l.nombre, l.cedula, clave_nombre(l.nombre) as clave, k.id as campana_id, k.nombre as campana,
           k.cargo, k.departamento, k.municipio, k.localidad,
           case when k.cargo is not null then
               concat_ws('|', k.cargo, clave_lugar(k.departamento), clave_lugar(k.municipio), clave_lugar(k.localidad))
           end as eleccion,
           coalesce(r.registros, 0) as registros
    from lider l
    join campana k on k.id = l.campana_id and k.estado <> 'CERRADA'
    left join por_rama r on r.cabeza_id = l.id
), en_comun as (
    -- Solo confirmados: una cedula por revisar puede estar mal leida.
    select a.lider_id as un_lider_id, b.lider_id as otro_lider_id, count(distinct a.cedula) as personas
    from apoyo a
    join apoyo b on b.cedula = a.cedula and b.campana_id > a.campana_id and b.estado = 'CONFIRMADO'
    where a.estado = 'CONFIRMADO'
    group by a.lider_id, b.lider_id
), pares as (
    select una.cargo, una.departamento, una.municipio, una.localidad,
           una.eleccion is null as una_sin_cargo, otra.eleccion is null as otra_sin_cargo,
           case
               when una.cedula = otra.cedula then 'MISMO_LIDER'
               -- Si estan las dos cedulas y son distintas, son dos personas aunque se llamen igual.
               when (una.cedula is null or otra.cedula is null) and una.clave = otra.clave then 'POSIBLE_MISMO_LIDER'
               when c.personas > 0 then 'PERSONAS_EN_COMUN'
           end as tipo,
           coalesce(c.personas, 0) as personas,
           una.campana_id as una_campana_id, una.campana as una_campana, una.id as un_lider_id,
           una.nombre as un_nombre, una.registros as unos_registros,
           otra.campana_id as otra_campana_id, otra.campana as otra_campana, otra.id as otro_lider_id,
           otra.nombre as otro_nombre, otra.registros as otros_registros
    from lideres una
    join lideres otra on otra.campana_id > una.campana_id
         -- Si una no dice a que cargo aspira, puede ser rival: se avisa hasta que se aclare.
         and (otra.eleccion = una.eleccion or otra.eleccion is null or una.eleccion is null)
    left join en_comun c on c.un_lider_id = una.id and c.otro_lider_id = otra.id
)
select p.*, v.nota, v.atendida_en,
       v.atendida_en is not null and v.tipo = p.tipo
           and (p.tipo <> 'PERSONAS_EN_COMUN' or p.personas <= v.personas) as atendida
from pares p
left join alerta_atendida v on v.un_lider_id = p.un_lider_id and v.otro_lider_id = p.otro_lider_id
where p.tipo is not null;

create index apoyo_confirmado_por_cedula on apoyo (cedula) where estado = 'CONFIRMADO';
