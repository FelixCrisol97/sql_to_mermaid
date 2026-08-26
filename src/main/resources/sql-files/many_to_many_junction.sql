-- Caso N:N "de libro": tabla de unión con solo 2 FKs y PK compuesta.
CREATE TABLE public.alumnos (
    id_alumno integer PRIMARY KEY,
    nombre character varying(120)
);

CREATE TABLE public.cursos (
    id_curso integer PRIMARY KEY,
    titulo character varying(120)
);

CREATE TABLE public.alumno_curso (
    id_alumno integer REFERENCES public.alumnos(id_alumno),
    id_curso integer REFERENCES public.cursos(id_curso),
    PRIMARY KEY (id_alumno, id_curso)
);

-- Caso N:N "real": la tabla de unión trae columnas de auditoría además
-- de las 2 FKs. La heurística ya no exige un tope de columnas totales
-- (solo exactamente 2 FKs), así que esto también se colapsa en una
-- relación N:N entre alumnos y cursos.
CREATE TABLE public.inscripciones (
    id_alumno integer REFERENCES public.alumnos(id_alumno),
    id_curso integer REFERENCES public.cursos(id_curso),
    fecha_inscripcion timestamp without time zone DEFAULT now(),
    creado_por character varying(50) DEFAULT 'sistema'
);
