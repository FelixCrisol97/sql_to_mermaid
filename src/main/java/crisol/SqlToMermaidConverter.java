package crisol;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class SqlToMermaidConverter {

    public static ConversionResult convert(
            String sql,
            String diagramType,
            String layoutDirection,
            boolean hideJunctionTables) {

        sql = removeComments(sql);

        List<String> tableBlocks = extractCreateTableBlocks(sql);

        List<Table> tables = new ArrayList<>();
        List<Relation> relations = new ArrayList<>();
        Set<String> tableNames = new HashSet<>(); // Para deduplicar

        for (String block : tableBlocks) {
            Table table = parseTable(block, relations);
            if (table != null && isValidTableName(table.name)) {
                // Evitar duplicados (mismo nombre de tabla)
                if (tableNames.add(table.name)) {
                    tables.add(table);
                }
            }
        }

        detectManyToMany(tables, relations, hideJunctionTables);

        String mermaid = generateMermaid(tables, relations, diagramType, layoutDirection, hideJunctionTables);
        
        return new ConversionResult(mermaid, tables.size(), relations.size());
    }

    private static String removeComments(String sql) {
        sql = sql.replaceAll("--.*?(\\r?\\n|$)", " ");
        sql = sql.replaceAll("(?s)/\\*.*?\\*/", " ");
        return sql;
    }

    public static List<String> extractCreateTableBlocks(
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
                "CREATE\\s+TABLE\\s+(?:IF\\s+NOT\\s+EXISTS\\s+)?((?:\"[^\"]+\"|[^\\s(])+)",
                Pattern.CASE_INSENSITIVE);

        Matcher tableMatcher = tableNamePattern.matcher(block);
        if (!tableMatcher.find()) {
            return null;
        }

        String tableName = normalizeName(tableMatcher.group(1));
        Table table = new Table(tableName);

        int firstParen = block.indexOf("(");
        int lastParen = block.lastIndexOf(")");
        if (firstParen == -1 || lastParen == -1) {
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

            int nameEnd = getTokenEnd(line);
            if (nameEnd <= 0) {
                continue;
            }

            String rawName = line.substring(0, nameEnd);
            
            // Rechazar columnas que empiezan con comillas simples (SQL dinámico o literales)
            if (rawName.trim().startsWith("'")) {
                continue;
            }
            
            String columnName = normalizeName(rawName);
            String rest = line.substring(nameEnd).trim();
            if (rest.isEmpty()) {
                continue;
            }

            String columnType = extractColumnType(rest);
            
            // Validar que la columna tiene nombre y tipo válidos
            if (!isValidColumn(columnName, columnType)) {
                continue;
            }
            
            // Sanitizar para Mermaid
            columnName = sanitizeForMermaid(columnName);
            columnType = sanitizeForMermaid(columnType);
            
            boolean isPk = normalizedLine.contains("PRIMARY KEY");
            boolean isFk = normalizedLine.contains("REFERENCES");
            boolean isUnique = normalizedLine.contains("UNIQUE");

            Column column = new Column(
                    columnName,
                    columnType,
                    isPk,
                    isFk,
                    isUnique);
            table.columns.add(column);

            if (isFk) {
                Pattern inlineFkPattern = Pattern.compile(
                        "REFERENCES\\s+((?:\"[^\"]+\"|[^\\s(])+?)\\s*\\(([^)]+)\\)",
                        Pattern.CASE_INSENSITIVE);
                Matcher fkMatcher = inlineFkPattern.matcher(line);
                if (fkMatcher.find()) {
                    String referencedTable = normalizeName(fkMatcher.group(1));
                    RelationType relationType = isUnique
                            ? RelationType.ONE_TO_ONE
                            : RelationType.ONE_TO_MANY;
                    relations.add(new Relation(
                            referencedTable,
                            tableName,
                            columnName,
                            relationType));
                }
            }
        }

        return table;
    }

    private static void parseConstraintRelation(
            String line,
            Table table,
            List<Relation> relations) {

        String normalizedLine = line.toUpperCase(Locale.ROOT);

        Pattern primaryKeyPattern = Pattern.compile(
                "PRIMARY KEY\\s*\\(([^)]+)\\)",
                Pattern.CASE_INSENSITIVE);
        Matcher primaryKeyMatcher = primaryKeyPattern.matcher(line);
        if (primaryKeyMatcher.find()) {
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
        if (uniqueMatcher.find()) {
            for (String column : splitColumns(uniqueMatcher.group(1))) {
                for (Column c : table.columns) {
                    if (c.name.equalsIgnoreCase(column)) {
                        c.unique = true;
                    }
                }
            }
        }

        Pattern fkPattern = Pattern.compile(
                "FOREIGN KEY\\s*\\(([^)]+)\\)\\s*REFERENCES\\s+((?:\"[^\"]+\"|[^\\s(])+?)\\s*\\(([^)]+)\\)",
                Pattern.CASE_INSENSITIVE);
        Matcher matcher = fkPattern.matcher(line);
        if (matcher.find()) {
            List<String> columns = splitColumns(matcher.group(1));
            String referencedTable = normalizeName(matcher.group(2));
            for (String column : columns) {
                RelationType relationType = RelationType.ONE_TO_MANY;
                for (Column c : table.columns) {
                    if (c.name.equalsIgnoreCase(column)) {
                        c.foreignKey = true;
                        if (c.unique) {
                            relationType = RelationType.ONE_TO_ONE;
                        }
                    }
                }
                relations.add(new Relation(
                        referencedTable,
                        table.name,
                        column,
                        relationType));
            }
        }
    }

    private static String generateMermaid(
            List<Table> tables,
            List<Relation> relations,
            String diagramType,
            String layoutDirection,
            boolean hideJunctionTables) {

        StringBuilder sb = new StringBuilder();
        String direction = layoutDirection == null ? "TB" : layoutDirection;
        String type = diagramType == null ? "ER Diagram" : diagramType;

        if ("ER Diagram".equals(type)) {
            sb.append("---\n");
            sb.append("config:\n");
            sb.append("  layout: elk\n");
            sb.append("  look: handDrawn\n");
            sb.append("  theme: base\n");
            sb.append("---\n");
            sb.append("erDiagram\n");
            sb.append("%%{init: {\n");
            sb.append("  'theme': 'base',\n");
            sb.append("  'themeVariables': {\n");
            sb.append("    'primaryColor': '#E3F2FD',\n");
            sb.append("    'primaryTextColor': '#000',\n");
            sb.append("    'primaryBorderColor': '#1565C0',\n");
            sb.append("    'lineColor': '#424242',\n");
            sb.append("    'fontSize': '14px'\n");
            sb.append("  },\n");
            sb.append("  'er': {\n");
            sb.append("    'layoutDirection': '" + direction + "',\n");
            sb.append("    'edgeRouting': 'orthogonal'\n");
            sb.append("  }\n");
            sb.append("}}%%\n\n");

            for (Table table : tables) {
                // Ignorar tablas sin columnas (evita bloques vacíos en Mermaid)
                if (table.columns.isEmpty()) {
                    continue;
                }
                
                List<String> pkFkColumns = new ArrayList<>();
                sb.append("    ")
                        .append(table.name.toUpperCase())
                        .append(" {\n");
                for (Column column : table.columns) {
                    sb.append("        ")
                            .append(column.name)
                            .append(" ")
                            .append(column.type);
                    if (column.primaryKey) {
                        sb.append(" PK");
                        if (column.foreignKey) {
                            pkFkColumns.add(column.name);
                        }
                    } else if (column.foreignKey) {
                        sb.append(" FK");
                    }
                    sb.append("\n");
                }
                sb.append("    }\n");
                if (!pkFkColumns.isEmpty()) {
                    for (String column : pkFkColumns) {
                        sb.append("    %% ")
                                .append(table.name.toUpperCase())
                                .append(".")
                                .append(column)
                                .append(" es PK y FK\n");
                    }
                }
                sb.append("\n");
            }

            for (Relation relation : relations) {
                String connector;
                switch (relation.type) {
                    case ONE_TO_ONE -> connector = "||--||";
                    case ONE_TO_MANY -> connector = "||--o{";
                    case MANY_TO_MANY -> connector = "}o--o{";
                    default -> connector = "||--o{";
                }
                String cardinalityLabel;
                switch (relation.type) {
                    case ONE_TO_ONE -> cardinalityLabel = "has 1:1";
                    case ONE_TO_MANY -> cardinalityLabel = "has 1:N";
                    case MANY_TO_MANY -> cardinalityLabel = "has N:N";
                    default -> cardinalityLabel = "";
                }
                String label = relation.column + " " + cardinalityLabel;
                sb.append("    ")
                        .append(relation.sourceTable)
                        .append(" ")
                        .append(connector)
                        .append(" ")
                        .append(relation.targetTable)
                        .append(" : ")
                        .append("\"")
                        .append(label)
                        .append("\"")
                        .append("\n");
            }

            sb.append("\n");
            sb.append("""
                        classDef blue fill:#E3F2FD,stroke:#1565C0,stroke-width:2px,color:#000;
                        classDef green fill:#E8F5E9,stroke:#2E7D32,stroke-width:2px,color:#000;
                        classDef orange fill:#FFF3E0,stroke:#E65100,stroke-width:2px,color:#000;
                        classDef purple fill:#F3E5F5,stroke:#6A1B9A,stroke-width:2px,color:#000;
                    """);
            String[] classes = {"blue", "green", "orange", "purple"};
            int index = 0;
            for (Table table : tables) {
                // Ignorar tablas sin columnas
                if (table.columns.isEmpty()) {
                    continue;
                }
                String cssClass = classes[index % classes.length];
                sb.append("class ")
                        .append(table.name.toUpperCase())
                        .append(" ")
                        .append(cssClass)
                        .append("\n");
                index++;
            }
        } else if ("Flowchart".equals(type)) {
            sb.append("flowchart ").append(direction).append("\n\n");
            for (Table table : tables) {
                // Ignorar tablas sin columnas
                if (table.columns.isEmpty()) {
                    continue;
                }
                String id = sanitizeId(table.name);
                StringBuilder nodeLabel = new StringBuilder();
                nodeLabel.append(table.name.toUpperCase()).append("\\n");
                for (Column column : table.columns) {
                    nodeLabel.append(column.name).append(" : ").append(column.type).append("\\n");
                }
                sb.append(id)
                        .append("[\"")
                        .append(nodeLabel)
                        .append("\"]\n");
            }
            for (Relation relation : relations) {
                String sourceId = sanitizeId(relation.sourceTable);
                String targetId = sanitizeId(relation.targetTable);
                String label = relation.column + " ";
                switch (relation.type) {
                    case ONE_TO_ONE -> label += "1:1";
                    case ONE_TO_MANY -> label += "1:N";
                    case MANY_TO_MANY -> label += "N:N";
                    default -> label += "";
                }
                sb.append(sourceId)
                        .append(" --|\"")
                        .append(label)
                        .append("\"| ")
                        .append(targetId)
                        .append("\n");
            }
        } else if ("Class Diagram".equals(type)) {
            sb.append("classDiagram\n\n");
            for (Table table : tables) {
                // Ignorar tablas sin columnas
                if (table.columns.isEmpty()) {
                    continue;
                }
                String className = sanitizeId(table.name);
                sb.append("    class ").append(className).append(" {\n");
                for (Column column : table.columns) {
                    sb.append("        ")
                            .append(column.type)
                            .append(" ")
                            .append(column.name)
                            .append("\n");
                }
                sb.append("    }\n\n");
            }
            for (Relation relation : relations) {
                String sourceId = sanitizeId(relation.sourceTable);
                String targetId = sanitizeId(relation.targetTable);
                String relationSymbol = relation.type == RelationType.MANY_TO_MANY ? "--" : "--";
                String label = relation.column + " ";
                switch (relation.type) {
                    case ONE_TO_ONE -> label += "1:1";
                    case ONE_TO_MANY -> label += "1:N";
                    case MANY_TO_MANY -> label += "N:N";
                    default -> label += "";
                }
                sb.append("    ")
                        .append(sourceId)
                        .append(" ")
                        .append(relationSymbol)
                        .append(" ")
                        .append(targetId)
                        .append(" : ")
                        .append(label)
                        .append("\n");
            }
        }

        return sb.toString();
    }

    private static boolean isJunctionTable(Table table) {
        long fkCount = table.columns.stream()
                .filter(c -> c.foreignKey)
                .count();
        return fkCount == 2 && table.columns.size() <= 3;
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
                .map(SqlToMermaidConverter::normalizeName)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    private static String normalizeName(String raw) {
        String name = raw.trim();
        
        // Remove double quotes (PostgreSQL)
        if (name.startsWith("\"") && name.endsWith("\"")) {
            name = name.substring(1, name.length() - 1);
        }
        name = name.replace("\"", "");
        
        // Remove square brackets (SQL Server)
        name = name.replace("[", "").replace("]", "");
        
        // Handle schema.table format - take only table name
        if (name.contains(".")) {
            String[] parts = name.split("\\.");
            name = parts[parts.length - 1]; // Take last part (table name)
        }
        
        return name.toUpperCase(Locale.ROOT);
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
            .replace("\"", "");
        
        // Reemplazar espacios con guiones bajos (Mermaid no permite espacios en tipos)
        sanitized = sanitized.replaceAll("\\s+", "_").trim();
        
        return sanitized;
    }

    private static String sanitizeId(String raw) {
        return raw.replaceAll("[^A-Za-z0-9_]", "_");
    }
}
