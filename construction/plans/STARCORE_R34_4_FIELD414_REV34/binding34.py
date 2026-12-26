"""F23 metadata methods only. No archive loading, teacher binding, model, database or publication."""
from pathlib import Path
from collections import Counter
from quality import need
import hashlib,json,re,subprocess,sys,tempfile

PINS={'FamilyRegistryR26.java':'b4decb3102cd8c52bbd505c68a3c6361a8a96bc521992f96dc8c9847267cf4b8',
      'HistoricalGenomeImportR967.java':'8bc57cf7db94b939ca50b09cd51cb9417aae8bd2f5f49966b87d69296dc34b4a'}

def read(folder):
    root=Path(folder)
    path=root/'app/src/main/java/com/ethk3/novaonepro'
    if not path.is_dir():path=root
    src=[]
    for name,h in PINS.items():
        f=path/name
        if name=='FamilyRegistryR26.java' and (path/'strategyv2'/name).is_file():f=path/'strategyv2'/name
        data=f.read_bytes()
        need(hashlib.sha256(data).hexdigest()==h,'pinned file '+name)
        src.append(data.decode('utf8'))
    return src

def constant(src,key):
    m=re.findall(r'^\s*(?:public|private) static final String '+key+r'\s*=\s*"[^"]+";',src,re.M)
    need(len(m)==1,'constant scope')
    return m[0]+'\n'

def method(src,signature):
    need(src.count(signature)==1,'method scope')
    start=src.index(signature)
    stop=src.index('{',start)+1
    level=1
    while level:
        level+=(src[stop]=='{')-(src[stop]=='}')
        stop+=1
    return src[start:stop]+'\n'

def run(root):
    original,archive=read(root)
    source='package com.ethk3.novaonepro; public final class HistoricalGenomeImportR967 {\n'+constant(archive,'SOURCE_SHA')+'}\n'
    registry='package com.ethk3.novaonepro.strategyv2;\nimport java.util.*;\npublic final class FamilyRegistryR26 {\n'
    for name in ('ORIGINAL_TEACHER','ORIGINAL_STATE','ORIGINAL_TRAINED_THROUGH'):
        registry+=constant(original,name)
    for name in ('public static boolean originalProgramR24(', 'static String originalTeacherDependencyR344(',
                 'static Map<String,Object> originalTeacherEvidenceR344('):
        registry+=method(original,name)
    registry+="""
    static void require(boolean ok){if(!ok)throw new AssertionError();}
    static void inspect(Map<String,String> b,String expected) {
        String dep=originalTeacherDependencyR344(b);
        Map<String,Object> e=originalTeacherEvidenceR344(b);
        require(dep.equals(expected));
        require(e.keySet().equals(Set.of("dependency","role","binding","trainedThrough")));
        require(Objects.equals(e.get("binding"),b));
        require(Objects.equals(e.get("dependency"),expected.isEmpty()?null:expected));
        require(Objects.equals(e.get("role"),expected.isEmpty()?b.get("scope"):null));
        require(Objects.equals(e.get("trainedThrough"),expected.isEmpty()?ORIGINAL_TRAINED_THROUGH:null));
        System.out.println(expected.isEmpty()?"MATCHED_METADATA_ONLY":expected);
    }
    public static void main(String[] args){
        require(originalProgramR24(ORIGINAL_TEACHER));
        require(!originalProgramR24(null) && !originalProgramR24(ORIGINAL_STATE));
        var ref=Map.of("abi","1","scope","LEGACY_REPORTED_PREFERENCE_PROJECTION_V1",
            "asset",com.ethk3.novaonepro.HistoricalGenomeImportR967.SOURCE_SHA,
            "teacher",ORIGINAL_TEACHER,"state",ORIGINAL_STATE);
        inspect(null,"F23_ORIGINAL_TEACHER_NOT_BOUND");
        inspect(Map.of(),"F23_ORIGINAL_TEACHER_NOT_BOUND");
        inspect(ref,"");
        String[] keys={"abi","scope","asset","teacher","state"};
        String[] errors={"F23_BINDING_ABI","F23_BINDING_ROLE","F23_ORIGINAL_ARCHIVE_SHA256",
                         "F23_ORIGINAL_TEACHER_HASH","F23_ORIGINAL_STATE_DIGEST"};
        for(int i=0;i<keys.length;i++){
            String key=keys[i],s=ref.get(key);
            var b=new HashMap<>(ref);
            b.remove(key);inspect(b,errors[i]);
            b.put(key,null);inspect(b,errors[i]);
            b.put(key,(s.charAt(0)=='0'?"1":"0")+s.substring(1));inspect(b,errors[i]);
            for(int j=i;j<keys.length;j++)b.put(keys[j],"");
            inspect(b,errors[i]);
        }
        var tag=new HashMap<>(ref);
        tag.put("trainedThrough","ignored");inspect(tag,"");
        // Evidence is a projection. Check that it cannot serve as an immutable receipt by itself.
        var evidence=originalTeacherEvidenceR344(tag);
        tag.remove("state");
        require(evidence.get("binding")==tag && evidence.get("dependency")==null);
        inspect(tag,"F23_ORIGINAL_STATE_DIGEST");
    }
}
"""
    need(not any(t in registry for t in ('bindLegacyTeacher(', 'ADAPTERS.', 'ModelReplaySU2','SQLite')),'isolated')
    with tempfile.TemporaryDirectory() as d:
        p=Path(d)
        (p/'FamilyRegistryR26.java').write_text(registry,encoding='utf8')
        (p/'HistoricalGenomeImportR967.java').write_text(source,encoding='utf8')
        # Avoid echoing arbitrary compiler diagnostics or any extracted field values.
        for argv in (['java','-m','jdk.compiler/com.sun.tools.javac.Main','-proc:none','-encoding','UTF-8','-classpath','.', '-d','.',
                      'FamilyRegistryR26.java','HistoricalGenomeImportR967.java'],
                     ['java','-cp','.','com.ethk3.novaonepro.strategyv2.FamilyRegistryR26']):
            proc=subprocess.run(argv,cwd=d,text=True,capture_output=True,timeout=90)
            need(proc.returncode==0,'isolated '+argv[0]+' failed')
    tally=Counter(proc.stdout.splitlines())
    need(tally==dict(MATCHED_METADATA_ONLY=2,F23_ORIGINAL_TEACHER_NOT_BOUND=2,F23_BINDING_ABI=4,
          F23_BINDING_ROLE=4,F23_ORIGINAL_ARCHIVE_SHA256=4,F23_ORIGINAL_TEACHER_HASH=4,F23_ORIGINAL_STATE_DIGEST=5),
          'metadata counts')
    return dict(scope='JAVA_METADATA_ONLY',pins=PINS,methods=3,program_checks=3,checks=sum(tally.values()),
                reasons=dict(tally),evidence_alias_on_mutable_input=True,extra_field_ignored=True,
                archive_verified=False,teacher_loaded=False,authorized=False,promotions=0)
if __name__=='__main__':print(json.dumps(run(sys.argv[1]),sort_keys=True,indent=2))
