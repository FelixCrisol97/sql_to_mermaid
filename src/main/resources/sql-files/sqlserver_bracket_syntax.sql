-- Sintaxis estilo SQL Server: corchetes, esquema [dbo], FK inline
-- y FK/UNIQUE agregadas después vía ALTER TABLE.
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
