-- Cada fila de "lider" es el lugar de alguien en una campana. El codigo dice quien es, y es el mismo en todas: asi se
-- reconoce a un lider aunque nunca entregue su cedula. Se muestra como L-0042.
create sequence codigo_de_lider as bigint;

alter table lider
    add column codigo bigint,
    -- El que recibio al registrarse. Si lo unen por error a otra persona, al separarlo lo recupera.
    add column codigo_propio bigint,
    add column celular text check (celular ~ '^3[0-9]{9}$'),
    add column apodo text check (apodo <> '');

update lider set codigo_propio = en_orden.codigo
from (select id, nextval('codigo_de_lider') as codigo from (select id from lider order by creado_en, id) l) en_orden
where lider.id = en_orden.id;
update lider set codigo = codigo_propio;

alter table lider
    alter column codigo set not null,
    alter column codigo_propio set not null,
    add unique (codigo_propio),
    -- Una persona ocupa un solo lugar en cada campana.
    add constraint una_vez_por_campana unique (campana_id, codigo);
create index lider_por_codigo on lider (codigo);

-- "Se parecen, pero no son la misma persona": para no volver a preguntarlo.
create table lideres_distintos (
    un_lider_id   uuid not null references lider (id),
    otro_lider_id uuid not null references lider (id),
    primary key (un_lider_id, otro_lider_id)
);

create view codigos_distintos as
select distinct least(una.codigo, otra.codigo) as un_codigo, greatest(una.codigo, otra.codigo) as otro_codigo
from lideres_distintos d
join lider una on una.id = d.un_lider_id
join lider otra on otra.id = d.otro_lider_id;

create extension if not exists fuzzystrmatch;

-- Si cada palabra de un nombre esta en el otro. Desde cuatro letras acepta una distinta, de mas o de menos: quien anota
-- "Martha Gomes" puede estar escribiendo a "Marta Gomez".
-- Va en plpgsql porque se llama una vez por cada pareja de lideres, y asi es unas siete veces mas rapida que en sql.
create function nombre_dentro_de(una_clave text, otra_clave text) returns boolean
language plpgsql immutable parallel safe as $$
declare
    otras text[] := string_to_array(otra_clave, ' ');
    una text;
    otra text;
    esta boolean;
begin
    if una_clave = '' then
        return false;
    end if;
    foreach una in array string_to_array(una_clave, ' ') loop
        esta := una = any (otras);
        if not esta and length(una) >= 4 then
            foreach otra in array otras loop
                esta := length(otra) >= 4 and levenshtein_less_equal(una, otra, 1) <= 1;
                exit when esta;
            end loop;
        end if;
        if not esta then
            return false;
        end if;
    end loop;
    return true;
end
$$;

-- Por que dos lideres podrian ser la misma persona, o vacio si no se parecen. "Juan Perez" se parece a
-- "Juan Carlos Peres Gomez": todas sus palabras, dos o mas, estan en el otro.
create function parecido(
    una_cedula text, un_celular text, una_clave text, otra_cedula text, otro_celular text, otra_clave text
) returns text language sql immutable parallel safe as $$
    select case
        when una_cedula = otra_cedula then 'CEDULA'
        -- Con las dos cedulas y distintas, son dos personas aunque se llamen igual.
        when una_cedula <> otra_cedula then null
        when un_celular = otro_celular then 'CELULAR'
        when una_clave = otra_clave then 'NOMBRE'
        when least(cardinality(string_to_array(una_clave, ' ')), cardinality(string_to_array(otra_clave, ' '))) >= 2
             and (nombre_dentro_de(una_clave, otra_clave) or nombre_dentro_de(otra_clave, una_clave)) then 'NOMBRE_PARECIDO'
    end
$$;

-- "¿Es el mismo?": lideres de campanas distintas que se parecen y nadie ha dicho si son la misma persona.
create view lider_por_aclarar as
with lideres as (
    select l.*, clave_nombre(l.nombre) as clave, k.nombre as campana
    from lider l join campana k on k.id = l.campana_id and k.estado <> 'CERRADA'
)
select p.motivo, una.id as un_lider_id, otra.id as otro_lider_id
from lideres una
join lideres otra on otra.campana_id > una.campana_id and otra.codigo <> una.codigo
cross join lateral (
    select parecido(una.cedula, una.celular, una.clave, otra.cedula, otra.celular, otra.clave) as motivo
) p
where p.motivo is not null
  and not exists (
      select 1 from codigos_distintos d
      where d.un_codigo = least(una.codigo, otra.codigo) and d.otro_codigo = greatest(una.codigo, otra.codigo))
  -- Si los dos ya estan en una misma campana, no pueden ser la misma persona.
  and not exists (
      select 1 from lider x join lider y on y.campana_id = x.campana_id
      where x.codigo = una.codigo and y.codigo = otra.codigo);

-- La misma alerta de V9, que ahora reconoce al lider por su codigo.
drop view alerta_entre_rivales;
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
    select l.id, l.nombre, l.codigo, l.cedula, l.celular, clave_nombre(l.nombre) as clave, k.id as campana_id, k.nombre as campana,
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
               when una.codigo = otra.codigo then 'MISMO_LIDER'
               when d.un_codigo is null and p.motivo = 'CEDULA' then 'MISMO_LIDER'
               when d.un_codigo is null and p.motivo is not null then 'POSIBLE_MISMO_LIDER'
               when c.personas > 0 then 'PERSONAS_EN_COMUN'
           end as tipo,
           case when una.codigo = otra.codigo then 'CODIGO' when d.un_codigo is null then p.motivo end as motivo,
           coalesce(c.personas, 0) as personas,
           una.campana_id as una_campana_id, una.campana as una_campana, una.id as un_lider_id,
           una.nombre as un_nombre, una.registros as unos_registros,
           otra.campana_id as otra_campana_id, otra.campana as otra_campana, otra.id as otro_lider_id,
           otra.nombre as otro_nombre, otra.registros as otros_registros
    from lideres una
    join lideres otra on otra.campana_id > una.campana_id
         -- Si una no dice a que cargo aspira, puede ser rival: se avisa hasta que se aclare.
         and (otra.eleccion = una.eleccion or otra.eleccion is null or una.eleccion is null)
    cross join lateral (
        select parecido(una.cedula, una.celular, una.clave, otra.cedula, otra.celular, otra.clave) as motivo
    ) p
    left join codigos_distintos d
        on d.un_codigo = least(una.codigo, otra.codigo) and d.otro_codigo = greatest(una.codigo, otra.codigo)
    left join en_comun c on c.un_lider_id = una.id and c.otro_lider_id = otra.id
)
select p.*, v.nota, v.atendida_en,
       v.atendida_en is not null and v.tipo = p.tipo
           and (p.tipo <> 'PERSONAS_EN_COMUN' or p.personas <= v.personas) as atendida
from pares p
left join alerta_atendida v on v.un_lider_id = p.un_lider_id and v.otro_lider_id = p.otro_lider_id
where p.tipo is not null;
