-- Los registros que salen de leer un documento, y las cedulas que el lider escribio mal en su hoja.
alter table documento add column leido_en timestamptz;

alter table apoyo
    -- Vacio si no salio de un documento subido.
    add column documento_id uuid,
    -- Por que lo mandaron a revision, cuando quien lo leyo lo explico.
    add column motivo_revision text check (motivo_revision <> ''),
    -- El numero imposible, tal como esta en la hoja. Se conserva aunque despues se corrija.
    add column cedula_mal_escrita text check (cedula_mal_escrita <> ''),
    -- La campana hace parte de la llave: un apoyo no puede salir de un documento de otra campana.
    add foreign key (campana_id, documento_id) references documento (campana_id, id),
    drop constraint apoyo_estado_check,
    add constraint apoyo_estado_check
        check (estado in ('POR_REVISAR', 'CONFIRMADO', 'DESCARTADO', 'MAL_ESCRITA')),
    add constraint mal_escrita_con_su_numero check (estado <> 'MAL_ESCRITA' or cedula_mal_escrita is not null);

create index apoyo_por_documento on apoyo (campana_id, documento_id) where documento_id is not null;
