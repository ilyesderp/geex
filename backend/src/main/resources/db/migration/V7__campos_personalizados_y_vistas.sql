-- ─────────────────────────────────────────────────────────────────────────────
-- Campos personalizados y vistas guardadas.
--
-- - Campos personalizados: cada despacho define campos propios (texto, número, fecha, sí/no o lista
--   de opciones) para sus fichas ("poder añadir los campos que sean necesarios conforme varíen las
--   necesidades del despacho"). Los valores se guardan como JSONB en la propia ficha (fase 1, paso 2).
-- - Vistas guardadas: cada usuario guarda, por listado, qué columnas ve, los filtros y el orden
--   ("quiero que pueda ser parametrizable y poder añadir columnas adicionales").
-- ─────────────────────────────────────────────────────────────────────────────

CREATE TABLE campos_personalizados
(
    id          uuid PRIMARY KEY,
    despacho_id uuid        NOT NULL REFERENCES despachos (id),
    entidad     varchar(30) NOT NULL,
    clave       varchar(60) NOT NULL,
    etiqueta    varchar(80) NOT NULL,
    tipo        varchar(20) NOT NULL,
    opciones    jsonb       NOT NULL DEFAULT '[]',
    orden       integer     NOT NULL,
    activo      boolean     NOT NULL DEFAULT true,
    version     bigint      NOT NULL DEFAULT 0,
    CONSTRAINT campos_personalizados_clave_uk UNIQUE (despacho_id, entidad, clave),
    CONSTRAINT campos_personalizados_tipo_ck CHECK (tipo IN ('TEXTO', 'NUMERO', 'FECHA', 'SI_NO', 'LISTA')),
    CONSTRAINT campos_personalizados_opciones_ck CHECK (jsonb_typeof(opciones) = 'array')
);
CREATE INDEX campos_personalizados_entidad_idx ON campos_personalizados (despacho_id, entidad, orden);

ALTER TABLE campos_personalizados ENABLE ROW LEVEL SECURITY;
ALTER TABLE campos_personalizados FORCE ROW LEVEL SECURITY;
CREATE POLICY campos_personalizados_aislamiento ON campos_personalizados
    USING (geex_modo_sistema() OR despacho_id = geex_despacho_actual())
    WITH CHECK (geex_modo_sistema() OR despacho_id = geex_despacho_actual());

CREATE TABLE vistas_guardadas
(
    id             uuid PRIMARY KEY,
    despacho_id    uuid        NOT NULL REFERENCES despachos (id),
    usuario_id     uuid        NOT NULL REFERENCES usuarios (id),
    lista          varchar(30) NOT NULL,
    nombre         varchar(60) NOT NULL,
    configuracion  jsonb       NOT NULL,
    predeterminada boolean     NOT NULL DEFAULT false,
    creada_en      timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT vistas_guardadas_configuracion_ck CHECK (jsonb_typeof(configuracion) = 'object')
);
-- Nombres únicos por usuario y listado (sin distinguir mayúsculas) y una sola vista predeterminada
CREATE UNIQUE INDEX vistas_guardadas_nombre_uk ON vistas_guardadas (despacho_id, usuario_id, lista, lower(nombre));
CREATE UNIQUE INDEX vistas_guardadas_predeterminada_uk ON vistas_guardadas (despacho_id, usuario_id, lista)
    WHERE predeterminada;

ALTER TABLE vistas_guardadas ENABLE ROW LEVEL SECURITY;
ALTER TABLE vistas_guardadas FORCE ROW LEVEL SECURITY;
CREATE POLICY vistas_guardadas_aislamiento ON vistas_guardadas
    USING (geex_modo_sistema() OR despacho_id = geex_despacho_actual())
    WITH CHECK (geex_modo_sistema() OR despacho_id = geex_despacho_actual());
