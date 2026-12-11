#!/usr/bin/env python3
"""Reproduce the real adapter's double invocation and compare real target methods at a fixed SHA."""
import argparse,json,re,subprocess,tempfile
from pathlib import Path
from source_scan import HEADS,syntax
from tree_sitter import QueryCursor

def main():
    ap=argparse.ArgumentParser();ap.add_argument('repo',type=Path);ap.add_argument('out',type=Path);args=ap.parse_args()
    base='app/src/main/java/com/ethk3/novaonepro/'
    h=HEADS['application']
    def source(name):return subprocess.check_output(['git','-C',str(args.repo),'show',h+':'+base+name+'.java'])
    def methods(name):
        parser,q=syntax('java'); t=parser.parse(source(name)); ns=QueryCursor(q).captures(t.root_node)['method_declaration']
        return {n.child_by_field_name('name').text.decode():n for n in ns}
    service=methods('AutoFetchService'); target=methods('DeepLearningBridgeEngine')
    body=service['runDeepLearningBridgeByReflection'].text.decode()
    dispatches=[{'name':m.group(1),'params':m.group(2).strip()} for m in re.finditer(r'deepLearningBridgeEngine,\s*"([^"]+)",\s*new Class\[\] \{([^}]*)\}',body)]
    assert len(dispatches)==5 and not any(row['name'] in target for row in dispatches)
    method=service['invokeOptional'].text.decode()
    probe='''import java.lang.reflect.Method;
public class ReflectionProbe {
    private static final Object REFLECTION_NO_METHOD=new Object();
    public static class CounterTarget {
        int calls;
        public void writeThenFail(){ calls++; throw new IllegalStateException("controlled target failure"); }
    }
''' + method + '''
    public static void main(String[] args) {
        CounterTarget target=new CounterTarget(); ReflectionProbe caller=new ReflectionProbe();
        Object result=caller.invokeOptional(target,"writeThenFail",new Class[0],new Object[0]);
        System.out.println(target.calls+" "+(result==REFLECTION_NO_METHOD));
    }
}'''
    with tempfile.TemporaryDirectory() as td:
        f=Path(td)/'ReflectionProbe.java';f.write_text(probe);r=subprocess.run(['java',str(f)],capture_output=True,text=True);
        if r.returncode:raise RuntimeError(r.stderr)
    calls,sentinel=r.stdout.strip().split(); assert calls=='2' and sentinel=='true'
    src=source('AutoFetchService').decode()
    actual_holders=sorted(set(re.findall(r'createOptionalEngine\("([^"]+)"\)',src)))
    names=set(n.rsplit('.',1)[-1] for n in actual_holders)
    out={'head':h,'java_method_copied_from_source':base+'AutoFetchService.java:'+str(service['invokeOptional'].start_point.row+1),'actual_AST_dispatches':dispatches,'names_present_on_target':sum(d['name'] in target for d in dispatches),'supported_settled_input_methods':sorted(n for n in target if n.startswith('learnAndPersistFrom')),'synthetic_target_effects_for_one_invocation':int(calls),'real_adapter_reports_sentinel_no_method':sentinel=='true','service_optional_constructor_count':len(names),'scope':'JDK host executing the verbatim helper against a controlled target, without Android scheduler/SQLite. This does not establish duplicate production bets or live bridge calls.'}
    (args.out/'reflective_adapter_probe.json').write_text(json.dumps(out,indent=2,sort_keys=True)+'\n')
if __name__=='__main__':main()
