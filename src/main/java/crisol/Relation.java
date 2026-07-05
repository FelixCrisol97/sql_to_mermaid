package crisol;

public class Relation {

    String sourceTable;
    String targetTable;
    String column;
    RelationType type;

    public Relation(
            String sourceTable,
            String targetTable,
            String column,
            RelationType type) {
        this.sourceTable = sourceTable;
        this.targetTable = targetTable;
        this.column = column;
        this.type = type;
    }
}
