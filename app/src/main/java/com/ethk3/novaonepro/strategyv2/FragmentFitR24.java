package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24.K;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24.require;
import static com.ethk3.novaonepro.strategyv2.FragmentArchiveR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixScalesR24.MARKS;
import static com.ethk3.novaonepro.strategyv2.SetReliabilityR24.MASK;
import static com.ethk3.novaonepro.strategyv2.SetReliabilityR24.mass;

/**
 * Project the cross-covariance of two consecutive movements into
 * a new, disjoint context. Summing the cross-covariance over outcomes
 * is exactly zero so a popular source slot cannot by itself predict
 * a successor. Coefficients are tied across all candidate slots.
 * The archive has no voting history. Only on-time future disclosures
 * of this *new* segment can select a model or admit an exchange.
 */
final class FragmentFitR24 {
    static final int D=6,WORK=114688+3*ExchangeContextR24.COST;
    static final class Head {
        final double[] design=new double[K*D],coef=new double[D],square=new double[D],g=new double[D];
        final double[] p=new double[K];
        final MatrixProductsR24.Evidence evidence=new MatrixProductsR24.Evidence();
        final Statistics report;
        boolean pending;
        double weight;
        int support,external;
        Head(Statistics r){report=r;clear();}
        void clear(){
            Arrays.fill(coef,0.);Arrays.fill(square,1.);evidence.clear();pending=false;
        }
        // Query channels are the focal row, proposed source row, all
        // other rows, reversal, chronological trend and the actual
        // operand learned by the matrix program. Remove the empirical
        // marginal in BOTH coordinates before contracting.
        void project(FragmentArchiveR24 a,Table table,double[] program){
            require(table.n>0);
            double scale=1./StrictMath.sqrt(table.n);
            Arrays.fill(design,0.);
            for(int j=0;j<K;j++){
                int offset=j*D;
                double total=0.,reverse=0.,trend=0.,through=0.;
                for(int i=0;i<K;i++){
                    double row=0.;
                    for(int k=0;k<K;k++){
                        int z=i*K+k;
                        double r=table.centred(j,z);
                        row+=r*a.current[z];
                        reverse+=r*(a.current[k*K+i]-a.current[z]);
                        trend+=r*a.slope[z];
                        through+=r*program[z];
                    }
                    if(i==a.position)design[offset]=row;
                    else if(i==j)design[offset+1]=row;
                    else total+=row;
                }
                design[offset+2]=total;design[offset+3]=reverse;
                design[offset+4]=trend/StrictMath.sqrt(60.);
                design[offset+5]=through;
            }
            // The same scale and centering apply to every candidate.
            // Do not amplify unsupported near-zero projections.
            for(int k=0;k<D;k++){
                double mean=0.;for(int j=0;j<K;j++)mean+=design[j*D+k]/K;
                double norm=0.;
                for(int j=0;j<K;j++){
                    double z=design[j*D+k]=(design[j*D+k]-mean)*scale;
                    norm+=z*z;
                }
                double d=StrictMath.sqrt(1.+norm);
                for(int j=0;j<K;j++)design[j*D+k]/=d;
            }
        }
        void score(double[] ref){
            double sum=0.;
            boolean moved=false;
            for(int j=0;j<K;j++){
                double change=0.;
                for(int k=0;k<D;k++)change+=design[j*D+k]*coef[k];
                moved|=change!=0.;
                sum+=p[j]=ref[j]*StrictMath.exp(change);
            }
            require(Double.isFinite(sum)&&sum>0.);
            // An identity update pays exactly one even when summing the
            // reference in this order produces 1 +/- one rounding unit.
            if(!moved)return;
            for(int j=0;j<K;j++)p[j]/=sum;
        }
        void derive(int label){
            Arrays.fill(g,0.);
            for(int j=0;j<K;j++){
                double r=p[j]-(j==label?1.:0.);
                for(int k=0;k<D;k++)g[k]+=r*design[j*D+k];
            }
        }
        void start(FragmentArchiveR24 a,int index,double[] program,double[] ref){
            start(a,index,program,ref,null,-1);
        }
        void start(FragmentArchiveR24 a,int index,double[] program,double[] ref,MatrixCommonR24 common,int t){
            var table=a.tables[index];
            support=table.n;external=table.external;
            if(common==null)project(a,table,program);
            else common.project(t,index,a,program,this);
            score(ref);
            weight=evidence.weight(index);
            pending=true;report.issued++;
        }
        void learn(int actual,double[] reference){
            if(!pending)return;
            pending=false;report.paid++;
            if(weight>0.)report.participated++;
            report.largest=Math.max(report.largest,support);
            report.fromEarlier=Math.max(report.fromEarlier,external);
            if(external>0)report.joined++;
            double r=p[actual]/reference[actual];
            evidence.pay(r);report.gain+=StrictMath.log(r);
            derive(actual);
            MatrixModelR24.step(coef,square,g,StrictMath.sqrt(D));
        }
    }
    static final class Statistics {
        int issued,paid,participated,largest,fromEarlier,joined;
        double gain;
        List<Object> values(int j){
            return Arrays.asList(MARKS[j],MARKS[j+1],issued,paid,participated,largest,fromEarlier,joined,gain);
        }
    }
    static final class Book {
        final SetExchangeR24.Log trials=new SetExchangeR24.Log();
        int paid,changed,won,lost;
        Map<String,Object> result(){
            var m=trials.record();
            m.put("effect",Arrays.asList(paid,changed,won,lost));return m;
        }
    }
    static final class Gate {
        final SetExchangeR24 proof;
        final Book log;
        final SetReliabilityR24 rank=new SetReliabilityR24(true);
        int old,next;
        boolean pending;
        Gate(Book b){this(b,MatrixPolicyR24.Cut.FULL);}
        Gate(Book b,MatrixPolicyR24.Cut mode){log=b;proof=new SetExchangeR24(log.trials,mode);}
        void clear(){proof.clear();pending=false;}
        void skip(){pending=false;proof.discard();}
        void apply(double[] reference,double[] candidate){apply(reference,candidate,null);}
        void apply(double[] reference,double[] candidate,MatrixScalesR24.Scale[] windows){
            skip();
            old=rank.seal(reference,0)&MASK;
            next=rank.seal(candidate,0)&MASK;
            if(old==0||next==0){
                System.arraycopy(reference,0,candidate,0,K);return;
            }
            pending=true;
            if(next==old)return;
            if(!proof.propose(old,next,mass(next,candidate,0)>mass(old,reference,0),reference,candidate,windows)){
                next=old;System.arraycopy(reference,0,candidate,0,K);
            }
        }
        void learn(int actual){
            if(!pending)return;
            pending=false;proof.settle(actual);log.paid++;
            if(next==old)return;
            log.changed++;
            boolean a=(old&1<<actual)!=0,b=(next&1<<actual)!=0;
            if(a&&!b)log.lost++;
            if(!a&&b)log.won++;
        }
    }
    static final class Log {
        final Statistics[] windows=new Statistics[BANDS];
        final Book archive=new Book(),continuous=new Book();
        Log(){for(int i=0;i<BANDS;i++)windows[i]=new Statistics();}
        Map<String,Object> record(){
            var data=new LinkedHashMap<String,Object>();
            data.put("scope","COMPLETE_TRIPLE_HISTORY");
            data.put("formal",false);data.put("independent",false);
            var list=new ArrayList<Object>();data.put("blocks",list);
            for(int i=0;i<BANDS;i++)list.add(windows[i].values(i));
            data.put("continuous",continuous.result());data.put("archive",archive.result());
            return data;
        }
    }
    final FragmentArchiveR24 archive;
    MatrixCommonR24 shared;
    final Gate continuous,transfer;
    final Head[] heads=new Head[BANDS];
    final double[] saved=new double[K];
    FragmentFitR24(int target,int end,int skipped,MatrixPolicyR24.Cut mode,Log log){
        continuous=mode==MatrixPolicyR24.Cut.NO_WINDOW_PROOF?null:new Gate(log.continuous,mode);
        boolean enabled=mode!=MatrixPolicyR24.Cut.NO_FRAGMENT&&skipped!=0&&end>MARKS[1];
        archive=enabled?new FragmentArchiveR24(target,end,mode!=MatrixPolicyR24.Cut.NO_PAST_SEGMENTS):null;
        transfer=enabled?new Gate(log.archive,mode):null;
        if(enabled)for(int j=0;j<BANDS;j++)if(archive.tables[j]!=null
                &&MatrixScalesR24.band(MARKS[j+1])!=skipped)heads[j]=new Head(log.windows[j]);
    }
    void clear(){
        if(continuous!=null)continuous.clear();
        if(transfer!=null)transfer.clear();
        for(var head:heads)if(head!=null)head.clear();
    }
    void issue(ReplayDatasetR27 data,int t,int length,double[] program,double[] original,double[] out,MatrixScalesR24.Scale[] windows){
        if(continuous!=null)continuous.apply(original,out,windows);
        if(archive==null)return;
        transfer.skip();
        for(var h:heads)if(h!=null)h.pending=false;
        if(length<MARKS[0]||!archive.read(data,t))return;
        System.arraycopy(out,0,saved,0,K);
        double total=1.;
        for(int j=0;j<BANDS;j++){
            var h=heads[j];
            if(h==null||!archive.supports(j))continue;
            h.start(archive,j,program,saved,shared,t);
            if(h.weight==0.)continue;
            total+=h.weight;
            for(int k=0;k<K;k++)out[k]+=h.weight*h.p[k];
        }
        if(total==1.){
            System.arraycopy(saved,0,out,0,K);return;
        }
        for(int k=0;k<K;k++)out[k]/=total;
        transfer.apply(saved,out,windows);
    }
    void settle(int actual){
        if(continuous!=null)continuous.learn(actual);
        if(archive==null)return;
        transfer.learn(actual);
        for(var h:heads)if(h!=null)h.learn(actual,saved);
    }
}
