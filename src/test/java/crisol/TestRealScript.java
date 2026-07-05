package crisol;

import java.nio.file.Files;
import java.nio.file.Paths;

public class TestRealScript {
    public static void main(String[] args) throws Exception {
        String sql = Files.readString(Paths.get("test-real-script.sql"));
        
        var result = SqlToMermaidConverter.convert(sql, "ER Diagram", "TB", false);
        
        System.out.println("========================================");
        System.out.println("CONVERSION RESULT");
        System.out.println("========================================");
        System.out.println("Tables parsed: " + result.getTableCount());
        System.out.println("Relations found: " + result.getRelationCount());
        System.out.println();
        
        String diagram = result.getMermaidDiagram();
        
        // Check for spaces in types (would cause Mermaid error)
        if (diagram.contains("timestamp without time zone")) {
            System.out.println("❌ ERROR: Found 'timestamp without time zone' with spaces!");
            System.out.println("   This will cause Mermaid parse error");
        } else {
            System.out.println("✓ SUCCESS: No 'timestamp without time zone' with spaces found");
        }
        
        // Check for underscore replacement
        if (diagram.contains("timestamp_without_time_zone")) {
            System.out.println("✓ SUCCESS: Found 'timestamp_without_time_zone' (spaces replaced with underscores)");
        } else {
            System.out.println("⚠ WARNING: Did not find 'timestamp_without_time_zone'");
        }
        
        // Check for character varying
        if (diagram.contains("character varying")) {
            System.out.println("❌ ERROR: Found 'character varying' with spaces!");
        } else if (diagram.contains("character_varying")) {
            System.out.println("✓ SUCCESS: Found 'character_varying' (spaces replaced with underscores)");
        }
        
        System.out.println();
        System.out.println("========================================");
        System.out.println("GENERATED MERMAID DIAGRAM (first 1500 chars)");
        System.out.println("========================================");
        System.out.println(diagram.substring(0, Math.min(1500, diagram.length())));
        System.out.println("...");
    }
}
