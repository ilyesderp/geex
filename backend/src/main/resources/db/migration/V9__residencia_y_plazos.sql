-- ─────────────────────────────────────────────────────────────────────────────
-- Residencia, nacionalidad y plazos (fase 1, paso 3; págs. 19-26, 50-52 y 59-60).
--
-- - contactos: datos de nacionalidad y de la residencia que no son de una tarjeta concreta.
-- - contacto_residencias: la tarjeta vigente y el histórico ("histórico de residencias que le hayamos
--   tramitado al cliente", pág. 23). Como mucho una vigente por contacto.
-- - reglas_renovacion / reglas_nacionalidad: solo los cambios del despacho; si no hay fila, se aplican los
--   valores de la norma que lleva el programa (ReglasPorDefecto).
-- - plazos: modelo de lectura con las fechas ya calculadas (una fila por contacto y tipo), del que leen
--   Renovaciones, Nacionalidades y Plazos. El estado (Próxima, En plazo…) se deduce de la fecha de hoy.
-- ─────────────────────────────────────────────────────────────────────────────

ALTER TABLE contactos
    ADD COLUMN fecha_residencia_inicial      date,
    ADD COLUMN siguiente_tipo_residencia     varchar(60),
    ADD COLUMN supuesto_nacionalidad         varchar(60),
    ADD COLUMN segundo_apellido_nacionalidad varchar(100);

CREATE TABLE contacto_residencias
(
    id              uuid PRIMARY KEY,
    despacho_id     uuid        NOT NULL REFERENCES despachos (id),
    contacto_id     uuid        NOT NULL REFERENCES contactos (id) ON DELETE CASCADE,
    tipo            varchar(60),
    fecha_concesion date,
    fecha_caducidad date,
    -- Fecha en que se presentó la renovación de esta tarjeta (estado «Presentada»)
    presentada_el   date,
    vigente         boolean     NOT NULL,
    creado_en       timestamptz NOT NULL,
    creado_por      uuid,
    actualizado_en  timestamptz NOT NULL,
    CONSTRAINT contacto_residencias_fechas_ck
        CHECK (fecha_concesion IS NULL OR fecha_caducidad IS NULL OR fecha_caducidad > fecha_concesion)
);
CREATE UNIQUE INDEX contacto_residencias_vigente_uk ON contacto_residencias (contacto_id) WHERE vigente;
CREATE INDEX contacto_residencias_contacto_idx ON contacto_residencias (contacto_id, creado_en);
CREATE INDEX contacto_residencias_caducidad_idx ON contacto_residencias (despacho_id, fecha_caducidad) WHERE vigente;
ALTER TABLE contacto_residencias ENABLE ROW LEVEL SECURITY;
ALTER TABLE contacto_residencias FORCE ROW LEVEL SECURITY;
CREATE POLICY contacto_residencias_aislamiento ON contacto_residencias
    USING (geex_modo_sistema() OR despacho_id = geex_despacho_actual())
    WITH CHECK (geex_modo_sistema() OR despacho_id = geex_despacho_actual());

-- Unidades: DIAS_HABILES, DIAS_NATURALES, MESES, ANIOS. Apertura y plazo posterior pueden no existir.
CREATE TABLE reglas_renovacion
(
    despacho_id        uuid        NOT NULL REFERENCES despachos (id),
    regimen            varchar(60) NOT NULL,
    aviso_cantidad     integer     NOT NULL,
    aviso_unidad       varchar(20) NOT NULL,
    apertura_cantidad  integer,
    apertura_unidad    varchar(20),
    posterior_cantidad integer,
    posterior_unidad   varchar(20),
    fundamento         varchar(500),
    actualizado_en     timestamptz NOT NULL,
    actualizado_por    uuid,
    PRIMARY KEY (despacho_id, regimen),
    CONSTRAINT reglas_renovacion_apertura_ck CHECK ((apertura_cantidad IS NULL) = (apertura_unidad IS NULL)),
    CONSTRAINT reglas_renovacion_posterior_ck CHECK ((posterior_cantidad IS NULL) = (posterior_unidad IS NULL))
);
ALTER TABLE reglas_renovacion ENABLE ROW LEVEL SECURITY;
ALTER TABLE reglas_renovacion FORCE ROW LEVEL SECURITY;
CREATE POLICY reglas_renovacion_aislamiento ON reglas_renovacion
    USING (geex_modo_sistema() OR despacho_id = geex_despacho_actual())
    WITH CHECK (geex_modo_sistema() OR despacho_id = geex_despacho_actual());

CREATE TABLE reglas_nacionalidad
(
    despacho_id        uuid        NOT NULL REFERENCES despachos (id),
    supuesto           varchar(60) NOT NULL,
    requisito_cantidad integer     NOT NULL,
    requisito_unidad   varchar(20) NOT NULL,
    aviso_cantidad     integer     NOT NULL,
    aviso_unidad       varchar(20) NOT NULL,
    fundamento         varchar(500),
    actualizado_en     timestamptz NOT NULL,
    actualizado_por    uuid,
    PRIMARY KEY (despacho_id, supuesto)
);
ALTER TABLE reglas_nacionalidad ENABLE ROW LEVEL SECURITY;
ALTER TABLE reglas_nacionalidad FORCE ROW LEVEL SECURITY;
CREATE POLICY reglas_nacionalidad_aislamiento ON reglas_nacionalidad
    USING (geex_modo_sistema() OR despacho_id = geex_despacho_actual())
    WITH CHECK (geex_modo_sistema() OR despacho_id = geex_despacho_actual());

CREATE TABLE plazos
(
    id                     uuid PRIMARY KEY,
    despacho_id            uuid         NOT NULL REFERENCES despachos (id),
    contacto_id            uuid         NOT NULL REFERENCES contactos (id) ON DELETE CASCADE,
    tipo                   varchar(30)  NOT NULL,
    -- Copia de los datos del contacto para listar y filtrar sin consultar otro módulo
    contacto_codigo        integer      NOT NULL,
    contacto_nombre        varchar(400) NOT NULL,
    contacto_documento     varchar(100),
    colaborador_id         uuid,
    en_papelera            boolean      NOT NULL DEFAULT false,
    -- Nombre, documento y código sin tildes ni mayúsculas, para el buscador
    texto_busqueda         text         NOT NULL,
    -- Régimen (renovación) o supuesto (nacionalidad) cuya regla se aplicó
    clave_regla            varchar(60)  NOT NULL,
    tipo_residencia        varchar(60),
    siguiente_tipo         varchar(60),
    -- Caducidad de la tarjeta, o inicio de la residencia legal
    fecha_base             date         NOT NULL,
    fecha_aviso            date         NOT NULL,
    fecha_apertura         date,
    -- Caducidad de la tarjeta, o primer día en que puede pedir la nacionalidad
    fecha_vencimiento      date         NOT NULL,
    fecha_limite           date,
    limite_sin_prorroga    date,
    presentada_el          date,
    calendario_confirmado  boolean      NOT NULL DEFAULT true,
    actualizado_en         timestamptz  NOT NULL,
    CONSTRAINT plazos_tipo_ck CHECK (tipo IN ('RENOVACION_RESIDENCIA', 'NACIONALIDAD')),
    CONSTRAINT plazos_contacto_tipo_uk UNIQUE (contacto_id, tipo)
);
CREATE INDEX plazos_aviso_idx ON plazos (despacho_id, tipo, fecha_aviso);
CREATE INDEX plazos_vencimiento_idx ON plazos (despacho_id, tipo, fecha_vencimiento);
CREATE INDEX plazos_busqueda_idx ON plazos USING gin (texto_busqueda gin_trgm_ops);
ALTER TABLE plazos ENABLE ROW LEVEL SECURITY;
ALTER TABLE plazos FORCE ROW LEVEL SECURITY;
CREATE POLICY plazos_aislamiento ON plazos
    USING (geex_modo_sistema() OR despacho_id = geex_despacho_actual())
    WITH CHECK (geex_modo_sistema() OR despacho_id = geex_despacho_actual());

-- Nueva lista desplegable en los despachos ya creados (los nuevos la reciben al crearse)
INSERT INTO valores_catalogo (id, despacho_id, catalogo_codigo, codigo, etiqueta, orden, activo, sistema)
SELECT gen_random_uuid(), d.id, 'TIPO_RESIDENCIA', v.codigo, v.etiqueta, v.orden, true, true
FROM despachos d
CROSS JOIN (VALUES
    ('NO_LUCRATIVA', 'Residencia temporal no lucrativa', 1),
    ('CUENTA_AJENA', 'Residencia temporal y trabajo por cuenta ajena', 2),
    ('CUENTA_PROPIA', 'Residencia temporal y trabajo por cuenta propia', 3),
    ('REAGRUPACION_FAMILIAR', 'Reagrupación familiar', 4),
    ('ARRAIGO_SOCIOLABORAL', 'Arraigo sociolaboral', 5),
    ('ARRAIGO_SOCIOFORMATIVO', 'Arraigo socioformativo', 6),
    ('ARRAIGO_SOCIAL', 'Arraigo social', 7),
    ('ARRAIGO_FAMILIAR', 'Arraigo familiar', 8),
    ('ARRAIGO_SEGUNDA_OPORTUNIDAD', 'Arraigo de segunda oportunidad', 9),
    ('FAMILIAR_ESPANOL', 'Familiar de persona con nacionalidad española', 10),
    ('CIRCUNSTANCIAS_EXCEPCIONALES', 'Circunstancias excepcionales', 11),
    ('ESTUDIOS', 'Estancia por estudios', 12),
    ('BUSQUEDA_EMPLEO', 'Búsqueda de empleo', 13),
    ('LARGA_DURACION', 'Larga duración', 14),
    ('LARGA_DURACION_UE', 'Larga duración-UE', 15),
    ('FAMILIAR_UE', 'Tarjeta de familiar de ciudadano de la Unión', 16),
    ('FAMILIAR_UE_PERMANENTE', 'Tarjeta de residencia permanente de familiar de ciudadano de la Unión', 17),
    ('CERTIFICADO_UE', 'Certificado de registro de ciudadano de la Unión', 18),
    ('INVERSOR', 'Residencia para inversores', 19),
    ('ALTA_CUALIFICACION', 'Profesional altamente cualificado o Tarjeta azul-UE', 20),
    ('EMPRENDEDOR', 'Actividad empresarial (emprendedores)', 21),
    ('TELETRABAJO', 'Teletrabajo de carácter internacional', 22),
    ('PROTECCION_INTERNACIONAL', 'Protección internacional', 23),
    ('OTRA', 'Otra', 24)) AS v (codigo, etiqueta, orden)
ON CONFLICT (despacho_id, catalogo_codigo, codigo) DO NOTHING;

-- Etiquetas corregidas según el art. 22 del Código Civil (solo si el despacho no las había cambiado)
UPDATE valores_catalogo SET etiqueta = 'Refugiado (5 años)'
WHERE catalogo_codigo = 'SUPUESTO_NACIONALIDAD' AND codigo = 'REFUGIADO_5'
  AND etiqueta = 'Refugiado o protección internacional (5 años)';
UPDATE valores_catalogo
SET etiqueta = 'Tutela, curatela representativa, guarda o acogimiento de español o institución española (1 año)'
WHERE catalogo_codigo = 'SUPUESTO_NACIONALIDAD' AND codigo = 'TUTELA_1'
  AND etiqueta = 'Tutela, guarda o acogimiento de español o institución española (1 año)';
