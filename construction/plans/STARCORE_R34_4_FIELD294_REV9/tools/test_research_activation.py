#!/usr/bin/env python3
"""Pinned 296 parent scheduling and drift-window witnesses. Requires Git, Python 3 and a JDK 11+."""
import argparse
from contextlib import ExitStack
from hashlib import sha256
from io import BytesIO
import json
from pathlib import Path
import re
import sqlite3
import subprocess
import tempfile
from zipfile import ZipFile

COMMIT = "3d1743718be7905fd700856f6a336e26afe9f7c9"
PACKAGE = "app/src/main/java/com/ethk3/novaonepro/strategyv2/"
REPORT = "8999f58fab1e75e1bdcaa2412e2e11f35e7c5d78"


def require(condition, message):
    if not condition:
        raise ValueError(message)


def source(repo, name):
    return subprocess.check_output(["git", "-C", str(repo), "show",
                                    COMMIT + ":" + PACKAGE + name + ".java"], text=True)


def field(report):
    with ExitStack() as stack:
        book = stack.enter_context(ZipFile(report))
        inner = [p for p in book.namelist() if p.rsplit("/", 1)[-1] == "STARCORE_FULL_REPORT.zip"]
        if inner:
            require(len(inner) == 1, "ambiguous nested report")
            book = stack.enter_context(ZipFile(BytesIO(book.read(inner[0]))))
        members = {r["name"]: r["raw_sha256"] for r in
                   map(json.loads, book.read("ARCHIVE_MANIFEST.jsonl").splitlines()) if r.get("kind") == "member"}
        def read(name):
            raw = book.read(name)
            require(sha256(raw).hexdigest() == members[name], "member hash " + name)
            return json.loads(raw)
        diag, scope = read("DIAGNOSTIC_SCOPE.json"), read("R30_REPORT.json")
    require(diag["sourceCommit"] == REPORT, "requires field 294")
    cards = scope["objectIndex"]["researchCharts"]["objects"]
    require(len(cards) == 18, "chart count")
    rows = next(t["rows"] for t in diag["recentEvidence"] if t["table"] == "draws")
    days = {}
    for r in rows:
        if r["dirty"] != "0":
            continue
        numbers = tuple(int(r["n" + str(i)]) for i in range(1, 11))
        if sorted(numbers) == list(range(1, 11)):
            day, ordinal = r["issue"][:8], int(r["issue"][8:])
            day_rows = days.setdefault(day, {})
            require(ordinal not in day_rows, "ambiguous draw")
            day_rows[ordinal] = numbers
    names = {"r27_policy", "r27_lineage", "r30r1_chart_cache", "r30r1_consume", "r30r1_proposal",
             "r30r1_analysis_run", "r30r1_research_measure"}
    facts = {"retainedDraws": len(rows), "tables": {r["table"]: r["rows"] for r in diag["tables"] if r["table"] in names},
             "historicalReferenceIds": [v["id"] for v in cards if (v.get("runtimeReference") or {}).get("frame_id")],
             "currentProduced": sum(v["currentSourceProducedFrames"] for v in cards),
             "inputUnknownIds": [v["id"] for v in cards if v.get("inputAvailable") is None]}
    return facts, {"retained_" + day: sorted(days[day].items())[-512:] for day in ("20261128", "20261201")}


def page_witness(inputs, observatory, matrix):
    sql = re.search(r'rawQuery\("(SELECT policy_hash,spec_json,birth_generation FROM r27_policy [^"]+)"', inputs)[1]
    for fragment in ('while(policies.size()<8&&q.moveToNext())', 'String after="",last=""',
                     'last=q.getString(0)', 'scanKey=scope', 'm.put("after",nextAfter)'):
        require(fragment in inputs, "input scan contract " + fragment)
    for fragment in ('ps.get(i).position==ps.get(j).position&&!SetIntersectionPolicyR30.exact',
                     'PolicySpecR27 first=ps.isEmpty()?null:ps.get(0)', 'FusionStudyR30R1.trace(first,c);int[] count',
                     'if(p==null){outer:for(int i=0;i<ps.size();i++)', 'if(signatures.get(i)!=null&&signatures.get(j)!=null'):
        require(fragment in observatory, "consumer contract " + fragment)
    require('out.get(0).position==p.position' in matrix and 'if(out.size()==4)break' in matrix and
            'if(ps.size()<2)return null' in matrix, "teacher grouping")
    # Relational projection only: assume the typed/non-exact/hash verification already succeeded;
    # spec_json stores only the position needed by these predicates. This does not exercise a VM.
    db = sqlite3.connect(":memory:")
    try:
        db.execute("CREATE TABLE r27_policy(policy_hash TEXT,spec_json TEXT,birth_generation INTEGER,dataset_hash TEXT,state TEXT)")
        ids = [format(n, "064x") for n in range(1, 10)]
        inputs9 = [(pid, pos) for pid, pos in zip(ids, [1, 2, 3, 4, 5, 6, 7, 8, 8])]
        db.executemany("INSERT INTO r27_policy VALUES(?,?,0,'d','ACTIVE')", inputs9)
        after = ""
        pages = []
        for step in range(12):
            page = [(key, int(position)) for key, position, _ in db.execute(sql, ("d", after)).fetchmany(8)]
            after = page[-1][0] if page else ""
            pages.append(page)
        sizes = [len(p) for p in pages]
        reached = {k for page in pages for k, _ in page}
        first = {page[0][0] for page in pages if page}
        current_pairs = {(a, b) for page in pages for i, (a, p) in enumerate(page)
                         for b, q in page[:i] if p == q}
        intended_pairs = [(int(a, 16), int(b, 16)) for i, (b, p) in enumerate(inputs9)
                          for a, q in inputs9[:i] if p == q]
        require(sizes == [8, 1, 0] * 4 and len(reached) == 9 and len(first) == 2 and not current_pairs
                and intended_pairs == [(8, 9)], "paging witness")
        return {"pageSizes": sizes, "visitedParents": len(reached), "firstStudents": sorted(int(i,16) for i in first),
                "withinPageSamePositionPairs": len(current_pairs), "crossPageEligibleByPosition": intended_pairs}
    finally:
        db.close()


def expert_witness(obs):
    query = re.search(r'rawQuery\("(SELECT e.expert,p.spec_json,a.spec_json FROM r27_expert_proposal [^"]+)"', obs)[1]
    watermark = re.search(r'case "R09":sql="([^"]+)"', obs)[1]
    require('if(decided)' in obs and 'WAITING_NEW_RESEARCH_SOURCE_PAGE' in obs, "previous identity skip")
    db = sqlite3.connect(":memory:")
    try:
        db.executescript("""
            CREATE TABLE r27_expert_proposal(expert TEXT,policy_hash TEXT,generation INTEGER);
            CREATE TABLE r27_policy(policy_hash TEXT,spec_json TEXT,dataset_hash TEXT);
            CREATE TABLE r27_lineage(child_hash TEXT,parent_hash TEXT);
            INSERT INTO r27_expert_proposal VALUES('E','child',1);
            INSERT INTO r27_policy VALUES('parent','parent-body','d'),('child','child-body','d');
        """)
        def snapshot():
            return db.execute(watermark).fetchone()[0], db.execute(query, ("d","d")).fetchall()
        old_token, before = snapshot()
        db.execute("INSERT INTO r27_lineage VALUES('child','parent')")
        new_token, after = snapshot()
        require(old_token == new_token and before == [] and after == [('E', 'child-body', 'parent-body')],
                "R09 dependency token alias")
        return {"tokenBefore": old_token, "tokenAfter": new_token,
                "rawJoinRowsBefore": len(before), "rawJoinRowsAfter": len(after),
                "correctedJoinChanged": before != after}
    finally:
        db.close()


JAVA = """
import java.util.*;
import java.nio.file.*;
class ActivationProbe {
 static class PolicySpecR27 { int id; PolicySpecR27(int i){id=i;} }
 static class EvolutionLoopR27 { static class Member { PolicySpecR27 spec; Member(int i){spec=new PolicySpecR27(i);} } }
 static class D { int[][] draws; }
 static class S { int selectFrom,selectTo; }
 static class C { S split=new S(); D data=new D(); }
 static Map<String,Object> point(String l,Object v,long n,String d){Map<String,Object> p=new HashMap<>();p.put("value",v);return p;}
 static List<Object> points(Map<String,Object> f){return (List<Object>)f.get("points");}
 static Map<String,Object> blocked(Map<String,Object> f,String why){f.put("blocked",why);return f;}
 ROTATION_METHOD
 static Map<String,Object> frame(C c){Map<String,Object> f=new HashMap<>(); f.put("points",new ArrayList<>());String view="R15";
 DRIFT_BRANCH
 throw new AssertionError("unrecognized view");}
 public static void main(String[] args)throws Exception{
  List<EvolutionLoopR27.Member> ps=new ArrayList<>();
  for(int i=1;i<=9;i++)ps.add(new EvolutionLoopR27.Member(i));
  Set<Integer> seen=new TreeSet<>();
  for(int i=0;i<100;i++)for(PolicySpecR27 p:rotationR31(ps,0,8))seen.add(p.id);
  System.out.println("rotation|"+seen.toString().replace(" ",""));
  for(String file:args){
    List<String> lines=Files.readAllLines(Path.of(file)); C c=new C(); c.data.draws=new int[lines.size()][10];c.split.selectTo=lines.size();
    int prev=0,missing=0;
    int start=Math.max(0,lines.size()-512);
    for(int t=0;t<lines.size();t++){String[] cols=lines.get(t).split(" ");int ord=Integer.parseInt(cols[0]);
      if(t>start)missing+=ord-prev-1;prev=ord;for(int p=0;p<10;p++)c.data.draws[t][p]=Integer.parseInt(cols[p+1]);}
    Map<String,Object> f=frame(c);List<Double> values=new ArrayList<>();int alarms=0;
    for(Object o:points(f)){Map<?,?> row=(Map<?,?>)o;values.add((Double)row.get("value"));if(Boolean.TRUE.equals(row.get("inputAlarm")))alarms++;}
    System.out.println(Path.of(file).getFileName()+"|"+missing+"|"+alarms+"|"+values.toString().replace(" ","")+"|"+f.get("blocked"));
  }
 }
}
"""


def java_witness(study, obs, raw_rows):
    rotation = re.search(r"public static List<PolicySpecR27> rotationR31\(.*?\n \}", study, re.S)[0]
    require("loop.generation,8" in study and "WAITING_LEGAL_ADDITIVE_RESEARCH_PARENT_OR_NEW_INPUT" in study,
            "R06 worker handoff")
    drift = re.search(r'if\(view.equals\("R15"\)\)\{.*?\n  \}', obs, re.S)[0]
    code = JAVA.replace("ROTATION_METHOD", rotation).replace("DRIFT_BRANCH", drift)
    base = [(i + 1, tuple((p + (0 if i < 256 else 5)) % 10 + 1 for p in range(10))) for i in range(512)]
    examples = {"dense": base, "one_gap": [(i + (i > 256), ns) for i, ns in base],
                "short_319": base[:319], "short_320": base[:320], **raw_rows}
    with tempfile.TemporaryDirectory() as tmp:
        root = Path(tmp)
        file = root / "ActivationProbe.java"
        file.write_text(code)
        for name, rows in examples.items():
            (root / name).write_text("".join(" ".join(map(str, (t, *ns))) + "\n" for t, ns in rows))
        stdout = subprocess.check_output(["java", str(file), *(str(root / n) for n in examples)],
                                         text=True, stderr=subprocess.PIPE)
    result = {}
    for line in stdout.splitlines():
        cols = line.split("|")
        if cols[0] == "rotation":
            require(json.loads(cols[1]) == list(range(1, 9)), "fixed-generation coverage")
            continue
        name, missing, alarms, values, blocked = cols
        n = len(examples[name]); js = json.loads(values)
        result[name] = {"n": n, "first": examples[name][0][0], "last": examples[name][-1][0],
                        "missingOrdinals": int(missing), "actual296Alarms": int(alarms),
                        "actual296JS": js, "blocked296": None if blocked == "null" else blocked,
                        "repairedWindowEligible": n >= 320 and int(missing) == 0}
    require(len(result) == len(examples) and result["dense"]["actual296Alarms"] == 10
            and result["dense"]["actual296JS"] == result["one_gap"]["actual296JS"]
            and not result["one_gap"]["repairedWindowEligible"]
            and result["short_319"]["blocked296"] and len(result["short_320"]["actual296JS"]) == 10,
            "drift alias and row-count edges")
    if raw_rows:
        require(result["retained_20261128"]["missingOrdinals"] == 137 and
                result["retained_20261201"]["missingOrdinals"] == 0, "field window reproduction")
    return result


def main():
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("--source", required=True, type=Path)
    cli.add_argument("--report", type=Path, help="294 repository ZIP or original full diagnostic ZIP")
    args = cli.parse_args()
    obs = source(args.source, "ResearchObservatoryR30R1")
    facts, rows = field(args.report) if args.report else (None, {})
    pages = page_witness(source(args.source, "ResearchInputContextR33"), obs, source(args.source, "MatrixEvidenceR30R1"))
    drift = java_witness(source(args.source, "ResearchStudyTaskR30R1"), obs, rows)
    print(json.dumps({"source": COMMIT, "field": facts, "stablePopulationPageWitness": pages, "r09Dependency": expert_witness(obs),
                      "fixedGeneration100Slices": {"visitedIds": list(range(1, 9)), "unvisitedId": 9},
                      "inputDriftByPosition": drift}, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()
