package crisol;

public class ConversionResult {

    private final String mermaidDiagram;
    private final int tableCount;
    private final int relationCount;

    public ConversionResult(String mermaidDiagram, int tableCount, int relationCount) {
        this.mermaidDiagram = mermaidDiagram;
        this.tableCount = tableCount;
        this.relationCount = relationCount;
    }

    public String getMermaidDiagram() {
        return mermaidDiagram;
    }

    public int getTableCount() {
        return tableCount;
    }

    public int getRelationCount() {
        return relationCount;
    }
}
