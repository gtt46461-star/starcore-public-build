#!/usr/bin/env python3
"""JDK 17+ source-file launcher. Actual 414 archive with two narrow argument doubles."""
from pathlib import Path
from tempfile import TemporaryDirectory
from hashlib import sha256
import json,subprocess,sys
PATH='app/src/main/java/com/ethk3/novaonepro/strategyv2/EliteArchiveR27.java'
HASH='a778e728bf18512aeb0a4de372650b3afad78aed702590f40d7202e941839b6d'
HARNESS="""
class ArchiveProbe {
 public static void main(String[] args) {
  var z=new EliteArchiveR27();
  var a=new PolicySpecR27("P");
  int cell=EliteArchiveR27.cell(.30,3,.01);
  int dest=EliteArchiveR27.cell(.30,3,.90);
  BehaviorSignatureR30.Rejected mark=(signature,oldHash,newHash)->{};
  if(!z.offer(cell,a,.08,1,"pre",mark)) throw new AssertionError();
  z.bindBehavior(Map.of("P","now"));
  boolean kept=z.offer(cell,a,.01,2,"now",mark);
  double u=z.snapshot().get(cell).u;
  boolean distinct=z.offer(cell,new PolicySpecR27("Q"),.04,1,"other",mark);
  boolean moved=z.offer(dest,a,.01,2,"now",mark);
  System.out.printf(java.util.Locale.ROOT,"%b %s %b %b %d %d %b%n",kept,u,distinct,moved,z.filled(),
    z.members().stream().map(PolicySpecR27::policyHash).distinct().count(),
    EliteArchiveR27.actBand(.30)==EliteArchiveR27.actBand(1.0));
 }
}
record PolicySpecR27(String policyHash) {}
class BehaviorSignatureR30 {interface Rejected {void duplicate(String signature,String oldHash,String newHash);}}
"""
def run(app):
    raw=(Path(app)/PATH).read_bytes()
    if sha256(raw).hexdigest()!=HASH:raise ValueError('414 source required')
    head,body=raw.decode().split('/**',1)
    with TemporaryDirectory() as d:
        p=Path(d)/'ArchiveProbe.java'
        p.write_text(head+HARNESS+'/**'+body,encoding='utf8')
        output=subprocess.check_output(['java',str(p)],text=True,cwd=d,timeout=60).strip()
    if output!='true 0.08 false true 2 1 true':raise ValueError(output)
    return dict(scope='PINNED_414_CLASS_ONLY_WITH_ARGUMENT_DOUBLES',samePolicyReturnedTrue=True,
        oldU=.08,currentU=.01,storedU=.08,competitorU=.04,competitorAccepted=False,
        changedCellAccepted=True,cells=2,distinctPolicies=1,rate30And100SameBand=True)
if __name__=='__main__':print(json.dumps(run(sys.argv[1]),indent=2))
