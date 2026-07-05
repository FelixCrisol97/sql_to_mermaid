-- Fragmento del script real de PostgreSQL
CREATE TABLE public.mumovimientoscifrasmuebles (
    tienda smallint DEFAULT 0 NOT NULL,
    idmovimiento smallint DEFAULT 0 NOT NULL,
    fecha timestamp without time zone DEFAULT now() NOT NULL,
    folioinicial integer DEFAULT 0,
    foliofinal integer DEFAULT 0,
    unidades integer DEFAULT 0,
    importetotal integer DEFAULT 0,
    unidadesudis integer DEFAULT 0,
    keyx integer NOT NULL,
    num_unidadesentregatda integer DEFAULT 0 NOT NULL
);

CREATE TABLE public.ctl_versiones_scripts (
    nu_folio integer,
    de_nombre character varying(300),
    de_md5 character varying(100),
    fec_movto timestamp without time zone
);

CREATE TABLE public.muregdm (
    codigo integer NOT NULL,
    existencia smallint DEFAULT 0 NOT NULL,
    modoentrega character(1),
    impnal character(1),
    stock smallint DEFAULT 0,
    tipo smallint,
    agotado character(1),
    fecha date,
    keyx bigint NOT NULL,
    tienda integer NOT NULL
);
