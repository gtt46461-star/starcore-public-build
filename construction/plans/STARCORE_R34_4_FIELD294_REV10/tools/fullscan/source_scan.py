#!/usr/bin/env python3
"""Inspect pinned Git blobs. Never executes project code. See SOURCE_COVERAGE.md for scope."""
import argparse, ast, csv, gzip, hashlib, html.parser, io, json, os, re, sqlite3, subprocess, sys
from collections import Counter, defaultdict
from functools import lru_cache
from pathlib import Path, PurePosixPath
from xml.etree import ElementTree as ET

HEADS = {"application":"3d1743718be7905fd700856f6a336e26afe9f7c9","plan":"9b04f262e8bdac2dcf8c0b7e0e32c21bc7a61b36","signing":"34a22825b42d84c842495313d0a7985f1c6f70f1"}
CODES = {".java":"java",".c":"c",".inc":"c",".h":"c",".py":"python",".xml":"xml",".json":"json",".jsonl":"jsonl",".yml":"yaml",".yaml":"yaml",".sh":"shell",".sql":"sql",".gradle":"gradle",".properties":"properties",".pro":"proguard",".patch":"patch",".diff":"patch",".html":"html",".bat":"batch",".groovy":"gradle",".kt":"kotlin",".kts":"kotlin",".cpp":"cpp",".mk":"make",".js":"javascript",".svg":"xml"}
def kind(path,mode):
    p=PurePosixPath(path)
    if path.endswith(".java.inc"): return "java_fragment"
    if p.name=="CMakeLists.txt": return "cmake"
    if p.name in ("gradlew","quality_experiment_r341"): return "shell"
    if p.name=="local.properties.example": return "properties"
    if path.startswith("app/") and p.suffix in (".tsv",".csv"): return "asset_table"
    if path.startswith("app/") and p.suffix == ".gz": return "asset_gzip"
    if path.startswith("app/") and p.suffix == ".bin": return "asset_binary"
    if path.startswith("app/") and p.name in ("LICENSE","COPYING"): return "license_text"
    if path.startswith("app/") and p.suffix==".txt": return "asset_text"
    if p.name.lower().startswith("dockerfile") or p.name in ("Makefile","GNUmakefile"): return "build_script"
    if p.suffix==".jfc": return "xml"
    if p.suffix==".ast": return "serialized_ast"
    if p.suffix in ("",".txt"): return "text_probe"
    if p.suffix in CODES: return CODES[p.suffix]
    if mode=="100755": return "executable_payload"
    return "index_only"

def scope(p):
    if p.startswith("app/src/main/cpp/vendor/"): return "app-native-vendor"
    if p.startswith("app/src/main/java/"): return "app-production-java"
    if p.startswith("app/src/main/cpp/"): return "app-native"
    if p.startswith("app/src/main/"): return "app-manifest-resource-asset"
    if p.startswith("app/src/androidTest/"): return "app-device-test"
    if p.startswith("app/src/test/"): return "app-host-test"
    if p.startswith("app/build/generated/"): return "app-tracked-generated"
    if p.startswith(("app/","gradle/")) or PurePosixPath(p).name in ("build.gradle","settings.gradle","gradle.properties","gradlew","gradlew.bat","local.properties.example"): return "build-config"
    if p.startswith(".github/"): return "ci-dispatch-and-workflows"
    if p.startswith(("verification/","evidence/")): return "test-evidence-fixture"
    if p.startswith(("construction/","docs/")): return "plan-snapshot-history"
    if p.startswith(("tools/","scripts/","ci/","schema/","training/","engineering/","research_data/")): return "tool-schema-training"
    return "repository-other"

def git(repo,args,data=None,env=None):
    return subprocess.check_output(["git","-C",str(repo)]+args,input=data,env=env or os.environ)
def tree(repo,ref):
    result={}
    for s in git(repo,["ls-tree","-rz",ref]).split(b"\0"):
        if not s: continue
        desc,name=s.split(b"\t",1)
        mode,typ,oid=desc.decode().split()
        result[name.decode()] = (mode,oid)
    return result

def dumps(d): return json.dumps(d,sort_keys=True,ensure_ascii=False,separators=(",",":"))
def write_gzip(path,rows,header):
    with path.open("wb") as f,gzip.GzipFile(filename="",fileobj=f,mode="wb",mtime=0) as z, io.TextIOWrapper(z,encoding="utf-8",newline="") as w:
        wr=csv.writer(w,delimiter="\t",lineterminator="\n"); wr.writerow(header);wr.writerows(rows)

def prefetch(repo,oids):
    env=dict(os.environ,GIT_NO_LAZY_FETCH="1")
    ls=git(repo,["cat-file","--batch-check=%(objectname) %(objecttype)"],"".join(x+"\n" for x in sorted(oids)).encode(),env).decode().splitlines()
    missing=[x.split()[0] for x in ls if x.endswith(" missing")]
    print("Fetching",len(missing),"missing of",len(oids),"blobs",flush=True)
    for i in range(0,len(missing),1500):
        git(repo,["-c","maintenance.auto=false","fetch","--no-tags","--no-write-fetch-head","--filter=blob:none","--recurse-submodules=no","--stdin","origin"],"".join(x+"\n" for x in missing[i:i+1500]).encode())
        print("Fetched",min(i+1500,len(missing)),flush=True)

JAVA_NAMES=["class_declaration","interface_declaration","enum_declaration","annotation_type_declaration","record_declaration"]
RISK_CALLS={"rawQuery","execSQL","beginTransaction","endTransaction","setTransactionSuccessful","insert","insertOrThrow","update","delete","replace","replaceOrThrow","compileStatement","getReadableDatabase","getWritableDatabase","startService","startForegroundService","postDelayed","scheduleAtFixedRate","sleep","openOutputStream","deleteRecursively","renameTo","Class.forName","loadLibrary","nativeLoad","startForeground","getContentResolver"}
@lru_cache(maxsize=None)
def syntax(kind):
    import tree_sitter as ts
    if kind=="c": import tree_sitter_c as lang
    elif kind=="bash": import tree_sitter_bash as lang
    else: import tree_sitter_java as lang
    l=ts.Language(lang.language());p=ts.Parser(l)
    qtext = " ".join("("+t+") @"+t for t in JAVA_NAMES+["method_declaration","constructor_declaration","method_invocation","catch_clause","synchronized_statement","object_creation_expression","throw_statement","type_identifier","package_declaration","field_access","marker_annotation","annotation","method_reference"]) if kind=="java" else ("(function_definition) @fn (call_expression) @call (preproc_include) @include" if kind=="c" else "(command) @cmd (function_definition) @fn")
    return p,ts.Query(l,qtext)
def ts_parse(k,b):
    from tree_sitter import QueryCursor
    p,q=syntax(k);tr=p.parse(b);root=tr.root_node
    nodes=QueryCursor(q).captures(root)
    def name(n): 
        v=n.child_by_field_name("name")
        return v.text.decode("utf8",errors="replace") if v else ""
    m={t:len(ns) for t,ns in nodes.items() if t not in ("type_identifier","package_declaration","field_access","marker_annotation","annotation","method_reference")}
    refs=set()
    dt={}
    if k=="java":
        m["empty_catch"]=sum(len(n.child_by_field_name("body").named_children)==0 for n in nodes.get("catch_clause",[]) if n.child_by_field_name("body"))
        calls=Counter(name(n) for n in nodes.get("method_invocation",[]))
        m["review_calls"]={t:calls[t] for t in sorted(calls.keys()&RISK_CALLS)}
        m["types"]=sorted({name(n) for t in JAVA_NAMES for n in nodes.get(t,[])})
        declared=sorted({name(n) for t in JAVA_NAMES for n in nodes.get(t,[]) if n.parent and n.parent.type=="program"})
        # Static-use graph includes type tokens as well as utility classes in ClassName.call().
        refs={n.text.decode("utf8",errors="replace") for n in nodes.get("type_identifier",[])}
        for n in nodes.get("method_invocation",[])+nodes.get("field_access",[]):
            o=n.child_by_field_name("object")
            if o and o.type=="identifier": refs.add(o.text.decode("utf8",errors="replace"))
        for n in nodes.get("annotation",[])+nodes.get("marker_annotation",[]):
            nm=name(n).split(".")[-1]
            if nm: refs.add(nm)
        for n in nodes.get("method_reference",[]):
            if n.named_children: refs.add(n.named_children[0].text.decode(errors="replace").split(".")[-1])
        pkgs=nodes.get("package_declaration",[])
        pkg=re.sub(r"^package\s+|\s*;$","",pkgs[0].text.decode("utf8",errors="replace")) if pkgs else ""
        dt={"decl":declared,"pkg":pkg}
    issues=[]
    if root.has_error:
        queue=[root]
        while queue and len(issues)<8:
            n=queue.pop()
            if n.type=="ERROR" or n.is_missing: issues.append("%s@%d"%(n.type,n.start_point.row+1))
            else:queue.extend(x for x in reversed(n.children) if x.has_error or x.is_missing)
    return ("grammar_unresolved" if root.has_error else "parsed"),m,issues,dt,refs

def analyze(k,b):
    m={}; issues=[];info={};refs=set();s="inspected"
    try:
        if k in ("text_probe","executable_payload","build_script"):
            first=b.split(b"\n",1)[0]
            if first.startswith(b"#!") and b"python" in first:
                return analyze("python",b)
            if first.startswith(b"#!") and b"sh" in first:
                return analyze("shell",b)
            m={"has_shebang":first.startswith(b"#!"),"nonempty_lines":sum(bool(v.strip()) for v in b.splitlines())};s="text_signature_read"
        elif k in ("java","java_fragment","c"):
            if k=="java_fragment":
                s,m,issues,info,refs=ts_parse("java",b"class Fragment {\n"+b+b"\n}");s="fragment_"+s
            else:s,m,issues,info,refs=ts_parse(k,b)
        elif k=="python":
            a=ast.parse(b); c=Counter(type(n).__name__ for n in ast.walk(a));m={x:c[x] for x in ("ClassDef","FunctionDef","AsyncFunctionDef","Call","ExceptHandler")};s="parsed"
        elif k=="xml":
            root=ET.fromstring(b);m={"root":root.tag,"elements":sum(1 for _ in root.iter())};s="parsed"
        elif k=="yaml":
            import yaml
            root=yaml.safe_load(b);m={"jobs":len(root.get('jobs',{})) if isinstance(root,dict) else 0};s="parsed"
        elif k in ("json","jsonl") and not b.strip():
            s="empty_json_artifact";m={"bytes":len(b)}
        elif k in ("json","jsonl") and not b.strip(b"\0"):
            s="zero_filled_json_artifact";m={"bytes":len(b)}
        elif k=="json":
            o=json.loads(b);m={"root":type(o).__name__,"entries":len(o) if isinstance(o,(list,dict)) else 1};s="parsed"
        elif k=="jsonl":
            count=0
            for n,line in enumerate(b.splitlines(),1):
                if line.strip():json.loads(line);count+=1
            m={"records":count};s="parsed"
        elif k=="shell" or (k=="executable_payload" and b.startswith(b'#!') and b'sh' in b.split(b'\n',1)[0]):
            if k=="shell" and b.startswith(b'#!') and b'python' in b.split(b'\n',1)[0]: return analyze("python",b)
            r=subprocess.run(["bash","-n"],input=b,stdout=subprocess.DEVNULL,stderr=subprocess.PIPE,env={"PATH":"/usr/bin:/bin","LC_ALL":"C"})
            m={"syntax_return":r.returncode};s="parsed" if r.returncode==0 else "grammar_unresolved"
            if r.returncode:issues=[r.stderr.decode(errors="replace").splitlines()[0][:220]]
        elif k=="sql":
            # Token-based statement completeness with SQLite API; do not execute repo SQL.
            stmt="";n=0
            for part in b.decode("utf-8-sig").split(";")[:-1]: 
                stmt+=part+";"
                if sqlite3.complete_statement(stmt):n+=1;stmt=""
            m={"complete_statements":n};s="sqlite_delimiters"
        elif k=="asset_table":
            text=b.decode("utf-8-sig"); rows=csv.reader(io.StringIO(text),delimiter="\t" if "\t" in text.partition("\n")[0] else ",");m={"rows":sum(1 for _ in rows)};s="parsed"
        elif k=="asset_gzip":
            payload=gzip.decompress(b);m={"bytes":len(payload),"lines":len(payload.splitlines())};s="gzip_crc_read"
        elif k=="patch":
            m={"file_pairs":b.count(b"\n+++ "),"hunks":len(re.findall(br"^@@ ",b,re.M))};s="patch_structure"
        elif k=="html":
            hp=html.parser.HTMLParser();hp.feed(b.decode("utf-8-sig"));hp.close();s="html_tokens"
        elif k=="gradle" or k=="cmake":
            m={"tasks":len(re.findall(br"\btasks?\b",b)),"includes":len(re.findall(br"\binclude\b",b)),"apply_or_requires":len(re.findall(br"\b(apply|requires|target_link_libraries)\b",b))};s="build_tokens"
        else:
            m={"nonempty_lines":sum(bool(v.strip()) for v in b.splitlines())};s="bytes_read"
    except (ValueError,SyntaxError,UnicodeError,ET.ParseError,EOFError,csv.Error) as e:
        s="parse_failed";issues=[str(e).splitlines()[0][:220]]
    except Exception as e:
        if e.__class__.__module__.startswith("yaml"):s="parse_failed";issues=[str(e).splitlines()[0][:220]]
        else:raise
    return s,m,issues,info,refs
def main():
    ap=argparse.ArgumentParser();ap.add_argument("repo",type=Path);ap.add_argument("out",type=Path);ap.add_argument("--prefetch-only",action="store_true");ap.add_argument("--offline",action="store_true");args=ap.parse_args()
    repo=args.repo.resolve();out=args.out.resolve();out.mkdir(parents=True,exist_ok=True);csv.field_size_limit(100_000_000)
    trees={role:tree(repo,head) for role,head in HEADS.items()}
    with_by_hash=defaultdict(list)
    counts=Counter();paths_by_role=Counter()
    for role,t in trees.items():
        for p,(mode,oid) in t.items():
            k=kind(p,mode);paths_by_role[role]+=1
            if k!="index_only":with_by_hash[oid].append((k,role,p)); counts[role]+=1
    if not args.offline:prefetch(repo,with_by_hash)
    if args.prefetch_only:return
    # Read every selected blob; verify content against the frozen Git object identity.
    br=subprocess.Popen(["git","-C",str(repo),"cat-file","--batch"],stdin=subprocess.PIPE,stdout=subprocess.PIPE,env=dict(os.environ,GIT_NO_LAZY_FETCH="1"))
    output={};source_info={};rels={}; total=len(with_by_hash)
    for i,(oid,entries) in enumerate(sorted(with_by_hash.items())):
        br.stdin.write((oid+"\n").encode());br.stdin.flush();hdr=br.stdout.readline().split()
        if len(hdr)!=3 or hdr[0].decode()!=oid or hdr[1]!=b"blob":raise ValueError(hdr)
        n=int(hdr[2]);b=br.stdout.read(n)
        if br.stdout.read(1)!=b"\n" or hashlib.sha1(b"blob "+str(n).encode()+b"\0"+b).hexdigest()!=oid:raise ValueError(oid)
        for k in sorted({k for k,_,_ in entries}):
            s,m,issues,di,refs=analyze(k,b)
            output[(oid,k)]=(n,len(b.splitlines()),s,m,issues)
            current_java=[p for ek,r,p in entries if r=="application" and ek==k=="java" and (scope(p) in ("app-production-java","app-tracked-generated"))]
            for p in current_java:source_info[p]=(di,refs)
        if i%2000==0:print("Analyzed",i,"/",total,flush=True)
    br.stdin.close();br.stdout.close()
    if br.wait():raise ValueError("git cat-file failed")
    classes=defaultdict(set)
    for p,(di,_) in source_info.items():
        for nm in di["decl"]:classes[nm].add(p)
    readers=defaultdict(set);outrefs=defaultdict(set)
    for p,(_,refs) in source_info.items():
        for nm in sorted(refs):
            if nm not in classes:continue
            for dep in classes[nm]-{p}:readers[dep].add(p);outrefs[p].add(dep)
    write_gzip(out/"production_java_references.tsv.gz",((p,source_info[p][0]["pkg"],"|".join(source_info[p][0]["decl"]),len(readers[p]),len(outrefs[p]),"|".join(sorted(outrefs[p]))) for p in sorted(source_info)),["path","package","top_level_types","lexical_incoming_files","lexical_outgoing_files","outgoing_paths"])
    allpaths=sorted(set().union(*trees.values())); roles=list(trees)
    write_gzip(out/"pinned_tree_paths.tsv.gz",((p,scope(p),*[t[p][0]+":"+t[p][1] if p in t else "" for t in trees.values()]) for p in allpaths),["path","scope",*roles])
    curapp=Counter();byrole={r:Counter() for r in trees};byscope=defaultdict(Counter);anom=[];rows=[];sources=Counter()
    for p in allpaths:
        seen=defaultdict(list)
        for role,t in trees.items():
            if p in t:
                mode,oid=t[p];k=kind(p,mode)
                if k!="index_only":seen[(oid,k)].append(role)
        for (oid,k),roles in seen.items():
            n,loc,s,m,issues=output[(oid,k)]
            rows.append((p,"|".join(roles),scope(p),oid,k,n,loc,s,dumps(m)))
            for r in roles:byrole[r][s]+=1
            if "application" in roles:
                byscope[scope(p)][s]+=1
                if p.startswith("app/"):curapp[s]+=1
                if p in source_info:
                    for key,v in m.items():
                        if isinstance(v,int):sources[key]+=v
            if issues:anom.append((p,"|".join(roles),scope(p),oid,k,s,"|".join(issues)))
    write_gzip(out/"source_file_analysis.tsv.gz",rows,["path","roles","scope","git_blob","kind","bytes","lines","check_result","metrics_json"])
    write_gzip(out/"parser_exceptions.tsv.gz",anom,["path","roles","scope","git_blob","kind","status","locations_or_error"])
    stats={"heads":HEADS,"trees":{r:git(repo,["rev-parse",h+"^{tree}"]).decode().strip() for r,h in HEADS.items()},"paths_per_tree":paths_by_role,"analyzed_paths_per_tree":counts,"analyzed_stats":byrole,"unique_union_paths":len(allpaths),"unique_analyzed_git_blobs":len(with_by_hash),"path_versions_analyzed":len(rows),"application_path_results":byscope,"application_app_results":curapp,"application_java_files_for_type_graph":len(source_info),"application_java_ast":sources,"application_java_zero_static_incoming":sum(not readers[p] for p in source_info),"application_java_simple_name_collisions":sum(len(v)>1 for v in classes.values()),"current_by_kind":dict(Counter(kind(p,m) for p,(m,_) in trees["application"].items())),"app_current_by_kind":dict(Counter(kind(p,m) for p,(m,_) in trees["application"].items() if p.startswith("app/"))),"parser_exception_path_versions":len(anom)}
    (out/"coverage_summary.json").write_text(json.dumps(stats,ensure_ascii=False,sort_keys=True,indent=2)+"\n")
    print("Done",len(rows),"analyzed path versions,",len(anom),"parser exceptions",flush=True)
if __name__=="__main__":main()
