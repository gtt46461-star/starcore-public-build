#!/usr/bin/env python3
"""Isolated source-derived regression witnesses, no app state or network. Requires Python 3.10+, JDK 17+."""
from pathlib import Path
import argparse, hashlib, json, re, sqlite3, subprocess, tempfile

PIN = {
    "CertifiedPredictionR974.java": "c3f325f57adcfac98cf2c6b497bac1821c7d4e46fd2aa856c8f790fc28832470",
    "DbStore.java": "bb2f1db7760d53189d5cfd058fe6bf0041dc7d0b68769a0c2fa391ee6949408d",
    "ResearchPlatformStoreR929.java": "4305f546335dbc4fc4f139a2f85d29f0d2a52e987fe65995d2decdfee74859db",
    "UnifiedResearchChoiceR932.java": "d8df77be1b214d8f6d3af9d5615bd82a6a44f228a8f3cd3806a1619eeb7da75d",
    "V51AuthorizationCore.java": "76128c4f27fd536c925d551231644795d060f17598f94ea7638760b2bf41786f",
    "V51ChecksumEngine.java": "7eab28db8d9f9b2cb7ecd8c8e4c33e05da76ad619e769e1894b0c2af6123284d",
    "V51Models.java": "4dab3ae9f9988655f2d6dd2e3a35caaea396f6b94f0c1979803f35db2b940c5b",
    "V51Repository.java": "79ed2215980bee921ee16c2adf864ab5e74ab0cf1117796c54dd40e4731278bc",
    "V51RuntimeOrchestrator.java": "ed1a5c0cee27244287aaf0b63bb42edad65f64db389e4c3660d3499b775ca292",
    "strategyv2/CertificateSU2.java": "3581e95b502da707502d4b8ceb0f6135e6bfa6062d82eaa0ba94ba14df87e245",
    "strategyv2/EvidenceAccumulatorR26.java": "425690f5afdaf6e03f12f90b2c72eb636fe3d7f752abb5f15599265bd6a25c1d",
    "strategyv2/EvidenceBlockR26.java": "e1626167f6085824d082338b92638bf1216075f6459772ff9bcd85cbe8cdc7a1",
    "strategyv2/EvidenceLoopSU1.java": "1a3fa29e3ba2f5a77c660c58ce0f932987a6c8c60e0322fb332a4b866f5ebf50",
    "strategyv2/ForecastSnapshotR26.java": "d3694dc0d2e99008c48863027c2b780ece42e95efb72ddf96eee61749383509d",
    "strategyv2/HashingSU1.java": "5f0757a4374d1ff88babbfcfa306f96aee2a988ee91132743764ad1f4d18dc1a",
    "strategyv2/LivePoolR26.java": "ef2cdf733b5f40b08bd7099a5c106b77360a58414bf3330bc235e6f056c4a0c6",
    "strategyv2/MainlineAdapterSU1.java": "a31b19474627a65c9513842a99955a6202b186482e5d4b4742c63938b7d43a73",
    "strategyv2/MainlineAdapterSU2.java": "e3625ddf0815343d54ac19daba96a78f9ded2a7d837f05ece321fb60f447a0a9",
    "strategyv2/MainlineBridgeSU2.java": "915704b12522440b7696886affb69e3a2fefce5b7cd13608a5e94a00e2c76032",
    "strategyv2/ModelLiveSU2.java": "dbcbe4690034872c9c951f2f18fd86c6c89c5ff4aba0cfd9c0a62f5bb4363575",
    "strategyv2/ModelStoreSU2.java": "fbe0d2073681337507713aad1d903269820dae1ecfc8fb531806569609c234d2",
    "strategyv2/QualificationWindowR26.java": "feccc8ebe32f9ab4ff951ac8b6dc4dcd43f6980e5c34215175e7de7b4353f962",
    "strategyv2/RuntimeSchemaR26.java": "49016804fbb87c302cc5b6350bb99f18cca3b4caf203e686d93b3aac651d6062",
    "strategyv2/SelectiveCalibrationSU2.java": "84a12d7f0f6731e165a43f6f9ba1fe845e170fe986478665fca4c919d8ce796d",
    "strategyv2/SelectiveEvidenceSU2.java": "d615b64b72835e903bce70b5507cdf2df75b47e8d258d83d5784d875badea16c",
    "strategyv2/ShadowAdmissionR26.java": "1a7f4567dc52aaa7454d81844baf324ecdf7d6cc5e1765046b7b0d00e2d9482b",
    "strategyv2/SqlStatementsSU1.java": "712374b414366dbe89b8f47c30bddfbbf59261b3dd3a9f61d31615b67752248a",
    "strategyv2/StrategySchemaSU2.java": "e81c3779f69ffba61dbc579242bb9a06dd1bd8d8dfdecd3c867f0deea24bedb3",
    "strategyv2/Su2CommitAuthorityR30.java": "098c567e7a9ef3f4d5321d520e16aff50126034c8321bc9c467fa32221948328"
}
REPORT = "ce3b606c6fa7c5d42f419c1d2f1d84532d1c28ec65d2b7dbe96095ada3d9e47e"
SRC = {}


def check(ok, why):
    if not ok:
        raise ValueError(why)


def lines(name, start, end=None):
    return "\n".join(SRC[name].splitlines()[start-1:end or start])


def literal(name, number):
    # Single SQL string on a pinned Java line, except the one named task table.
    s = lines(name, number).replace('"+DbHelper.TABLE_R36_SETTLEMENT_TASK+"', 'v57_settlement_task_r36')
    s = s.partition("db.execSQL(")[2] or s
    return json.loads(re.search(r'"(?:\\.|[^"\\])*"', s).group(0))


def cohort_probe():
    db = sqlite3.connect(":memory:")
    db.execute('PRAGMA foreign_keys=OFF')  # No synthetic strategy catalog, only the four tables being read
    for n in (21,22,24,188):
        db.execute(literal('SqlStatementsSU1', n))
    db.execute('CREATE TABLE v57_settlement_task_r36(target_issue TEXT,settlement_hash TEXT,completed_at INTEGER,status TEXT)')
    t = '202501010001'
    get_cohorts = literal('EvidenceLoopSU1',15)
    recover = literal('EvidenceLoopSU1',60)
    keys = [f'{i:064x}' for i in range(1,34)]
    args = (t,t,t)
    for i,k in enumerate(keys,1):
        parent,role,ordinal=('f'*64,'CONFIRM',1) if i<=32 else (None,'RESEARCH_FUTURE',1000000)
        db.execute('INSERT INTO su1_eval_cohort VALUES('+','.join('?'*17)+')',
                   (k,k,parent,k,role,'PARENT_CHILD',99,t,1,k,'{}',k,.00001,ordinal,'[1]',k,i))
        db.execute("INSERT INTO su1_cohort_runtime(cohort_id,last_issue,policy_revision) VALUES(?,?,'SU1_ALL_CALENDAR_K3_CONFIRM_V1')",(k,t))
    pre=[r[0] for r in db.execute(get_cohorts,args)]
    check(pre==keys[:32],'predraw selection')
    db.execute('INSERT INTO v57_settlement_task_r36 VALUES(?,?,?,?)',(t,'a'*64,101,'COMPLETED'))
    for i,k in enumerate(pre,1):
        db.execute('INSERT INTO su1_opportunity VALUES(?,?,?,?,?,?,?,?,?,?)',(k,k,t,100,1,i,100,'epoch',k,'CONFIRM'))
        db.execute('INSERT INTO su1_opportunity_outcome VALUES(?,?,?,?,?,?,?)',(k,t,k,'a'*64,'epoch',100,101))
    sizes=[]
    for _ in range(3):
        page=[r[0] for r in db.execute(get_cohorts,args)]
        check(page==keys[:32] and [r[0] for r in db.execute(recover)]==[t], "cohort starvation witness")
        sizes.append(len(page))
    after = get_cohorts.replace(' ORDER BY c.created_at', ' AND (c.created_at,c.cohort_id)>(?,?) ORDER BY c.created_at')
    next_keys = [r[0] for r in db.execute(after,args+(32,keys[31]))]
    check(next_keys==keys[32:] and "freeze(store,a,target);return a" in lines('MainlineAdapterSU1',25)
          and "EvidenceLoopSU1.capture(store,target);" in lines('MainlineAdapterSU1',33), "resume")
    db.close()
    return dict(owner="W09/A27",eligibleByQuery=33,predrawRows=len(pre),withOutcome=32,originalPageSizes=sizes,
                repeatRecoveryTargets=3,visitsToLast=0,keysetControlNewRows=len(next_keys))


def sql_probability():
    db=sqlite3.connect(":memory:")
    for n in range(18,23):
        db.execute(literal("StrategySchemaSU2",n))
    insert=literal('ModelStoreSU2',102)
    for name,p in (('missing',None),('valid',.42)):
        db.execute(insert,(name,99,1,7,1,.45,p,10,20))
    second=db.execute(insert,('missing',99,2,14,1,.45,.42,11,20)).rowcount
    adapter=literal('MainlineAdapterSU2',33)
    verify=literal('Su2CommitAuthorityR30',26)
    check(verify==adapter and db.execute(verify,('missing','99')).fetchone()==(1,7,1,None)
          and second==0,"SU2 first original retained")
    try:
        db.execute(insert,('bad',99,1,15,1,.45,.42,11,20))
    except sqlite3.IntegrityError as err:
        check('SU2_DECISION_NOT_K3' in str(err),'K3 popcount trigger')
    else:
        raise AssertionError('K3 trigger missing')
    values=[db.execute(adapter,(k,'99')).fetchone()[3] for k in ('missing','valid')]
    settle=literal('ModelStoreSU2',109)
    counts=[db.execute(settle,tuple(range(1,11))+(at,99,at)).rowcount for at in (19,21,23)]
    check(counts==[0,2,0] and db.execute(literal("EvidenceAccumulatorR26",16),
          ('missing','99','100')).fetchone()==(99,1,1,None,10,20,21), "settlement")
    db.close()
    return dict(owner="W09/A26",conflictingInsertChanges=second,firstOriginalPhat=values[0],
                validPhat=values[1],badK3Rejected=True,settleChangesEarlyDueRetry=counts)


def queue_probe():
    db=sqlite3.connect(":memory:")
    for n in (47,48,58,59,78,86):
        db.execute(literal("RuntimeSchemaR26",n))
    protocol='R26_PREREGISTERED_AGGREGATE_LCB_V3'
    t=69220
    for key,role in [('A','CHALLENGER'), ('B','BASE')]:
        db.execute("INSERT INTO r26_live_model VALUES(?,?,X'',?,?,?,?,?,?,'ACTIVE',1,'fam')",
                   (key,'{}','state','cp','parent',t-1,99,100))
        db.execute("INSERT INTO r26_cohort(genome_key,from_sequence,to_sequence,incumbent,protocol,family_alpha) VALUES(?,100,?,'I',?,.00001)",(key,t,protocol))
        db.execute("INSERT INTO r26_shadow_admission VALUES(?,'fam',?,100,?,'parent')",(key,role,t if role=='CHALLENGER' else 0))
        db.execute("INSERT INTO r26_evidence_cursor VALUES(?,?,?,X'','test')",(key,protocol,t-2))
    fold=literal("EvidenceAccumulatorR26",23)
    qualify=literal("CertificateSU2",53)
    retire=literal("ShadowAdmissionR26",20)
    # Selector-only test. A has one pending label; the break + zero return leave its cursor unchanged.
    def who(q,*args):
        row=db.execute(q,args).fetchone()
        return None if row is None else row[0]
    picks=[who(fold,protocol,str(t-1)) for i in range(3)]
    check('state==1' in lines('EvidenceAccumulatorR26',34) and 'return 0;' in lines('EvidenceAccumulatorR26',38)
          and picks==['A']*3,'pending starvation')
    check(who(fold.replace(" ORDER BY"," AND q.genome_key<>? ORDER BY"),protocol,t-1,'A')=='B','bounded retry')
    reason="R26_CERT_AGGREGATES_NOT_COMPLETE"
    check(reason in lines("CertificateSU2",84),'reason')
    for key in ('A','B'):
        db.execute(literal("CertificateSU2",55),(t,reason,key))
    check(who(retire,str(t),protocol)=='A' and db.execute('SELECT COUNT(*) FROM r26_qualification_result').fetchone()[0]==0,'no terminal verdict')
    db.execute("SAVEPOINT expiry")
    db.execute(literal("ShadowAdmissionR26",22),('A',))
    after=who(fold,protocol,str(t-1))
    db.execute("ROLLBACK TO expiry")
    db.execute("UPDATE r26_evidence_cursor SET through_ordinal=?",(t-1,))
    control=[]
    for q,params,cut in ((fold,(protocol,),t-1),(qualify,(),t)):
        control.append([who(q,*params,str(cut)),who(q,*params,cut),who(q.replace('<?','<CAST(? AS INTEGER)'),*params,str(cut))])
    check(control==[['A',None,None]]*2 and after=='B','coalesce boundary')
    db.close()
    return dict(owner="W09/A27",unchangedCursorPicks=picks,deferAControl="B",boundaryOrder=['TEXT','INTEGER','CAST TEXT AS INTEGER'],
                fold=control[0],qualify=control[1],firstWindowEnd=t,qualificationRows=0,checkedState=reason,retireSelector="A",afterStatusUpdate=after)


def java_probe(prob):
    # Exact Java classes and selected expressions. Only fixture constants, enums and DTO shells are synthetic.
    h = """package com.ethk3.novaonepro.strategyv2;
import com.ethk3.novaonepro.V51ChecksumEngine;
class ModelLiveSU2 {
""" + lines('ModelLiveSU2',104,107) + """
}
class Audit15 {
    static class V51Enums { enum DecisionAction{BET} enum RejectCode{NONE} }
    static class V51BuildManifest { static String fingerprint(){return "test-build";} }
    static class V51FieldOwnerRegistry { static String fingerprint(){return "test-registry";} }
""" + lines('V51AuthorizationCore',97,162) + lines("CertifiedPredictionR974",95) + """
    static boolean match(double probability,double phat,SelectiveCalibrationSU2.Platt a){
""" + lines('Su2CommitAuthorityR30',29,30) + """
    }
    static void probability(double value)throws Exception {
        float[][] table=new float[10][10]; for(float[] row:table)java.util.Arrays.fill(row,.1f);
        ModelLiveSU2.Decision d=new ModelLiveSU2.Decision(99,1,7,true,.45,value);
        double phat=ForecastSnapshotR26.read(new ForecastSnapshotR26(d,table).bytes()).decision.phat;
        SelectiveCalibrationSU2.Platt a=new SelectiveCalibrationSU2.Platt(1,0);
""" + lines('MainlineAdapterSU2',54) + """
        class Row { int state=3; double phat; }
        Row r=new Row(); r.phat=phat;
""" + lines('EvidenceAccumulatorR26',17).split('c.getDouble(3);')[1].split('result.put(')[0] + """
        System.out.println(p+" "+validSelectedProbability(p)+" "+match(p,phat,a)+" "+r.state);
    }
    public static void main(String[] args)throws Exception {
        String k=HashingSU1.text("test");
        String ownerReceipt=sign(k,k,k,V51Enums.DecisionAction.BET,V51Enums.RejectCode.NONE,1000000000000L);
        String status="ACCEPTED";
        try { HashingSU1.sha(ownerReceipt); } catch(IllegalArgumentException e) { status=e.getMessage(); }
        System.out.println(isBetEnvelope(ownerReceipt)+" "+ownerReceipt.length()+" "+status+" "+HashingSU1.sha(HashingSU1.text(ownerReceipt)).length());
        probability(Double.parseDouble(args[0])); probability(Double.parseDouble(args[1]));
        long birth=100;
        System.out.println((QualificationWindowR26.completed(birth,birth+69119)==null)+" "+QualificationWindowR26.completed(birth,birth+69120).look+" "+QualificationWindowR26.completed(birth,birth+69840).look);
        for (int missing=0;missing<=1;missing++){
            EvidenceBlockR26[] quarters=new EvidenceBlockR26[4];
            for(int q=0;q<4;q++){
                quarters[q]=new EvidenceBlockR26();
                for(int i=0;i<17280;i++) quarters[q].add(q==0&&i<missing?0:3,i%5<2,.4,3,i%10<3);
            }
            EvidenceBlockR26 fit=new EvidenceBlockR26(); for(int i=0;i<3;i++)fit.merge(quarters[i]);
            SelectiveEvidenceSU2.Verdict v=EvidenceBlockR26.evaluate(quarters,1,.05/2/3,true);
            System.out.println(v.reason+" "+v.acts+" "+(quarters[3].ece(EvidenceBlockR26.fit(fit))<=.04));
        }
    }
}
"""
    with tempfile.TemporaryDirectory() as tmp:
        def run(args):
            return subprocess.run(["java",*args],cwd=tmp,stdout=subprocess.PIPE,text=True,check=True,timeout=60).stdout.splitlines()
        names=["V51ChecksumEngine","HashingSU1","EvidenceBlockR26","SelectiveEvidenceSU2","SelectiveCalibrationSU2","ForecastSnapshotR26","QualificationWindowR26"]
        for name in names:
            (Path(tmp)/(name+'.java')).write_text(SRC[name],encoding='utf-8')
        (Path(tmp)/'Audit15.java').write_text(h,encoding='utf-8')
        run(['-m','jdk.compiler/com.sun.tools.javac.Main','-proc:none','-encoding','UTF-8','-d','.','Audit15.java']+[n+'.java' for n in names])
        result=run(['-cp','.','com.ethk3.novaonepro.strategyv2.Audit15','NaN' if prob['firstOriginalPhat'] is None else '0',str(prob['validPhat'])])
    auth,missing,valid,windows,full,gap=result
    check(auth.split()[0]=='true' and auth.endswith('SU1_SHA256 64')
          and 'HashingSU1.sha(ownerReceipt)' in lines("MainlineAdapterSU1",71)
          and "bind(db,p,result.authorized.authorizationHash)" in lines("DbStore",5467),"receipt")
    check(missing=='0.3 true true 0' and valid.endswith(' true true 3'),'frozen probability')
    check(windows=='true 1 2' and full=='PASS 69120 true' and gap=='CALENDAR_INCOMPLETE 69119 true','window evidence')
    return (dict(owner="W09/A28",syntheticBetEnvelopeSyntax=True,chars=int(auth.split()[1]),
                 originalHashCheck=auth.split()[2],digestControlChars=64),
            dict(javaFields=['preparedP','validSelectedProbability','probabilityMatches','foldState'],
                 missing=missing.split(),valid=valid.split()),
            dict(beforeWindowNull=True,firstLook=1,nextLook=2,fields=['verdict','acts','eceWithinLimit'],
                 syntheticFull=full.split(),oneMissing=gap.split()))


def main():
    parser=argparse.ArgumentParser()
    parser.add_argument('--source',required=True,type=Path)
    parser.add_argument('--field',required=True,type=Path)
    args=parser.parse_args()
    root=args.source/'app/src/main/java/com/ethk3/novaonepro'
    for path,digest in PIN.items():
        b=(root/path).read_bytes()
        check(hashlib.sha256(b).hexdigest()==digest,path)
        SRC[Path(path).stem]=b.decode()
    raw=(args.field/'R30_REPORT.json').read_bytes()
    check(hashlib.sha256(raw).hexdigest()==REPORT,'294 R30 digest')
    r=json.loads(raw)
    t=r['snapshotWatermark']['tables']
    counts={k:t[k]['rows'] for k in ('su2_mainline_choice','r26_cohort','su2_live_decision','su2_certificate','trades')}
    q=next(m for m in r['metricResults'] if m['id']=='Q02')
    check(list(counts.values())==[2,0,0,0,0] and q['status']=='NOT_DEPLOYED' and q['value'] is None and q['denominator'] is None,'field')
    p=sql_probability()
    auth,compare,window=java_probe(p)
    out=dict(scope='Pinned 296 source excerpts and in-memory SQL fixtures. No Android or production transactions.',
             pinnedJavaFiles=len(PIN),field294=dict(R30=REPORT,rows=counts,Q02=q['status']),
             AD01=cohort_probe(),AD02=auth,AD03={**p,**compare},AD04={**queue_probe(),**window})
    print(json.dumps(out,sort_keys=True,indent=2))


if __name__=='__main__':
    main()
