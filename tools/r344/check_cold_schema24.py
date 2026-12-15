"""Replay only the declaration phase of DbHelper with desktop SQLite.
Complements Android instrumentation, not a replacement for an installation."""
from pathlib import Path
import argparse
import hashlib
import json
import re
import sqlite3
import subprocess
import tempfile
import time


def declarations(source, classpath, output, *, runtime_v20=False):
    methods = {m.group(1): m.group(0) for m in re.finditer(
        r'^    private void (\w+)\(SQLiteDatabase db[^)]*\)\s*\{.*?^    }', source, re.S | re.M)}
    use = {}
    def visit(name):
        if name in use or name in {'addColumn', 'createBase', 'execQuiet'}:
            return
        use[name] = methods[name]
        for callee in re.findall(r'\b(\w+)\(\s*db\b', use[name]):
            visit(callee)
    for method in ('createBaseTables', 'migrateColumns', 'ensureLinkModificationV2Schema'):
        visit(method)
    code = '''package com.ethk3.novaonepro;
import static com.ethk3.novaonepro.DbHelper.*;
import java.util.*;
public class DeclarationCapture {
    static class SQLiteDatabase {}
    final ColdColumnsR24 plan=new ColdColumnsR24();
    final List<String> ops=new ArrayList<>();
    void addColumn(SQLiteDatabase db,String table,String sql){
        plan.add(table,sql.trim().split(" ")[0],sql);
        ops.add("A\\t"+table+"\\t"+sql);
    }
    void createBase(SQLiteDatabase db,String table,String body){
        ops.add("C\\t"+table+"\\t"+body);
    }
    void execQuiet(SQLiteDatabase db,String sql){
        ops.add("S\\t-\\t"+sql.replace("\\n"," "));
    }
    void execute(){
        SQLiteDatabase db=new SQLiteDatabase();
        createBaseTables(db);migrateColumns(db);ensureLinkModificationV2Schema(db);
        plan.collecting=false;
        for(String op:ops){
            String[] parts=op.split("\\t",3);
            if("C".equals(parts[0]))op=op+"\\t"+plan.expand(parts[1],parts[2]);
            System.out.println(op);
        }
    }
    public static void main(String[] args){new DeclarationCapture().execute();}
''' + '\n'.join(use.values()) + '\n}\n'
    if runtime_v20:
        # The input snapshot is independent of this declaration pass. Capture
        # actual runtime order too, including the distinct generic fallback.
        code = code.replace("        plan.collecting=false;", """
        V20TailR24.pristine(plan);
        plan.collecting=false;
        for(String table:V20TailR24.tables())
            ops.add("G\\t"+table+"\\t"+V20TailR24.GENERIC_BODY);
        for(String table:V20TailR24.tables())
            V20TailR24.visit((name,type)->ops.add("V\\t"+table+"\\t"+name+" "+type));
""")
    java = output / 'DeclarationCapture.java'
    java.write_text(code, encoding='utf-8')
    subprocess.run(['javac', '-proc:none', '-encoding', 'UTF-8', '-d', output, '-cp', classpath, java], check=True)
    return subprocess.check_output(['java', '-cp', str(output)+':'+classpath,
                                    'com.ethk3.novaonepro.DeclarationCapture'], text=True).splitlines()


def replay(calls, merged):
    edits, created = 0, 0
    database = sqlite3.connect(':memory:')
    began = time.perf_counter()
    seen = {}
    with database:
        for item in calls:
            kind, table, text, *expanded = item.split('\t')
            if kind == 'C':
                body = expanded[0] if merged else text
                database.execute('CREATE TABLE IF NOT EXISTS ' + table + ' (' + body + ')')
                seen[table] = {x[1].lower() for x in database.execute('PRAGMA table_info(' + table + ')')}
                created += 1
            elif kind == 'A':
                column = text.split()[0].lower()
                if column not in seen[table]:
                    database.execute('ALTER TABLE ' + table + ' ADD COLUMN ' + text)
                    seen[table].add(column)
                    edits += 1
            else:
                database.execute(text)
    duration = time.perf_counter() - began
    sql = database.execute('SELECT type,name,tbl_name,sql FROM sqlite_master ORDER BY type,name').fetchall()
    cols = {table: database.execute('PRAGMA table_info(' + table + ')').fetchall() for table in seen}
    assert database.execute('PRAGMA integrity_check').fetchall() == [('ok',)]
    database.close()
    return sql, cols, dict(createCalls=created, alters=edits, seconds=round(duration, 4))


if __name__ == '__main__':
    args = argparse.ArgumentParser()
    args.add_argument('classes')
    source = Path('app/src/main/java/com/ethk3/novaonepro/DbHelper.java').read_text()
    with tempfile.TemporaryDirectory() as tmp:
        events = declarations(source, args.parse_args().classes, Path(tmp))
    a, x, before = replay(events, False)
    b, y, after = replay(events, True)
    assert x == y, [k for k in x if x[k] != y.get(k)]
    assert a == b, [(i[1], j[1]) for i, j in zip(a, b) if i != j]
    assert after['alters'] < before['alters']
    print(json.dumps(dict(scope='HOST_SQLITE_COLD_DECLARATIONS', before=before, after=after, sqlite=sqlite3.sqlite_version,
                          tables=len(x), sqlEntries=len(a), columns=sum(map(len, x.values())),
                          schemaSha256=hashlib.sha256(json.dumps([a,x], sort_keys=True).encode()).hexdigest(),
                          fullSchemaAndColumnDefinitionsEqual=True), sort_keys=True))
