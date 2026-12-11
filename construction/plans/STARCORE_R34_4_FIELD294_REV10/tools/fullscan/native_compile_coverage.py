#!/usr/bin/env python3
"""Recheck preprocessed host C syntax and track included repository headers/fragments for the current APK source tree."""
import argparse,hashlib,json,re,subprocess,tempfile
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
from source_scan import HEADS,tree
def main():
    ap=argparse.ArgumentParser();ap.add_argument("repo",type=Path);ap.add_argument("out",type=Path);ap.add_argument("--jni",required=True,type=Path,help="directory containing jni.h, with linux/jni_md.h underneath");ap.add_argument("--cc",default="cc");a=ap.parse_args()
    repo=a.repo.resolve();root=repo/"app/src/main/cpp"; out=a.out.resolve()
    if not all((a.jni/p).is_file() for p in ["jni.h","linux/jni_md.h"]):raise ValueError("JNI headers are required")
    tracked=tree(repo,HEADS["application"])
    def path_key(p): return p.resolve().relative_to(repo).as_posix()
    def confirm(p):
        b=p.read_bytes();expected=tracked[path_key(p)][1];observed=hashlib.sha1(b"blob "+str(len(b)).encode()+b"\0"+b).hexdigest()
        if observed!=expected:raise ValueError(path_key(p))
    cm=root/"CMakeLists.txt";confirm(cm);cfg=cm.read_text();globs=re.search(r"file\(GLOB ZSTD_FILES ([^\)]+)\)",cfg).group(1).split()
    args=re.search(r"add_library\(starcore_report_cp4 SHARED ([^)]+)\)",cfg).group(1).replace("${ZSTD_FILES}","").split()
    sources=sorted([root/f for f in args]+[p for g in globs for p in root.glob(g)])
    defs=["-D"+d for d in re.search(r"target_compile_definitions\(starcore_report_cp4 PRIVATE ([^)]+)\)",cfg).group(1).split()]
    opts=re.search(r"target_compile_options\(starcore_report_cp4 PRIVATE ([^)]+)\)",cfg).group(1).split()
    incs=["-I"+str(root/d) for d in re.search(r"target_include_directories\(starcore_report_cp4 PRIVATE ([^)]+)\)",cfg).group(1).split()]
    def run(pair):
        i,s=pair;confirm(s)
        with tempfile.TemporaryDirectory() as td:
            mf=Path(td)/"deps.d"; cmd=[a.cc,"-std=gnu11","-fsyntax-only","-MMD","-MF",str(mf),*defs,*opts,*incs,"-I"+str(a.jni),"-I"+str(a.jni/"linux"),str(s)]
            result=subprocess.run(cmd,capture_output=True);k=path_key(s)
            if result.returncode:raise ValueError((k,result.stderr.decode()[:250]))
            deps=mf.read_text().replace("\\\n"," ").partition(":")[2].split()
            repo_deps=sorted({path_key(Path(p)) for p in deps if Path(p).resolve().is_relative_to(root)})
            for p in repo_deps:confirm(repo/p)
            return {"source":k,"returncode":result.returncode,"dependencies":repo_deps}
    with ThreadPoolExecutor(4) as pool: receipts=list(pool.map(run,enumerate(sources)))
    observed={d for row in receipts for d in row["dependencies"]};code={p for p in tracked if p.startswith("app/src/main/cpp/") and Path(p).suffix in (".c",".h",".inc")}
    report={"head":HEADS["application"],"compiler":subprocess.check_output([a.cc,"--version"],text=True).splitlines()[0],"target":subprocess.check_output([a.cc,"-dumpmachine"],text=True).strip(),"flags":["-std=gnu11","-fsyntax-only","-MMD",*defs,*opts],"units":len(receipts),"unique_included_source_or_header_or_fragment":len(observed),"tracked_source_or_header_or_fragment":len(code),"not_in_host_preprocessed_build":sorted(code-observed),"receipts":receipts}
    (out/"native_compile_coverage.json").write_text(json.dumps(report,indent=2,sort_keys=True)+"\n")
    print(report["units"],len(observed),len(code),report["not_in_host_preprocessed_build"])
if __name__=="__main__":main()
