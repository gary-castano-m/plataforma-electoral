-- Quien puede entrar. No se borran, se desactivan: lo que hicieron queda a su nombre.
create table usuario (
    id                 uuid primary key,
    usuario            text not null unique check (usuario ~ '^[a-z0-9][a-z0-9._@-]{2,59}$'),
    nombre             text not null check (nombre <> ''),
    rol                text not null check (rol in ('ADMINISTRADOR', 'ASISTENTE', 'ASISTENTE_DE_CLIENTE', 'CLIENTE')),
    -- Nunca la contrasena: un calculo del que no se puede devolver.
    clave              text not null,
    activo             boolean not null default true,
    -- La que tiene se la dieron: al entrar debe escoger una propia.
    debe_cambiar_clave boolean not null,
    -- Sube cuando cambia la contrasena o se desactiva. Una sesion abierta con otra version ya no sirve.
    version            integer not null default 1,
    fallos             integer not null default 0,
    bloqueado_hasta    timestamptz,
    ultima_entrada_en  timestamptz,
    creado_en          timestamptz not null,
    check (rol <> 'ADMINISTRADOR' or activo)
);

create unique index un_solo_administrador on usuario (rol) where rol = 'ADMINISTRADOR';

-- Las campanas a las que llega cada uno. El administrador no aparece aqui: llega a todas.
create table usuario_campana (
    usuario_id uuid not null references usuario (id),
    campana_id uuid not null references campana (id),
    primary key (usuario_id, campana_id)
);

-- Quien hizo que y cuando. Solo se agrega, nunca se corrige.
create table actividad (
    id          bigint generated always as identity primary key,
    usuario_id  uuid not null references usuario (id),
    -- Sin referencia: la ruta puede nombrar algo que no llego a existir, y aun asi se anota.
    campana_id  uuid,
    accion      text not null check (accion <> ''),
    -- La direccion que pidio, con los identificadores de lo que toco. Sin los datos que envio.
    ruta        text not null,
    ocurrio_en  timestamptz not null
);

create index actividad_por_usuario on actividad (usuario_id, id desc);
