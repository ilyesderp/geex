-- ─────────────────────────────────────────────────────────────────────────────
-- Contactos (apartado 1 del documento de requisitos, págs. 4-27).
--
-- - contactos: la ficha (datos genéricos, medios de contacto, otros datos, campos personalizados y las dos
--   caras del documento de identidad). Borrado en dos pasos: papelera (borrado_en) y borrado definitivo.
-- - contacto_notas, contacto_vinculos (parentesco a efectos de extranjería) y contacto_consentimientos
--   (LOPD/RGPD: historial, nunca se sobrescribe).
-- - contadores: numeración correlativa por despacho (código de cliente), segura con altas simultáneas.
-- ─────────────────────────────────────────────────────────────────────────────

-- Búsqueda por trigramas (busca "garcia" dentro de "María García López" con índice)
CREATE EXTENSION IF NOT EXISTS pg_trgm;

CREATE TABLE contadores
(
    despacho_id uuid        NOT NULL REFERENCES despachos (id),
    nombre      varchar(40) NOT NULL,
    ultimo      bigint      NOT NULL,
    PRIMARY KEY (despacho_id, nombre)
);
ALTER TABLE contadores ENABLE ROW LEVEL SECURITY;
ALTER TABLE contadores FORCE ROW LEVEL SECURITY;
CREATE POLICY contadores_aislamiento ON contadores
    USING (geex_modo_sistema() OR despacho_id = geex_despacho_actual())
    WITH CHECK (geex_modo_sistema() OR despacho_id = geex_despacho_actual());

CREATE TABLE contactos
(
    id                          uuid PRIMARY KEY,
    despacho_id                 uuid         NOT NULL REFERENCES despachos (id),
    codigo                      integer      NOT NULL,
    fecha_alta                  date         NOT NULL,
    tipo_persona                varchar(60)  NOT NULL,
    tipo_cliente                varchar(60)  NOT NULL,
    residente                   boolean      NOT NULL DEFAULT false,
    genero                      varchar(60),
    nombre                      varchar(150) NOT NULL,
    apellido1                   varchar(100),
    apellido2                   varchar(100),
    tipo_documento              varchar(60),
    numero_documento            varchar(30),
    regimen                     varchar(60),
    nacionalidad                varchar(60),
    fecha_nacimiento            date,
    lugar_nacimiento            varchar(150),
    nombre_padre                varchar(150),
    nombre_madre                varchar(150),
    estado_civil                varchar(60),
    colaborador_id              uuid REFERENCES usuarios (id),
    numero_hijos                smallint,
    hijos_menores_nacidos_espana boolean,
    -- Medios de contacto: {"telefonos": [...], "emails": [...], "direcciones": [...]}
    medios                      jsonb        NOT NULL DEFAULT '{}',
    -- Primeros medios, para el listado, los filtros y la exportación
    telefono1                   varchar(30),
    telefono2                   varchar(30),
    email                       varchar(254),
    otros_datos                 text,
    campos                      jsonb        NOT NULL DEFAULT '{}',
    documento_anverso           jsonb,
    documento_reverso           jsonb,
    -- Texto normalizado (sin tildes, en minúsculas) de nombre, documento, teléfonos y correos
    texto_busqueda              text         NOT NULL,
    creado_en                   timestamptz  NOT NULL,
    creado_por                  uuid,
    actualizado_en              timestamptz  NOT NULL,
    version                     bigint       NOT NULL DEFAULT 0,
    borrado_en                  timestamptz,
    borrado_por                 uuid,
    CONSTRAINT contactos_codigo_uk UNIQUE (despacho_id, codigo),
    CONSTRAINT contactos_medios_ck CHECK (jsonb_typeof(medios) = 'object'),
    CONSTRAINT contactos_campos_ck CHECK (jsonb_typeof(campos) = 'object')
);

-- Un mismo documento no puede estar dos veces en el despacho (fuera de la papelera)
CREATE UNIQUE INDEX contactos_documento_uk ON contactos (despacho_id, tipo_documento, numero_documento)
    WHERE numero_documento IS NOT NULL AND borrado_en IS NULL;
CREATE INDEX contactos_busqueda_idx ON contactos USING gin (texto_busqueda gin_trgm_ops);
-- Orden alfabético en español (Á junto a A, Ñ después de N): primer apellido, o la razón social si no hay
CREATE INDEX contactos_nombre_idx ON contactos (despacho_id, (coalesce(apellido1, nombre) COLLATE "es-x-icu"),
                                                (apellido2 COLLATE "es-x-icu"), (nombre COLLATE "es-x-icu"), codigo)
    WHERE borrado_en IS NULL;
CREATE INDEX contactos_alta_idx ON contactos (despacho_id, fecha_alta, codigo) WHERE borrado_en IS NULL;
CREATE INDEX contactos_colaborador_idx ON contactos (despacho_id, colaborador_id) WHERE colaborador_id IS NOT NULL;
CREATE INDEX contactos_papelera_idx ON contactos (despacho_id, borrado_en) WHERE borrado_en IS NOT NULL;

ALTER TABLE contactos ENABLE ROW LEVEL SECURITY;
ALTER TABLE contactos FORCE ROW LEVEL SECURITY;
CREATE POLICY contactos_aislamiento ON contactos
    USING (geex_modo_sistema() OR despacho_id = geex_despacho_actual())
    WITH CHECK (geex_modo_sistema() OR despacho_id = geex_despacho_actual());

CREATE TABLE contacto_notas
(
    id          uuid PRIMARY KEY,
    despacho_id uuid        NOT NULL REFERENCES despachos (id),
    contacto_id uuid        NOT NULL REFERENCES contactos (id) ON DELETE CASCADE,
    texto       text        NOT NULL,
    autor_id    uuid        NOT NULL,
    creada_en   timestamptz NOT NULL
);
CREATE INDEX contacto_notas_contacto_idx ON contacto_notas (contacto_id, creada_en);
ALTER TABLE contacto_notas ENABLE ROW LEVEL SECURITY;
ALTER TABLE contacto_notas FORCE ROW LEVEL SECURITY;
CREATE POLICY contacto_notas_aislamiento ON contacto_notas
    USING (geex_modo_sistema() OR despacho_id = geex_despacho_actual())
    WITH CHECK (geex_modo_sistema() OR despacho_id = geex_despacho_actual());

CREATE TABLE contacto_vinculos
(
    id          uuid PRIMARY KEY,
    despacho_id uuid         NOT NULL REFERENCES despachos (id),
    contacto_id uuid         NOT NULL REFERENCES contactos (id) ON DELETE CASCADE,
    vinculado_id uuid        NOT NULL REFERENCES contactos (id) ON DELETE CASCADE,
    parentesco  varchar(60)  NOT NULL,
    detalle     varchar(150),
    creado_en   timestamptz  NOT NULL,
    creado_por  uuid,
    CONSTRAINT contacto_vinculos_par_uk UNIQUE (contacto_id, vinculado_id),
    CONSTRAINT contacto_vinculos_distintos_ck CHECK (contacto_id <> vinculado_id)
);
CREATE INDEX contacto_vinculos_vinculado_idx ON contacto_vinculos (vinculado_id);
ALTER TABLE contacto_vinculos ENABLE ROW LEVEL SECURITY;
ALTER TABLE contacto_vinculos FORCE ROW LEVEL SECURITY;
CREATE POLICY contacto_vinculos_aislamiento ON contacto_vinculos
    USING (geex_modo_sistema() OR despacho_id = geex_despacho_actual())
    WITH CHECK (geex_modo_sistema() OR despacho_id = geex_despacho_actual());

CREATE TABLE contacto_consentimientos
(
    id             uuid PRIMARY KEY,
    despacho_id    uuid        NOT NULL REFERENCES despachos (id),
    contacto_id    uuid        NOT NULL REFERENCES contactos (id) ON DELETE CASCADE,
    tipo           varchar(40) NOT NULL,
    otorgado       boolean     NOT NULL,
    fecha          date        NOT NULL,
    documento      jsonb,
    registrado_por uuid        NOT NULL,
    registrado_en  timestamptz NOT NULL,
    CONSTRAINT contacto_consentimientos_tipo_ck CHECK (tipo IN ('TRATAMIENTO_DATOS', 'COMUNICACIONES_COMERCIALES'))
);
CREATE INDEX contacto_consentimientos_contacto_idx ON contacto_consentimientos (contacto_id, registrado_en);
ALTER TABLE contacto_consentimientos ENABLE ROW LEVEL SECURITY;
ALTER TABLE contacto_consentimientos FORCE ROW LEVEL SECURITY;
CREATE POLICY contacto_consentimientos_aislamiento ON contacto_consentimientos
    USING (geex_modo_sistema() OR despacho_id = geex_despacho_actual())
    WITH CHECK (geex_modo_sistema() OR despacho_id = geex_despacho_actual());

-- Personas jurídicas: NIF de empresa como tipo de documento en los despachos ya creados
INSERT INTO valores_catalogo (id, despacho_id, catalogo_codigo, codigo, etiqueta, orden, activo, sistema)
SELECT gen_random_uuid(), d.id, 'TIPO_DOCUMENTO_IDENTIDAD', 'NIF', 'NIF (empresas)', 4, true, true
FROM despachos d
ON CONFLICT (despacho_id, catalogo_codigo, codigo) DO NOTHING;

-- Nuevo permiso: exportar contactos (datos personales en bloque). Por defecto, también el abogado.
INSERT INTO permisos_rol (despacho_id, rol, permiso)
SELECT d.id, 'ABOGADO', 'CONTACTOS_EXPORTAR'
FROM despachos d
ON CONFLICT DO NOTHING;
