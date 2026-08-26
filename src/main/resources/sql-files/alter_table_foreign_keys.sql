-- Patrón típico de pg_dump: las tablas se crean primero y las FKs
-- se declaran después vía ALTER TABLE ... ADD CONSTRAINT.
CREATE TABLE public.clientes (
    id_cliente integer NOT NULL,
    nombre character varying(120) NOT NULL,
    email character varying(150)
);

CREATE TABLE public.productos (
    id_producto integer NOT NULL,
    nombre character varying(120) NOT NULL,
    precio numeric(10,2) DEFAULT 0
);

CREATE TABLE public.pedidos (
    id_pedido integer NOT NULL,
    id_cliente integer NOT NULL,
    fecha_pedido date DEFAULT now(),
    total numeric(10,2) DEFAULT 0
);

CREATE TABLE public.pedido_detalle (
    id_pedido integer NOT NULL,
    id_producto integer NOT NULL,
    cantidad integer DEFAULT 1
);

ALTER TABLE ONLY public.clientes
    ADD CONSTRAINT clientes_pkey PRIMARY KEY (id_cliente);

ALTER TABLE ONLY public.productos
    ADD CONSTRAINT productos_pkey PRIMARY KEY (id_producto);

ALTER TABLE ONLY public.pedidos
    ADD CONSTRAINT pedidos_pkey PRIMARY KEY (id_pedido);

ALTER TABLE ONLY public.pedido_detalle
    ADD CONSTRAINT pedido_detalle_pkey PRIMARY KEY (id_pedido, id_producto);

ALTER TABLE ONLY public.pedidos
    ADD CONSTRAINT pedidos_cliente_fkey FOREIGN KEY (id_cliente) REFERENCES public.clientes(id_cliente);

ALTER TABLE ONLY public.pedido_detalle
    ADD CONSTRAINT pedido_detalle_pedido_fkey FOREIGN KEY (id_pedido) REFERENCES public.pedidos(id_pedido);

ALTER TABLE ONLY public.pedido_detalle
    ADD CONSTRAINT pedido_detalle_producto_fkey FOREIGN KEY (id_producto) REFERENCES public.productos(id_producto);
