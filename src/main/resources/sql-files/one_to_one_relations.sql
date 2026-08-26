-- Relación 1:1 vía FK con UNIQUE, tanto inline como declarada
-- después con ALTER TABLE.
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
