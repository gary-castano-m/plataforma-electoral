-- Un lider puede traer en un mismo listado gente que sirve a dos candidatos que no compiten. Se sube una vez y cada campana
-- recibe su propia ficha y sus propios registros, para que ninguna sepa de la otra. Estos dos numeros dicen de que
-- papel salieron, y son los mismos en todas.
alter table documento add column listado_id uuid;
update documento set listado_id = id;
alter table documento alter column listado_id set not null;
create unique index listado_una_vez_por_campana on documento (listado_id, campana_id) where retirado_en is null;

alter table apoyo add column renglon_id uuid;
update apoyo set renglon_id = id;
alter table apoyo alter column renglon_id set not null;
create index apoyo_por_renglon on apoyo (renglon_id);
