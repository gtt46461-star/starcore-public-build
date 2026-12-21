package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.LagWordR24.*;
import static com.ethk3.novaonepro.strategyv2.MotionLineageR24.digest;

/** Search for an explanatory *operation*, not a winning action rate.
 * Positions share the same pair of donors. Fit on the first interval;
 * use the second for extension proposals and the third for rejection.
 * No later correction of the selected position or its direction.
 * Branches can change an intermediate operand, the order of composition,
 * or splice the other representation's last evaluated expression.
 * A generation budget caps work, never the number of possible lineages.
 */
final class LagSearchR24 {
    static final int CAP=144;
    static final long BYTES=4L<<20;
    final LagPairsR24 panel;
    final String law;
    final int iteration;
    final Set<Long> skip,checked=new LinkedHashSet<>();
    final List<Object> trials=new ArrayList<>();
    int positions,supported,seen,duplicate,degenerate;
    Candidate seed,choice;
    final Map<String,Candidate> frontier=new LinkedHashMap<>();
    static final class Candidate {
        final int position;
        final long program;
        final String operation;
        final LagContrastR24.Fit evidence;
        final double merit;
        final int[] sizes;
        Candidate(String type,int p,long w,LagContrastR24.Fit fit,int[] n,int base){
            operation=type;position=p;program=w;evidence=fit;sizes=n;
            // Never look at the third block when ordering proposed edits.
            double sum=0.;
            for(int i=0;i<2;i++)sum+=1./n[i];
            merit=Math.min(fit.training,fit.transport)*2./sum-Math.log1p(base/(double)(n[0]+n[1]));
        }
        Map<String,Object> view(){
            var f=evidence;
            var v=new LinkedHashMap<String,Object>();
            v.put("operation",operation);v.put("word",Long.toString(program));
            v.put("topology",topology(program));v.put("position",position);
            v.put("support",sizes.clone());v.put("ranks",f.rank.clone());
            v.put("coefficients",Arrays.asList(f.beta,f.local));v.put("merit",merit);
            v.put("effects",Arrays.asList(f.training,f.transport,f.confirmation));
            return v;
        }
    }
    LagSearchR24(LagPairsR24 panel,String mode,int phase,Set<Long> seen){
        require(kind(mode)&&phase>=0);
        this.panel=panel;law=mode;iteration=phase;
        skip=new HashSet<>(seen);
    }
    static boolean better(Candidate q,Candidate best){
        return best==null||q.merit>best.merit||q.merit==best.merit&&q.program<best.program;
    }
    void inspect(String role,long w){
        if(!valid(w)){degenerate++;return;}
        if(!checked.add(w)){duplicate++;return;}
        require(checked.size()<=CAP);
        CooperativeContinuationR26.poll();
        boolean blocked=skip.contains(w);
        if(blocked)seen++;
        var test=panel.evaluate(w,ALTERNATING.equals(law));
        int[] n={test.rows(0),test.rows(1),test.rows(2)};
        var values=new ArrayList<Object>();
        trials.add(Arrays.asList(role,Long.toString(w),n,values,blocked));
        if(n[0]<2*K||n[1]<2*K)return;
        for(int p=0;p<K;p++){
            var f=new LagContrastR24.Fit();positions++;
            if(!f.solve(test.cells[p])){values.add(null);continue;}
            var c=new Candidate(role,p+1,w,f,n,panel.cut[2]-panel.from);
            values.add(Arrays.asList(f.training,f.transport,f.confirmation,f.beta,f.local,c.merit,f.rank));
            if(f.transport<=0.)continue;
            supported++;
            if("ROOT".equals(role)&&better(c,seed))seed=c;
            if(blocked)continue;
            if(better(c,choice))choice=c;
            if(better(c,frontier.get(role)))frontier.put(role,c);
        }
    }
    static long inverse(long w){
        require(valid(w));long q=0;
        for(int j=size(w)-1;j>=0;j--){
            int e=letter(w,j);
            q=append(q,edge(right(e),left(e)));
        }
        require(valid(q));return q;
    }
    static long join(long l,long r){
        if(!valid(l)||!valid(r)||size(l)+size(r)>N)return 0;
        long w=l|(r<<(size(l)*BITS));
        return valid(w)?w:0;
    }
    static long remove(long w,int j){
        require(valid(w)&&j>=0&&j<size(w));
        long q=(w&((1L<<(BITS*j))-1))|((w>>>((j+1)*BITS))<<(BITS*j));
        return valid(q)?q:0;
    }
    static long replace(long w,int at,int e){
        require(valid(w)&&at>=0&&at<size(w));
        long q=w&~(1023L<<(BITS*at));
        return q|((long)e<<(BITS*at));
    }
    void search(long stem,long partner){
        require(checked.isEmpty()&&(stem==0||valid(stem))&&(partner==0||valid(partner)));
        // One direction per initial sweep. Expand nonstationary operands
        // around the best transferred response and a rotating second basis.
        for(int j=1;j<OFFSETS.length;j++)
            inspect("ROOT",(iteration&1)==0?edge(0,j):edge(j,0));
        long root=seed==null?0:seed.program;
        long trunk=stem!=0?stem:root;
        if(trunk==0)trunk=edge(0,1+iteration%31);
        int k=size(trunk),pivot=iteration%k;
        inspect("REVERSE",inverse(trunk));
        for(int j=0;j<k;j++)inspect("DELETE",remove(trunk,j));
        // Each sweep covers both insertion sides. A second independently
        // selected root can contribute even without individual support.
        int e=letter(trunk,pivot),u=left(e),v=right(e);
        int scout=1+(iteration/2)%31;
        for(int j=1;j<OFFSETS.length;j++){
            if(k<N)inspect("PREFIX",join(left(letter(trunk,0))==0?edge(0,j):edge(j,0),trunk));
            if(k<N)inspect("SUFFIX",join(trunk,right(letter(trunk,k-1))==0?edge(j,0):edge(0,j)));
            if(k==1){
                long guide=edge(0,scout);
                if(j!=scout)inspect("BRIDGE",join(guide,edge(j,0)));
            }else{
                int a=(iteration&1)==0?u:j,b=(iteration&1)==0?j:v;
                if(a!=b)inspect("REPLACE",replace(trunk,pivot,edge(a,b)));
            }
        }
        if(partner!=0){
            if(checked.size()<CAP)inspect("SPLICE",join(trunk,partner));
            if(checked.size()<CAP)inspect("GRAFT",join(partner,trunk));
            if(checked.size()<CAP)inspect("EXCHANGE",replace(trunk,pivot,letter(partner,iteration%size(partner))));
        }
        require(checked.size()<=CAP);
    }
    Candidate confirmed(){
        if(choice==null||choice.sizes[2]<2*K||choice.evidence.confirmation<=0.)return null;
        return choice;
    }
    Map<String,Object> report(){
        var m=panel.report();m.put("law",law);m.put("iteration",iteration);
        m.put("paths",checked.size());m.put("positions",positions);m.put("supported",supported);
        m.put("seen",seen);m.put("duplicate",duplicate);m.put("degenerate",degenerate);
        m.put("checksum",digest(trials));m.put("confirmed",confirmed()!=null);
        m.put("basis",seed==null?null:seed.view());m.put("champion",choice==null?null:choice.view());
        var roles=new ArrayList<Object>();
        for(var c:frontier.values())roles.add(c.view());
        m.put("roles",roles);
        return m;
    }
}
