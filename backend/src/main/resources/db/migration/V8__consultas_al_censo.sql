-- Lo que respondio la Registraduria sobre cada persona de la campana. Es una por cedula, aunque la hayan traido
-- varios lideres: se pregunta una sola vez, y preguntar de nuevo reemplaza la respuesta anterior.
create table consulta_censo (
    campana_id     uuid not null references campana (id),
    cedula         text not null check (cedula ~ '^([1-9][0-9]{5,7}|1[0-9]{9})$'),
    resultado      text not null check (resultado in ('EN_CENSO', 'FUERA_DEL_CENSO')),
    departamento   text check (departamento <> ''),
    municipio      text check (municipio <> ''),
    puesto         text check (puesto <> ''),
    direccion      text check (direccion <> ''),
    mesa           text check (mesa <> ''),
    -- Lo que dijo la pagina cuando no la encontro.
    novedad        text check (novedad <> ''),
    consultado_por text not null check (consultado_por <> ''),
    consultado_en  timestamptz not null,

    primary key (campana_id, cedula),
    check (resultado <> 'EN_CENSO' or (puesto is not null and municipio is not null and departamento is not null))
);

-- A que cargo aspira el candidato, y donde votan quienes le sirven. Vacio mientras nadie lo haya dicho.
alter table campana
    add column cargo text check (cargo in ('EDIL', 'CONCEJO', 'ALCALDIA', 'ASAMBLEA', 'GOBERNACION')),
    add column departamento text check (departamento <> ''),
    add column municipio text check (municipio <> ''),
    add column localidad text check (localidad <> ''),
    add constraint territorio_completo check (
        cargo is null
        or departamento is not null
           and (cargo in ('ASAMBLEA', 'GOBERNACION') or municipio is not null)
           and (cargo <> 'EDIL' or localidad is not null));

-- La consulta no dice en que localidad queda el puesto. Una persona lo dice una vez y sirve para todos los que votan ahi.
create table localidad_del_puesto (
    campana_id uuid not null references campana (id),
    municipio  text not null check (municipio <> ''),
    puesto     text not null check (puesto <> ''),
    localidad  text not null check (localidad <> ''),
    primary key (campana_id, municipio, puesto)
);

-- El mismo lugar se escribe de varias formas: "Cartagena de Indias" y "CARTAGENA", "Bogota, D.C." y "BOGOTA D.C.".
create function clave_lugar(texto text) returns text language sql immutable parallel safe as $$
    select regexp_replace(
        btrim(regexp_replace(translate(lower(texto), 'áéíóúüñ', 'aeiouun'), '[^a-z0-9]+', ' ', 'g')),
        '^localidad( [0-9]+)? | de indias$| d ?c$', '', 'g')
$$;

-- Cada respuesta frente al territorio de su campana. Se calcula al consultar: si cambia el territorio, cambia sola.
create view consulta_en_territorio as
select c.*,
       case
           when c.resultado = 'FUERA_DEL_CENSO' then 'FUERA_DEL_CENSO'
           when clave_lugar(c.departamento) <> clave_lugar(k.departamento) then 'FUERA_DEL_TERRITORIO'
           when k.cargo in ('ASAMBLEA', 'GOBERNACION') then 'SIRVE'
           when clave_lugar(c.municipio) <> clave_lugar(k.municipio) then 'FUERA_DEL_TERRITORIO'
           when k.cargo <> 'EDIL' then 'SIRVE'
           when p.localidad is null then 'FALTA_LOCALIDAD'
           when clave_lugar(p.localidad) <> clave_lugar(k.localidad) then 'FUERA_DEL_TERRITORIO'
           else 'SIRVE'
       end as veredicto,
       p.localidad
from consulta_censo c
join campana k on k.id = c.campana_id
left join localidad_del_puesto p
    on p.campana_id = c.campana_id and p.municipio = c.municipio and p.puesto = c.puesto;
