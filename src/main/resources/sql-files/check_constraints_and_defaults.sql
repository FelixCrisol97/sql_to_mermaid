-- Casos reales de PostgreSQL (tomados del patrón del script de 20 tablas):
-- DEFAULT con funciones y casts, CHECK con ARRAY[...], tipo bit(1)
-- y FK declarada vía ALTER TABLE hacia una tabla con CHECK constraints.
CREATE SEQUENCE public.seq_id_ejecucion;

CREATE TABLE public.ctl_configuraciones_depuracion (
    idu_tabla integer NOT NULL,
    nom_tabla character varying(120) DEFAULT 'NA'::character varying NOT NULL,
    can_depuracion smallint DEFAULT 1,
    bit_depuracion_activo smallint DEFAULT 1,
    operador_logico character varying(10) DEFAULT 'AND'::character varying NOT NULL,
    CONSTRAINT pk_ctl_configuraciones_depuracion PRIMARY KEY (idu_tabla),
    CONSTRAINT chk_bit_depuracion_activo CHECK ((bit_depuracion_activo = ANY (ARRAY[0, 1]))),
    CONSTRAINT chk_operador_logico CHECK (((operador_logico)::text = ANY (ARRAY['AND'::text, 'OR'::text])))
);

CREATE TABLE public.ctl_ejecuciones_depuracion (
    idu_ejecucion integer DEFAULT nextval('public.seq_id_ejecucion'::regclass) NOT NULL,
    idu_tabla integer NOT NULL,
    fec_ejecucion timestamp without time zone NOT NULL,
    ref_mensaje text
);

CREATE TABLE public.ctldepuracionregionalhistorico (
    tabla character varying(50) NOT NULL,
    depurado bit(1) NOT NULL,
    descripcion character varying(300)
);

ALTER TABLE ONLY public.ctl_ejecuciones_depuracion
    ADD CONSTRAINT ctl_ejecuciones_depuracion_pkey PRIMARY KEY (idu_ejecucion);

ALTER TABLE ONLY public.ctl_ejecuciones_depuracion
    ADD CONSTRAINT ctl_ejecuciones_depuracion_tabla_fkey FOREIGN KEY (idu_tabla) REFERENCES public.ctl_configuraciones_depuracion(idu_tabla);
