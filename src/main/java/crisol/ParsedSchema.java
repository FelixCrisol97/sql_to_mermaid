package crisol;

import java.util.List;

/**
 * Resultado de parsear un script SQL: las tablas y relaciones ya resueltas
 * (sin colisiones de nombre entre esquemas, con las relaciones N:N ya
 * detectadas y las tablas de unión ocultas si corresponde).
 */
class ParsedSchema {

    final List<Table> tables;
    final List<Relation> relations;

    ParsedSchema(List<Table> tables, List<Relation> relations) {
        this.tables = tables;
        this.relations = relations;
    }
}
