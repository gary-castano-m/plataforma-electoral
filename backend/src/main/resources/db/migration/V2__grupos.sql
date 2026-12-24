-- Un nombre que encabeza a varios lideres. No es una persona y no entrega apoyos.
create table grupo (
    id         uuid primary key,
    campana_id uuid not null references campana (id),
    nombre     text not null check (nombre <> ''),
    creado_en  timestamptz not null,

    unique (campana_id, id)
);

-- "Nueva Generacion" y "nueva generacion" son el mismo grupo.
create unique index grupo_nombre_unico on grupo (campana_id, lower(nombre));

alter table lider
    add column grupo_id uuid,
    add foreign key (campana_id, grupo_id) references grupo (campana_id, id),
    -- Solo se agrupa a quien no tiene a nadie encima: sus sublideres entran con el.
    add constraint solo_se_agrupa_al_de_arriba check (grupo_id is null or lider_padre_id is null);
