#!/usr/bin/env python3
"""Read-only 296/294 audit. The restore and transfer probes are fault models, not APK tests."""
import argparse, collections, csv, gzip, hashlib, io, json, os, pathlib, re, shutil, sqlite3, subprocess, tempfile

P = pathlib.Path
BASE = 'app/src/main/java/com/ethk3/novaonepro/'
ARCHIVE = 'research/r967_history/R908_125_algorithms.tsv'
SEAL = '3697570b8db5ad0b14285685e7c2c12712dd02433d7efa6019e123838100ef80'
PRIOR = {'product_bytecode':'d1ce23b0e078c3e3e2c3f6c20e29b051b1bf2ea481e7794f0cf0966e1db0e132',
         'product_port_followup':'221ec0e5c0211e546b73f0595b3cda040f05804a3ebb43cb4123ad5836906a94',
         'star_dex_sources':'7bb75411c853bc9ce63e3a8d3d9e513f9798354365ae216c35c30c5a9f5f5fb0'}
SHA = {'LegacySourceLockManifestR915':'6c9ab29918e6b73abd9cf326aecbadfa6388e19b5cedc30b4ee3dc0ca148477a',
       'TeacherNumberMatrixEngine':'17f4073f3e7ad0e2ffc4160795b2baa25e743d78fe3ef70bf66b9524e27ae15f',
       'TeacherMatrixEngine':'45aa7a6003316897522169f8db9ea0f3efbdc0163d3126f720fde849594a0023',
       'SchemaUpgradeCoordinatorR815':'c120848d80bad381b274dceaad4ec6eaf6a9ecb50e3090f538ac247f0ff69d8c',
       'ReportExportServiceCP4':'e487855da715e89945a853f7a3b9dc617c2e73cf4bd21030a1fa9de8282b51fb',
       'HistoricalGenomeImportR967':'7fa1bfe5d70e3e02f64ed9227ead42159aa51ba797aa4a38e35257f31fa67967',
       'LegacyTeacherOwnerR26':'b6461d719a80beecab6a0258e550dd8146db07d4d284644753d8f9ef758135a9'}

def need(ok, tag):
    if not ok: raise ValueError(tag)

def sha(x):
    return hashlib.sha256(x if isinstance(x,bytes) else x.encode('utf-8')).hexdigest()

def inventory(src, prior, lines):
    def index(name,field):
        b=(prior/'audit'/(name+'.tsv.gz')).read_bytes()
        need(sha(b)==PRIOR[name],name)
        return {x[field]:x for x in csv.DictReader(io.StringIO(gzip.decompress(b).decode()),delimiter='\t')}
    graph=index('product_bytecode','source')
    ports=index('product_port_followup','path')
    dex=index('star_dex_sources','source_path')
    locks=re.findall(r'lock\(out,"(\w+)","([a-f0-9]{64})"\)',lines['LegacySourceLockManifestR915'])
    need(len(locks)==len(dict(locks))==133,'source-lock count')
    buf=io.StringIO()
    writer=csv.writer(buf,delimiter='\t',lineterminator='\n')
    writer.writerow(['owner','lockLine','r915_sha256','source296_sha256','git_blob','source_status','dex_source_matches','manifest_file_path','inbound_files','review_wave','review_port'])
    counter=collections.Counter()
    for name,expected in sorted(locks):
        path=BASE+name+'.java'
        body=(src/path).read_bytes()
        actual=sha(body)
        key=hashlib.sha1(b'blob '+str(len(body)).encode()+b'\0'+body).hexdigest()
        face=dex[path]
        need(face['git_blob']==key and int(face['sourcefile_matches'])>0,name+' DEX mapping')
        status='SAME' if expected==actual else 'DIFF'
        incoming=int(graph[path]['incoming_source_count'])
        route='STATIC_PATH' if graph[path]['manifest_roots_via_file_call_edges'] else 'INBOUND_ONLY' if incoming else 'NO_EXTERNAL_STATIC_CALL'
        need((path in ports)==(route!='STATIC_PATH'),name+' follow-up mismatch')
        hint=ports.get(path,{})
        counter[status+'/'+route]+=1
        num=lines['LegacySourceLockManifestR915'].split('"'+name+'"')[0].count('\n')+1
        writer.writerow([name,num,expected,actual,key,status,face['sourcefile_matches'],route,incoming,hint.get('wave',''),hint.get('port_to_investigate','')])
    need(counter=={'SAME/STATIC_PATH':69,'SAME/INBOUND_ONLY':9,'SAME/NO_EXTERNAL_STATIC_CALL':16,'DIFF/STATIC_PATH':36,'DIFF/NO_EXTERNAL_STATIC_CALL':3},'changed 296 baseline')
    return {'method':'296 Git blobs + archived REV10 bytecode and DEX source indexes','source_counts':dict(counter),'table_sha256':sha(buf.getvalue())},buf.getvalue()

def history(src,field,lines):
    raw=(src/'app/src/main/assets'/ARCHIVE).read_bytes()
    need(sha(raw)==SEAL,'source SHA')
    rows=raw.decode().splitlines()
    data=list(csv.DictReader(rows, delimiter='\t',quoting=csv.QUOTE_NONE))
    need(len(data)==125 and all(None not in row for row in data),'R908 records')
    best=min(data,key=lambda x:(-float(x['dev_hit_rate']),x['genome_id']))
    f=(src/BASE/'strategyv2/FamilyRegistryR26.java').read_text()
    for key,expected in [('TEACHER',best['structural_hash']),('STATE',sha(best['state_blob'])),('TRAINED_THROUGH',best['trained_until_issue'])]:
        need('ORIGINAL_'+key+' = "'+expected+'"' in f,key)
    out={'archive_sha256':SEAL,'rows':len(data),'historical_status':dict(collections.Counter(x['status'] for x in data)),
         'nonzero_state_updates':sum(int(x['state_updates'])>0 for x in data),
         'F23_selected_archive_row':data.index(best)+1,
         'F23_training_cutoff':best['trained_until_issue'],
         'F23_dev_hits_n':[int(best[k]) for k in ['dev_hit','dev_n']],
         'F23_future_n':int(best['future_n']),'F23_old_updates':int(best['state_updates']),'field_reopened':field is not None}
    if field:
        part=(field/'report-text-b3778da398672cc974265441bf4e0d5b783033be983f6d7d66ab888a5c432a31.txt').read_text()
        need(SEAL in part.splitlines()[0],'294 source')
        evidence=[dict(z.split('=',1) for z in s.split('|') if '=' in z) for s in part.splitlines() if s.startswith('row=')]
        need(len(evidence)==125,'294 row count')
        for i,(item,row) in enumerate(zip(evidence,data),1):
            need(int(item['row'])==i and item['original']==row['genome_id'] and item['old_status']==row['status'] and
                 item['row_sha']==sha(rows[i]) and item['program_sha']==sha(row['genome_spec']) and
                 item['state_sha']==sha(row['state_blob']),'294 source mismatch '+str(i))
        out['field_status']=dict(collections.Counter(x['verdict']+'/'+(x['use_state'] or 'NO_USE_RECORD') for x in evidence))
        need(out['field_status']=={'ACCEPT_RESEARCH_SEED/CREATED_N0':1,'ACCEPT_RESEARCH_SEED/NO_USE_RECORD':62,'REJECT/NO_USE_RECORD':62},'294 verdicts')
        used=next(row for row in evidence if row['use_state']=='CREATED_N0')
        need(used['original']==best['genome_id'],'legacy lineage')
        child=(field/'report-text-05b69361b34c260080148b18f977e3daebc795bbc032e57c39a0d1879698e4e2.txt').read_text().splitlines()
        need('父代='+best['genome_id'] in child[10] and used['new_seed'].split(':')[-1] in child[16] and 'status=IDEA_WAIT_FUTURE_OOS' in child[16],'seed origin')
        def parse_gene(line):
            return dict(z.split('=',1) for z in line.split('|')[1:])
        old_gene=parse_gene(best['genome_spec'])
        new_gene=parse_gene(child[13].split('=',1)[1])
        need(new_gene['id']==used['new_seed'].split(':')[-1] and new_gene['parents']==old_gene['id'],'generation binding')
        out['field_generation']=[int(x['generation']) for x in [old_gene,new_gene]]
        out['field_unchanged_program_parts']=[k for k in ('out','score','update') if old_gene[k]==new_gene[k]]
        need(out['field_generation']==[40,41] and len(out['field_unchanged_program_parts'])==3 and '未来样本/命中=0/0' in child[6] and '开发回放样本/命中率（不作未来证明）=0/0' in child[9],'development lineage')
        tables={row['table']:row['rows'] for row in json.loads((field/'DIAGNOSTIC_SCOPE.json').read_bytes())['tables']}
        out['field_counts']={k:tables[k] for k in ['research_legacy_fixed_registry_v41','research_historical_genome_archive_r967','research_historical_genome_use_r967','v57_legacy_predraw_context_r915','v57_legacy_postsettlement_context_r919','teacher_matrix_profile','teacher_number_matrix']}
    # Exact archive SELECT with table constants replaced. All test IDs and issue slots below are artificial.
    q=next(s for s in lines['HistoricalGenomeImportR967'].splitlines() if 'SELECT a.record_id,a.source_hash,a.row_hash,a.raw_tsv' in s)
    sql=q.split('rawQuery("',1)[1].split('",new String',1)[0].replace('"+ARCHIVE+"','arc').replace('"+USE+"','uses')
    conn=sqlite3.connect(':memory:')
    try:
        conn.executescript('CREATE TABLE arc(record_id INTEGER,source_hash,row_hash,raw_tsv,seed_spec,seed_hash,imported_issue,row_number,verdict);CREATE TABLE uses(record_id INTEGER);')
        conn.executemany('INSERT INTO arc VALUES(?,?,"r","v","s","h",?,?,"ACCEPT_RESEARCH_SEED")',[(i,SEAL,'202612121000' if i<9 else '202612120998',i) for i in range(1,10)])
        args=(SEAL,'ACCEPT_RESEARCH_SEED')
        legacy=[x[0] for x in conn.execute(sql,args)]
        fixed=sql.replace(' ORDER BY a.row_number',' AND a.imported_issue<=? ORDER BY a.row_number')
        now=[x[0] for x in conn.execute(fixed,(*args,'202612120999'))]
        later=[x[0] for x in conn.execute(fixed,(*args,'202612121000'))]
        need(legacy==list(range(1,9)) and now==[9] and later==legacy,'archive cut')
        out['synthetic_archive_page']={'original':legacy,'scheduled_at_cut':now,'when_time_recovers':later}
    finally: conn.close()
    return out

def restore(folder,lines):
    src=lines['SchemaUpgradeCoordinatorR815']
    need(src.index('deleteSqliteSidecars(destination)')<src.index('!destination.delete()')<src.index('!restoreTemp.renameTo(destination)')<src.index('copyReplace(restoreTemp,destination)'),'restore order')
    def create(path,value):
        c=sqlite3.connect(path)
        try:
            c.execute('CREATE TABLE facts(k INTEGER PRIMARY KEY)')
            c.execute('INSERT INTO facts VALUES (?)',(value,))
            c.commit()
        finally: c.close()
    def inspect(path):
        if not path.exists(): return 'MISSING'
        c=sqlite3.connect(path.as_uri()+'?mode=ro',uri=True)
        try:
            need(c.execute('PRAGMA quick_check').fetchone()[0]=='ok','quick check')
            return c.execute('SELECT k FROM facts').fetchone()[0]
        finally: c.close()
    target,staged,backup=map(lambda x:folder/x,['test.db','staged','backup'])
    create(target,11);create(backup,10)
    shutil.copyfile(backup,staged)
    target.unlink()
    interrupted=inspect(target)
    need(interrupted=='MISSING' and inspect(staged)==10,'old crash')
    create(target,11)
    before=inspect(target)
    os.replace(staged,target)
    after=inspect(target)
    need((before,after)==(11,10) and sha(target.read_bytes())==sha(backup.read_bytes()),'atomic replace test')
    return {'synthetic_only':True,'original_between_delete_and_rename':interrupted,'same_fs_replace_before_after':[before,after],'backup_unchanged':True}

def saf(folder,lines):
    s=lines['ReportExportServiceCP4']
    methods=[]
    for key,start,end in [('one','private void runSafRequest(','private void runSafTreeRequest('),('tree','private void runSafTreeRequest(','private void verifySavedTreeParts(')]:
        body=s.split(start,1)[1].split(end,1)[0].split('state.put("state","VERIFIED_READBACK")',1)[1]
        order=['writeAtomic(journal,','ack.json','ReportRequestQueueCP12.remove','catch(Exception error)','retry?"PAUSED":"FAILED"']
        need([body.index(t) for t in order]==sorted(body.index(t) for t in order),key+' transfer commit order')
        begin=body.index('boolean retry=')
        expr=body[begin:body.index(';',begin)+1]
        call=body.index('state.put("state",reason.equals')
        assign=body[call:body.index(';',call)+1]
        methods.append('static String '+key+'(State state,String reason) { boolean preempt=false; '+expr+assign+' return state.value; }')
    body="""public class SafProbe {
        static final class State {
            String value="VERIFIED_READBACK"; int attempt;
            State(int n){attempt=n;}
            int optInt(String key,int fallback){return key.equals("attempt") ? attempt : fallback;}
            void put(String key,String x){value=x;}
        }
        public static void main(String[] args) {
            for(int n:new int[]{1,3}){
                try{throw new java.io.IOException("ack fault");}
                catch(java.io.IOException ex){System.out.println(one(new State(n),"IOException")+"/"+tree(new State(n),"IOException"));}
            }
        }
    """+'\n'.join(methods)+'}'
    f=folder/'SafProbe.java'
    f.write_text(body,encoding='utf-8')
    trial=subprocess.check_output(['java','-Dfile.encoding=UTF-8',str(f)],text=True).splitlines()
    need(trial==['PAUSED/PAUSED','FAILED/FAILED'],'SAF transition')
    return {'mode':'original Java retry and state expressions with stub map and injected IOException',
            'one_tree_on_attempt_1_and_3':trial,'proposed_pending':['ACK','DEQUEUE']}

def teacher(folder,lines):
    nums=lines['TeacherNumberMatrixEngine']
    general=lines['TeacherMatrixEngine']
    # Use the actual Java nested classes, builders, lifecycle and hash, only add a temporary outer class and test entry.
    body='public class MatrixProbe {\n'+nums.splitlines()[48]+'\n'+nums.splitlines()[49]+'\n'
    body+='\n'.join(nums.splitlines()[4987:-1])+'\n'
    body+='static class Other {\n'+'\n'.join(general.splitlines()[4442:-1])+'\n}\n'
    body+="""
    public static void main(String[] args) {
      for(long newest:new long[]{995,1000,1001}){
        V57TeacherNumberEvidence a=v57b08BuildEvidence("202612120100",1,1,110,10,120,newest,1000,1001,10000);
        Other.V57TeacherEvidenceRow b=Other.v57b08EvidenceOnly("k",110,10,120,newest,1000,1001,10000);
        System.out.println(newest+"/"+a.lifecycle+"/"+a.pitValid()+"/"+b.status+"/"+b.pitValid()+"/"+(newest>0 && newest<1000 && a.pitValid() && b.pitValid()));
      }
      System.out.println("authority/"+v57b08AuthorityInvariant()+"/"+Other.v57b08CanWriteProductionDecision());
    }
    }
    """
    f=folder/'MatrixProbe.java'
    f.write_text(body,encoding='utf-8')
    result=subprocess.check_output(['java','-Dfile.encoding=UTF-8',str(f)],text=True).splitlines()
    need(result==['995/STRONG/true/STRONG/true/true','1000/STRONG/true/STRONG/true/false','1001/STRONG/false/PIT_REJECT/false/false','authority/true/false'],'teacher PIT '+str(result))
    return {'mode':'JDK source fragments and synthetic inputs','observations':result}

def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('--source',type=P,required=True)
    p.add_argument('--field',type=P)
    p.add_argument('--prior10',type=P,default=P(__file__).resolve().parents[2]/'STARCORE_R34_4_FIELD294_REV10')
    p.add_argument('--git294',action='store_true',help='also require a locally available 294 Git tree')
    p.add_argument('--table',type=P,help='optional TSV destination')
    a=p.parse_args()
    lines={}
    for name,expected in SHA.items():
        content=(a.source/BASE/(name+'.java')).read_bytes()
        need(sha(content)==expected,name+' 296 baseline required')
        lines[name]=content.decode()
    out={}
    out['PV01'],table=inventory(a.source,a.prior10,lines)
    if a.git294:
        cmd=['git','-C',str(a.source),'ls-tree','-r','8999f58fab1e75e1bdcaa2412e2e11f35e7c5d78','--',BASE]
        refs={r.split('\t')[1]:r.split()[2] for r in subprocess.check_output(cmd,text=True,env={**os.environ,'GIT_NO_LAZY_FETCH':'1'}).splitlines()}
        owners=list(csv.DictReader(io.StringIO(table),delimiter='\t'))
        n=sum(refs[BASE+r['owner']+'.java']==r['git_blob'] for r in owners)
        need(n==133,'294 owners')
        out['PV01']['unchanged_blobs_294_to_296']=n
        manifest=lines['LegacySourceLockManifestR915'].encode()
        need(refs[BASE+'LegacySourceLockManifestR915.java']==hashlib.sha1(b'blob '+str(len(manifest)).encode()+b'\0'+manifest).hexdigest(),'294 lock')
    out['PV02']=history(a.source,a.field,lines)
    with tempfile.TemporaryDirectory() as t:
        out['PV03']=restore(P(t),lines)
        out['PV04']=saf(P(t),lines)
        out['PV05']=teacher(P(t),lines)
    if a.table: a.table.write_bytes(table.encode())
    print(json.dumps(out,ensure_ascii=False,indent=2,sort_keys=True))

if __name__=='__main__': main()
