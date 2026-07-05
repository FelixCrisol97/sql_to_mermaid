package crisol;

public class Column {

    String name;
    String type;
    boolean primaryKey;
    boolean foreignKey;
    boolean unique;

    public Column(
            String name,
            String type,
            boolean primaryKey,
            boolean foreignKey,
            boolean unique) {
        this.name = name;
        this.type = type;
        this.primaryKey = primaryKey;
        this.foreignKey = foreignKey;
        this.unique = unique;
    }
}
