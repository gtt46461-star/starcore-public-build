package com.ethk3.novaonepro;

import com.ethk3.novaonepro.strategyv2.FormulaCurveR24;
import java.util.ArrayList;
import java.util.List;

/** Project the fixed K3 rules without reading model utility as money. One
 * account has one domain, one executable identity and one declared window.
 * This projection cannot grant eligibility or change a frozen forecast. */
final class FormulaWindowR24 {
    enum Domain {
        SELECT("历史筛选","固定单注回算","尚无历史开发评分"),
        OBSERVE("逐期观察","影子模拟净值","等待逐期冻结并结算"),
        FROZEN("模型观察","模型单注回算","等待模型冻结后登记逐期机会"),
        REAL("正式出手","正式已结净额","等待授权、合格出手及结算");
        final String label,unit,empty;
        Domain(String name,String amount,String reason){label=name;unit=amount;empty=reason;}
    }
    static final int LIMIT=60;
    static final long WIN=Math.round(AppConfig.WIN_PNL_K3*100);
    static final long MISS=Math.round(AppConfig.MISS_PNL_K3*100);
    static final class Step {
        final String key,detail;
        final long n,hits,cents;
        Step(String k,String detail,long n,long hits,long cents){
            key=k;this.detail=detail;this.n=n;this.hits=hits;this.cents=cents;
        }
    }
    final Domain domain;
    final String identity;
    final List<Step> series=new ArrayList<>();
    long scheduled,pass,pending,invalid,acts,hits,cents,peak,maxDrawdown;
    int losing,maxLosing;
    String first="",last="";
    private final String[] dates=new String[LIMIT];
    private final byte[] states=new byte[LIMIT];
    String issueAt(int i){return dates[i];}
    int codeAt(int i){return states[i];}
    FormulaWindowR24(Domain d,String id){
        if(d==null||id==null||id.isEmpty())throw new IllegalArgumentException("FORMULA_ACCOUNT");
        domain=d;identity=id;
    }
    void reject(String issue){visit(issue,FormulaCurveR24.GAP);invalid++;}
    void waitFor(String issue){visit(issue,FormulaStabilityR24.PENDING);pending++;}
    void abstain(String issue){visit(issue,FormulaCurveR24.PASS);pass++;}
    private void visit(String issue,int code){
        if(domain==Domain.SELECT||scheduled>=LIMIT||issue==null||issue.isEmpty()
                ||(!last.isEmpty()&&last.compareTo(issue)>=0))throw new IllegalArgumentException("ACCOUNT_ORDER");
        if(first.isEmpty())first=issue;
        dates[(int)scheduled]=issue;states[(int)scheduled]=(byte)code;
        last=issue;scheduled++;
    }
    static boolean amountMatches(double amount,boolean hit){
        return Double.isFinite(amount)&&Math.abs(amount*100-(hit?WIN:MISS))<1e-6;
    }
    static boolean event(int actual,int n1,int n2,int n3,int hit){
        return actual>=1&&actual<=10&&n1>=1&&n1<=10&&n2>=1&&n2<=10&&n3>=1&&n3<=10
                &&n1!=n2&&n2!=n3&&n1!=n3&&hit==((n1==actual||n2==actual||n3==actual)?1:0);
    }
    void settle(String issue,boolean hit,Double storedNet,String detail){
        if(domain==Domain.REAL&&(storedNet==null||!amountMatches(storedNet,hit))
                ||domain!=Domain.REAL&&storedNet!=null){reject(issue);return;}
        visit(issue,hit?FormulaCurveR24.HIT:FormulaCurveR24.MISS);
        long amount=domain==Domain.REAL?Math.round(storedNet*100):hit?WIN:MISS;
        payment(issue,hit,amount,detail);
    }
    private void payment(String issue,boolean hit,long amount,String detail){
        acts++;
        if(hit){hits++;losing=0;}else{maxLosing=Math.max(++losing,maxLosing);}
        cents=Math.addExact(cents,amount);
        peak=Math.max(peak,cents);
        maxDrawdown=Math.max(maxDrawdown,peak-cents);
        series.add(new Step(issue,detail,acts,hits,cents));
    }
    void history(String dataset,long n,long shots,long correct,long gaps,long worst){
        if(domain!=Domain.SELECT||scheduled!=0||n<=0||n>Integer.MAX_VALUE
                ||gaps<0||gaps>n||shots<0||shots>n-gaps||correct<0||correct>shots
                ||worst<0||worst>shots-correct)throw new IllegalArgumentException("SELECT_ACCOUNT");
        scheduled=n;acts=shots;hits=correct;invalid=gaps;pass=n-gaps-shots;maxLosing=(int)worst;
        cents=correct*WIN+(shots-correct)*MISS;
        if(shots>0)series.add(new Step(dataset,"H_SELECT",shots,correct,cents));
    }
    /** A historical slice never passes through live settlement. Show its
     * measured issue IDs, preserving gaps and no-actions across page turns. */
    String replay(FormulaCurveR24 source,String earlier){return replay(source,earlier,null);}
    String replay(FormulaCurveR24 source,String earlier,com.ethk3.novaonepro.strategyv2.BoardTimelineR24 sites){
        if(domain!=Domain.SELECT||scheduled!=0||source==null||!source.complete())
            throw new IllegalArgumentException("NO_SELECT_TAPE");
        int end=source.before(earlier),start=Math.max(0,end-LIMIT);
        if(end==0)return "";
        first=source.issue(start);last=source.issue(end-1);
        for(int i=start;i<end;i++){
            int code=source.state(i);
            dates[(int)scheduled]=source.issue(i);states[(int)scheduled]=(byte)code;
            scheduled++;
            if(code==FormulaCurveR24.GAP){invalid++;continue;}
            if(code==FormulaCurveR24.PASS){pass++;continue;}
            boolean hit=code==FormulaCurveR24.HIT;
            payment(source.issue(i),hit,hit?WIN:MISS,sites!=null?"历史筛选 · "+sites.detail(i):
                    hit?"历史筛选 · 命中":"历史筛选 · 未中");
        }
        return start==0?"":first;
    }
    double rate(){return acts==0?Double.NaN:hits/(double)acts;}
    /** Per-formula descriptive interval, never a selection or qualification bound. */
    double bound(boolean upper){
        if(acts==0)return Double.NaN;
        double p=rate(),z=1.959963984540054;
        double radius=z*Math.sqrt((p*(1-p)+z*z/(4*acts))/acts),center=p+z*z/(2*acts);
        double q=(center+(upper?radius:-radius))/(1+z*z/acts);
        return Math.min(1,Math.max(0,q));
    }
}
