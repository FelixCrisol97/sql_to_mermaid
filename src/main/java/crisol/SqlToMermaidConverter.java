package crisol;

public class SqlToMermaidConverter {

    public static ConversionResult convert(
            String sql,
            String diagramType,
            String layoutDirection,
            boolean hideJunctionTables) {

        ParsedSchema parsed = SqlSchemaParser.parse(sql, hideJunctionTables);
        String mermaid = MermaidGenerator.generate(parsed.tables, parsed.relations, diagramType, layoutDirection);

        return new ConversionResult(mermaid, parsed.tables.size(), parsed.relations.size());
    }
}
