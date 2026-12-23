package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;

import java.nio.ByteBuffer;
import java.util.*;

/**
 * One original for one (shadow, issue). The other nine positions are model
 * outputs only. They cannot be settled, selected after opening or substituted
 * for the one row written to r27_live_frozen. No retrofit for old rows.
 */
public final class BoardOriginalR24 {
    static final String TABLE="r24_board_predraw";
    static final int BYTES=8*(100+10+4)+4*(10+2);
    static final String CREATE="CREATE TABLE IF NOT EXISTS "+TABLE+"("+
            "policy_hash TEXT NOT NULL,target_ordinal INTEGER NOT NULL,base_policy TEXT NOT NULL,"+
            "source_hash TEXT NOT NULL,source_revision INTEGER NOT NULL,source_schema INTEGER NOT NULL,"+
            "frozen_at INTEGER NOT NULL,board BLOB NOT NULL CHECK(length(board)="+BYTES+"),"+
            "binding TEXT NOT NULL,PRIMARY KEY(policy_hash,target_ordinal))";
    private static final String SELECT="SELECT "+RankedResultR24.FIELDS+
            ",b.base_policy,b.source_hash,b.source_revision,b.source_schema,b.frozen_at,"+
            "CASE WHEN typeof(b.board)='blob' AND length(b.board)="+BYTES+" THEN b.board END,b.binding "+
            "FROM r27_live_frozen f JOIN "+TABLE+" b ON b.policy_hash=f.policy_hash AND b.target_ordinal=f.target_ordinal "+
            "WHERE f.policy_hash=? AND f.status='FROZEN' ";
    private static String bind(String id,long t,String issue,int site,byte[] probs,int a,int b,int c,int act,
                               long deadline,String policy,String source,long revision,long schema,byte[] data){
        return FreezeReturnR24.hash("R24_BOARD_ORIGINAL_1",id,t,issue,site,StatsR27.sha256(probs),
                a,b,c,act,deadline,policy,source,revision,schema,StatsR27.sha256(data));
    }
    static byte[] pack(BoardFieldR24.Frame f){
        ByteBuffer b=ByteBuffer.allocate(BYTES);
        b.putInt(f.index).putInt(f.settled);
        for(double x:f.values)b.putDouble(x);
        for(double x:f.merit)b.putDouble(x);
        for(double x:f.mixture)b.putDouble(x);
        for(int mask:f.masks)b.putInt(mask);
        if(b.hasRemaining())throw new IllegalArgumentException("BOARD_SIZE");
        return b.array();
    }
    static BoardFieldR24.Frame unpack(byte[] data,long target,int site,byte[] raw,int a,int b,int c,int act){
        if(data==null||data.length!=BYTES||site<1||site>10||a<1||a>=b||b>=c||c>10||act<0||act>1)return null;
        ByteBuffer in=ByteBuffer.wrap(data);
        int index=in.getInt(),count=in.getInt();
        if(count<24||count>index)return null;
        double[] p=new double[100],rank=new double[10],alpha=new double[4];
        int[] masks=new int[10];
        for(double[] v:new double[][]{p,rank,alpha})for(int j=0;j<v.length;j++)
            if(!Double.isFinite(v[j]=in.getDouble()))return null;
        double sum=0.;
        for(double x:alpha){if(x<=0||x>1)return null;sum+=x;}
        if(Math.abs(sum-1.)>1e-9)return null;
        for(int i=0;i<10;i++){
            sum=0.;
            for(int k=i*10;k<i*10+10;k++){if(p[k]<0||p[k]>1)return null;sum+=p[k];}
            if(Math.abs(sum-1.)>1e-9)return null;
            masks[i]=in.getInt();
            if(masks[i]!=BoardFieldR24.top(p,i*10)||
                    rank[i]>BoardFieldR24.mass(p,i*10,masks[i])+1e-12||rank[i]<-2.)return null;
        }
        if(BoardFieldR24.best(rank)!=site-1||masks[site-1]!=((1<<(a-1))|(1<<(b-1))|(1<<(c-1)))||
                !Arrays.equals(raw,StoreR27.pack(Arrays.copyOfRange(p,10*(site-1),10*site))))return null;
        return new BoardFieldR24.Frame(index,target,site,count,p,rank,masks,alpha);
    }
    // Must immediately follow the INSERT OR IGNORE of the one actionable original.
    static void append(ResearchWriteQueueR27.Batch q,BoardFieldR24.Frame f,String id,String policy,long t,String issue,
                       int site,byte[] raw,int a,int b,int c,int act,long deadline,String source,long rev,long schema){
        byte[] data=pack(f);
        if(t!=f.ordinal||site!=f.selected||rev<0||schema<0||source==null||source.length()!=64||
                unpack(data,t,site,raw,a,b,c,act)==null)throw new IllegalArgumentException("BOARD_FREEZE_MISMATCH");
        String proof=bind(id,t,issue,site,raw,a,b,c,act,deadline,policy,source,rev,schema,data);
        q.add("INSERT INTO "+TABLE+" SELECT policy_hash,target_ordinal,?,?,?,?,frozen_at,?,? "+
                "FROM r27_live_frozen WHERE changes()=1 AND policy_hash=? AND target_ordinal=? AND target_issue=? "+
                "AND status='FROZEN' AND hit=-1 AND settled_at=0 AND deadline_at=? AND position=? "+
                "AND n1=? AND n2=? AND n3=? AND act=? AND probabilities=?",
                policy,source,rev,schema,data,proof,id,t,issue,deadline,site,a,b,c,act,raw);
        if(f.reference!=null)f.reference.append(q,id,t,proof,site);
        if(f.comparison!=null)f.comparison.append(q,f,id,t,proof);
        if(f.tree!=null)f.tree.append(q,f,id,t,proof);
    }
    static BoardFieldR24.Frame decode(Cursor q,RankedResultR24 f,String base){
        if(!f.wellTyped||!f.frozen||f.raw==null||!LiveInputR24.exact(f.issue,f.ordinal)||
                !RankedResultR24.exact(q,16,18)||q.getLong(18)!=f.freeze||q.isNull(19))return null;
        String policy=q.getString(14),source=q.getString(15);
        long rev=q.getLong(16),schema=q.getLong(17);
        if(policy==null||policy.length()!=64||base!=null&&!base.equals(policy)||
                source==null||source.length()!=64||rev<0||schema<0)return null;
        byte[] bytes=q.getBlob(19);
        if(!bind(f.policy,f.ordinal,f.issue,f.pos,f.raw,f.a,f.b,f.c,f.act,f.deadline,
                policy,source,rev,schema,bytes).equals(q.getString(20)))return null;
        return unpack(bytes,f.ordinal,f.pos,f.raw,f.a,f.b,f.c,f.act);
    }
    private static final String ARCHIVE="predrawBoardR24";
    private static String hex(byte[] bytes){
        char[] chars=new char[bytes.length*2];
        for(int i=0;i<bytes.length;i++){
            chars[i*2]=Character.forDigit((bytes[i]&255)>>>4,16);
            chars[i*2+1]=Character.forDigit(bytes[i]&15,16);
        }
        return new String(chars);
    }
    /** Preserve the actual selection input in the sealed choice. The
     * certificate, consent, deadline and one-action checks remain with
     * their original owners. No second proposal is constructed here. */
    static boolean bindChoice(SQLiteDatabase db,PolicySpecR27 spec,String policy,long target,int pos,
                              long revision,long schema,Map<String,Object> proof){
        if(spec.position!=0)return pos==spec.position&&!BoardProgramR24.root(spec);
        if(!BoardProgramR24.contract(spec)||proof.containsKey(ARCHIVE))return false;
        try(Cursor q=db.rawQuery(SELECT+"AND f.target_ordinal=?",new String[]{policy,Long.toString(target)})){
            if(!q.moveToFirst())return false;
            var f=new RankedResultR24(q);
            if(f.act!=1||f.pos!=pos||f.ordinal!=target||!policy.equals(f.policy)||
                    q.getLong(16)!=revision||q.getLong(17)!=schema||decode(q,f,spec.policyHash())==null)return false;
            if(BoardNeuralR24.member(spec.ast)&&!BoardPublicationR24.complete(db,policy,target,f.freeze,f.deadline))
                return false;
            var a=new LinkedHashMap<String,Object>();
            a.put("source",q.getString(15));a.put("edges",hex(q.getBlob(19)));a.put("binding",q.getString(20));
            proof.put(ARCHIVE,a);
            return true;
        }
    }
    static boolean archived(Map<String,Object> proof,PolicySpecR27 spec,String policy,long target,String issue,int pos,
                             byte[] raw,int a,int b,int c,long deadline,long revision,long schema){
        if(spec.position!=0)return spec.position==pos&&!BoardProgramR24.root(spec)&&!proof.containsKey(ARCHIVE);
        return original(proof,spec,policy,target,issue,pos,raw,a,b,c,deadline,revision,schema)!=null;
    }
    /** Reconstruct all ten rows from the certificate's existing bytes, with
     * exactly the same ownership and clock checks as the settlement reader. */
    static BoardFieldR24.Frame original(Map<String,Object> proof,PolicySpecR27 spec,String policy,
            long target,String issue,int pos,byte[] raw,int a,int b,int c,long deadline,long revision,long schema){
        if(!BoardProgramR24.contract(spec)||!(proof.get(ARCHIVE) instanceof Map))return null;
        Map<?,?> m=(Map<?,?>)proof.get(ARCHIVE);
        if(m.size()!=3||!(m.get("source") instanceof String)||!(m.get("edges") instanceof String))return null;
        String source=(String)m.get("source"),encoded=(String)m.get("edges");
        if(source.length()!=64||encoded.length()!=2*BYTES||schema<0||revision<0)return null;
        byte[] data=LeagueOriginR24.bytes(encoded,BYTES);
        if(!hex(data).equals(encoded)||
                !bind(policy,target,issue,pos,raw,a,b,c,1,deadline,spec.policyHash(),source,revision,schema,data).equals(m.get("binding")))
            return null;
        return unpack(data,target,pos,raw,a,b,c,1);
    }
    // A paired-control or portfolio page must validate all sites in one range
    // scan. The ordinal alone is insufficient in case of a superseded owner.
    static int[] sites(SQLiteDatabase db,PolicySpecR27 owner,String id,long first,long through){
        if(first<=0||through<first||through-first>=SupportRowsR24.LIMIT)throw new IllegalArgumentException("R24_BOARD_PAGE");
        int[] valid=new int[(int)(through-first+1)];
        if(owner==null)return valid;
        if(owner.position!=0){
            if(owner.position>0&&owner.position<=10&&!BoardProgramR24.root(owner))Arrays.fill(valid,owner.position);
            return valid;
        }
        if(!BoardProgramR24.contract(owner)||!RankedResultR24.has(db,TABLE))return valid;
        String base=owner.policyHash();
        try(Cursor r=db.rawQuery(SELECT+"AND f.target_ordinal BETWEEN ? AND ? ORDER BY f.target_ordinal LIMIT 65",
                new String[]{id,String.valueOf(first),String.valueOf(through)})){
            int prev=-1;
            while(r.moveToNext()){
                CooperativeContinuationR26.poll();
                var f=new RankedResultR24(r);
                int k=(int)(f.ordinal-first);
                if(k<=prev||k>=valid.length||f.ordinal!=first+k||!id.equals(f.policy))return new int[valid.length];
                if(decode(r,f,base)!=null)valid[k]=f.pos;
                prev=k;
            }
        }
        return valid;
    }
    static boolean matches(SQLiteDatabase db,PolicySpecR27 owner,String id,long t,int site){
        if(owner==null||site<1||site>10)return false;
        if(owner.position!=0)return owner.position==site&&!BoardProgramR24.root(owner);
        return BoardProgramR24.contract(owner)&&checked(db,id,t,site,owner.policyHash());
    }
    static boolean checked(SQLiteDatabase db,String id,long t,int site,String base){
        try(Cursor r=db.rawQuery(SELECT+"AND f.target_ordinal=?",new String[]{id,String.valueOf(t)})){
            if(!r.moveToFirst())return false;
            RankedResultR24 f=new RankedResultR24(r);
            return site==f.pos&&f.ordinal==t&&id.equals(f.policy)&&decode(r,f,base)!=null;
        }
    }

    // Resolve each runtime owner once per bounded page. Legacy fixtures
    // without the board schema remain readable. Invalid board owners fail closed.
    static final class Owners {
        final Map<String,String> required=new HashMap<>();
        final SQLiteDatabase db;
        final boolean present;
        Owners(SQLiteDatabase db){
            this.db=db;present=RankedResultR24.has(db,TABLE);
        }
        String base(String id){
            String base=required.get(id);
            if(base!=null)return base;
            base="";
            try(Cursor c=db.rawQuery("SELECT spec_json FROM r27_live_shadow WHERE policy_hash=?",new String[]{id})){
                if(c.moveToFirst()){
                    String spec=c.getString(0);
                    if(spec!=null&&(spec.contains("field_")||spec.contains("\"position\":0"))){
                        base="invalid";
                        try{
                            var s=PolicySpecR27.parse(spec);
                            if(BoardProgramR24.contract(s))base=BoardProgramR24.root(s)?s.policyHash():"";
                        }catch(IllegalArgumentException malformed){/* keep invalid */}
                    }
                }
            }
            required.put(id,base);return base;
        }
        boolean accepts(RankedResultR24 f){
            if(!present||!f.frozen)return true;
            String base=base(f.policy);
            return base.isEmpty()||base.length()==64&&checked(db,f.policy,f.ordinal,f.pos,base);
        }
    }
    /** One range read per chart page. Detail is always an original, never
     * re-inference from today's weights or a scan for the best realised hit. */
    public static final class Page {
        private final Map<String,RankedResultR24> valid=new HashMap<>();
        private String latest="";
        private BoardFieldR24.Frame last;
        private int changes;
        public boolean accepts(RankedResultR24.Observation x){
            if("ABSTAIN".equals(x.status)&&x.position==0&&!x.acted)return true;
            RankedResultR24 f=valid.get(x.issue);
            return f!=null&&x.position==f.pos&&x.n1==f.a&&x.n2==f.b&&x.n3==f.c&&x.acted==(f.act==1);
        }
        /** Most recent authenticated selection in this page. Never guess
         * a site from the policy's all-board domain or a settled winner. */
        public String head(){
            if(last==null)return "";
            return latest+" 期 · 第 "+last.selected+" 位 · "+(valid.get(latest).act==1?"观察信号":"原定跳过")+
                    "\n冻结前已用 "+last.settled+" 期反馈";
        }
        public String detail(){
            if(last==null)return "暂无可核对的十位联选记录";
            StringBuilder s=new StringBuilder("开奖前选位 · ").append(latest).append(" 期\n选第 ")
                    .append(last.selected).append(" 位 · ").append(valid.get(latest).act==1?"观察出号":"本期观察跳过");
            if(valid.size()>1)s.append(" · 本页 ").append(valid.size()).append(" 次评分，换位 ").append(changes).append(" 次");
            s.append("\n已用 ").append(last.settled).append(" 期反馈 · 学习尺度及权重");
            for(int h=0;h<last.mixture.length;h++)
                s.append(h%2==0?"\n":"    ").append(BoardFieldR24.SPANS[h]).append(" 期 ")
                        .append(String.format(Locale.ROOT,"%.1f%%",100.*last.mixture[h]));
            s.append("\n位置    三个号码    合计概率    评分");
            Integer[] order=new Integer[10];
            for(int n=0;n<10;n++)order[n]=n;
            Arrays.sort(order,(x,y)->Double.compare(last.merit[y],last.merit[x]));
            for(int n:order){
                StringBuilder k=new StringBuilder();
                for(int j=0;j<10;j++)if((last.masks[n]&(1<<j))!=0){
                    if(k.length()>0)k.append('/');k.append(j+1);
                }
                s.append(String.format(Locale.ROOT,"\n%s%02d    %s    %.2f%%    %+.4f",
                        n==last.selected-1?"● ":"   ",n+1,k,100.*BoardFieldR24.mass(last.values,n*10,last.masks[n]),last.merit[n]));
            }
            return s.append("\n评分会扣除过往高估和不同学习尺度间的分歧。仅所选位置按当时决定记账。").toString();
        }
    }
    public static Page page(SQLiteDatabase db,CancellationSignal cancel,String id,FormulaDescriptionR24 owner,
                            Deque<RankedResultR24.Observation> rows,long before){
        return page(db,cancel,id,owner,rows,before,null);
    }
    public static Page page(SQLiteDatabase db,CancellationSignal cancel,String id,FormulaDescriptionR24 owner,
                            Deque<RankedResultR24.Observation> rows,long before,List<BoardReceiptR24> receipts){
        Page page=new Page();
        if(!owner.board||rows.isEmpty()||!RankedResultR24.has(db,TABLE))return page;
        Map<String,RankedResultR24.Observation> wanted=new HashMap<>();
        for(RankedResultR24.Observation x:rows)wanted.put(x.issue,x);
        String base=BoardReferenceR24.withReference(db,SELECT);
        String sql=owner.motion?BoardTreeProofR24.join(db,base,receipts!=null):
                BoardChoiceProofR24.join(db,base,receipts!=null&&owner.choice);
        try(Cursor q=db.rawQuery(sql+"AND f.target_ordinal<? ORDER BY f.target_ordinal DESC LIMIT ?",
                new String[]{id,String.valueOf(before),String.valueOf(rows.size())},cancel)){
            int prior=0;
            while(q.moveToNext()){
                if(cancel!=null)cancel.throwIfCanceled();
                RankedResultR24 f=new RankedResultR24(q);
                var item=wanted.get(f.issue);
                if(item==null||!("PENDING".equals(item.status)||"VERIFIED".equals(item.status)))continue;
                var frame=decode(q,f,owner.policy);
                if(frame==null)continue;
                page.valid.put(f.issue,f);
                if(!page.accepts(item)){page.valid.remove(f.issue);continue;}
                if(receipts!=null)receipts.add(new BoardReceiptR24(frame,item,BoardReferenceR24.read(q,frame.selected),
                        owner.choice?BoardChoiceProofR24.read(q,frame):null,
                        owner.motion?BoardTreeProofR24.read(q,frame):null,owner.motion));
                if(page.last==null){page.last=frame;page.latest=f.issue;}
                if(prior!=0&&prior!=frame.selected)page.changes++;
                prior=frame.selected;
            }
        }
        return page;
    }
    private BoardOriginalR24(){}
}
