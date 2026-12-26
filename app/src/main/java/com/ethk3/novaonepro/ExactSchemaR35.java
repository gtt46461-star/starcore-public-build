package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A closed, additive DDL set. Missing owned objects can be created before the
 * first seal only. Never normalize quoted strings or accept foreign attachments. */
public final class ExactSchemaR35 {
    private static final Pattern HEAD = Pattern.compile(
            "^CREATE (?:UNIQUE )?(TABLE|INDEX|TRIGGER|VIEW) (?:IF NOT EXISTS )?([a-zA-Z_][a-zA-Z_0-9]*)\\b");
    private final Map<String,String> ddl = new LinkedHashMap<>();
    private final Map<String,String> types = new LinkedHashMap<>();
    private final String[] args;
    private final String filter;
    public final String fingerprint;

    public ExactSchemaR35(String[]... groups) {
        for (String[] statements : groups) for (String sql : statements) {
            String stored = sql.trim().replaceFirst(";$", "").replaceFirst(
                    "^CREATE ((?:UNIQUE )?(?:TABLE|INDEX|TRIGGER|VIEW)) IF NOT EXISTS ", "CREATE $1 ");
            Matcher header = HEAD.matcher(stored);
            if (!header.find() || ddl.put(header.group(2), stored) != null)
                throw new IllegalArgumentException("R35_BAD_DEFINITION");
            types.put(header.group(2), header.group(1).toLowerCase(Locale.US));
        }
        List<String> bindings = new ArrayList<>(ddl.keySet());
        String names = slots(bindings.size());
        for (String name : types.keySet()) if (types.get(name).equals("table") || types.get(name).equals("view"))
            bindings.add(name);
        filter = " WHERE (name COLLATE NOCASE IN (" + names + ") OR (tbl_name COLLATE NOCASE IN ("
                + slots(bindings.size() - ddl.size()) + ") AND sql IS NOT NULL))";
        args = bindings.toArray(new String[0]);
        StringBuilder all = new StringBuilder("R35_EXACT_DDL_V1");
        for (String sql : ddl.values()) all.append('|').append(sql.length()).append('|').append(sql);
        fingerprint = V51ChecksumEngine.sha256(all.toString());
    }

    private static String slots(int count) {
        return String.join(",", Collections.nCopies(count, "?"));
    }

    public String[] names() { return ddl.keySet().toArray(new String[0]); }

    private Set<String> inspect(SQLiteDatabase db) {
        Set<String> found = new HashSet<>();
        try (Cursor c = db.rawQuery("SELECT name,type,sql FROM main.sqlite_master" + filter, args)) {
            while (c.moveToNext()) {
                String name = c.getString(0);
                if (!found.add(name) || !ddl.containsKey(name) || !types.get(name).equals(c.getString(1))
                        || !ddl.get(name).equals(c.getString(2)))
                    throw new IllegalStateException("R35_SCHEMA_CONFLICT:" + name);
            }
        }
        try (Cursor c = db.rawQuery("SELECT name FROM sqlite_temp_master" + filter + " LIMIT 1", args)) {
            if (c.moveToFirst()) throw new IllegalStateException("R35_SCHEMA_SHADOW:" + c.getString(0));
        }
        return found;
    }

    public void installMissing(SQLiteDatabase db) {
        if (!db.inTransaction()) throw new IllegalStateException("R35_DDL_WRITER_REQUIRED");
        Set<String> present = inspect(db);
        for (String name : ddl.keySet()) if (!present.contains(name)) db.execSQL(ddl.get(name));
        verify(db);
    }

    public void verify(SQLiteDatabase db) {
        Set<String> missing = new LinkedHashSet<>(ddl.keySet());
        missing.removeAll(inspect(db));
        if (!missing.isEmpty()) throw new IllegalStateException("R35_SCHEMA_MISSING:" + missing.iterator().next());
    }

    public boolean complete(SQLiteDatabase db) {
        try { verify(db); return true; }
        catch (IllegalStateException unavailable) { return false; }
    }
}
