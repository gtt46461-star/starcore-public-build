"""Offline Java type check. This does not package, sign, install or run the Android app."""
from pathlib import Path as P
import argparse, json, hashlib, subprocess, sys, tempfile, re, xml.etree.ElementTree as ET
def main():
    ap=argparse.ArgumentParser()
    ap.add_argument('--source',type=P,required=True,help='Disposable application checkout with reviewed semantic bindings')
    ap.add_argument('--android',type=P,required=True,help='platforms/android-36/android.jar')
    ap.add_argument('--export',type=P,required=True)
    args=ap.parse_args()
    root=args.source.resolve()
    jar=args.android.resolve(strict=True)
    def run(*cmd): subprocess.run(list(cmd),cwd=root,check=True,stdout=sys.stderr)
    run(sys.executable,'-B','scripts/r967_semantic_identity.py','--check')
    run(sys.executable,'-B','scripts/r926_release_manifest.py','--check')
    for check in [[],['--check']]:
        run(sys.executable,'-B','scripts/r815_generate_provenance.py','--toolchain-file','android36='+str(jar),*check)
    base=root/'app/src/main'
    src=sorted((base/'java').rglob('*.java'))
    gen=sum([sorted((root/'app/build/generated/source'/key).rglob('*.java')) for key in ['r967','r815']],[])
    if len(gen)!=2:raise ValueError('missing generated sources')
    res={}
    def add(k,v):
        if k and v and re.fullmatch('[A-Za-z_]\\w*',v):res.setdefault(k,set()).add(v)
    xml=0
    for p in sorted((base/'res').rglob('*')):
        if not p.is_file(): continue
        tp=p.parent.name.split('-')[0]
        if tp!='values':add(tp,p.stem)
        if p.suffix!='.xml':continue
        node=ET.parse(p).getroot()
        xml+=1
        if tp=='values':
            for c in node:add(c.attrib.get('type',c.tag),c.attrib.get('name','').replace('.','_'))
        for c in node.iter():
            for value in c.attrib.values():
                if value.startswith('@+id/'):add('id',value[5:])
    with tempfile.TemporaryDirectory() as d:
        dest=P(d)
        def put(name,t):
            file=dest/(name+'.java')
            file.write_text(t)
            return file
        stub=(root/'verification/r36-stubs/com/ethk3/novaonepro/BuildConfig.java').read_text()
        stub=stub[:stub.rindex('}')]+ 'public static final String SOURCE_COMMIT_R26="",SOURCE_WORKTREE_SHA256_R31="";}'
        facades=[put('BuildConfig',stub),
            put('RequiresApi','package androidx.annotation; public @interface RequiresApi { int value(); }'),
            put('ChecksSdkIntAtLeast','package androidx.annotation; public @interface ChecksSdkIntAtLeast { int api(); }')]
        contents=['package com.ethk3.novaonepro; public final class R {']
        n=0
        for k,vals in sorted(res.items()):
            contents.append('public static final class '+k+' {')
            for v in sorted(vals):
                n+=1
                contents.append(f'public static final int {v}={n};')
            contents.append('}')
        facades.append(put('R','\n'.join(contents+['}'])))
        (dest/'javac.files').write_text('\n'.join('"'+str(p)+'"' for p in src+gen+facades))
        run("java","-Xmx3800m","-XX:ActiveProcessorCount=4","-m","jdk.compiler/com.sun.tools.javac.Main","-proc:none","-encoding","UTF-8","-source","17","-target","17","-classpath",str(jar),"-d",str(dest/'out'),"@"+str(dest/'javac.files'))
        import shutil
        shutil.copytree(dest/'out',args.export)
        print(json.dumps(dict(production=len(src),generated=len(gen),typeFacades=len(facades),xml=xml,resources=n,classes=len(list((dest/'out').rglob('*.class'))),jarSha256=hashlib.sha256(jar.read_bytes()).hexdigest(),scope='HOST_TYPECHECK_ONLY')))
if __name__=='__main__':main()
