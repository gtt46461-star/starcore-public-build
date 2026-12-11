#!/usr/bin/env python3
"""Map physical Java declarations, C function definitions and candidate Java database API calls."""
import argparse
import hashlib
import json
import re
from collections import Counter
from pathlib import Path
from tree_sitter import Language, Parser, Query, QueryCursor
import tree_sitter_java
import tree_sitter_c
from scan_source import save_tsv

JAVA = Language(tree_sitter_java.language())
C = Language(tree_sitter_c.language())
JDECL = Query(JAVA, "[(method_declaration) (constructor_declaration) (compact_constructor_declaration)] @declaration")
CDECL = Query(C,"(function_definition) @declaration")
PORTS = {"rawQuery","query","execSQL","insert","insertOrThrow","insertWithOnConflict","replace","replaceOrThrow","update","updateWithOnConflict","delete","compileStatement","executeInsert","executeUpdateDelete","add"}
CALL = Query(JAVA,"(method_invocation name: (identifier) @method) @whole")
OP = re.compile(r'\b(SELECT|INSERT|UPDATE|DELETE|CREATE|ALTER|DROP|WITH|REPLACE|PRAGMA)\b', re.I)
TABLE = re.compile(r'\b(?:r\d{2,4}_\w+|v\d{2,3}_\w+|[A-Za-z_][A-Za-z0-9_]*_r\d{2,4}|draws|trades)\b|\b(?:[A-Za-z_]\w*\.)?TABLE_[A-Z0-9_]+\b')
CNAME = Query(C,"(function_declarator declarator: (identifier) @id)")
SQLFRAG = Query(JAVA,"(string_fragment) @literal")

def audit(source,out):
    declarations=[["path","grammar","name","line_first","line_last","byte_start","byte_end_exclusive","body_sha256"]]
    ports=[["path","line","end_line","byte_start","byte_end_exclusive","owner_method_line","api","literal_verbs","table_spellings","expression_sha256"]]
    inventory=[["path","grammar","parser_has_error","declaration_count","candidate_db_calls","sql_fragments"]]
    counts=Counter()
    selected=sorted(p for p in (source/"app").rglob("*") if p.is_file() and p.suffix in {".java",".c",".h",".inc"})
    for path in selected:
        java=path.suffix==".java"; lang=JAVA if java else C; raw=path.read_bytes()
        tree=Parser(lang).parse(raw); rel=path.relative_to(source).as_posix()
        kind="Java" if java else "C"; counts[kind+"_files"]+=1
        nodes=QueryCursor(JDECL if java else CDECL).captures(tree.root_node).get("declaration",[])
        for node in sorted(nodes,key=lambda n:n.start_byte):
            if java: name=node.child_by_field_name("name")
            else:
                dec=node.child_by_field_name("declarator")
                ids=QueryCursor(CNAME).captures(dec).get("id",[]) if dec else []
                name=min(ids,key=lambda n:n.start_byte) if ids else None
            label=name.text.decode() if name else ""
            declarations.append([rel,kind,label,node.start_point.row+1,node.end_point.row+1,node.start_byte,node.end_byte,hashlib.sha256(node.text).hexdigest()])
        calls=0; fragments=0
        if java:
            fragments=sum(1 for n in QueryCursor(SQLFRAG).captures(tree.root_node).get("literal",[]) if OP.search(n.text.decode()))
            matches=QueryCursor(CALL).matches(tree.root_node)
            for _,capture in sorted(matches,key=lambda r:r[1]["whole"][0].start_byte):
                name=capture["method"][0].text.decode()
                if name not in PORTS: continue
                node=capture["whole"][0]; expr=node.text.decode()
                literals=QueryCursor(SQLFRAG).captures(node).get("literal",[])
                verbs=sorted({m.group().upper() for lit in literals for m in OP.finditer(lit.text.decode())})
                if name=="add" and not verbs: continue
                parent=node.parent
                while parent and parent.type not in {"method_declaration","constructor_declaration","compact_constructor_declaration"}: parent=parent.parent
                ports.append([rel,node.start_point.row+1,node.end_point.row+1,node.start_byte,node.end_byte,parent.start_point.row+1 if parent else "",name,",".join(verbs),",".join(sorted(set(TABLE.findall(expr)))),hashlib.sha256(node.text).hexdigest()])
                calls+=1
        error=tree.root_node.has_error
        counts[kind+"_error_files"]+=int(error); counts[kind+"_declarations"]+=len(nodes);counts["candidate_db_calls"]+=calls;counts["sql_fragments"]+=fragments
        inventory.append([rel,kind,int(error),len(nodes),calls,fragments])
        del tree,nodes
    for name,rows in (("source_declarations",declarations),("sql_call_sites",ports),("syntax_files",inventory)):save_tsv(out/(name+".tsv.gz"),rows)
    (out/"syntax_totals.json").write_text(json.dumps(dict(counts),sort_keys=True,indent=2)+"\n")

if __name__=="__main__":
    p=argparse.ArgumentParser(description=__doc__);p.add_argument("source",type=Path);p.add_argument("--out",type=Path,required=True)
    a=p.parse_args();a.out.mkdir(exist_ok=True,parents=True);audit(a.source,a.out)
