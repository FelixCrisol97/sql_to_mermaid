package crisol;

import java.util.ArrayList;
import java.util.List;

public class Table {

    String name;
    String schema = "";
    List<Column> columns = new ArrayList<>();

    public Table(String name) {
        this.name = name;
    }
}
