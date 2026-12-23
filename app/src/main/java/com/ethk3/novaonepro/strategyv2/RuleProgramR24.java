package com.ethk3.novaonepro.strategyv2;

import java.util.*;

/**
 * An immutable, executable decision tree over a pre-draw probability
 * simplex and earlier score receipts. It changes only selection. It
 * cannot read labels, money, opportunity counts or authorization, and
 * cannot create an action when a valid forecast is absent.
 *
 * A positive instruction is a dimensional comparison. The next subtree
 * is the true arm, then the false arm. A repair may leave one region
 * under the registered pre-draw score clock. Missing inputs fail closed.
 * Bounds limit work in one program, not a list of registered formulas.
 */
final class RuleProgramR24 {
    static final String KEY="conditionalRuleR24";
    static final int WAIT=-1,TAKE=-2,ORIGINAL=-3,MAX_DEPTH=4,MAX_NODES=(1<<(MAX_DEPTH+1))-1;
    static final int TEST=0,MIDPOINT=1,GEOMETRIC=2,SAME_SIDE=3;
    static final String[] FEATURE=SetMotionR24.names(new String[]{
            "首位概率","第二概率","第三概率","第四概率","第五概率",
            "前三平均","第四到六位平均","末四位平均","全体平均","碰撞概率",
            "当前边界间距","首三间距","首二间距","次三间距","中段极差",
            "长窗前三均值","短窗前三均值","上一份前三均值","前三波动","近窗波动",
            "当前偏离","近远偏离","短期变化","尾部偏离","短窗边界偏离",
            "单位置映射一致度","去单位置后的配对一致度","有向交换一致度",
            "复合顺序的配对一致度","两步路径重合度","两步路径有向一致度",
        "前一期映射前三单点作用","前一期映射前三配对作用","前一期映射前三三元作用",
        "两步顺序前三单点作用","两步顺序前三配对作用","两步顺序前三三元作用",
        "两步逆序前三单点作用","两步逆序前三配对作用","两步逆序前三三元作用",
        "三步路径前三单点作用","三步路径前三配对作用","三步路径前三三元作用",
        "交换路径前三单点作用","交换路径前三配对作用","交换路径前三三元作用",
        "24期前三单点作用","24期前三配对作用","24期前三三元作用",
        "72期前三单点作用","72期前三配对作用","72期前三三元作用",
        "240期前三单点作用","240期前三配对作用","240期前三三元作用",
        "720期前三单点作用","720期前三配对作用","720期前三三元作用"
    });
    static final int N=FEATURE.length;
    private static final int WIDE=1<<26;
    private final int[] ops,skip;
    private final int depth,inputs;
    final BoardTimingR24.Form joint;
    private final String canonical;
    private final boolean raw,anchored;
    boolean anchored(){return anchored;}
    boolean needsDraws(){return raw;}
    int inputs(){return inputs;}
    boolean usesTriples(){return inputs>ChoiceGeometryR24.FIRST;}
    boolean usesSetMotion(){return inputs>SetMotionR24.FIRST;}
    int setCost(){
        if(joint!=null&&joint.kind==BoardFilterR24.KIND)return BoardFilterR24.COST;
        if(joint!=null&&joint.kind==BoardRenewalR24.KIND)return BoardRenewalR24.COST;
        if(joint!=null)return joint.kind==BoardOpportunityR24.KIND?BoardOpportunityR24.COST:BoardTimingR24.COST;
        return usesSetMotion()?ChoiceGeometryR24.MAX_WORK:usesTriples()?ChoiceGeometryR24.PRIOR_WORK:0;
    }
    static int compare(int kind,int a,int b,int c){
        if(a<0||b<=a||b>=N||kind<0||kind>SAME_SIDE||
                (kind==TEST?c!=0:c<0||c>=N||c==a||c==b))
            throw new IllegalArgumentException("R24_RULE_TEST");
        // Preserve old encodings exactly. Never reinterpret unused values
        // of the 6-bit format as members of the new evidence family.
        if(Math.max(b,c)>=SetMotionR24.FIRST)return WIDE|(kind+1)<<21|a<<14|b<<7|c;
        if(Math.max(b,c)>=ChoiceGeometryR24.FIRST)return 1<<24|(kind+1)<<18|a<<12|b<<6|c;
        return (kind+1)<<15|a<<10|b<<5|c;
    }
    static int kind(int op){return (op>=WIDE?op>>>21&7:op>=1<<24?op>>>18&7:op>>>15)-1;}
    static int a(int op){return op>=WIDE?op>>>14&127:op>=1<<24?op>>>12&63:op>>>10&31;}
    static int b(int op){return op>=WIDE?op>>>7&127:op>=1<<24?op>>>6&63:op>>>5&31;}
    static int c(int op){return op>=WIDE?op&127:op>=1<<24?op&63:op&31;}
    static boolean supported(int op,double[] x){
        return Double.isFinite(x[a(op)])&&Double.isFinite(x[b(op)])&&(kind(op)==TEST||Double.isFinite(x[c(op)]))
                &&(op<WIDE||SetRegimeR24.supported(op,x));
    }
    static boolean test(int op,double[] x){
        double l=x[a(op)],r=x[b(op)],s=x[c(op)];
        switch(kind(op)){
            case TEST:return l>r;
            case MIDPOINT:return l+r>2*s;
            case GEOMETRIC:return l*r>s*s;
            case SAME_SIDE:return (l-s)*(r-s)>0;
            default:throw new IllegalArgumentException("R24_RULE_OPERATOR");
        }
    }
    private static void require(boolean valid){if(!valid)throw new IllegalArgumentException("R24_RULE_GRAPH");}
    RuleProgramR24(int... tree){
        require(tree!=null&&tree.length>=3&&tree.length<=MAX_NODES);
        ops=tree.clone();skip=new int[ops.length];
        joint=ops[0]==BoardTimingR24.TAG?new BoardTimingR24.Form(ops):null;
        if(joint!=null){
            depth=1;inputs=0;raw=false;anchored=false;
            canonical=JsonR27.write(code());return;
        }
        int[] cursor=new int[1],path=new int[MAX_DEPTH];
        depth=check(cursor,0,path);
        require(cursor[0]==ops.length);
        boolean use=false;
        for(int op:ops)if(op>0&&(a(op)>=DrawAlgebraR24.RAW||b(op)>=DrawAlgebraR24.RAW||c(op)>=DrawAlgebraR24.RAW))use=true;
        int limit=0;
        for(int op:ops)if(op>0)limit=Math.max(limit,1+Math.max(b(op),c(op)));
        inputs=limit;raw=use;
        boolean keep=false;
        for(int op:ops)if(op==ORIGINAL)keep=true;
        anchored=keep;
        canonical=JsonR27.write(code());
    }
    private int check(int[] cursor,int d,int[] path){
        int pos=cursor[0]++;
        require(pos<ops.length);
        int op=ops[pos];
        if(op==WAIT||op==TAKE||op==ORIGINAL)return d;
        require(d<MAX_DEPTH&&op==compare(kind(op),a(op),b(op),c(op)));
        for(int i=0;i<d;i++)require(op!=path[i]);
        path[d]=op;
        int left=check(cursor,d+1,path);
        int rightStart=skip[pos]=cursor[0];
        int right=check(cursor,d+1,path);
        int width=rightStart-pos-1;
        if(width==cursor[0]-rightStart){
            boolean equal=true;
            for(int j=0;j<width;j++)if(ops[pos+1+j]!=ops[rightStart+j])equal=false;
            require(!equal);
        }
        return Math.max(left,right);
    }
    List<Integer> code(){
        var list=new ArrayList<Integer>(ops.length);
        for(int op:ops)list.add(op);
        return list;
    }
    static RuleProgramR24 parse(Object raw){
        require(raw instanceof List);
        var list=(List<?>)raw;
        require(list.size()<=MAX_NODES);
        int[] tree=new int[list.size()];
        for(int i=0;i<tree.length;i++){
            Object x=list.get(i);
            require((x instanceof Long||x instanceof Integer)&&((Number)x).longValue()==((Number)x).intValue());
            tree[i]=((Number)x).intValue();
        }
        return new RuleProgramR24(tree);
    }
    boolean choose(double[] x){
        if(anchored)throw new IllegalStateException("R24_ORIGINAL_MASK_REQUIRED");
        return choose(x,false);
    }
    boolean choose(double[] x,boolean before){
        if(joint!=null)throw new IllegalStateException("R24_JOINT_CONTEXT_REQUIRED");
        int i=0;
        while(ops[i]>0){
            if(!supported(ops[i],x))return false;
            i=test(ops[i],x)?i+1:skip[i];
        }
        return ops[i]==TAKE||ops[i]==ORIGINAL&&before;
    }
    int size(){return ops.length;}
    int depth(){return depth;}
    @Override public String toString(){return canonical;}
    private String describe(int i){
        int op=ops[i];
        if(op==ORIGINAL)return "沿用原出手条件";
        if(op<=0)return op==TAKE?"候选":"等待";
        String l=FEATURE[a(op)],r=FEATURE[b(op)],s=FEATURE[c(op)];
        String q;
        switch(kind(op)){
            case TEST:q=l+"大于"+r;break;
            case MIDPOINT:q=l+"与"+r+"的均值大于"+s;break;
            case GEOMETRIC:q=l+"与"+r+"的几何均值大于"+s;break;
            case SAME_SIDE:q=l+"与"+r+"在"+s+"同侧";break;
            default:throw new IllegalArgumentException("R24_RULE_OPERATOR");
        }
        return "若"+q+"（"+describe(i+1)+"），否则（"+describe(skip[i])+"）";
    }
    String describe(){return joint==null?describe(0):joint.label();}
    static boolean uses(PolicySpecR27 s){return s.rule==PolicySpecR27.Rule.CONDITIONAL;}
    static boolean timed(PolicySpecR27 s){return ScoreCalendarR24.uses(s)||uses(s);}
    static boolean ring(PolicySpecR27 s){return ScoreCalendarR24.quantile(s)||uses(s);}
    static RuleProgramR24 golden(){
        return new RuleProgramR24(compare(SAME_SIDE,5,16,15),compare(GEOMETRIC,0,2,17),TAKE,WAIT,WAIT);
    }

    /** One scratch frame per selector, including in paired studies.
     * History is chronological by issue, never the last 200 labels. */
    static final class Frame {
        final double[] x=new double[N],q=new double[10];
        private final DrawAlgebraR24.Frame draw=new DrawAlgebraR24.Frame();
        private boolean ready;
        private ReplayDatasetR27 current;
        private final ChoiceGeometryR24 triples=new ChoiceGeometryR24();
        private final int end;
        Frame(){this(N);}
        Frame(int end){require(end>=0&&end<=N&&N==SetMotionR24.END);this.end=end;}
        private long at=-1;
        boolean bind(ReplayDatasetR27 d,int row){
            current=d;at=d.ordinals[row];
            ready=draw.coordinates(d,row,x);
            if(!ready)Arrays.fill(x,DrawAlgebraR24.RAW,N,Double.NaN);
            return ready;
        }
        boolean available(long ordinal){return ready&&at==ordinal;}
        boolean read(double[] p,long issue,double mass,double[] prior,long[] times,int head,int count){
            if(p==null||p.length!=10||!Double.isFinite(mass)||mass<0||mass>1+1.e-12||issue<0||
                    count>0&&times[(head+prior.length-1)%prior.length]>=issue)
                throw new IllegalArgumentException("R24_RULE_INPUT");
            double sum=0,ss=0;
            for(int i=0;i<10;i++){
                double r=q[i]=p[i];
                if(!(r>=0&&r<=1))throw new IllegalArgumentException("R24_RULE_SIMPLEX");
                sum+=r;
            }
            Arrays.sort(q);
            if(Math.abs(sum-1)>1.e-8||Math.abs(q[9]+q[8]+q[7]-mass)>1.e-10)
                throw new IllegalArgumentException("R24_RULE_MASS");
            for(double v:q)ss+=v*v;
            double longSum=0,longSq=0,shortSum=0,shortSq=0,prev=0;
            int n=0,m=0;
            for(int j=1;j<=count;j++){
                int i=(head+times.length-j)%times.length;
                long age=issue-times[i];
                if(age>times.length)break;
                double v=prior[i]/3;
                if(n==0)prev=v;
                n++;longSum+=v;longSq+=v*v;
                if(age<=24){m++;shortSum+=v;shortSq+=v*v;}
            }
            if(n<ScoreCalendarR24.MIN||m<2)return false;
            for(int k=0;k<5;k++)x[k]=q[9-k];
            x[5]=mass/3;x[6]=(q[4]+q[5]+q[6])/3;x[7]=(q[0]+q[1]+q[2]+q[3])/4;
            x[8]=.1;x[9]=ss;x[10]=q[7]-q[6];x[11]=q[9]-q[7];
            x[12]=q[9]-q[8];x[13]=q[8]-q[7];x[14]=q[6]-q[4];
            x[15]=longSum/n;x[16]=shortSum/m;x[17]=prev;
            x[18]=StrictMath.sqrt(Math.max(0,longSq/n-x[15]*x[15]));
            x[19]=StrictMath.sqrt(Math.max(0,shortSq/m-x[16]*x[16]));
            x[20]=Math.abs(x[5]-x[15]);x[21]=Math.abs(x[16]-x[15]);
            x[22]=Math.abs(x[5]-prev);x[23]=Math.abs(x[6]-x[7]);x[24]=Math.abs(x[2]-x[16]);
            if(end>ChoiceGeometryR24.FIRST){
                if(available(issue))triples.read(current,draw,p,x,end);
                else Arrays.fill(x,ChoiceGeometryR24.FIRST,N,Double.NaN);
            }
            return true;
        }
    }
}
