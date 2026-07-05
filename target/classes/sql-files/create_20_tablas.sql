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

CREATE TABLE public.muregdm (

    codigo integer DEFAULT 0,
    existencia smallint DEFAULT 0,
    modoentrega character(1) DEFAULT '0'::bpchar,
    impnal character(1) DEFAULT '0'::bpchar,
    stock smallint DEFAULT 0,
    tipo smallint DEFAULT 0,
    agotado character(1) DEFAULT '0'::bpchar,
    fecha date DEFAULT now(),
    keyx bigint NOT NULL,
    tienda integer DEFAULT 0 NOT NULL

);

CREATE TABLE public.muregst (

    tienda smallint DEFAULT 0,
    fecha date DEFAULT now(),
    codigo integer DEFAULT 0,
    referencia integer DEFAULT 0,
    cantidad integer DEFAULT 0,
    keyx integer NOT NULL

);

CREATE TABLE public.muregux (

    tienda smallint DEFAULT 0,
    fecha date DEFAULT now(),
    vale integer DEFAULT 0,
    dcf integer DEFAULT 0,
    articulo character(10) DEFAULT ' '::bpchar,
    marca character(10) DEFAULT ' '::bpchar,
    modelo character(20) DEFAULT ' '::bpchar,
    preciovtaudi integer DEFAULT 0,
    keyx integer NOT NULL,
    codigonuevo integer DEFAULT 0,
    fechareferencia date DEFAULT now(),
    quincenas smallint DEFAULT 0,
    fechaaltatda date DEFAULT now()

);

CREATE TABLE public.boderroresdesistema (

    nombredefuncion character(50),
    consulta character(5000),
    fechadeerror timestamp without time zone DEFAULT now(),
    tienda integer DEFAULT 0 NOT NULL,
    flagerror smallint DEFAULT 0 NOT NULL,
    keyx integer NOT NULL

);

CREATE TABLE public.cat_estatus_depuracion (

    idu_estatus_depuracion smallint NOT NULL,
    des_estatus_depuracion character varying(120) NOT NULL,
    bit_activo smallint DEFAULT 1 NOT NULL

);

CREATE TABLE public.cat_tipo_depuracion (

    idu_tipo_depuracion smallint NOT NULL,
    des_tipo_depuracion character varying(120) NOT NULL,
    bit_activo smallint DEFAULT 1 NOT NULL

);

CREATE TABLE public.ctl_catalogo_depuracion (

    idu integer NOT NULL,
    descripcion text DEFAULT ''::text NOT NULL,
    valor integer DEFAULT 0 NOT NULL

);

CREATE TABLE public.ctl_configuraciones_depuracion (

    idu_tabla integer NOT NULL,
    nom_base_datos character varying(120) DEFAULT 'NA'::character varying NOT NULL,
    nom_tabla character varying(120) DEFAULT 'NA'::character varying NOT NULL,
    nom_campo_criterio character varying(120) DEFAULT 'NA'::character varying NOT NULL,
    idu_tipo_depuracion smallint DEFAULT 1 NOT NULL,
    can_depuracion smallint DEFAULT 1,
    bit_depuracion_activo smallint DEFAULT 1,
    fec_registro timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    fec_actualizacion timestamp without time zone DEFAULT CURRENT_TIMESTAMP,
    fec_inactivo timestamp without time zone,
    filtro_adicional smallint DEFAULT 0 NOT NULL,
    filtro_depuracion text DEFAULT ''::text,
    operador_logico character varying(10) DEFAULT 'AND'::character varying NOT NULL,
    ejecutar_filtro_diario smallint DEFAULT 1 NOT NULL,
    cantidadregistroxbloque bigint DEFAULT 0,
    CONSTRAINT chk_bit_depuracion_activo CHECK ((bit_depuracion_activo = ANY (ARRAY[0, 1]))),
    CONSTRAINT chk_can_depuracion CHECK ((can_depuracion > 0)),
    CONSTRAINT chk_ejecutar_filtro_diario CHECK ((ejecutar_filtro_diario = ANY (ARRAY[0, 1]))),
    CONSTRAINT chk_filtro_adicional CHECK ((filtro_adicional = ANY (ARRAY[0, 1]))),
    CONSTRAINT chk_operador_logico CHECK (((operador_logico)::text = ANY (ARRAY['AND'::text, 'OR'::text])))

);

CREATE TABLE public.ctl_ejecuciones_depuracion (

    idu_ejecucion integer DEFAULT nextval('public.seq_id_ejecucion'::regclass) NOT NULL,
    idu_tabla integer NOT NULL,
    nom_tabla character varying(120) NOT NULL,
    fec_ejecucion timestamp without time zone NOT NULL,
    idu_estatus smallint NOT NULL,
    can_filas_inicial bigint NOT NULL,
    can_filas_para_depurar bigint NOT NULL,
    can_filas_depuradas bigint NOT NULL,
    usr_ejecutor character varying(128) NOT NULL,
    fec_inicio timestamp without time zone NOT NULL,
    fec_fin timestamp without time zone,
    fec_caducidad_registro timestamp without time zone NOT NULL,
    ref_mensaje text

);

CREATE TABLE public.ctl_facturaregaloshistorial (

    num_tienda smallint DEFAULT 0 NOT NULL,
    num_factura integer DEFAULT 0 NOT NULL,
    fec_fecha date DEFAULT now() NOT NULL,
    num_codigoprincipal integer DEFAULT 0 NOT NULL,
    num_codigo integer DEFAULT 0 NOT NULL,
    num_cantidad smallint DEFAULT 0 NOT NULL,
    imp_precio integer DEFAULT 0 NOT NULL,
    clv_quienentrega character(1) DEFAULT ''::bpchar NOT NULL,
    fec_fechamovto timestamp without time zone DEFAULT now() NOT NULL,
    idu_keyx integer NOT NULL

);

CREATE TABLE public.ctl_pendienteentregatda (

    num_tienda integer DEFAULT 0 NOT NULL,
    num_factura integer DEFAULT 0 NOT NULL,
    idu_cliente integer DEFAULT 0 NOT NULL,
    opc_recogecliente smallint DEFAULT 0 NOT NULL,
    idu_tipoventa smallint DEFAULT 0 NOT NULL,
    nom_nombrerecoge character(15) DEFAULT ''::bpchar NOT NULL,
    nom_apellidopaternorecoge character(15) DEFAULT ''::bpchar NOT NULL,
    nom_apellidomaternorecoge character(15) DEFAULT ''::bpchar NOT NULL,
    fec_fechaventa date DEFAULT '1900-01-01'::date NOT NULL,
    fec_fechamovto timestamp without time zone DEFAULT '1900-01-01 00:00:00'::timestamp without time zone NOT NULL,
    sec_keyx bigint DEFAULT 0 NOT NULL

);

CREATE TABLE public.ctl_pendienteentregatdadetalle (

    num_tienda integer DEFAULT 0 NOT NULL,
    num_factura integer DEFAULT 0 NOT NULL,
    num_codigo integer DEFAULT 0 NOT NULL,
    num_cantidad smallint DEFAULT 0 NOT NULL,
    num_cvesort smallint DEFAULT 0 NOT NULL,
    num_estatus smallint DEFAULT 0 NOT NULL,
    des_quienentrega character(2) DEFAULT ''::bpchar NOT NULL,
    num_tiendaentrega integer DEFAULT 0 NOT NULL,
    fec_fechaentregapropuesta date DEFAULT '1900-01-01'::date NOT NULL,
    fec_fechaentregarealizada date DEFAULT '1900-01-01'::date NOT NULL,
    des_serie character(25) DEFAULT ''::bpchar NOT NULL,
    opc_flagcorreo smallint DEFAULT 0 NOT NULL,
    fec_fechaactualizacion date DEFAULT '1900-01-01'::date NOT NULL,
    num_referenciats integer DEFAULT 0 NOT NULL,
    sec_keyx bigint DEFAULT 0 NOT NULL

);

CREATE TABLE public.ctl_ventascaidasclientehistorial (

    folio bigint DEFAULT 0,
    cliente integer DEFAULT 0,
    saldototal integer DEFAULT 0,
    vencidototal integer DEFAULT 0,
    situacionespecial character(1) DEFAULT ' '::bpchar,
    causasituacionespecial smallint DEFAULT 0,
    puntualidad character(1) DEFAULT ' '::bpchar,
    fecha date DEFAULT now(),
    tienda smallint DEFAULT 0

);

CREATE TABLE public.ctl_ventascaidasfacturadetallehistorial (

    folio bigint DEFAULT 0,
    sku integer DEFAULT 0,
    cantidad smallint DEFAULT 0,
    flagriesgo smallint DEFAULT 0,
    fechaentrega date DEFAULT now(),
    quienentrega character(1) DEFAULT ' '::bpchar,
    dcf integer DEFAULT 0,
    fecha date DEFAULT now(),
    tienda smallint DEFAULT 0

);

CREATE TABLE public.ctl_ventascaidasfacturahistorial (

    folio bigint DEFAULT 0,
    foliofactura integer DEFAULT 0,
    pipropuesto integer DEFAULT 0,
    picliente integer DEFAULT 0,
    importeventa integer DEFAULT 0,
    fecha date DEFAULT now(),
    tienda smallint DEFAULT 0

);

CREATE TABLE public.ctl_ventascaidashistorial (

    folio bigint DEFAULT 0,
    tipomovimiento smallint DEFAULT 0,
    causa smallint DEFAULT 0,
    tienda smallint DEFAULT 0,
    area character(1) DEFAULT ' '::bpchar,
    caja smallint DEFAULT 0,
    huellainvalida smallint DEFAULT 0,
    tarjetarechazada smallint DEFAULT 0,
    fechainiciaventa timestamp without time zone DEFAULT now(),
    fechaterminaventa timestamp without time zone DEFAULT now(),
    fecha date DEFAULT now()

);

CREATE TABLE public.ctl_ventascaidastramitehistorial (

    folio bigint DEFAULT 0,
    foliotramite integer DEFAULT 0,
    condicionestramite character(30) DEFAULT ' '::bpchar,
    respcredito1 smallint DEFAULT 0,
    respcredito2 smallint DEFAULT 0,
    picredito integer DEFAULT 0,
    fechainiciatramite timestamp without time zone DEFAULT now(),
    fechaterminatramite timestamp without time zone DEFAULT now(),
    fecha date DEFAULT now(),
    tienda smallint DEFAULT 0

);

CREATE TABLE public.ctl_versiones_scripts (

    nu_folio integer DEFAULT 0,
    de_nombre character varying(300) DEFAULT ''::character varying,
    de_md5 character varying(100) DEFAULT ''::character varying,
    fec_movto timestamp without time zone DEFAULT now()

);

CREATE TABLE public.ctldepuracionregionalhistorico (

    tabla character varying(50) NOT NULL,
    num_registrosdepurados bigint NOT NULL,
    fec_registro timestamp without time zone NOT NULL,
    depurado bit(1) NOT NULL,
    descripcion character varying(300),
    hora_inicio timestamp without time zone,
    hora_fin timestamp without time zone

);

