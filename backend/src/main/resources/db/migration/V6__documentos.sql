-- Los archivos que entregan los lideres. Aqui va la ficha; el contenido va en el almacen de archivos.
create table documento (
    id            uuid primary key,
    campana_id    uuid not null references campana (id),
    lider_id      uuid not null,
    entregado_el  date not null,
    nombre        text not null check (nombre <> ''),
    tipo          text not null,
    tamano        bigint not null check (tamano > 0),
    -- SHA-256 del contenido: dos archivos iguales tienen la misma, aunque cambien de nombre.
    huella        text not null check (huella ~ '^[0-9a-f]{64}$'),
    creado_en     timestamptz not null,
    retirado_en   timestamptz,
    motivo_retiro text check (motivo_retiro <> ''),

    unique (campana_id, id),
    foreign key (campana_id, lider_id) references lider (campana_id, id),
    check ((retirado_en is null) = (motivo_retiro is null))
);

create index documento_por_huella on documento (campana_id, lider_id, huella, creado_en, id) where retirado_en is null;
create index documento_por_entrega on documento (campana_id, entregado_el desc, creado_en desc, id);
