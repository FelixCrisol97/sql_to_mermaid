-- =====================================================================
-- Script único con todos los casos corregidos durante esta sesión.
-- Cada sección usa nombres de tabla distintos para que no se mezclen.
-- =====================================================================


-- ---------------------------------------------------------------------
-- 1) FKs y PK compuesta declaradas 100% vía ALTER TABLE
--    (patrón típico de pg_dump: las tablas primero, las FKs después).
--    order_items también es una tabla de unión real -> debería
--    colapsarse en una relación N:N entre customers y products.
-- ---------------------------------------------------------------------
CREATE TABLE public.customers (
    id_customer integer NOT NULL,
    name character varying(120) NOT NULL,
    email character varying(150)
);

CREATE TABLE public.products (
    id_product integer NOT NULL,
    name character varying(120) NOT NULL,
    price numeric(10,2) DEFAULT 0
);

CREATE TABLE public.orders (
    id_order integer NOT NULL,
    id_customer integer NOT NULL,
    order_date date DEFAULT now(),
    total numeric(10,2) DEFAULT 0
);

CREATE TABLE public.order_items (
    id_order integer NOT NULL,
    id_product integer NOT NULL,
    quantity integer DEFAULT 1
);

ALTER TABLE ONLY public.customers
    ADD CONSTRAINT customers_pkey PRIMARY KEY (id_customer);

ALTER TABLE ONLY public.products
    ADD CONSTRAINT products_pkey PRIMARY KEY (id_product);

ALTER TABLE ONLY public.orders
    ADD CONSTRAINT orders_pkey PRIMARY KEY (id_order);

ALTER TABLE ONLY public.order_items
    ADD CONSTRAINT order_items_pkey PRIMARY KEY (id_order, id_product);

ALTER TABLE ONLY public.orders
    ADD CONSTRAINT orders_customer_fkey FOREIGN KEY (id_customer) REFERENCES public.customers(id_customer);

ALTER TABLE ONLY public.order_items
    ADD CONSTRAINT order_items_order_fkey FOREIGN KEY (id_order) REFERENCES public.orders(id_order);

ALTER TABLE ONLY public.order_items
    ADD CONSTRAINT order_items_product_fkey FOREIGN KEY (id_product) REFERENCES public.products(id_product);


-- ---------------------------------------------------------------------
-- 2) Tabla de unión "real" con columnas de auditoría además de las 2 FKs
--    y sin PK propia. Con la heurística relajada, debe seguir
--    detectándose como N:N entre students y courses.
-- ---------------------------------------------------------------------
CREATE TABLE public.students (
    id_student integer PRIMARY KEY,
    name character varying(120)
);

CREATE TABLE public.courses (
    id_course integer PRIMARY KEY,
    title character varying(120)
);

CREATE TABLE public.enrollments (
    id_student integer REFERENCES public.students(id_student),
    id_course integer REFERENCES public.courses(id_course),
    enrolled_at timestamp without time zone DEFAULT now(),
    created_by character varying(50) DEFAULT 'system'
);


-- ---------------------------------------------------------------------
-- 3) Entidad real con 2 FKs no relacionadas entre sí (auto-referencia +
--    departamento). Tiene su propia PK (id serial), así que NO debe
--    tratarse como tabla de unión ni colapsarse en una relación N:N.
-- ---------------------------------------------------------------------
CREATE TABLE public.departments (
    id_department integer PRIMARY KEY,
    name character varying(100)
);

CREATE TABLE public.employees (
    id_employee integer PRIMARY KEY,
    id_department integer REFERENCES public.departments(id_department),
    id_manager integer REFERENCES public.employees(id_employee),
    name character varying(100)
);


-- ---------------------------------------------------------------------
-- 4) Sintaxis estilo SQL Server: corchetes, esquema [dbo], FK inline
--    y UNIQUE agregado después vía ALTER TABLE.
-- ---------------------------------------------------------------------
CREATE TABLE [dbo].[Sucursales] (
    [IdSucursal] [int] NOT NULL PRIMARY KEY,
    [Nombre] [varchar](100) NOT NULL
);

CREATE TABLE [dbo].[Empleados] (
    [IdEmpleado] [int] NOT NULL PRIMARY KEY,
    [IdSucursal] [int] NOT NULL,
    [Nombre] [varchar](100) NOT NULL,
    CONSTRAINT [FK_Empleados_Sucursales] FOREIGN KEY ([IdSucursal]) REFERENCES [dbo].[Sucursales]([IdSucursal])
);

ALTER TABLE [dbo].[Empleados]
    ADD CONSTRAINT [UQ_Empleados_Nombre] UNIQUE ([Nombre]);


-- ---------------------------------------------------------------------
-- 5) DEFAULT con funciones/casts, CHECK con ARRAY[...], tipo bit(1),
--    CREATE SEQUENCE (debe ignorarse) y FK vía ALTER TABLE hacia una
--    tabla con CHECK constraints.
-- ---------------------------------------------------------------------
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


-- ---------------------------------------------------------------------
-- 6) Relaciones 1:1 vía FK con UNIQUE, tanto inline como declaradas
--    después con ALTER TABLE (UNIQUE primero, FOREIGN KEY después).
-- ---------------------------------------------------------------------
CREATE TABLE public.usuarios (
    id_usuario integer PRIMARY KEY,
    correo character varying(150) UNIQUE NOT NULL
);

CREATE TABLE public.perfiles (
    id_usuario integer UNIQUE REFERENCES public.usuarios(id_usuario),
    biografia text,
    avatar_url character varying(300)
);

CREATE TABLE public.credenciales (
    id_usuario integer NOT NULL,
    hash_password character varying(255) NOT NULL
);

ALTER TABLE ONLY public.credenciales
    ADD CONSTRAINT credenciales_usuario_unique UNIQUE (id_usuario);

ALTER TABLE ONLY public.credenciales
    ADD CONSTRAINT credenciales_usuario_fkey FOREIGN KEY (id_usuario) REFERENCES public.usuarios(id_usuario);


-- ---------------------------------------------------------------------
-- 7) Mismo nombre de tabla en dos esquemas distintos. Antes se
--    fusionaban perdiendo columnas; ahora deben verse como
--    PUBLIC_CLIENTES y STAGING_CLIENTES por separado.
-- ---------------------------------------------------------------------
CREATE TABLE public.clientes (
    id_cliente integer PRIMARY KEY,
    nombre character varying(120)
);

CREATE TABLE staging.clientes (
    id_cliente integer PRIMARY KEY,
    email_temporal character varying(150)
);

CREATE TABLE public.pedidos (
    id_pedido integer PRIMARY KEY,
    id_cliente integer REFERENCES public.clientes(id_cliente)
);


-- ---------------------------------------------------------------------
-- 8) Tabla particionada de PostgreSQL. La cláusula "PARTITION BY RANGE
--    (fecha)" viene después del cierre de la lista de columnas y trae
--    sus propios paréntesis: antes esto corrompía el parseo de la
--    última columna. La tabla hija "PARTITION OF" no tiene columnas
--    propias (las hereda del padre) y debe ignorarse, no aparecer como
--    una tabla vacía.
-- ---------------------------------------------------------------------
CREATE TABLE public.ventas (
    id_venta integer NOT NULL,
    fecha date NOT NULL,
    monto numeric(10,2) DEFAULT 0
) PARTITION BY RANGE (fecha);

CREATE TABLE public.ventas_2024 PARTITION OF public.ventas
    FOR VALUES FROM ('2024-01-01') TO ('2025-01-01');


-- ---------------------------------------------------------------------
-- 9) Sintaxis estilo MySQL: identificadores entre backticks, incluido
--    uno con espacio adentro, y FK vía CONSTRAINT ... FOREIGN KEY.
-- ---------------------------------------------------------------------
CREATE TABLE `tienda`.`usuarios_mysql` (
    `id` INT NOT NULL PRIMARY KEY,
    `nombre completo` VARCHAR(100) NOT NULL
);

CREATE TABLE `pedidos_mysql` (
    `id` INT NOT NULL PRIMARY KEY,
    `id_usuario` INT,
    FOREIGN KEY (`id_usuario`) REFERENCES `tienda`.`usuarios_mysql`(`id`)
);


-- ---------------------------------------------------------------------
-- 10) Columnas agregadas después vía ALTER TABLE ADD [COLUMN], incluida
--     una con FK inline. Antes desaparecían del diagrama por completo.
-- ---------------------------------------------------------------------
CREATE TABLE public.categorias (
    id integer PRIMARY KEY,
    nombre character varying(100)
);

CREATE TABLE public.productos_catalogo (
    id integer PRIMARY KEY,
    nombre character varying(100)
);

ALTER TABLE public.productos_catalogo ADD COLUMN precio numeric(10,2) DEFAULT 0;
ALTER TABLE public.productos_catalogo ADD stock integer DEFAULT 0 NOT NULL;
ALTER TABLE public.productos_catalogo ADD COLUMN IF NOT EXISTS id_categoria integer REFERENCES public.categorias(id);


-- ---------------------------------------------------------------------
-- 11) FK compuesta (multi-columna): debe verse como UNA sola relación
--     etiquetada con ambas columnas, no una línea duplicada por columna.
-- ---------------------------------------------------------------------
CREATE TABLE public.tenants (
    tenant_id integer,
    region_id integer,
    PRIMARY KEY (tenant_id, region_id)
);

CREATE TABLE public.tenant_accounts (
    id integer PRIMARY KEY,
    tenant_id integer,
    region_id integer,
    FOREIGN KEY (tenant_id, region_id) REFERENCES public.tenants(tenant_id, region_id)
);
