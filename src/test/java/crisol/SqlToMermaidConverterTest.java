package crisol;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SqlToMermaidConverterTest {

    @Test
    void testBasicTableParsing() {
        String sql = """
            CREATE TABLE users (
                id SERIAL PRIMARY KEY,
                name VARCHAR(100) NOT NULL,
                email VARCHAR(100) UNIQUE
            );
            """;
        
        ConversionResult result = SqlToMermaidConverter.convert(sql, "ER Diagram", "TB", false);
        
        assertEquals(1, result.getTableCount(), "Should parse 1 table");
        assertTrue(result.getMermaidDiagram().contains("USERS"), "Diagram should contain USERS table");
    }

    @Test
    void testQuotedTableNames() {
        String sql = """
            CREATE TABLE "User Account" (
                id INTEGER PRIMARY KEY,
                "user name" VARCHAR(50)
            );
            """;
        
        ConversionResult result = SqlToMermaidConverter.convert(sql, "ER Diagram", "TB", false);
        
        assertEquals(1, result.getTableCount(), "Should parse quoted table name");
        assertTrue(result.getMermaidDiagram().contains("USER ACCOUNT"), "Should normalize quoted names");
    }

    @Test
    void testForeignKeyRelations() {
        String sql = """
            CREATE TABLE authors (
                id SERIAL PRIMARY KEY,
                name VARCHAR(100)
            );
            
            CREATE TABLE books (
                id SERIAL PRIMARY KEY,
                author_id INTEGER REFERENCES authors(id),
                title VARCHAR(200)
            );
            """;
        
        ConversionResult result = SqlToMermaidConverter.convert(sql, "ER Diagram", "TB", false);
        
        assertEquals(2, result.getTableCount(), "Should parse 2 tables");
        assertEquals(1, result.getRelationCount(), "Should detect 1 foreign key relation");
    }

    @Test
    void testCompositePrimaryKey() {
        String sql = """
            CREATE TABLE order_items (
                order_id INTEGER,
                product_id INTEGER,
                quantity INTEGER,
                PRIMARY KEY (order_id, product_id)
            );
            """;
        
        ConversionResult result = SqlToMermaidConverter.convert(sql, "ER Diagram", "TB", false);
        
        assertEquals(1, result.getTableCount(), "Should parse table with composite PK");
        assertTrue(result.getMermaidDiagram().contains("PK"), "Should mark primary key columns");
    }

    @Test
    void testForeignKeyConstraint() {
        String sql = """
            CREATE TABLE orders (
                id SERIAL PRIMARY KEY,
                customer_id INTEGER,
                FOREIGN KEY (customer_id) REFERENCES customers(id)
            );
            """;
        
        ConversionResult result = SqlToMermaidConverter.convert(sql, "ER Diagram", "TB", false);
        
        assertEquals(1, result.getTableCount(), "Should parse table with FK constraint");
        assertEquals(1, result.getRelationCount(), "Should detect FK constraint relation");
    }

    @Test
    void testManyToManyDetection() {
        String sql = """
            CREATE TABLE students (
                id SERIAL PRIMARY KEY,
                name VARCHAR(100)
            );
            
            CREATE TABLE courses (
                id SERIAL PRIMARY KEY,
                title VARCHAR(100)
            );
            
            CREATE TABLE enrollments (
                student_id INTEGER REFERENCES students(id),
                course_id INTEGER REFERENCES courses(id),
                PRIMARY KEY (student_id, course_id)
            );
            """;
        
        ConversionResult result = SqlToMermaidConverter.convert(sql, "ER Diagram", "TB", false);
        
        assertEquals(3, result.getTableCount(), "Should parse all 3 tables when not hiding junction tables");
        assertTrue(result.getRelationCount() >= 2, "Should detect relations through junction table");
    }

    @Test
    void testManyToManyWithHiddenJunctionTable() {
        String sql = """
            CREATE TABLE students (
                id SERIAL PRIMARY KEY,
                name VARCHAR(100)
            );
            
            CREATE TABLE courses (
                id SERIAL PRIMARY KEY,
                title VARCHAR(100)
            );
            
            CREATE TABLE enrollments (
                student_id INTEGER REFERENCES students(id),
                course_id INTEGER REFERENCES courses(id),
                PRIMARY KEY (student_id, course_id)
            );
            """;
        
        ConversionResult resultHidden = SqlToMermaidConverter.convert(sql, "ER Diagram", "TB", true);
        
        assertEquals(2, resultHidden.getTableCount(), "Should hide junction table");
        assertEquals(1, resultHidden.getRelationCount(), "Should have N:N relation between main tables");
    }

    @Test
    void testCommentsAreIgnored() {
        String sql = """
            -- This is a single line comment
            CREATE TABLE products (
                id SERIAL PRIMARY KEY, -- inline comment
                name VARCHAR(100),
                /* Multi-line comment
                   spanning several lines */
                price DECIMAL(10, 2)
            );
            """;
        
        ConversionResult result = SqlToMermaidConverter.convert(sql, "ER Diagram", "TB", false);
        
        assertEquals(1, result.getTableCount(), "Should parse table ignoring comments");
        assertFalse(result.getMermaidDiagram().contains("comment"), "Comments should not appear in diagram");
    }

    @Test
    void testIfNotExists() {
        String sql = """
            CREATE TABLE IF NOT EXISTS users (
                id SERIAL PRIMARY KEY,
                username VARCHAR(50)
            );
            """;
        
        ConversionResult result = SqlToMermaidConverter.convert(sql, "ER Diagram", "TB", false);
        
        assertEquals(1, result.getTableCount(), "Should parse CREATE TABLE IF NOT EXISTS");
    }

    @Test
    void testMultipleColumnConstraints() {
        String sql = """
            CREATE TABLE employees (
                id SERIAL,
                email VARCHAR(100) NOT NULL UNIQUE,
                department_id INTEGER,
                manager_id INTEGER REFERENCES employees(id),
                CONSTRAINT pk_employees PRIMARY KEY (id),
                CONSTRAINT fk_department FOREIGN KEY (department_id) REFERENCES departments(id)
            );
            """;
        
        ConversionResult result = SqlToMermaidConverter.convert(sql, "ER Diagram", "TB", false);
        
        assertEquals(1, result.getTableCount(), "Should parse table with multiple constraints");
        assertEquals(2, result.getRelationCount(), "Should detect self-reference and FK");
    }

    @Test
    void testFlowchartDiagram() {
        String sql = """
            CREATE TABLE users (
                id SERIAL PRIMARY KEY,
                name VARCHAR(100)
            );
            """;
        
        ConversionResult result = SqlToMermaidConverter.convert(sql, "Flowchart", "LR", false);
        
        assertTrue(result.getMermaidDiagram().startsWith("flowchart LR"), "Should generate flowchart diagram");
    }

    @Test
    void testClassDiagram() {
        String sql = """
            CREATE TABLE users (
                id SERIAL PRIMARY KEY,
                name VARCHAR(100)
            );
            """;
        
        ConversionResult result = SqlToMermaidConverter.convert(sql, "Class Diagram", "TB", false);
        
        assertTrue(result.getMermaidDiagram().startsWith("classDiagram"), "Should generate class diagram");
    }

    @Test
    void testEmptyInput() {
        String sql = "";
        
        ConversionResult result = SqlToMermaidConverter.convert(sql, "ER Diagram", "TB", false);
        
        assertEquals(0, result.getTableCount(), "Empty SQL should produce 0 tables");
        assertEquals(0, result.getRelationCount(), "Empty SQL should produce 0 relations");
    }

    @Test
    void testOneToOneRelation() {
        String sql = """
            CREATE TABLE users (
                id SERIAL PRIMARY KEY,
                email VARCHAR(100) UNIQUE
            );
            
            CREATE TABLE profiles (
                user_id INTEGER UNIQUE REFERENCES users(id),
                bio TEXT
            );
            """;
        
        ConversionResult result = SqlToMermaidConverter.convert(sql, "ER Diagram", "TB", false);
        
        assertEquals(2, result.getTableCount(), "Should parse 2 tables");
        assertTrue(result.getMermaidDiagram().contains("||--||"), "Should detect 1:1 relation with UNIQUE FK");
    }

    @Test
    void testBracketSyntaxCompatibility() {
        // Test SQL Server-style bracket syntax for non-standard input
        String sql = """
            CREATE TABLE [dbo].[CtlVentasPorTiendaCaja](
                [NumTienda] [smallint] NOT NULL,
                [NumCaja] [smallint] NOT NULL,
                [FechaVenta] [datetime] NOT NULL,
                [Unidades] [int] NOT NULL,
                [Venta] [int] NOT NULL,
                [Utilidad] [float] NULL,
                [UtilidadAnterior] [int] NULL
            );
            """;
        
        ConversionResult result = SqlToMermaidConverter.convert(sql, "ER Diagram", "TB", false);
        
        assertEquals(1, result.getTableCount(), "Should parse table with bracket syntax");
        String diagram = result.getMermaidDiagram();
        assertTrue(diagram.contains("CTLVENTASPORTIENDACAJA"), "Should normalize table name without schema/brackets");
        assertFalse(diagram.contains("["), "Should not contain brackets in output");
        assertFalse(diagram.contains("DBO."), "Should not contain schema prefix");
    }

    @Test
    void testSchemaQualifiedNames() {
        String sql = """
            CREATE TABLE schema1.users (
                id INTEGER PRIMARY KEY,
                name VARCHAR(100)
            );
            
            CREATE TABLE "schema2"."products" (
                id INTEGER PRIMARY KEY,
                user_id INTEGER REFERENCES schema1.users(id)
            );
            """;
        
        ConversionResult result = SqlToMermaidConverter.convert(sql, "ER Diagram", "TB", false);
        
        assertEquals(2, result.getTableCount(), "Should parse schema-qualified tables");
        String diagram = result.getMermaidDiagram();
        assertTrue(diagram.contains("USERS"), "Should extract table name from schema.table");
        assertTrue(diagram.contains("PRODUCTS"), "Should extract table name from quoted schema.table");
        assertEquals(1, result.getRelationCount(), "Should detect FK with schema-qualified reference");
    }

    @Test
    void testIgnoreDynamicSqlTables() {
        // Simula SQL dinámico con concatenación PL/pgSQL
        String sql = """
            CREATE TABLE '||sNombreTabla||' (
                tipoServicio INTEGER,
                desTipo CHARACTER VARYING(2)
            );
            
            CREATE TABLE ' (
                campo1 INTEGER
            );
            
            -- Tabla válida para verificar que no se ignora todo
            CREATE TABLE usuarios (
                id INTEGER PRIMARY KEY,
                nombre VARCHAR(100)
            );
            
            -- Otra tabla con SQL dinámico
            CREATE TABLE '||variable||' AS varchar) AS documento;
            
            -- Tabla duplicada (debe ignorarse la segunda)
            CREATE TABLE usuarios (
                id INTEGER PRIMARY KEY,
                email VARCHAR(100)
            );
            """;
        
        ConversionResult result = SqlToMermaidConverter.convert(sql, "ER Diagram", "TB", false);
        
        // Solo debe detectar la tabla válida "usuarios" una vez
        assertEquals(1, result.getTableCount(), "Should only parse valid tables and deduplicate");
        String diagram = result.getMermaidDiagram();
        assertTrue(diagram.contains("USUARIOS"), "Should contain valid table");
        assertFalse(diagram.contains("||"), "Should not contain dynamic SQL concatenation");
        assertFalse(diagram.contains("SNOMBRETABLA"), "Should not contain variable names from dynamic SQL");
        // No verificamos comillas en general porque pueden aparecer en tipos de datos
        // Verificamos que no haya nombres de tabla inválidos
        assertFalse(diagram.contains("' {"), "Should not contain invalid table names starting with quotes");
    }
    
    @Test
    void testIgnoreTablesWithInvalidColumns() {
        // Simula tablas con columnas problemáticas o vacías
        String sql = """
            -- Tabla con columnas válidas
            CREATE TABLE productos (
                id INTEGER PRIMARY KEY,
                nombre VARCHAR(100)
            );
            
            -- Tabla sin definición válida de columnas
            CREATE TABLE tabla_vacia (
            );
            
            -- Tabla con columnas que tienen SQL dinámico
            CREATE TABLE tabla_dinamica (
                '||campo1||' INTEGER,
                campo2 VARCHAR(50)
            );
            
            -- Tabla con caracteres problemáticos en tipos
            CREATE TABLE tabla_problematica (
                campo1 VARCHAR{50},
                campo2 INTEGER|BIGINT
            );
            """;
        
        ConversionResult result = SqlToMermaidConverter.convert(sql, "ER Diagram", "TB", false);
        
        // El parser filtra columnas inválidas pero mantiene tablas con al menos una columna válida
        String diagram = result.getMermaidDiagram();
        assertTrue(diagram.contains("PRODUCTOS"), "Should contain valid table");
        assertTrue(diagram.contains("ID"), "Should contain valid columns");
        assertTrue(diagram.contains("NOMBRE"), "Should contain valid columns");
        
        // Verificar que no hay bloques vacíos (TABLA_VACIA se rechaza completamente)
        assertFalse(diagram.contains("TABLA_VACIA {"), "Should not contain empty table blocks");
        
        // TABLA_DINAMICA aparece con campo2 (campo1 con '||' fue rechazado)
        assertTrue(diagram.contains("TABLA_DINAMICA"), "Should contain table with valid columns");
        assertTrue(diagram.contains("CAMPO2"), "Should contain valid column");
        
        // Extraer solo el bloque de TABLA_DINAMICA para verificar que no tiene CAMPO1
        int tablaDinamicaStart = diagram.indexOf("TABLA_DINAMICA {");
        int tablaDinamicaEnd = diagram.indexOf("}", tablaDinamicaStart);
        String tablaDinamicaBlock = diagram.substring(tablaDinamicaStart, tablaDinamicaEnd);
        assertFalse(tablaDinamicaBlock.contains("CAMPO1"), 
            "TABLA_DINAMICA should not contain CAMPO1 (rejected due to SQL dynamic syntax)");
        
        // TABLA_PROBLEMATICA aparece con tipos sanitizados
        assertTrue(diagram.contains("TABLA_PROBLEMATICA"), "Should contain table with sanitized columns");
        assertTrue(diagram.contains("VARCHAR50"), "Should sanitize types by removing special chars");
        assertTrue(diagram.contains("INTEGERBIGINT"), "Should sanitize types by removing special chars");
        
        // Verificar que se sanitizaron los tipos originales problemáticos
        assertFalse(diagram.contains("VARCHAR{50}"), "Should remove curly braces from type VARCHAR{50}");
        assertFalse(diagram.contains("INTEGER|BIGINT"), "Should remove pipes from type INTEGER|BIGINT");
        assertFalse(diagram.contains("'||campo1||'"), "Should reject SQL dynamic column names");
    }
    
    @Test
    void testPostgreSQLTypesWithSpaces() {
        String sql = """
            CREATE TABLE versiones (
                id INTEGER PRIMARY KEY,
                nombre VARCHAR(300),
                fecha_movto timestamp without time zone,
                fecha_reg character varying(50)
            );
            """;
        
        ConversionResult result = SqlToMermaidConverter.convert(sql, "ER Diagram", "TB", false);
        String diagram = result.getMermaidDiagram();
        
        // Verificar que los espacios en tipos se reemplazan con guiones bajos
        assertTrue(diagram.contains("timestamp_without_time_zone"), 
            "Should replace spaces with underscores in timestamp types");
        assertTrue(diagram.contains("character_varying"), 
            "Should replace spaces with underscores in character varying types");
        
        // Verificar que no hay espacios en los tipos (causarían error de sintaxis Mermaid)
        assertFalse(diagram.matches("(?s).*\\{[^}]*\\s[^}]*\\s[^}]*\\}"), 
            "Should not have spaces in column types");
    }
    
    @Test
    void testRealPostgreSQLScriptWithMixedTypes() {
        // Script real con tipos PostgreSQL variados
        String sql = """
            CREATE TABLE CTL_VERSIONES_SCRIPTS (
                NU_FOLIO INTEGER,
                DE_NOMBRE VARCHAR(300),
                DE_MD5 VARCHAR(100),
                FEC_MOVTO timestamp without time zone
            );
            
            CREATE TABLE MUMOVIMIENTOSCIFRASMUEBLES (
                TIENDA smallint,
                IDMOVIMIENTO smallint,
                FECHA timestamp without time zone,
                FOLIOINICIAL integer,
                FOLIOFINAL integer,
                UNIDADES integer,
                IMPORTETOTAL integer,
                UNIDADESUDIS integer,
                KEYX integer,
                NUM_UNIDADESENTREGATDA integer
            );
            """;
        
        ConversionResult result = SqlToMermaidConverter.convert(sql, "ER Diagram", "TB", false);
        String diagram = result.getMermaidDiagram();
        
        // Verificar que las tablas se procesaron correctamente
        assertTrue(diagram.contains("CTL_VERSIONES_SCRIPTS"), "Should contain first table");
        assertTrue(diagram.contains("MUMOVIMIENTOSCIFRASMUEBLES"), "Should contain second table");
        
        // Verificar que los tipos con espacios se convirtieron correctamente
        assertTrue(diagram.contains("timestamp_without_time_zone"), 
            "Should convert 'timestamp without time zone' to 'timestamp_without_time_zone'");
        
        // Verificar que no contiene sintaxis inválida que causaría error Mermaid
        assertFalse(diagram.contains("timestamp without time zone"), 
            "Should not contain spaces in type names");
        assertFalse(diagram.contains("BLOCK_STOP"), 
            "Should not generate BLOCK_STOP Mermaid error");
    }
}
