package com.ethk3.novaonepro.r952;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.ResearchTaskQueueR967.Lease;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import static com.ethk3.novaonepro.V51ChecksumEngine.sha256;
import static com.ethk3.novaonepro.r952.CandidateCompilerR952.*;
import static com.ethk3.novaonepro.r952.DevelopmentProductionCP12.*;
import static com.ethk3.novaonepro.r952.DevelopmentTrainerCP9.*;
import static com.ethk3.novaonepro.r952.ResearchTrainingHookRegistryR952.*;
import static com.ethk3.novaonepro.r952.ModernSeedFactoryCP12.*;
import static com.ethk3.novaonepro.r952.RuleGrammarR24.*;
import com.ethk3.novaonepro.strategyv2.XiIncumbentSU2;
import static com.ethk3.novaonepro.r952.StudyRulesR24.check;
import static com.ethk3.novaonepro.r952.ModernFamilyFactoryCP12.FactorArm;
import static com.ethk3.novaonepro.r952.DevelopmentScreenR24.mask;

/** Independently recompute raw columns, TRAIN-only normalization, softmax and K3
 * from read-only archives. A 541-row suffix is a derived input. Xi is always
 * called on its own prefix. No promotion, no live credit and no real writes. */
public final class FactorReplayR24 {
    static void catalog(SQLiteDatabase db,Path bank)throws Exception{
        check(AtomCatalogPinnedCP12.SHA256.equals(OptimizerR24.hash(Files.readAllBytes(bank))),"BANK");
        db.execSQL("CREATE TABLE research_atom_spec_v2(atom_id TEXT PRIMARY KEY,spec_hash,params_json,output_type,min_history,missing_policy,state)");
        int n=0;
        try(BufferedReader reader=Files.newBufferedReader(bank)){
            for(String line;(line=reader.readLine())!=null;){
                if(!line.contains("\"position\":3,")||!(line.contains("\"family\":\"FREQUENCY\"")&&line.contains("\"digit\":0,")
                        &&(line.contains("\"window\":20}")||line.contains("\"window\":120}"))
                        ||line.contains("\"family\":\"ENTROPY\"")&&line.contains("\"window\":20}")))continue;
                AtomSpecCP4 a=AtomSpecCP4.fromAssetLine(line);
                db.execSQL("INSERT INTO research_atom_spec_v2 VALUES(?,?,?,?,?,?,?)",new Object[]{
                        a.atomId,a.specHash,a.canonicalSpec,a.outputType,a.minimumHistory,a.missingPolicy,a.state});
                n++;
            }
        }
        check(n==3,"CATALOG");
    }
    static DevelopmentInputCP9.Input suffix(DevelopmentInputCP9.Input in,int size)throws IOException{
        List<Models.Draw> rows=new ArrayList<>();
        for(int i=in.rowCount()-size;i<in.rowCount();i++){
            Models.Draw d=new Models.Draw();
            d.issue=in.issue(i);d.openTime=d.fetchTime=in.openTime(i);
            for(int p=1;p<=10;p++)d.numbers[p-1]=in.actual(i,p);
            rows.add(d);
        }
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        DevelopmentInputCP9.Receipt receipt=DevelopmentInputCP9.write(bytes,in.header,rows);
        check(receipt.rows==size&&!receipt.inputHash.equals(in.inputHash),"SUFFIX");
        return DevelopmentInputCP9.read(new ByteArrayInputStream(bytes.toByteArray()),bytes.size(),receipt.inputHash,
                in.header,new MemoryBudgetCP4(8L<<20));
    }
    static double[] formula(DevelopmentInputCP9.Input in,int t,int f){
        int[] shortCounts=new int[10];int longCount=0;
        for(int j=t-120;j<t;j++){
            int x=in.actual(j,3)-1;
            if(x==0)longCount++;
            if(j>=t-20)shortCounts[x]++;
        }
        double freq=shortCounts[0]/20.0-longCount/120.0,h=0;
        for(int c:shortCounts)if(c>0)h-=c/20.0*Math.log(c/20.0);
        return f==2?new double[]{freq,h}:new double[]{freq,h,freq*h};
    }
    static double close(double a,double b,String reason){
        double err=Math.abs(a-b);
        check(err<=2e-10,reason+" "+Double.toHexString(a)+" / "+Double.toHexString(b));
        return err;
    }
    static double[] softmax(double[] w,double[] x){
        double[] z=new double[10];int d=x.length;double max=-Double.MAX_VALUE,sum=0;
        for(int i=0;i<10;i++){
            double logit=w[d*10+i];
            for(int j=0;j<d;j++)logit+=x[j]*w[d*i+j];
            z[i]=logit;max=Math.max(max,logit);
        }
        for(int i=0;i<10;i++)sum+=(z[i]=Math.exp(z[i]-max));
        for(int i=0;i<10;i++)z[i]/=sum;
        return z;
    }
    static int rank(double[] p){
        Integer[] each={0,1,2,3,4,5,6,7,8,9};
        Arrays.sort(each,(a,b)->Double.compare(p[b],p[a]));
        return (1<<each[0])|(1<<each[1])|(1<<each[2]);
    }
    static final class Pair {
        double maxError;
        int disabledHits,actionChanges,changedRows,hits;
        final List<Integer> masks=new ArrayList<>();
        final List<String> frozen=new ArrayList<>();
        void confirm(double got,double expected,String field){maxError=Math.max(maxError,close(got,expected,field));}
        void compare(Modern trained,Modern initial,State state,double[][] raw,Row[] rows,int n)throws Exception{
            int f=raw[0].length;double[] mu=new double[f],sd=new double[f];
            double[] w=trained.weights();
            check(w.length==20*f+10&&trained.uniqueTrainN==n,"MODEL_SHAPE");
            check(weightHashR24(initial.weights()).equals(initialWeightsHash(initial.kind,initial.inputDimension,
                    initial.featureN,0,initial.seed)),"FROZEN_START");
            for(int j=0;j<f;j++){
                for(int i=0;i<n;i++)mu[j]+=raw[i][j];
                mu[j]/=n;
                for(int i=0;i<n;i++){double dev=raw[i][j]-mu[j];sd[j]+=dev*dev;}
                sd[j]=Math.sqrt(sd[j]/n);
                if(sd[j]<1e-6)sd[j]=1;
                confirm(trained.means()[j],mu[j],"TRAIN_MEAN");
                confirm(trained.standardDeviations()[j],sd[j],"TRAIN_STD");
            }
            DataInputStream tape=new DataInputStream(new ByteArrayInputStream(state.validationTapeR24()));
            for(int i=n;i<n+120;i++){
                Row row=rows[i];
                check(row.issue.equals(tape.readUTF())&&row.inputHash.equals(tape.readUTF()),"VALIDATION_ORDER");
                double[] x=new double[f*2];
                for(int j=0;j<f;j++){x[j]=(raw[i][j]-mu[j])/sd[j];x[f+j]=1;}
                double[] p=softmax(w,x),fixed=initial.probabilities(x),observed=new double[10];
                double[] live=trained.probabilities(DevelopmentScreenR24.vector(row,trained));
                boolean changed=false;
                for(int j=0;j<10;j++){
                    observed[j]=tape.readDouble();
                    confirm(observed[j],p[j],"SOFTMAX");
                    confirm(observed[j],live[j],"FROZEN_MODEL");
                    confirm(fixed[j],.1,"ZERO_UPDATES");
                    if(Math.abs(p[j]-fixed[j])>1e-12)changed=true;
                }
                int y=tape.readUnsignedByte(),learned=rank(p),disabled=rank(fixed);
                check(y==row.actual-1&&learned==mask(observed)&&learned==mask(live)&&disabled==mask(fixed),"ACTION_OR_LABEL");
                if(changed)changedRows++;
                if(learned!=disabled)actionChanges++;
                if((disabled&(1<<y))!=0)disabledHits++;
                if((learned&(1<<y))!=0)hits++;
                masks.add(learned);
                frozen.add(row.issue+"|"+row.inputHash+"|"+Arrays.toString(observed)+"|"+learned+"|"+disabled);
            }
            check(tape.read()==-1&&hits==state.validationHits(),"EXACT_END");
        }
    }
    static Pair fit(SQLiteDatabase catalog,DevelopmentInputCP9.Input in,String source,String target,FactorArm arm)throws Exception{
        ModernFamilyFactoryCP12.Proposal proposal=ModernFamilyFactoryCP12.factorR24(catalog,3,0,arm);
        CandidateAstR952 ast=proposal.ast;
        Program program=CandidateCompilerR952.compile(ast,ast.graphSpec.manifest,proposal.specs);
        check(program.manifest.requiredHistory==120,"HISTORY");
        DevelopmentInputCP9.Split s=in.split(120);int n=s.trainN;
        int f=arm==FactorArm.WITH_INTERACTION?3:2;
        check(n==(in.rowCount()==541?300:1200)&&s.trainEnd==s.embargo&&s.validationFirst==s.embargo+1
                &&s.validationEnd==in.rowCount()&&s.validationEnd-s.validationFirst==120,"CALENDAR");
        String first=in.issue(s.validationFirst),last=in.issue(s.validationEnd-1);
        check(TargetIssueResolver.exact(last,target).valid,"CUTOFF");
        SeedPlan seed=new SeedPlan(ast,in.issue(s.trainFirst),in.issue(s.trainEnd-1),n);
        DevelopmentScreenR24.Plan plan=new DevelopmentScreenR24.Plan(in,s,ast,TrainingEvidenceR24.DEV,program.specs);
        Map<String,Object> d=fields("role","HISTORICAL_ONLY","design",arm.name(),"ast",ast.structuralHash,
                "input",in.inputHash,"trainFirst",in.issue(s.trainFirst),"trainLast",in.issue(s.trainEnd-1),
                "embargoIssue",in.issue(s.embargo),"validationFirst",first,"validationLast",last,"boundFiles",Collections.emptyList());
        seed.bind(d);plan.bind(d);
        String protocol=sha256(StrictCanonicalJson.writeContext(d));
        try(SQLiteDatabase scratch=SQLiteDatabase.create(null)){
            Lease lease=StudyRulesR24.registration(scratch,protocol,in.inputHash,ast.structuralHash,target);
            MemoryBudgetCP4 mem=new MemoryBudgetCP4(12L<<20);
            Modern shape=initialShapeR24(ast,n,seed.seed,last);
            Dataset.Assembly matrix=new Dataset.Assembly(shape,protocol,in.inputHash,program.manifest.orderedFeatureIds,
                    program.manifest.missingPolicyPerFeature,n);
            double[][] raw=new double[n+120][];
            Row[] rows=new Row[n+120];Pair result=new Pair();
            for(int lo=0;lo<n+120;lo+=32)try(FeatureAtomHistoryR79 history=new FeatureAtomHistoryR79(in,ast.position,mem)){
                for(int i=lo;i<Math.min(n+120,lo+32);i++){
                    int t=i<n?s.trainFirst+i:s.validationFirst+i-n;
                    FeatureRow r=computeFeatureR24(null,program,d,in,lease,history,i,t,n,mem);
                    Row row=rows[i]=decode(r.issue,r.rawHash,r.actual,r.payload);
                    double[] expected=raw[i]=formula(in,t,f);
                    boolean[] mask=row.presentCopy();double[] values=row.valuesCopy();
                    check(mask.length==f&&values.length==f&&in.issue(t).equals(row.issue)&&in.actual(t,3)==row.actual,"ROW_SHAPE");
                    for(int j=0;j<f;j++){
                        check(mask[j],"UNEXPECTED_MISSING");
                        result.confirm(values[j],expected[j],"RAW_"+j);
                    }
                    matrix.accept(row);
                }
            }
            Dataset data=matrix.finish();State restored=start(data);
            int steps=0,reopens=0;
            while(!restored.complete()){
                check(step(data,restored),"NO_STEP");
                if(++steps%197==0){restored=restore(data,checkpoint(data,restored));reopens++;}
            }
            try(PreparedNumericsCP9 full=prepareNumericsCP9(data,null,Long.MAX_VALUE,mem)){
                check(full.complete()&&reopens>0&&Arrays.equals(full.checkpoint(),checkpoint(data,restored)),"RESUME");
                DevelopmentBatchCP11 b=candidateBatchCP11(lease,ast,full,"",0,first,last);
                TrainingEvidenceR24.Fit fit=b.fit;DevelopmentScreenR24.Score score=fit.score;
                Model model=Model.parse(b.modelPayload);
                check(fit.train==n&&fit.gradients>0&&fit.selected!=null&&fit.selected>0&&fit.initial.equals(d.get("initialWeightsHash"))
                        &&fit.initial.equals(weightHashR24(shape.weights()))&&!fit.initial.equals(fit.weights)
                        &&model.hash().equals(b.modelHash)&&b.receiptHash.equals(sha256(b.receiptJson))
                        &&b.validationHash.equals(sha256(b.validationJson)),"PUBLICATION");
                result.compare(model.modern(),shape,restored,raw,rows,n);
                check(result.hits==score.hits&&result.changedRows>0,"LABEL_OR_UPDATE");
                Map<String,Object> out=fields("source",source,"input",in.inputHash,"design",arm.name(),"rows",in.rowCount(),
                        "calendar",plan.calendar,"train",n,"valid",120,"initial",fit.initial,"weights",fit.weights,
                        "checkpoint",OptimizerR24.hash(full.checkpoint()),"reopens",reopens,"restoreMatches",true,
                        "trainStart",in.issue(s.trainFirst),"trainEnd",in.issue(s.trainEnd-1),"embargo",in.issue(s.embargo),
                        "validStart",first,"validEnd",last,"receipt",b.receiptHash,"model",b.modelHash,
                        "validation",b.validationHash,"features",data.rowsHash,"ast",ast.structuralHash,"structure",plan.meaning.structure,
                        "gradients",fit.gradients,"selected",fit.selected,"steps",fit.steps,"hits",score.hits,"ce",Double.toHexString(score.ce),
                        "brier",Double.toHexString(score.brier),"distinct",score.distinctActions,"actions",score.maskHash,
                        "disabledHits",result.disabledHits,"vsDisabledChangedActions",result.actionChanges,
                        "vsDisabledChangedProbabilities",result.changedRows,"independentMaxError",Double.toHexString(result.maxError),
                        "matchedRows",n+120,"matchedScalars",f*(n+120),"reopenedPredictions",sha256(String.join("\n",result.frozen)));
                emit("ARM",out);
                return result;
            }
        }
    }
    static void emit(String tag,Map<String,Object> data){
        System.out.println(tag+" "+StrictCanonicalJson.writeContext(data));
    }
    static String table(float[][] p)throws IOException{
        check(p!=null&&p.length==10,"XI_TABLE");
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();DataOutputStream out=new DataOutputStream(bytes);
        for(float[] row:p){
            check(row.length==10,"XI_WIDTH");
            for(float x:row){check(Float.isFinite(x),"XI_NONFINITE");out.writeFloat(x);}
        }
        out.flush();
        return Base64.getEncoder().encodeToString(bytes.toByteArray());
    }
    static void audit(SQLiteDatabase catalog,DevelopmentInputCP9.Input in,String source,String target)throws Exception{
        Pair base=fit(catalog,in,source,target,FactorArm.WITHOUT_INTERACTION);
        Pair test=fit(catalog,in,source,target,FactorArm.WITH_INTERACTION);
        int[][] history=new int[in.rowCount()][10];
        for(int t=0;t<history.length;t++)for(int p=1;p<=10;p++)history[t][p-1]=in.actual(t,p);
        XiIncumbentSU2.Result batch=XiIncumbentSU2.evaluate(history,XiIncumbentSU2.WARMUP,history.length);
        int available=0,acted=0,hits=0,changed=0,eligibleHits=0,eligibleBase=0;
        DevelopmentInputCP9.Split split=in.split(120);
        for(int t=split.validationFirst;t<split.validationEnd;t++){
            int i=t-split.validationFirst;
            XiIncumbentSU2.Decision d=XiIncumbentSU2.decideNextFull(Arrays.copyOf(history,t));
            check((d==null)==(t<XiIncumbentSU2.WARMUP+60),"XI_COLD");
            if(d!=null){
                check(d.act==batch.act[t]&&d.position==batch.position[t]&&Arrays.equals(d.k3,batch.k3[t])
                        &&Double.compare(d.phat,batch.prob[t])==0,"XI_PREFIX_MISMATCH_"+t);
                available++;
                if(d.act){
                    acted++;if(batch.hit[t])hits++;
                    int y=1<<(in.actual(t,3)-1);
                    if((test.masks.get(i)&y)!=0)eligibleHits++;
                    if((base.masks.get(i)&y)!=0)eligibleBase++;
                }
            }
            if(!test.masks.get(i).equals(base.masks.get(i)))changed++;
            // The raw replay label is conditional on the selected position.
            // It is not an action when the pool rejected the opportunity.
            emit("XI",fields("source",source,"input",in.inputHash,"issue",in.issue(t),"prefixN",t,"index",i,
                    "genome",XiIncumbentSU2.GENOME_KEY,"evaluateAct",batch.act[t],"position",batch.position[t],
                    "k3",Arrays.toString(batch.k3[t]),"rawLabel",batch.hit[t],"gate",Double.toHexString(batch.prob[t]),
                    "next",d==null?"INSUFFICIENT_HISTORY":d.act?"ACTION":"ABSTAIN",
                    "nextPooledF32BE",d==null?"":table(d.table),
                    "base",base.masks.get(i),"interaction",test.masks.get(i)));
        }
        emit("PAIR",fields("source",source,"input",in.inputHash,"rows",in.rowCount(),"valid",120,
                "genome",XiIncumbentSU2.GENOME_KEY,"available",available,"unavailable",120-available,
                "actions",acted,"abstained",available-acted,"hits",hits,"interactionOnXiActions",eligibleHits,
                "baseOnXiActions",eligibleBase,"interactionAll",test.hits,"baseAll",base.hits,"actionDifferences",changed));
        System.err.println("PAIRED "+source.substring(0,12)+" rows="+in.rowCount()+" different="+changed+" Xi="+acted);
    }
    public static void main(String[] args)throws Exception{
        try(BufferedReader reader=new BufferedReader(new InputStreamReader(System.in,"UTF-8"));
            SQLiteDatabase catalog=SQLiteDatabase.create(null)){
            catalog(catalog,Path.of(args[0]));
            for(String line;(line=reader.readLine())!=null;){
                String[] f=line.split("\t",-1);check(f.length==4,"WIRE");
                byte[] raw=Base64.getDecoder().decode(f[2]);
                Map<String,Object> declaration=StrictCanonicalJson.readContextObject(f[1]);
                DevelopmentInputCP9.Header header=new DevelopmentInputCP9.Header((String)declaration.get("header"));
                try(DevelopmentInputCP9.Input input=DevelopmentInputCP9.read(new ByteArrayInputStream(raw),raw.length,f[0],
                        header,new MemoryBudgetCP4(8L<<20));
                    DevelopmentInputCP9.Input shortInput=suffix(input,541);
                    DevelopmentInputCP9.Input tooShort=suffix(input,540)){
                    try{tooShort.split(120);throw new AssertionError("540 must not enter training");}
                    catch(IllegalArgumentException expected){
                        check("WAIT_HISTORY".equals(expected.getMessage()),"540_REJECTED_FOR_WRONG_REASON");
                    }
                    for(int i=1;i<=120;i++)check(input.issue(input.rowCount()-i).equals(shortInput.issue(541-i)),"PAIRED");
                    audit(catalog,shortInput,f[0],f[3]);audit(catalog,input,f[0],f[3]);
                }
            }
        }
    }
}
