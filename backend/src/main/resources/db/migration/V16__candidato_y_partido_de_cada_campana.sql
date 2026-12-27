-- Los partidos y movimientos con personeria juridica: solo ellos avalan sin recoger firmas.
-- La lista cambia. Para actualizarla se agrega otra migracion, y a uno que pierde la personeria se le pone
-- vigente = false en lugar de borrarlo, porque puede haber campanas suyas.
create table partido (
    codigo  text primary key,
    nombre  text not null unique check (nombre <> ''),
    -- Vacio si no se conoce: su campana queda neutra, o con el que se escoja.
    color   text check (color ~ '^#[0-9A-F]{6}$'),
    -- Algo que conviene saber antes de escogerlo.
    nota    text check (nota <> ''),
    vigente boolean not null default true
);

-- Fuente: Consejo Nacional Electoral, tabla del 25 de noviembre de 2026 (27 organizaciones), mas el Movimiento
-- Bolivariano, reconocido el 9 de diciembre de 2026. Ver docs/decisiones/0021.
-- El color se midio en el logo que publica el CNE; los cuatro ultimos no tienen logo ahi.
insert into partido (codigo, nombre, color, nota) values
    ('LIBERAL',              'Partido Liberal Colombiano',                       '#E3000B', null),
    ('CONSERVADOR',          'Partido Conservador Colombiano',                   '#0250CF', null),
    ('CAMBIO_RADICAL',       'Partido Cambio Radical',                           '#00519D', null),
    ('ALIANZA_VERDE',        'Partido Alianza Verde',                            '#017C3D', null),
    ('AICO',                 'Movimiento Autoridades Indígenas de Colombia (AICO)', '#4C7F2A', null),
    ('ASI',                  'Partido Alianza Social Independiente (ASI)',       '#035902', null),
    ('MIRA',                 'Partido Político MIRA',                            '#034A96', null),
    ('LA_U',                 'Partido de la Unión por la Gente (Partido de la U)', '#E67113', null),
    ('CENTRO_DEMOCRATICO',   'Partido Centro Democrático',                       '#02085A', null),
    ('MAIS',                 'Movimiento Alternativo Indígena y Social (MAIS)',  '#D3222A', null),
    ('JUSTA_LIBRES',         'Partido Colombia Justa Libres',                    '#1E3559', null),
    ('RENACIENTE',           'Partido Colombia Renaciente',                      '#EA891D', null),
    ('ADA',                  'Movimiento Alianza Democrática Amplia (ADA)',      '#05874F', null),
    ('DIGNIDAD_COMPROMISO',  'Partido Dignidad y Compromiso',                    '#432E7D', null),
    ('NUEVO_LIBERALISMO',    'Partido Nuevo Liberalismo',                        '#C21200', null),
    ('SALVACION_NACIONAL',   'Movimiento Salvación Nacional',                    '#1B1E4D', null),
    ('OXIGENO',              'Partido Político Oxígeno',                         '#5B3C90',
        'Las noticias dicen que no alcanzó el umbral en 2026 y que el CNE decide en 2027 si conserva la personería.'),
    ('REPUBLICANO',          'Partido Republicano',                              '#000C2E',
        'Antes se llamaba Liga de Gobernantes Anticorrupción.'),
    ('DEMOCRATA',            'Partido Demócrata Colombiano',                     '#0E4182', null),
    ('ECOLOGISTA',           'Partido Ecologista Colombiano',                    '#409603',
        'El CNE lo lista como vigente, pero varias noticias dicen que perdió la personería en 2026. Confírmalo.'),
    ('LA_FUERZA',            'Partido Político La Fuerza',                       '#E00F30',
        'Las noticias dicen que no alcanzó el umbral en 2026 y que el CNE decide en 2027 si conserva la personería.'),
    ('EN_MARCHA',            'Partido Político En Marcha',                       '#DA0101', null),
    ('PACTO_HISTORICO',      'Movimiento Político Pacto Histórico',              '#903294', null),
    ('DEFENSORES_PATRIA',    'Partido Político Defensores de la Patria',         '#111235', null),
    ('LIBRES',               'Partido Político Libres',                          null, null),
    ('UNIDAD_EN_MINGA',      'Movimiento Unidad en Minga por Colombia',          null, null),
    ('ESPERANZA_DEMOCRATICA', 'Partido Político Esperanza Democrática',          null,
        'El CNE lo lista como vigente, pero varias noticias dicen que perdió la personería en 2026. Confírmalo.'),
    ('BOLIVARIANO',          'Movimiento Bolivariano',                           null,
        'El CNE lo reconoció el 9 de diciembre de 2026, después de publicar su lista. Confirma que ya esté en firme.');

-- Vacios en las campanas que se crearon solo con un nombre.
alter table campana
    add column candidato text check (candidato <> ''),
    add column tipo_aval text check (tipo_aval in ('PARTIDO', 'COALICION', 'FIRMAS')),
    add column partido_codigo text references partido (codigo),
    -- El nombre de la coalicion o del grupo que recogio firmas.
    add column agrupacion text check (agrupacion <> ''),
    -- El de la interfaz, si no es el del partido.
    add column color text check (color ~ '^#[0-9A-F]{6}$'),
    add constraint aval_completo check (
        case
            when tipo_aval is null then partido_codigo is null and agrupacion is null
            when tipo_aval = 'PARTIDO' then partido_codigo is not null and agrupacion is null
            else partido_codigo is null and agrupacion is not null
        end);
