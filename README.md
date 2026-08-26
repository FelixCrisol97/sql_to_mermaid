# SQL to Mermaid

Aplicación de escritorio (JavaFX) que convierte scripts SQL (`CREATE TABLE` / `ALTER TABLE`) en diagramas [Mermaid](https://mermaid.js.org/): ER Diagram, Flowchart o Class Diagram. Pensada para generar rápido un diagrama de un esquema real (PostgreSQL, SQL Server o MySQL) sin tener que dibujarlo a mano.

## Requisitos

- Java 21
- Maven

## Compilar y ejecutar

```bash
mvn clean package
java -jar target/sql-to-mermaid.jar
```

O directamente en modo desarrollo, sin empaquetar:

```bash
mvn javafx:run
```

## Uso

1. Pegá el script SQL en el panel izquierdo, o cargalo con **"Cargar SQL"**.
2. Elegí el tipo de diagrama (ER Diagram / Flowchart / Class Diagram) y la dirección del layout (TB / LR).
3. Click en **"Generar Diagrama"**.
4. Copiá el resultado con **"Copiar Mermaid"** o guardalo como `.mmd` con **"Guardar .mmd"**.

El checkbox **"Ocultar tablas de unión"** colapsa las tablas de unión N:N (2 FKs, sin PK propia fuera de ellas) en una sola relación N:N directa entre las dos tablas que conecta, en vez de mostrar la tabla intermedia.

## Qué soporta

- **Dialectos**: PostgreSQL (`"comillas"`), SQL Server (`[corchetes]`, `[dbo].[Tabla]`), MySQL (`` `backticks` ``).
- **Nombres calificados por esquema** (`esquema.tabla`), incluyendo el caso de dos tablas con el mismo nombre en esquemas distintos (se desambiguan como `ESQUEMA_TABLA` en vez de fusionarse).
- **Primary keys, foreign keys y UNIQUE**, tanto inline como por `CONSTRAINT` / `PRIMARY KEY (...)` / `FOREIGN KEY (...) REFERENCES ...` a nivel de tabla.
- **FKs y PKs declaradas después, vía `ALTER TABLE ... ADD CONSTRAINT`** (el patrón típico de `pg_dump`).
- **Columnas agregadas después, vía `ALTER TABLE ... ADD [COLUMN] [IF NOT EXISTS] ...`**, incluyendo FK inline en la columna agregada.
- **FKs compuestas (multi-columna)**: se muestran como una sola relación etiquetada con todas las columnas, no una línea por columna.
- **Relaciones 1:1** (FK con `UNIQUE`), **1:N** y **N:N** (detectadas automáticamente a partir de tablas de unión).
- **Indicador `NOT NULL`** en las columnas (salvo en las que ya son PK, donde es redundante).
- **Tablas particionadas de PostgreSQL** (`PARTITION BY RANGE (...)`); las tablas hijas (`PARTITION OF`) se ignoran ya que no aportan columnas propias.
- Limpieza de comentarios (`--` y `/* */`) y filtrado de SQL dinámico (fragmentos con `||` o comillas sueltas, típicos de PL/pgSQL).

## Limitaciones conocidas

- No es un parser SQL completo (usa regex + balance de paréntesis), así que construcciones muy exóticas pueden no reconocerse.
- No soporta `VIEW`, índices, ni tipos `ENUM` como entidades propias.
- Una FK sin esquema explícito hacia un nombre de tabla ambiguo (mismo nombre en dos esquemas) se resuelve contra la primera tabla declarada, igual que haría cualquier motor sin un `search_path` resuelto.
- Todos los nombres se normalizan a MAYÚSCULAS en el diagrama.

## Estructura del proyecto

| Clase | Responsabilidad |
|---|---|
| `SqlToMermaidApp` | UI JavaFX (cargar/pegar SQL, opciones, generar, copiar, guardar) |
| `SqlToMermaidConverter` | Punto de entrada público: orquesta parser + generador |
| `SqlSchemaParser` | Parsea el SQL en `Table`/`Relation`, resuelve esquemas y detecta N:N |
| `MermaidGenerator` | Genera el texto Mermaid a partir del modelo ya parseado |
| `Table`, `Column`, `Relation`, `RelationType` | Modelo de datos interno |
| `ConversionResult` | Resultado expuesto por `convert()`: diagrama + conteos |

## Archivos de prueba (`src/main/resources/sql-files/`)

| Archivo | Qué ejercita |
|---|---|
| `casos_corregidos.sql` | Script combinado con todos los casos de esta lista, en uno solo |
| `alter_table_foreign_keys.sql` | FKs y PK compuesta declaradas vía `ALTER TABLE` |
| `many_to_many_junction.sql` | Tablas de unión N:N, incluida una con columnas de auditoría |
| `sqlserver_bracket_syntax.sql` | Sintaxis `[dbo].[Tabla]` de SQL Server |
| `check_constraints_and_defaults.sql` | `CHECK`, `DEFAULT` con funciones, `bit(1)`, `CREATE SEQUENCE` |
| `one_to_one_relations.sql` | Relaciones 1:1 inline y vía `ALTER TABLE` |
| `create_20_tablas.sql` | Script real grande (20 tablas) |
| `test-real-script.sql` | Fragmento de prueba más chico |

## Tests

```bash
mvn test
```
