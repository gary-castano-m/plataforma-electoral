create table campana (
    id        uuid primary key,
    nombre    text not null check (nombre <> ''),
    estado    text not null check (estado in ('ACTIVA', 'SUSPENDIDA', 'CERRADA')),
    creada_en timestamptz not null
);

create table lider (
    id             uuid primary key,
    campana_id     uuid not null references campana (id),
    nombre         text not null check (nombre <> ''),
    -- Vacio si es lider; si es sublider, el lider al que pertenece.
    lider_padre_id uuid,
    creado_en      timestamptz not null,

    unique (campana_id, id),
    -- La campana hace parte de la llave: un sublider no puede colgar de un lider de otra campana.
    foreign key (campana_id, lider_padre_id) references lider (campana_id, id)
);

create table apoyo (
    id          uuid primary key,
    campana_id  uuid not null references campana (id),
    lider_id    uuid not null,
    -- Pueden faltar solo mientras el apoyo esta por revisar o si se descarto.
    cedula      text check (cedula ~ '^([1-9][0-9]{5,7}|1[0-9]{9})$'),
    nombre      text check (nombre <> ''),
    -- Lo que se leyo del documento, tal cual. No cambia aunque una persona lo corrija.
    cedula_leida text not null,
    nombre_leido text not null,
    origen      text not null check (origen in ('DIGITACION', 'ARCHIVO', 'FOTO', 'VOZ')),
    estado      text not null check (estado in ('POR_REVISAR', 'CONFIRMADO', 'DESCARTADO')),
    creado_en   timestamptz not null,
    revisado_en timestamptz,

    foreign key (campana_id, lider_id) references lider (campana_id, id),
    check (estado <> 'CONFIRMADO' or (cedula is not null and nombre is not null))
);

-- Un lider no puede tener dos veces la misma cedula confirmada.
-- Dos lideres distintos si pueden traer a la misma persona: eso no se borra, se cuenta como repetido.
create unique index apoyo_confirmado_unico_por_lider
    on apoyo (campana_id, lider_id, cedula) where estado = 'CONFIRMADO';

-- Para encontrar rapido los repetidos entre lideres y para listar por orden de llegada.
create index apoyo_por_cedula on apoyo (campana_id, cedula, creado_en, id) where estado = 'CONFIRMADO';
create index apoyo_por_llegada on apoyo (campana_id, creado_en, id);
