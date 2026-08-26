package crisol;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parsea un script SQL (CREATE TABLE + ALTER TABLE) en tablas y relaciones,
 * resolviendo colisiones de nombre entre esquemas y detectando relaciones N:N
 * a partir de tablas de unión.
 */
class SqlSchemaParser {

    static ParsedSchema parse(String sql, boolean hideJunctionTables) {
        sql = removeComments(sql);

        List<String> tableBlocks = extractCreateTableBlocks(sql);

        List<Table> tables = new ArrayList<>();
        List<Relation> relations = new ArrayList<>();
        Set<String> seenQualifiedKeys = new HashSet<>(); // Para deduplicar (esquema + nombre)

        for (String block : tableBlocks) {
            Table table = parseTable(block, relations);
            if (table != null && isValidTableName(table.name)) {
                // Evitar duplicados (mismo esquema y nombre de tabla)
                if (seenQualifiedKeys.add(qualifiedKey(table.schema, table.name))) {
                    tables.add(table);
                }
            }
        }

        parseAlterTableStatements(sql, tables, relations);

        // Dos tablas con el mismo nombre en esquemas distintos (p.ej. public.clientes
        // y staging.clientes) ya no se fusionan: se desambiguan aquí antes de generar
        // el diagrama y de detectar relaciones N:N.
        resolveDisplayNames(tables, relations);

        detectManyToMany(tables, relations, hideJunctionTables);

        return new ParsedSchema(tables, relations);
    }

    private static String removeComments(String sql) {
        sql = sql.replaceAll("--.*?(\\r?\\n|$)", " ");
        sql = sql.replaceAll("(?s)/\\*.*?\\*/", " ");
        return sql;
    }

    private static List<String> extractCreateTableBlocks(
            String sql) {

        List<String> blocks = new ArrayList<>();
        String upperSql = sql.toUpperCase();
        int index = 0;

        while ((index = upperSql.indexOf(
                "CREATE TABLE",
                index)) != -1) {

            int startParen = upperSql.indexOf("(", index);
            if (startParen == -1) {
                break;
            }

            int balance = 1;
            int current = startParen + 1;

            while (current < sql.length() && balance > 0) {
                char c = sql.charAt(current);
                if (c == '(') {
                    balance++;
                }
                if (c == ')') {
                    balance--;
                }
                current++;
            }

            while (current < sql.length() && sql.charAt(current) != ';') {
                current++;
            }

            if (current < sql.length()) {
                current++;
            }

            String block = sql.substring(index, current);
            blocks.add(block);
            index = current;
        }

        return blocks;
    }

    private static Table parseTable(
            String block,
            List<Relation> relations) {

        Pattern tableNamePattern = Pattern.compile(
                "CREATE\\s+TABLE\\s+(?:IF\\s+NOT\\s+EXISTS\\s+)?((?:\"[^\"]+\"|`[^`]+`|[^\\s(])+)",
                Pattern.CASE_INSENSITIVE);

        Matcher tableMatcher = tableNamePattern.matcher(block);
        if (!tableMatcher.find()) {
            return null;
        }

        String[] schemaAndName = splitSchemaAndName(tableMatcher.group(1));
        String tableSchema = schemaAndName[0];
        String tableName = schemaAndName[1];

        // "CREATE TABLE hija PARTITION OF padre FOR VALUES FROM (...) TO (...)"
        // no define columnas propias (las hereda del padre) y no tiene lista de
        // columnas entre paréntesis justo después del nombre. Se ignora en vez
        // de intentar parsear "FOR VALUES FROM (...)" como si fueran columnas.
        String afterName = block.substring(tableMatcher.end()).trim();
        if (afterName.toUpperCase(Locale.ROOT).startsWith("PARTITION OF")) {
            return null;
        }

        Table table = new Table(tableName);
        table.schema = tableSchema;

        int firstParen = block.indexOf("(");
        if (firstParen == -1) {
            return table;
        }
        // Se busca el paréntesis que realmente cierra la lista de columnas
        // (por balance), no el último ')' del bloque completo: una tabla
        // particionada trae después una cláusula "PARTITION BY RANGE (col)"
        // con sus propios paréntesis, y block.lastIndexOf(")") tomaría el de
        // esa cláusula en vez del de la lista de columnas.
        int lastParen = findMatchingParenIndex(block, firstParen);
        if (lastParen == -1) {
            return table;
        }

        String content = block.substring(firstParen + 1, lastParen);
        List<String> definitions = splitDefinitionLines(content);

        for (String definition : definitions) {
            String line = definition.trim();
            if (line.isEmpty()) {
                continue;
            }

            if (line.endsWith(",")) {
                line = line.substring(0, line.length() - 1).trim();
            }

            String normalizedLine = line.toUpperCase(Locale.ROOT);
            if (normalizedLine.startsWith("CONSTRAINT")
                    || normalizedLine.startsWith("PRIMARY KEY")
                    || normalizedLine.startsWith("UNIQUE")
                    || normalizedLine.startsWith("FOREIGN KEY")) {
                parseConstraintRelation(line, table, relations);
                continue;
            }

            parseColumnDefinition(line, table, relations);
        }

        return table;
    }

    /**
     * Parsea una definición de columna suelta (nombre + tipo + modificadores
     * inline como PRIMARY KEY/REFERENCES/UNIQUE/NOT NULL) y la agrega a la
     * tabla. Se usa tanto para columnas del CREATE TABLE original como para
     * columnas agregadas después vía ALTER TABLE ADD COLUMN.
     */
    private static void parseColumnDefinition(
            String line,
            Table table,
            List<Relation> relations) {

        String normalizedLine = line.toUpperCase(Locale.ROOT);

        int nameEnd = getTokenEnd(line);
        if (nameEnd <= 0) {
            return;
        }

        String rawName = line.substring(0, nameEnd);

        // Rechazar columnas que empiezan con comillas simples (SQL dinámico o literales)
        if (rawName.trim().startsWith("'")) {
            return;
        }

        String columnName = normalizeName(rawName);
        String rest = line.substring(nameEnd).trim();
        if (rest.isEmpty()) {
            return;
        }

        String columnType = extractColumnType(rest);

        // Validar que la columna tiene nombre y tipo válidos
        if (!isValidColumn(columnName, columnType)) {
            return;
        }

        // Sanitizar para Mermaid
        columnName = sanitizeForMermaid(columnName);
        columnType = sanitizeForMermaid(columnType);

        boolean isPk = normalizedLine.contains("PRIMARY KEY");
        boolean isFk = normalizedLine.contains("REFERENCES");
        boolean isUnique = normalizedLine.contains("UNIQUE");
        boolean isNotNull = normalizedLine.contains("NOT NULL");

        Column column = new Column(
                columnName,
                columnType,
                isPk,
                isFk,
                isUnique,
                isNotNull);
        table.columns.add(column);

        if (isFk) {
            Pattern inlineFkPattern = Pattern.compile(
                    "REFERENCES\\s+((?:\"[^\"]+\"|`[^`]+`|[^\\s(])+?)\\s*\\(([^)]+)\\)",
                    Pattern.CASE_INSENSITIVE);
            Matcher fkMatcher = inlineFkPattern.matcher(line);
            if (fkMatcher.find()) {
                String[] refSchemaAndName = splitSchemaAndName(fkMatcher.group(1));
                String referencedTable = qualifiedKey(refSchemaAndName[0], refSchemaAndName[1]);
                RelationType relationType = isUnique
                        ? RelationType.ONE_TO_ONE
                        : RelationType.ONE_TO_MANY;
                relations.add(new Relation(
                        referencedTable,
                        qualifiedKey(table.schema, table.name),
                        columnName,
                        relationType));
            }
        }
    }

    /**
     * Procesa sentencias ALTER TABLE ... ADD CONSTRAINT / ADD PRIMARY KEY / ADD FOREIGN KEY,
     * el patrón habitual con el que pg_dump y otras herramientas declaran las FKs
     * después de crear todas las tablas.
     */
    private static void parseAlterTableStatements(
            String sql,
            List<Table> tables,
            List<Relation> relations) {

        Map<String, Table> tablesByQualifiedKey = new HashMap<>();
        Map<String, List<Table>> tablesByBareName = new HashMap<>();
        for (Table table : tables) {
            tablesByQualifiedKey.put(qualifiedKey(table.schema, table.name), table);
            tablesByBareName.computeIfAbsent(table.name, k -> new ArrayList<>()).add(table);
        }

        Pattern alterTableNamePattern = Pattern.compile(
                "ALTER\\s+TABLE\\s+(?:ONLY\\s+)?(?:IF\\s+EXISTS\\s+)?((?:\"[^\"]+\"|`[^`]+`|[^\\s(])+)",
                Pattern.CASE_INSENSITIVE);

        for (String block : extractAlterTableBlocks(sql)) {
            Matcher nameMatcher = alterTableNamePattern.matcher(block);
            if (!nameMatcher.find()) {
                continue;
            }

            String[] schemaAndName = splitSchemaAndName(nameMatcher.group(1));
            Table table = tablesByQualifiedKey.get(qualifiedKey(schemaAndName[0], schemaAndName[1]));
            if (table == null) {
                // Sin esquema (o esquema no reconocido): si el nombre es único, se
                // resuelve igual; si hay varias tablas con ese mismo nombre en
                // distintos esquemas, es ambiguo y se usa la primera declarada.
                List<Table> candidates = tablesByBareName.get(schemaAndName[1]);
                if (candidates == null || candidates.isEmpty()) {
                    continue;
                }
                table = candidates.get(0);
            }

            parseConstraintRelation(block, table, relations);
            parseAddColumnStatements(block.substring(nameMatcher.end()), table, relations);
        }
    }

    /**
     * Procesa cláusulas "ADD [COLUMN] [IF NOT EXISTS] nombre tipo ..." dentro
     * de un ALTER TABLE, agregando la columna a la tabla igual que si viniera
     * declarada en el CREATE TABLE original. Ignora las cláusulas ADD
     * CONSTRAINT / ADD PRIMARY KEY / ADD FOREIGN KEY / ADD UNIQUE, que ya
     * maneja parseConstraintRelation.
     */
    private static void parseAddColumnStatements(
            String clauseText,
            Table table,
            List<Relation> relations) {

        Pattern addColumnPrefix = Pattern.compile(
                "^ADD\\s+(?:COLUMN\\s+)?(?:IF\\s+NOT\\s+EXISTS\\s+)?",
                Pattern.CASE_INSENSITIVE);

        for (String rawClause : splitDefinitionLines(clauseText)) {
            String clause = rawClause.trim();
            if (clause.endsWith(";")) {
                clause = clause.substring(0, clause.length() - 1).trim();
            }
            String normalizedClause = clause.toUpperCase(Locale.ROOT);

            if (!normalizedClause.startsWith("ADD ")
                    || normalizedClause.startsWith("ADD CONSTRAINT")
                    || normalizedClause.startsWith("ADD PRIMARY KEY")
                    || normalizedClause.startsWith("ADD FOREIGN KEY")
                    || normalizedClause.startsWith("ADD UNIQUE")) {
                continue;
            }

            Matcher prefixMatcher = addColumnPrefix.matcher(clause);
            if (!prefixMatcher.find()) {
                continue;
            }

            String columnDefinition = clause.substring(prefixMatcher.end());
            parseColumnDefinition(columnDefinition, table, relations);
        }
    }

    private static List<String> extractAlterTableBlocks(String sql) {
        List<String> blocks = new ArrayList<>();
        String upperSql = sql.toUpperCase(Locale.ROOT);
        int index = 0;

        while ((index = upperSql.indexOf("ALTER TABLE", index)) != -1) {
            int current = index;
            int balance = 0;

            while (current < sql.length()) {
                char c = sql.charAt(current);
                if (c == '(') {
                    balance++;
                } else if (c == ')') {
                    balance--;
                } else if (c == ';' && balance == 0) {
                    break;
                }
                current++;
            }

            if (current < sql.length()) {
                current++;
            }

            blocks.add(sql.substring(index, current));
            index = current;
        }

        return blocks;
    }

    private static void parseConstraintRelation(
            String line,
            Table table,
            List<Relation> relations) {

        Pattern primaryKeyPattern = Pattern.compile(
                "PRIMARY KEY\\s*\\(([^)]+)\\)",
                Pattern.CASE_INSENSITIVE);
        Matcher primaryKeyMatcher = primaryKeyPattern.matcher(line);
        while (primaryKeyMatcher.find()) {
            for (String column : splitColumns(primaryKeyMatcher.group(1))) {
                for (Column c : table.columns) {
                    if (c.name.equalsIgnoreCase(column)) {
                        c.primaryKey = true;
                    }
                }
            }
        }

        Pattern uniquePattern = Pattern.compile(
                "UNIQUE\\s*\\(([^)]+)\\)",
                Pattern.CASE_INSENSITIVE);
        Matcher uniqueMatcher = uniquePattern.matcher(line);
        while (uniqueMatcher.find()) {
            for (String column : splitColumns(uniqueMatcher.group(1))) {
                for (Column c : table.columns) {
                    if (c.name.equalsIgnoreCase(column)) {
                        c.unique = true;
                    }
                }
            }
        }

        Pattern fkPattern = Pattern.compile(
                "FOREIGN KEY\\s*\\(([^)]+)\\)\\s*REFERENCES\\s+((?:\"[^\"]+\"|`[^`]+`|[^\\s(])+?)\\s*\\(([^)]+)\\)",
                Pattern.CASE_INSENSITIVE);
        Matcher matcher = fkPattern.matcher(line);
        while (matcher.find()) {
            List<String> columns = splitColumns(matcher.group(1));
            String[] refSchemaAndName = splitSchemaAndName(matcher.group(2));
            String referencedTable = qualifiedKey(refSchemaAndName[0], refSchemaAndName[1]);

            // Una FK compuesta (varias columnas) es UNA sola relación entre las
            // dos tablas, no una línea por columna. Se considera 1:1 solo si
            // todas las columnas de la FK están marcadas UNIQUE.
            boolean allColumnsUnique = true;
            for (String column : columns) {
                boolean matchedColumn = false;
                for (Column c : table.columns) {
                    if (c.name.equalsIgnoreCase(column)) {
                        c.foreignKey = true;
                        matchedColumn = true;
                        if (!c.unique) {
                            allColumnsUnique = false;
                        }
                    }
                }
                if (!matchedColumn) {
                    allColumnsUnique = false;
                }
            }

            RelationType relationType = allColumnsUnique ? RelationType.ONE_TO_ONE : RelationType.ONE_TO_MANY;
            relations.add(new Relation(
                    referencedTable,
                    qualifiedKey(table.schema, table.name),
                    String.join(", ", columns),
                    relationType));
        }
    }

    private static boolean isJunctionTable(Table table) {
        // Tabla de unión: exactamente 2 FKs y ninguna PK propia fuera de esas FKs.
        // No se exige un tope de columnas totales, porque las tablas de unión reales
        // suelen traer columnas de auditoría (fecha_alta, creado_por, etc.) además de
        // las FKs. Pero si hay una PK propia (p.ej. un id serial) que no sea una de las
        // FKs, es una entidad real (como "employees" con id PK y 2 FKs no relacionadas
        // entre sí), no una tabla de unión.
        long fkCount = table.columns.stream()
                .filter(c -> c.foreignKey)
                .count();
        if (fkCount != 2) {
            return false;
        }
        return table.columns.stream()
                .noneMatch(c -> c.primaryKey && !c.foreignKey);
    }

    private static void detectManyToMany(
            List<Table> tables,
            List<Relation> relations,
            boolean hideJunctionTables) {

        List<Relation> manyToManyRelations = new ArrayList<>();
        Set<String> hiddenTables = new HashSet<>();

        for (Table table : new ArrayList<>(tables)) {
            if (!isJunctionTable(table)) {
                continue;
            }

            List<Relation> tableRelations = relations.stream()
                    .filter(r -> r.targetTable.equalsIgnoreCase(table.name))
                    .toList();
            if (tableRelations.size() != 2) {
                continue;
            }

            Relation first = tableRelations.get(0);
            Relation second = tableRelations.get(1);
            manyToManyRelations.add(new Relation(
                    first.sourceTable,
                    second.sourceTable,
                    table.name,
                    RelationType.MANY_TO_MANY));
            if (hideJunctionTables) {
                hiddenTables.add(table.name);
            }
        }

        relations.addAll(manyToManyRelations);

        if (hideJunctionTables && !hiddenTables.isEmpty()) {
            relations.removeIf(r -> hiddenTables.contains(r.sourceTable) || hiddenTables.contains(r.targetTable));
            tables.removeIf(t -> hiddenTables.contains(t.name));
        }
    }

    /**
     * Devuelve el índice del paréntesis que cierra el que está en openParenIndex,
     * contando el balance de paréntesis anidados. Devuelve -1 si no hay cierre.
     */
    private static int findMatchingParenIndex(String text, int openParenIndex) {
        int balance = 1;
        for (int i = openParenIndex + 1; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '(') {
                balance++;
            } else if (c == ')') {
                balance--;
                if (balance == 0) {
                    return i;
                }
            }
        }
        return -1;
    }

    private static List<String> splitDefinitionLines(String content) {
        List<String> lines = new ArrayList<>();
        int balance = 0;
        int start = 0;
        for (int i = 0; i < content.length(); i++) {
            char c = content.charAt(i);
            if (c == '(') {
                balance++;
            } else if (c == ')') {
                balance--;
            } else if (c == ',' && balance == 0) {
                String part = content.substring(start, i).trim();
                if (!part.isEmpty()) {
                    lines.add(part);
                }
                start = i + 1;
            }
        }
        String last = content.substring(start).trim();
        if (!last.isEmpty()) {
            lines.add(last);
        }
        return lines;
    }

    private static int getTokenEnd(String text) {
        // Handle quoted identifiers (PostgreSQL)
        if (text.startsWith("\"")) {
            int end = text.indexOf('"', 1);
            return end < 0 ? text.length() : end + 1;
        }
        // Handle bracketed identifiers (SQL Server compatibility)
        if (text.startsWith("[")) {
            int end = text.indexOf(']', 1);
            return end < 0 ? text.length() : end + 1;
        }
        // Handle backtick-quoted identifiers (MySQL compatibility)
        if (text.startsWith("`")) {
            int end = text.indexOf('`', 1);
            return end < 0 ? text.length() : end + 1;
        }
        int spaceIndex = text.indexOf(' ');
        return spaceIndex < 0 ? text.length() : spaceIndex;
    }

    private static String extractColumnType(String rest) {
        String upper = rest.toUpperCase(Locale.ROOT);
        List<String> keywords = Arrays.asList(
                "PRIMARY KEY",
                "REFERENCES",
                "UNIQUE",
                "NOT NULL",
                "DEFAULT",
                "CHECK",
                "COLLATE",
                "CONSTRAINT",
                "GENERATED");
        int cut = rest.length();
        for (String keyword : keywords) {
            int index = upper.indexOf(keyword);
            if (index != -1) {
                cut = Math.min(cut, index);
            }
        }
        String type = rest.substring(0, cut).trim();
        // Remove brackets from type (SQL Server compatibility)
        type = type.replace("[", "").replace("]", "");
        return type;
    }

    private static List<String> splitColumns(String text) {
        return Arrays.stream(text.split(","))
                .map(String::trim)
                .map(SqlSchemaParser::normalizeName)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    private static String normalizeName(String raw) {
        return splitSchemaAndName(raw)[1];
    }

    /**
     * Separa un identificador posiblemente calificado ("esquema"."tabla") en
     * [esquema, nombre], normalizando comillas/corchetes y mayúsculas. El esquema
     * queda vacío si el identificador no está calificado.
     */
    private static String[] splitSchemaAndName(String raw) {
        String name = raw.trim();

        // Remove double quotes (PostgreSQL)
        if (name.startsWith("\"") && name.endsWith("\"")) {
            name = name.substring(1, name.length() - 1);
        }
        name = name.replace("\"", "");

        // Remove backticks (MySQL)
        if (name.startsWith("`") && name.endsWith("`")) {
            name = name.substring(1, name.length() - 1);
        }
        name = name.replace("`", "");

        // Remove square brackets (SQL Server)
        name = name.replace("[", "").replace("]", "");

        String schema = "";
        if (name.contains(".")) {
            int lastDot = name.lastIndexOf('.');
            schema = name.substring(0, lastDot).toUpperCase(Locale.ROOT);
            name = name.substring(lastDot + 1);
        }

        return new String[] { schema, name.toUpperCase(Locale.ROOT) };
    }

    private static String qualifiedKey(String schema, String name) {
        return (schema == null || schema.isEmpty()) ? name : schema + "." + name;
    }

    /**
     * Resuelve colisiones de nombre de tabla entre esquemas distintos (p.ej.
     * public.clientes y staging.clientes). Si el nombre no es ambiguo, la tabla
     * conserva su nombre tal cual; si dos o más tablas de distinto esquema
     * comparten el mismo nombre, se desambiguan anteponiendo el esquema para no
     * perder columnas ni mezclar sus relaciones. Debe ejecutarse después de
     * parsear todas las tablas y relaciones (CREATE TABLE + ALTER TABLE), y antes
     * de detectar relaciones N:N o generar el diagrama.
     */
    private static void resolveDisplayNames(List<Table> tables, List<Relation> relations) {
        Map<String, List<Table>> byBareName = new HashMap<>();
        for (Table table : tables) {
            byBareName.computeIfAbsent(table.name, k -> new ArrayList<>()).add(table);
        }

        Map<String, String> qualifiedKeyToDisplayName = new HashMap<>();
        Map<String, String> bareNameToDisplayName = new HashMap<>();

        for (List<Table> group : byBareName.values()) {
            if (group.size() == 1) {
                Table table = group.get(0);
                qualifiedKeyToDisplayName.put(qualifiedKey(table.schema, table.name), table.name);
                bareNameToDisplayName.put(table.name, table.name);
                continue;
            }

            for (Table table : group) {
                String prefix = table.schema.isEmpty() ? "SIN_ESQUEMA" : table.schema;
                String displayName = prefix + "_" + table.name;
                qualifiedKeyToDisplayName.put(qualifiedKey(table.schema, table.name), displayName);
                table.name = displayName;
            }
            // No se registra en bareNameToDisplayName: una referencia sin
            // esquema a este nombre es ambigua entre las tablas del grupo.
        }

        for (Relation relation : relations) {
            relation.sourceTable = resolveToken(relation.sourceTable, qualifiedKeyToDisplayName, bareNameToDisplayName);
            relation.targetTable = resolveToken(relation.targetTable, qualifiedKeyToDisplayName, bareNameToDisplayName);
        }
    }

    private static String resolveToken(
            String token,
            Map<String, String> qualifiedKeyToDisplayName,
            Map<String, String> bareNameToDisplayName) {

        String resolved = qualifiedKeyToDisplayName.get(token);
        if (resolved != null) {
            return resolved;
        }

        // Token sin esquema (o con un esquema que no coincide con ninguna tabla
        // conocida): se intenta resolver solo por el nombre simple. Si tampoco
        // hay coincidencia (referencia a una tabla ausente del script), se deja
        // el nombre simple tal cual, igual que el comportamiento previo.
        String bareName = token.contains(".") ? token.substring(token.lastIndexOf('.') + 1) : token;
        resolved = bareNameToDisplayName.get(bareName);
        return resolved != null ? resolved : bareName;
    }

    /**
     * Valida si un nombre de tabla es válido y no proviene de SQL dinámico
     */
    private static boolean isValidTableName(String name) {
        if (name == null || name.trim().isEmpty()) {
            return false;
        }

        String trimmed = name.trim();

        // Rechazar SQL dinámico con concatenación ||
        if (trimmed.contains("||")) {
            return false;
        }

        // Rechazar nombres que contienen comillas simples (fragmentos de SQL dinámico)
        if (trimmed.contains("'")) {
            return false;
        }

        // Rechazar nombres que son solo comillas o símbolos
        if (trimmed.matches("^['\"`\\[\\]]+$")) {
            return false;
        }

        // Validar que contiene al menos una letra o número
        if (!trimmed.matches(".*[A-Za-z0-9].*")) {
            return false;
        }

        return true;
    }

    /**
     * Valida si una columna tiene nombre y tipo válidos
     */
    private static boolean isValidColumn(String name, String type) {
        if (name == null || name.trim().isEmpty()) {
            return false;
        }
        if (type == null || type.trim().isEmpty()) {
            return false;
        }

        // Rechazar columnas con SQL dinámico
        if (name.contains("||") || type.contains("||")) {
            return false;
        }
        if (name.contains("'") || type.contains("'")) {
            return false;
        }

        return true;
    }

    /**
     * Sanitiza un nombre/tipo para que sea compatible con Mermaid
     */
    private static String sanitizeForMermaid(String text) {
        if (text == null) {
            return "";
        }

        // Eliminar caracteres problemáticos para Mermaid
        String sanitized = text
            .replace("{", "")
            .replace("}", "")
            .replace("|", "")
            .replace("<", "")
            .replace(">", "")
            .replace("[", "")
            .replace("]", "")
            .replace("'", "")
            .replace("\"", "")
            .replace("`", "");

        // Reemplazar espacios con guiones bajos (Mermaid no permite espacios en tipos)
        sanitized = sanitized.replaceAll("\\s+", "_").trim();

        return sanitized;
    }
}
