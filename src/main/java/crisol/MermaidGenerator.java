package crisol;

import java.util.ArrayList;
import java.util.List;

/**
 * Genera el texto Mermaid (ER Diagram, Flowchart o Class Diagram) a partir de
 * las tablas y relaciones ya resueltas por {@link SqlSchemaParser}.
 */
class MermaidGenerator {

    static String generate(
            List<Table> tables,
            List<Relation> relations,
            String diagramType,
            String layoutDirection) {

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
                    // PK ya implica NOT NULL, así que solo se anota cuando aporta
                    // información nueva.
                    if (column.notNull && !column.primaryKey) {
                        sb.append(" \"NOT NULL\"");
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

    private static String sanitizeId(String raw) {
        return raw.replaceAll("[^A-Za-z0-9_]", "_");
    }
}
