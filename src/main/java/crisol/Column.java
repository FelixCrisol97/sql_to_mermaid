package crisol;

public class Column {

    String name;
    String type;
    boolean primaryKey;
    boolean foreignKey;
    boolean unique;
    boolean notNull;

    public Column(
            String name,
            String type,
            boolean primaryKey,
            boolean foreignKey,
            boolean unique,
            boolean notNull) {
        this.name = name;
        this.type = type;
        this.primaryKey = primaryKey;
        this.foreignKey = foreignKey;
        this.unique = unique;
        this.notNull = notNull;
    }
}
