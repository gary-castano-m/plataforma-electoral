-- La Registraduria y el DANE escriben distinto algunos lugares de Bolivar. Si la consulta responde MOMPOS y la campana
-- dice Santa Cruz de Mompox, es el mismo municipio: sin esto, un voto valido saldria fuera del territorio.
create or replace function clave_lugar(texto text) returns text language sql immutable parallel safe as $$
    select case limpio
        when 'mompos' then 'santa cruz de mompox'
        when 'mompox' then 'santa cruz de mompox'
        when 'santa cruz de mompos' then 'santa cruz de mompox'
        when 'rioviejo' then 'rio viejo'
        when 'arroyo hondo' then 'arroyohondo'
        when 'tiquisio pto rico' then 'tiquisio'
        when 'carmen de bolivar' then 'el carmen de bolivar'
        when 'historica y del caribe' then 'historica y del caribe norte'
        when 'la virgen y turistica' then 'de la virgen y turistica'
        when 'industrial de la bahia' then 'industrial y de la bahia'
        else limpio
    end
    from (select regexp_replace(
        btrim(regexp_replace(translate(lower(texto), 'áéíóúüñ', 'aeiouun'), '[^a-z0-9]+', ' ', 'g')),
        '^loc(alidad)?( [0-9]+)? | de indias$| d ?c$', '', 'g') as limpio) l
$$;

-- Los puestos que publica la Registraduria. Son datos publicos y sirven a todas las campanas. Cada eleccion trae su
-- lista completa y una sola esta vigente: la nueva reemplaza a la anterior sin borrarla.
create table lista_de_puestos (
    eleccion text primary key check (eleccion <> ''),
    fuente   text not null check (fuente <> ''),
    vigente  boolean not null
);
create unique index una_lista_vigente on lista_de_puestos (vigente) where vigente;

create table puesto_votacion (
    id                      bigint generated always as identity primary key,
    eleccion                text not null references lista_de_puestos (eleccion),
    departamento            text not null default 'Bolívar' check (departamento <> ''),
    codigo_dane             text not null check (codigo_dane ~ '^[0-9]{5}$'),
    municipio               text not null check (municipio <> ''),
    municipio_registraduria text not null check (municipio_registraduria <> ''),
    zona                    text,
    codigo_puesto           text,
    puesto                  text not null check (puesto <> ''),
    localidad_o_comuna      text,
    direccion               text,
    latitud                 numeric(9, 6),
    longitud                numeric(9, 6),
    -- Lo que no es seguro de la fuente, por ejemplo un nombre que puede venir cortado.
    por_comprobar           text,
    municipio_clave         text not null generated always as (clave_lugar(municipio)) stored,
    puesto_clave            text not null generated always as (clave_nombre(puesto)) stored,
    unique (eleccion, codigo_dane, puesto)
);
create index puesto_por_municipio on puesto_votacion (municipio_clave, eleccion);

-- La localidad que dice la lista vigente, o vacio si no se sabe o hay mas de una posible. La fuente corta algunos
-- nombres a 30 o 40 letras: en esos basta que el puesto empiece igual.
create function localidad_segun_la_lista(un_municipio text, un_puesto text) returns text
language sql stable parallel safe as $$
    select min(p.localidad_o_comuna)
    from puesto_votacion p
    join lista_de_puestos l on l.eleccion = p.eleccion and l.vigente
    where p.municipio_clave = clave_lugar(un_municipio)
      and (p.puesto_clave = clave_nombre(un_puesto)
           or length(p.puesto) in (30, 40) and starts_with(clave_nombre(un_puesto), p.puesto_clave))
    having count(*) = 1
$$;

-- La misma vista de V8, con la localidad sugerida. Solo es una pista: el veredicto usa lo que diga una persona, porque
-- las localidades de Cartagena pueden cambiar antes de la eleccion.
create or replace view consulta_en_territorio as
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
       p.localidad,
       case when k.cargo = 'EDIL' and p.localidad is null and clave_lugar(c.municipio) = clave_lugar(k.municipio)
           then localidad_segun_la_lista(c.municipio, c.puesto)
       end as localidad_sugerida
from consulta_censo c
join campana k on k.id = c.campana_id
left join localidad_del_puesto p
    on p.campana_id = c.campana_id and p.municipio = c.municipio and p.puesto = c.puesto;
