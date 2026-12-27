package com.ethk3.novaonepro.strategyv2;

import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.Test;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.Assert.*;

/** Reconstruct the exact 296 sources before running the original H15 chain.
 * The current owner, each replaced slice, the restored owner and this inventory
 * have separate byte pins. The preexisting owner tests keep all of their hashes. */
@SuppressWarnings("unchecked")
public final class ReviewedMainlineR24Test {
    private static final String PIN="f20f48313995556fb55566346b4f3814915919f8edbb45f3c0bf9d0ac9b4dd8b";
    private static final String ROOT="app/src/main/java/com/ethk3/novaonepro/";
    private static Map<String,Object> read() throws Exception {
        byte[] b=Files.readAllBytes(R27TestSupport.root().toPath().resolve("verification/r344/repaired-owners-review.json"));
        assertEquals("H15 R34.4 review changed",PIN,StatsR27.sha256(b));
        Map<String,Object> data=(Map<String,Object>)JsonR27.parse(new String(b,UTF_8));
        assertEquals("H15_R344_REVIEW_1",data.get("schema"));
        assertEquals("3d1743718be7905fd700856f6a336e26afe9f7c9",data.get("base"));
        return data;
    }

    static String previous(String id,String body) throws Exception {
        return new String(restore(id,body.getBytes(UTF_8)),UTF_8);
    }

    static byte[] restore(String id,byte[] source) throws Exception {
        return restore414(id,ReviewedDelta35Test.from414(id,source));
    }

    static byte[] restore414(String id,byte[] source) throws Exception {
        Map<String,Object> owners=(Map<String,Object>)read().get("owners");
        Map<String,Object> entry=(Map<String,Object>)owners.get(id);
        assertNotNull(entry);
        assertEquals(ROOT+id+".java",entry.get("path"));
        assertEquals("Unreviewed owner bytes "+id,entry.get("afterSha256"),StatsR27.sha256(source));
        ByteArrayOutputStream result=new ByteArrayOutputStream();
        int offset=0;
        List<Map<String,Object>> changes=(List<Map<String,Object>>)entry.get("hunks");
        assertFalse(changes.isEmpty());
        for(Map<String,Object> row:changes) {
            int begin=((Number)row.get("start")).intValue();
            int length=((Number)row.get("length")).intValue();
            assertTrue(begin>=offset&&length>0&&begin<=source.length-length);
            assertEquals(row.get("afterSha256"),StatsR27.sha256(Arrays.copyOfRange(source,begin,begin+length)));
            byte[] prior=((String)row.get("before")).getBytes(UTF_8);
            assertEquals(row.get("beforeSha256"),StatsR27.sha256(prior));
            result.write(source,offset,begin-offset);
            result.write(prior);
            offset=begin+length;
        }
        result.write(source,offset,source.length-offset);
        byte[] restored=result.toByteArray();
        assertEquals("Owner must match the 296 baseline "+id,entry.get("beforeSha256"),StatsR27.sha256(restored));
        return restored;
    }

    // Keep the prior 14 dependency pins. Only the reviewed final-commit
    // diagnostic hunk may be unwound. Changes elsewhere still fail H15.
    private static byte[] ownerReceipt320(byte[] bytes){
        assertEquals("e83a6622b37309c1e745bf078083914dca799556d339dacc09664f71c6165c7b",StatsR27.sha256(bytes));
        int at=7158,end=at+1749;
        assertEquals("bc4dc85b51d90bb6cfcbe35d18b9ab02e863cbaf7d065083377f62d515fc3e61",StatsR27.sha256(Arrays.copyOfRange(bytes,at,end)));
        String before="    static void finish(SQLiteDatabase db,V51RuntimeResult result,long trade,String canonical,ExactOriginR24.Prepared inputs){\n        if(!applies(result))return;\n        if(!db.inTransaction()||trade<=0||!result.contract.certifiedPrediction.matches(result.selected)||\n                !V51CandidateRealGateR915.verifyAuthorizedEnvelopeR24(result.contract,result.authorized))\n            throw new IllegalStateException(\"SU1_CANONICAL_PROOF_REQUIRED\");\n        V51OwnerReceiptR24 original=read(db,result,trade,canonical);\n        if(original.proof.candidate.startsWith(CertificateSU1.PREFIX)){\n            MainlineAdapterSU1.bind(db,original);\n            if(!MainlineAdapterSU1.bound(db,original))throw new IllegalStateException(\"SU1_BINDING_READBACK\");\n        }\n        ExactOriginR24.bind(db,inputs,original,canonical,original.committed);\n        if(original.proof.expired())throw new IllegalStateException(\"R24_ORIGIN_LATE\");\n    }\n\n";
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        out.write(bytes,0,at);
        byte[] old=before.getBytes(UTF_8);
        out.write(old,0,old.length);
        out.write(bytes,end,bytes.length-end);
        return out.toByteArray();
    }

    // The board proof only replaces the old fixed-site predicate. Verify the
    // entire new file first, then reconstruct it and verify the original H15 pin.
    private static byte[] boardReceipt368(byte[] source){
        assertEquals("9537622f1e54249243fe8515faaf75bb17f5620e38effb4e8f10ab8aeabd3049",StatsR27.sha256(source));
        source=before377("MainlineFreezeProofR31",source);
        assertEquals("0dc00c40a5ec204c0be4789e8d4008500aac2622d8d77587c20bc1b6f3d70346",StatsR27.sha256(source));
        String now=new String(source,UTF_8);
        String added="!BoardOriginalR24.bindChoice(db,c.spec,policy,target,position,c.choice.sourceRevision,schema,p)";
        assertTrue(now.contains(added));
        assertEquals(now.indexOf(added),now.lastIndexOf(added));
        return now.replace(added,"position!=c.spec.position").getBytes(UTF_8);
    }
    private static String revert369(String body,String added,String previous){
        int i=body.indexOf(added);
        assertTrue(i>=0&&i==body.lastIndexOf(added));
        return body.substring(0,i)+previous+body.substring(i+added.length());
    }
    private static byte[] before369(String name,byte[] src){
        String body=new String(src,UTF_8);
        if("BoardProgramR24".equals(name)){
            body=revert369(body,"    static String explain(Node n){\n        if(BoardBlendR24.blend(n))return BoardBlendR24.describe(n);","    static String explain(Node n){");
            body=revert369(body,"    static String relation(Node n,boolean broad){\n        if(BoardBlendR24.blend(n))return BoardBlendR24.shape(n,broad);","    static String relation(Node n,boolean broad){");
            body=revert369(body,"    static int need(Node n){\n        if(BoardBlendR24.blend(n))return Math.max(need(BoardBlendR24.arm(n,0)),need(BoardBlendR24.arm(n,1)));\n        return Math.max(depth(n.ints[0]),depth(n.ints[1]));\n    }","    static int need(Node n){return Math.max(depth(n.ints[0]),depth(n.ints[1]));}");
            body=revert369(body,"        if(BoardBlendR24.blend(n))return BoardBlendR24.legal(n);\n        if(BoardPreferenceR24.OP.equals(n.op)){\n            if(n.ints.length!=3","        if(BoardPreferenceR24.OP.equals(n.op)){\n            if(n.ints.length!=3");
            body=revert369(body,"||structured(op)||BoardPreferenceR24.OP.equals(op)||BoardBlendR24.OP.equals(op);","||structured(op)||BoardPreferenceR24.OP.equals(op);");
            body=revert369(body,"        if(BoardBlendR24.OP.equals(op))return \"I11\";\n        if(BoardSequenceR24.supports(op))return BoardSequenceR24.source(op);","        if(BoardSequenceR24.supports(op))return BoardSequenceR24.source(op);");
            body=revert369(body,"        String law=BoardSequenceR24.supports(n.op)?BoardSequenceR24.label(n.op):TRANSPORT.equals(n.op)?","        String law=TRANSPORT.equals(n.op)?");
            body=revert369(body,"        if(BoardSequenceR24.supports(n.op))return a!=b;\n        if(POOL.equals(n.op))return a!=0&&a!=b;","        if(POOL.equals(n.op))return a!=0&&a!=b;");
            body=revert369(body,"boolean structured(String op){return EXCHANGE.equals(op)||COMPATIBLE.equals(op)||BoardSequenceR24.supports(op);}","boolean structured(String op){return EXCHANGE.equals(op)||COMPATIBLE.equals(op);}");
            body=revert369(body,"        if(BoardSequenceR24.supports(op))return BoardSequenceR24.source(op);\n        return EXCHANGE.equals(op)?\"I08\"","        return EXCHANGE.equals(op)?\"I08\"");
            body=revert369(body,"TRANSPORT,RELATION,POOL,EXCHANGE,COMPATIBLE,\n            BoardSequenceR24.LINK,BoardSequenceR24.PATH,BoardSequenceR24.SWITCH};","TRANSPORT,RELATION,POOL,EXCHANGE,COMPATIBLE};");
            body=revert369(body,"    static String explain(Node n){\n        if(BoardPreferenceR24.OP.equals(n.op))\n            return explain(underlying(n))+\" · 配对选位 \"+BoardPreferenceR24.formula(n.ints[2]);","    static String explain(Node n){");
            body=revert369(body,"    static String relation(Node n,boolean broad){\n        if(BoardPreferenceR24.OP.equals(n.op)){\n            // Different lag values alone are never new mechanisms.\n            String law=relation(underlying(n),broad);\n            return broad?law:law+\"/PAIRED(\"+BoardPreferenceR24.formula(n.ints[2])+\")\";\n        }","    static String relation(Node n,boolean broad){");
            body=revert369(body,"    static Node underlying(Node n){\n        return BoardPreferenceR24.OP.equals(n.op)?leaf(BoardPreferenceR24.base(n),n.ints[0],n.ints[1]):n;\n    }\n    static int depth(int w){","    static int depth(int w){");
            body=revert369(body,"if(n==null||!kind(n.op)||n.kids.length!=0||n.param!=0)return false;\n        if(BoardPreferenceR24.OP.equals(n.op)){\n            if(n.ints.length!=3||!BoardPreferenceR24.validGene(n.ints[2]))return false;\n            return valid(underlying(n));\n        }\n        if(n.ints.length!=2)return false;","if(n==null||!kind(n.op)||n.kids.length!=0||n.ints.length!=2||n.param!=0)return false;");
            body=revert369(body,"||structured(op)||BoardPreferenceR24.OP.equals(op);","||structured(op);");
        }
        if("BoardFieldR24".equals(name)){
            body=revert369(body,"            if(fusion!=null)fusion.tick();","            if(fusion!=null){for(var f:fusion.fits)f.clock();}");
            body=revert369(body,"        BoardPreferenceR24.Receipt duel;\n        BoardContestR24.Snapshot contest;","        BoardPreferenceR24.Receipt duel;");
            body=revert369(body,"                bytes(node,f.data,end),","                bytes(f.data,end),");
            body=revert369(body,"    static long bytes(PolicyAstR27.Node n,ReplayDatasetR27 data,int end){\n        return (BoardBlendR24.blend(n)?3L:1L)*bytes(data,end);\n    }\n    static long bytes(ReplayDatasetR27 data,int end){","    static long bytes(ReplayDatasetR27 data,int end){");
            body=revert369(body,"            Ticket q;\n            if(fusion!=null){\n                q=reusable.isEmpty()?new Ticket():reusable.removeLast();\n                if(!fusion.forecast(this,q,labels,t,collect)){reusable.addLast(q);return null;}\n                if(receipts>=24)chosen=best(rank);\n            }else{\n                int need=need(node);\n                if(visible(d,t,need)<need)return null;\n                q=reusable.isEmpty()?new Ticket():reusable.removeLast();\n                coordinate(q,t);\n                if(receipts>=24)chosen=forecast(q);\n            }","            int need=need(node);\n            if(visible(d,t,need)<need)return null;\n            Ticket q=reusable.isEmpty()?new Ticket():reusable.removeLast();\n            coordinate(q,t);\n            if(receipts>=24)chosen=forecast(q);");
            body=revert369(body,"            if(!d.legacyIdentityR31&&cutoff<=0){\n                if(fusion!=null)fusion.skip(this,labels,t);\n                return null;\n            }\n            if(fusion!=null){for(var f:fusion.fits)f.clock();}\n            else for(View b:bank)b.tick();","            if(!d.legacyIdentityR31&&cutoff<=0)return null;\n            for(View b:bank)b.tick();");
            body=revert369(body,"            if(fusion!=null){\n                fusion.learn(q,y,t);++receipts;LearningStepsR24.observed(t);return;\n            }\n            if(preference!=null)preference.settle(q,y,t);","            if(preference!=null)preference.settle(q,y,t);");
            body=revert369(body,"            receipts=prior=0;\n            if(BoardBlendR24.blend(node)){\n                if(fusion==null)fusion=new BoardBlendR24(node,d);\n                else fusion.reset();\n            }","            receipts=prior=0;");
            body=revert369(body,"        BoardPreferenceR24 preference;\n        BoardBlendR24 fusion;","        BoardPreferenceR24 preference;");
            body=revert369(body,"(280L<<10)+end+24576L*(peak+3)","(216L<<10)+end+24576L*(peak+3)");
            body=revert369(body,"            if(alignment instanceof BoardSequenceR24)\n                ((BoardSequenceR24)alignment).context(q,d.draws[t-1],alpha);\n            Arrays.fill(q.masks,0);q.energy=0.;","            Arrays.fill(q.masks,0);q.energy=0.;");
            body=revert369(body,"            String law=BoardPreferenceR24.base(node);\n            alignment=BoardSequenceR24.supports(law)?new BoardSequenceR24(law):BoardAlignmentR24.create(underlying(node));","            alignment=BoardAlignmentR24.create(underlying(node));");
            body=revert369(body,"        double energy,retention;","        double energy;");
            body=revert369(body,"(216L<<10)+end+24576L*(peak+3)","(192L<<10)+end+22528L*(peak+3)");
            body=revert369(body,"            if(preference!=null)preference.predict(q,p,alpha,rank);\n            return best(rank);","            return best(rank);");
            body=revert369(body,"if(preference!=null)preference.settle(q,y,t);\n            if(alignment!=null)alignment.learn(q,y);","if(alignment!=null)alignment.learn(q,y);");
            body=revert369(body,"alignment=BoardAlignmentR24.create(underlying(node));\n            preference=BoardPreferenceR24.OP.equals(node.op)?new BoardPreferenceR24(node.ints[2]):null;","alignment=BoardAlignmentR24.create(node);");
            body=revert369(body,"node=n;String law=BoardPreferenceR24.base(n);\n            relation=RELATION.equals(law);pool=POOL.equals(law);d=data;","node=n;relation=RELATION.equals(n.op);pool=POOL.equals(n.op);d=data;");
            body=revert369(body,"        BoardAlignmentR24 alignment;\n        BoardPreferenceR24 preference;","        BoardAlignmentR24 alignment;");
            body=revert369(body,"        double[] hidden;\n        BoardPreferenceR24.Receipt duel;","        double[] hidden;");
        }
        return body.getBytes(UTF_8);
    }
    private static byte[] before370(String name,byte[] src){
        String body=new String(src,UTF_8);
        if("BoardProgramR24".equals(name)){
            body=revert369(body,"String law=BoardAdaptiveR24.supports(n.op)?BoardAdaptiveR24.name(n.op):\n                BoardSequenceR24.supports(n.op)?","String law=BoardSequenceR24.supports(n.op)?");
            body=revert369(body,"if(BoardSequenceR24.supports(n.op)||BoardAdaptiveR24.ORBIT.equals(n.op))return a!=b;","if(BoardSequenceR24.supports(n.op))return a!=b;");
            body=revert369(body,"||BoardSequenceR24.supports(op)||BoardAdaptiveR24.supports(op);}","||BoardSequenceR24.supports(op);}");
            body=revert369(body,"if(BoardAdaptiveR24.supports(op))return BoardAdaptiveR24.source(op);\n        if(BoardSequenceR24.supports(op))return BoardSequenceR24.source(op);","if(BoardSequenceR24.supports(op))return BoardSequenceR24.source(op);");
            body=revert369(body,"BoardSequenceR24.PATH,BoardSequenceR24.SWITCH,\n            BoardAdaptiveR24.LOCAL,BoardAdaptiveR24.ORBIT,BoardAdaptiveR24.GRAPH};","BoardSequenceR24.PATH,BoardSequenceR24.SWITCH};");
        }
        if("BoardFieldR24".equals(name)){
            body=revert369(body,"double risk=local?BoardAdaptiveR24.disagreement(q,i,mask):StrictMath.sqrt(dispersion);\n                rank[i]=m+Math.min(0.,reliability)-risk;","rank[i]=m+Math.min(0.,reliability)-StrictMath.sqrt(dispersion);");
            body=revert369(body,"// Local fits have already projected both endpoint responses. A\n            // second scalar multiplier would erase their signed contrasts.\n            boolean local=alignment instanceof BoardAdaptiveR24;\n            double slope=local?1.:0.;\n            if(!local)for(int h=0;h<bank.length;h++)slope+=alpha[h]*bank[h].retention();","double slope=0.;\n            for(int h=0;h<bank.length;h++)slope+=alpha[h]*bank[h].retention();");
            body=revert369(body,"if(alignment instanceof BoardAdaptiveR24)((BoardAdaptiveR24)alignment).reveal(q,y,t);\n            else if(alignment!=null)alignment.learn(q,y);","if(alignment!=null)alignment.learn(q,y);");
            body=revert369(body,"((BoardSequenceR24)alignment).context(q,d.draws[t-1],alpha);\n            if(alignment instanceof BoardAdaptiveR24)\n                ((BoardAdaptiveR24)alignment).context(q,d.draws[t-1]);","((BoardSequenceR24)alignment).context(q,d.draws[t-1],alpha);");
            body=revert369(body,"alignment=BoardAdaptiveR24.supports(law)?new BoardAdaptiveR24(law):\n                    BoardSequenceR24.supports(law)?new BoardSequenceR24(law):BoardAlignmentR24.create(underlying(node));","alignment=BoardSequenceR24.supports(law)?new BoardSequenceR24(law):BoardAlignmentR24.create(underlying(node));");
        }
        if("BoardBlendR24".equals(name)){
            body=revert369(body,"BoardPreferenceR24.law(gene-1)!=code","((gene-1)&7)!=code");
        }
        if("BoardPreferenceR24".equals(name)){
            body=revert369(body,"OPS[law(node.ints[2])]","OPS[node.ints[2]&7]");
            body=revert369(body,"gene>=0&&law(gene)<OPS.length","gene>=0&&(gene&7)<OPS.length");
            body=revert369(body,"static int mode(int gene){return (gene>>>11)&3;}\n    static int law(int gene){return (gene&7)|((gene>>>13)<<3);}","static int mode(int gene){return gene>>>11;}");
            body=revert369(body,"return (law&7)|((law>>>3)<<13)|(left<<3)|(right<<7)|(interaction<<11);","return law|(left<<3)|(right<<7)|(interaction<<11);");
            body=revert369(body,"// different factor axes, 11..12 the type of interaction on those axes.\n    // Bits above 12 extend the immutable law table. Legacy codes retain\n    // their exact values, even in blend parents and replay documents.","// different factor axes, 11..12 the type of interaction on those axes.");
        }
        if("BoardOriginalR24".equals(name)){
            body=revert369(body,"                if(receipts!=null)receipts.add(new BoardReceiptR24(frame,item));\n                if(page.last==null){page.last=frame;page.latest=f.issue;}","                if(page.last==null){page.last=frame;page.latest=f.issue;}");
            body=revert369(body,"    public static Page page(SQLiteDatabase db,CancellationSignal cancel,String id,FormulaDescriptionR24 owner,\n                            Deque<RankedResultR24.Observation> rows,long before){\n        return page(db,cancel,id,owner,rows,before,null);\n    }\n    public static Page page(SQLiteDatabase db,CancellationSignal cancel,String id,FormulaDescriptionR24 owner,\n                            Deque<RankedResultR24.Observation> rows,long before,List<BoardReceiptR24> receipts){","    public static Page page(SQLiteDatabase db,CancellationSignal cancel,String id,FormulaDescriptionR24 owner,\n                            Deque<RankedResultR24.Observation> rows,long before){");
        }
        return body.getBytes(UTF_8);
    }
    private static byte[] before371(String name,byte[] src){
        String body=new String(src,UTF_8);
        if("BoardProgramR24".equals(name)){
            body=revert369(body,"boolean known=p.rule==PolicySpecR27.Rule.SCORE_QUANTILE&&p.program==null||\n                p.rule==PolicySpecR27.Rule.CONDITIONAL&&BoardTimingR24.uses(p);\n        return p.position==DOMAIN&&valid(p.ast)&&known&&p.temperature","return p.position==DOMAIN&&valid(p.ast)&&p.rule==PolicySpecR27.Rule.SCORE_QUANTILE&&\n                p.program==null&&p.temperature");
            body=revert369(body,"if(!root(p))return p.position>=1&&p.position<=K&&!present(p.ast)&&!BoardTimingR24.uses(p);","if(!root(p))return p.position>=1&&p.position<=K&&!present(p.ast);");
        }
        if("BoardFieldR24".equals(name)){
            body=revert369(body,"(304L<<10)+21L*(end+2)+24576L*(peak+3)","(280L<<10)+end+24576L*(peak+3)");
            body=revert369(body,"            Tape tape=new Tape(end);tape.holdLearning=frozen;","            Tape tape=new Tape(end);");
            body=revert369(body,"            tape.rows.capture(t,p,q.masks);\n            tape.position[t]=(byte)physical;tape.scored++;","            tape.position[t]=(byte)physical;tape.scored++;");
            body=revert369(body,"Tape(int n){position=new byte[n];rows=new BoardRowsR24(n);}","Tape(int n){position=new byte[n];}");
            body=revert369(body,"        final BoardRowsR24 rows;\n        boolean holdLearning;\n        Frame last;","        Frame last;");
        }
        if("BoardReceiptR24".equals(name)){
            body=revert369(body,"    public int opened(int row){return permutation==null?0:permutation[row];}\n    public String comparison(){\n        if(!settled)return \"开奖后核对原选与其余位置\";\n        int n=0;\n        for(int i=0;i<10;i++)if(included(i,opened(i)-1))n++;\n        return \"十位中有 \"+n+\" 位的候选包含对应开奖号\";\n    }\n    /** Every issue has equal weight. Non-actions contribute to the diagnostic\n     * denominators only. No alternative action, trade or monetary amount. */\n    public static String account(java.util.List<BoardReceiptR24> list){\n        int n=0,all=0,chosen=0,acts=0,hits=0;\n        for(var b:list){\n            if(!b.settled)continue;\n            n++;\n            for(int i=0;i<10;i++)if(b.included(i,b.opened(i)-1))all++;\n            if(b.included(b.position-1,b.actual-1))chosen++;\n            if(b.acted){acts++;if(b.hit)hits++;}\n        }\n        if(n==0)return \"本页尚无核实开奖的联选原件\";\n        double baseline=10.*all/n,raw=100.*chosen/n;\n        String summary=String.format(Locale.ROOT,\n                \"已核实 %d 期    十位平均 %.2f%%\\n原选位置 %d/%d    %.2f%%    %+.2f 点\",\n                n,baseline,chosen,n,raw,raw-baseline);\n        if(acts==0)return summary+\"\\n全部跳过，暂无出手样本\";\n        return summary+String.format(Locale.ROOT,\n                \"\\n按规则出手 %d/%d    %.2f%%    %+.2f 点\",hits,acts,100.*hits/acts,100.*hits/acts-raw);\n    }\n    public String state(){","    public String state(){");
            body=revert369(body,"        permutation=fact.opened();\n        if(settled&&(permutation==null||permutation[position-1]!=fact.actual))throw new IllegalArgumentException(\"R24_FIELD_OPEN\");\n        actual=settled?fact.actual:0;","        actual=settled?fact.actual:0;");
            body=revert369(body,"    private final int[] selected,permutation;","    private final int[] selected;");
        }
        return body.getBytes(UTF_8);
    }
    private static byte[] before372(String name,byte[] src){
        String body=new String(src,UTF_8);
        if("BoardProgramR24".equals(name)){
            body=revert369(body,"        String law=BoardProcessR24.supports(n.op)?BoardProcessR24.label(n.op):\n                BoardAdaptiveR24.supports(n.op)?BoardAdaptiveR24.name(n.op):","        String law=BoardAdaptiveR24.supports(n.op)?BoardAdaptiveR24.name(n.op):");
            body=revert369(body,"if(BoardSequenceR24.supports(n.op)||BoardAdaptiveR24.ORBIT.equals(n.op)||BoardProcessR24.supports(n.op))return a!=b;","if(BoardSequenceR24.supports(n.op)||BoardAdaptiveR24.ORBIT.equals(n.op))return a!=b;");
            body=revert369(body,"||BoardSequenceR24.supports(op)||BoardAdaptiveR24.supports(op)||BoardProcessR24.supports(op);","||BoardSequenceR24.supports(op)||BoardAdaptiveR24.supports(op);");
            body=revert369(body,"        if(BoardProcessR24.supports(op))return BoardProcessR24.source(op);\n        if(BoardAdaptiveR24.supports(op))return BoardAdaptiveR24.source(op);","        if(BoardAdaptiveR24.supports(op))return BoardAdaptiveR24.source(op);");
            body=revert369(body,"            BoardAdaptiveR24.LOCAL,BoardAdaptiveR24.ORBIT,BoardAdaptiveR24.GRAPH,\n            BoardProcessR24.PRODUCT,BoardProcessR24.BRANCH};","            BoardAdaptiveR24.LOCAL,BoardAdaptiveR24.ORBIT,BoardAdaptiveR24.GRAPH};");
        }
        if("BoardFieldR24".equals(name)){
            body=revert369(body,"if(capture){\n                double[] shown=alignment instanceof BoardProcessR24?((BoardProcessR24)alignment).shares(alpha):alpha;\n                tape.last=new Frame(t,d.ordinals[t],physical,receipts,p,rank,q.masks,shown);\n            }","if(capture)tape.last=new Frame(t,d.ordinals[t],physical,receipts,p,rank,q.masks,alpha);");
            body=revert369(body,"            if(alignment instanceof BoardProcessR24)((BoardProcessR24)alignment).reveal(q,y,t);\n            else if(alignment instanceof BoardAdaptiveR24)((BoardAdaptiveR24)alignment).reveal(q,y,t);","            if(alignment instanceof BoardAdaptiveR24)((BoardAdaptiveR24)alignment).reveal(q,y,t);");
            body=revert369(body,"            if(alignment instanceof BoardProcessR24)\n                ((BoardProcessR24)alignment).context(q,d.draws[t-1]);\n            if(alignment instanceof BoardSequenceR24)\n","            if(alignment instanceof BoardSequenceR24)\n");
            body=revert369(body,"            alignment=BoardProcessR24.supports(law)?new BoardProcessR24(law):\n                    BoardAdaptiveR24.supports(law)?new BoardAdaptiveR24(law):","            alignment=BoardAdaptiveR24.supports(law)?new BoardAdaptiveR24(law):");
        }
        if("BoardReceiptR24".equals(name)){
            body=revert369(body,"    public String weights(){\n        var text=new StringBuilder(\"当期学习权重\");\n        for(int h=0;h<scale.length;h++){\n            double pct=100.*scale[h];\n            text.append(h%2==0?'\\n':\"      \").append(BoardFieldR24.SPANS[h]).append(\" 期    \")\n                    .append(pct<.05?\"<0.05%\":String.format(Locale.ROOT,\"%.1f%%\",pct));\n        }\n        return text.toString();\n    }\n    public double probability(int row,int value)","    public double probability(int row,int value)");
            body=revert369(body,"scale=board.mixture.clone();values=board.values.clone();","values=board.values.clone();");
            body=revert369(body,"private final double[] values,score,scale;","private final double[] values,score;");
        }
        if("BoardGrowthR24".equals(name)){
            body=revert369(body,"            trial.put(\"program\",program.toString());\n            BoardProcessNoteR24.measured(trial,best);\n            issued.put(program,trial);","            trial.put(\"program\",program.toString());\n            issued.put(program,trial);");
            body=revert369(body,"long units=(BoardAdaptiveR24.supports(law)||BoardProcessR24.supports(law)?32768L:","long units=(BoardAdaptiveR24.supports(law)?32768L:");
            body=revert369(body,"long readoutCost=(BoardAdaptiveR24.supports(best.n.op)||BoardProcessR24.supports(best.n.op)?","long readoutCost=(BoardAdaptiveR24.supports(best.n.op)?");
            body=revert369(body,"parent==null&&(BoardSequenceR24.supports(law)||BoardAdaptiveR24.ORBIT.equals(law)||BoardProcessR24.supports(law))","parent==null&&(BoardSequenceR24.supports(law)||BoardAdaptiveR24.ORBIT.equals(law))");
            body=revert369(body,"long units=(law==null?16384L:BoardProcessR24.supports(law)||BoardAdaptiveR24.supports(law)?98304L:49152L)*n;","long units=(law==null?16384L:BoardAdaptiveR24.supports(law)?98304L:49152L)*n;");
        }
        if("PolicyAstR27".equals(name)){
            body=revert369(body,"            case BoardProcessR24.PRODUCT:case BoardProcessR24.BRANCH:\n            case BoardAdaptiveR24.LOCAL:case BoardAdaptiveR24.ORBIT:case BoardAdaptiveR24.GRAPH:","            case BoardAdaptiveR24.LOCAL:case BoardAdaptiveR24.ORBIT:case BoardAdaptiveR24.GRAPH:");
        }
        if("PolicySpecR27".equals(name)){
            body=revert369(body,"&&(BoardAdaptiveR24.member(ast)||BoardProcessR24.member(ast));","&&BoardAdaptiveR24.member(ast);");
        }
        if("BoardFeedReaderR24".equals(name)){
            body=revert369(body,"            ObservationScopeR24.ONLY+","            \" AND ((s.status='OBSERVE_REPAIR1' AND s.reason GLOB 'EXPLORATION_H_SELECT_G[0-9]*')\"+\n            \" OR (s.status='OBSERVE_REPAIR1_RETIRED' AND s.reason GLOB 'LEFT_EXPLORATION_G[0-9]*'))\"+\n            \" AND NOT EXISTS(SELECT 1 FROM r27_eprocess e WHERE e.policy_hash IN (s.policy_hash,s.base_policy))\"+");
        }
        if("ResearchIntakeR24".equals(name)){
            body=revert369(body,"            +ObservationScopeR24.ONLY","            +\" AND ((s.status='OBSERVE_REPAIR1' AND s.reason GLOB 'EXPLORATION_H_SELECT_G[0-9]*')\"\n            +\" OR (s.status='OBSERVE_REPAIR1_RETIRED' AND s.reason GLOB 'LEFT_EXPLORATION_G[0-9]*'))\"\n            +\" AND NOT EXISTS(SELECT 1 FROM r27_eprocess e WHERE e.policy_hash IN(s.policy_hash,s.base_policy))\"");
        }
        return body.getBytes(UTF_8);
    }
    @Test public void adaptiveAssignmentsAndObservationRolesRemainPinned() throws Exception {
        Path root=R27TestSupport.root().toPath().resolve(ROOT+"strategyv2");
        String[][] reviewed={
                {"BoardProgramR24","d4533e19e6c56b01e9f01b8a82c91480da35daac1b12eec4f380fa209fa8415c"},
                {"BoardFieldR24","3c82c29185fe9b8743006371333b961ee656ce4a69966460af79d770f87c5c0d"},
                {"BoardReceiptR24","39eeebd1fff72561844c9dd511853190dda334e46fd9dfaa9d0fae857378ee0a"},
                {"BoardGrowthR24","62a762f92274b414b1093b4b27a8f37eb0a98f911f9006f8a061b13fd5e0d82d"},
                {"PolicyAstR27","829b83b8cbd5e3178db4cd30342e5bb48d0837c045cc08cafff0c4f13582fe0a"},
                {"PolicySpecR27","1ac1194775aa22396bd48750285a7ad4389186b2b22d4c2cd18d6aab808e85b1"},
                {"BoardFeedReaderR24","9e94fe7cdf9156edd8087386863c6b45ba1684f78c0be29aaf42e47a3b855272"},
                {"ResearchIntakeR24","65a5dfbc9f609a8645c7de2aaace487ec1336cc0de8e53224e8d3369a62f0186"},
                {"ObservationScopeR24","590590518b15d4eebb9d73d9631c9693de48a654609226f034b41f6876b29232"},
                {"ObserverResidualR24","96808426d8e01666fd1905530e618af207ffa45abdd198016caa2ebd26e0256a"},
                {"BoardProcessR24","1dfc18422317d37e91976189a3dbf4178acd9dcab15ee5c63493f14cd89df879"},
                {"BoardProcessNoteR24","7767c6a40d9fefa2a881d86952ab8baa927f7ce2328a3d7d7c885fb7d2e4e9b1"},
                {"BoardWordsR24","a3a590b69167e7d1134400acbaa7156060e462a31ff4b5a090a5ef1c5e5c69e4"},
                {"BoardBranchesR24","89725204ffb25eab099621248e02ebcc6519f3dcc2006f7048ff9dcf1c7e5871"},
                {"DiscoveryPagesR24","c8ccec66a6debd1b19e6879c1b08bf5d1b535f14dc9cb5239df354c6b9834d65"},
                {"ResearchSheetR24","2bb1e59d5e723ff3f18edb82558f615a26998cfa532d4c11bf109b2b68575800"},
                {"EvolutionLoopR27","9ae2cd9198c28eebfc297e18d65a26ce85edab563e1b9c0a4890f47deab2776f"},
                {"FormulaDescriptionR24","c6955b6bd2379050bc408bbd47bbbcf3051aa274b5665adfb83c6e0a702649c1"}
        };
        for(String[] x:reviewed){
            byte[] source=ReviewedDelta35Test.from414("strategyv2/"+x[0],Files.readAllBytes(root.resolve(x[0]+".java")));
            source=before414(x[0],source);
            source=before413(x[0],source);
            source=before412(x[0],source);
            source=before411(x[0],source);
            source=before410(x[0],source);
            source=before409(x[0],source);
            source=before408(x[0],source);
            source=before407(x[0],source);
            source=before406(x[0],source);
            source=before405(x[0],source);
            source=before404(x[0],source);
            source=before403(x[0],source);
            source=before402(x[0],source);
            source=before401(x[0],source);
            source=before400(x[0],source);
            source=before399(x[0],source);
            source=before398(x[0],source);
            source=before397(x[0],source);
            source=before396(x[0],source);
            source=before395(x[0],source);
            source=before394(x[0],source);
            source=before393(x[0],source);
            source=before392(x[0],source);
            source=before391(x[0],source);
            source=before390(x[0],source);
            source=before389(x[0],source);
            source=before388(x[0],source);
            source=before387(x[0],source);
            source=before386(x[0],source);
            source=before385(x[0],source);
            source=before384(x[0],source);
            source=before383(x[0],source);
            source=before382(x[0],source);
            source=before381(x[0],source);
            source=before380(x[0],source);
            source=before379(x[0],source);
            source=before378(x[0],source);
            source=before377(x[0],source);
            source=before376(x[0],source);
            source=before375(x[0],source);
            source=before374(x[0],source);
            source=before373(x[0],source);
            assertEquals(x[0],x[1],StatsR27.sha256(source));
            source[source.length/2]^=1;
            assertNotEquals(x[1],StatsR27.sha256(source));
        }
    }

    private static byte[] before373(String name,byte[] src){
        String body=new String(src,UTF_8);
        if("ReplayEvaluatorR27".equals(name)){
            body=revert369(body,"                tr.u[t] = act ? (h ? 1 : 0) - StatsR27.BASE : 0;\n                if(tr.routing!=null)tr.routing.count(field,t,labels[t],pos,h,act);","                tr.u[t] = act ? (h ? 1 : 0) - StatsR27.BASE : 0;");
            body=revert369(body,"        if(field!=null&&field.originalSite!=null&&!BoardBlendR24.blend(spec.ast)&&BoardRoutingR24.member(spec.ast))\n            tr.routing=new BoardRoutingR24.Impact();\n        if(trainingEnd>=0)tr.changedTrainingStepsR24=0;","        if(trainingEnd>=0)tr.changedTrainingStepsR24=0;");
            body=revert369(body,"        final byte[] physical;\n        BoardRoutingR24.Impact routing;","        final byte[] physical;");
        }
        if("BoardPreferenceR24".equals(name)){
            body=revert369(body,"        if(route!=null)route.settle(q,label,t);\n        int hits=0;","        int hits=0;");
            body=revert369(body,"        for(int i=0;i<K;i++)rank[i]+=(gain[i]-max)*.5;\n        if(route!=null)route.predict(q,basis.v,r.x,rank);","        for(int i=0;i<K;i++)rank[i]+=(gain[i]-max)*.5;");
            body=revert369(body,"        this.gene=gene;\n        route=BoardRoutingR24.enabled(gene)?new BoardRoutingR24.Learner():null;","        this.gene=gene;");
            body=revert369(body,"    final int gene;\n    final BoardRoutingR24.Learner route;","    final int gene;");
            body=revert369(body,"return (BoardRoutingR24.enabled(gene)?\"动态次序竞选 · \":\"\")+COMPOSE[mode(gene)]+","return COMPOSE[mode(gene)]+");
            body=revert369(body,"static int law(int gene){return (gene&7)|((BoardRoutingR24.original(gene)>>>13)<<3);}","static int law(int gene){return (gene&7)|((gene>>>13)<<3);}");
        }
        if("BoardFieldR24".equals(name)){
            body=revert369(body,"            tape.position[t]=(byte)physical;tape.scored++;\n            if(preference!=null&&preference.route!=null&&q.ballot!=null){\n                if(tape.originalSite==null)tape.originalSite=new byte[tape.position.length];\n                tape.originalSite[t]=(byte)(q.ballot.pick[BoardRoutingR24.ANCHOR]+1);\n            }","            tape.position[t]=(byte)physical;tape.scored++;");
            body=revert369(body,"        final byte[] position;\n        byte[] originalSite;","        final byte[] position;");
            body=revert369(body,"long base=(BoardBlendR24.blend(n)?3L:1L)*bytes(data,end);\n        if(!BoardRoutingR24.member(n))return base;\n        // Two competing parents may own disjoint histories. The per-ticket\n        // reserve already includes the stored keys, positions and centering.\n        return base+(BoardBlendR24.blend(n)?2L:1L)*(48L<<10);","return (BoardBlendR24.blend(n)?3L:1L)*bytes(data,end);");
            body=revert369(body,"        BoardPreferenceR24.Receipt duel;\n        BoardRoutingR24.Ballot ballot;","        BoardPreferenceR24.Receipt duel;");
        }
        if("BoardProcessNoteR24".equals(name)){
            body=revert369(body,"        if(m.containsKey(\"siteContest\")){\n            var a=list(m.get(\"siteContest\"),8);check(a.size()==8);\n            int n=val(a,0,screened),kept=val(a,1,Math.min(n,survived));\n            int rows=val(a,2,Integer.MAX_VALUE),switched=val(a,3,rows);\n            int signals=val(a,4,rows),changed=val(a,5,Math.min(signals,switched));\n            int plus=val(a,6,changed),minus=val(a,7,changed-plus);\n            check(n>0&&rows<=10000L*n&&switched-changed<=rows-signals&&n-kept<=screened-survived);\n            out.append(\"\\n动态选位 · 历史送筛 \").append(n).append(\" 条 · 通过 \").append(kept)\n                    .append(\" 条\\n评分 \").append(rows).append(\" 次 · 与原选不同 \").append(switched)\n                    .append(\" 次\\n原定信号对照 · 本规则发出 \").append(signals).append(\" 次信号，其中换位 \")\n                    .append(changed).append(\" 次 · 挽回 \").append(plus).append(\" 次 · 丢失 \").append(minus)\n                    .append(\" 次\\n只在新规则发信号的期次比较，不改变原结算。\");\n        }\n        if(m.containsKey(\"observed\")){","        if(m.containsKey(\"observed\")){");
            body=revert369(body,"        note.put(\"outcomes\",byLaw);\n        if(roles[0]>0){\n            var summary=new ArrayList<Integer>();\n            for(int n:roles)summary.add(n);\n            note.put(\"siteContest\",summary);\n        }","        note.put(\"outcomes\",byLaw);");
            body=revert369(body,"                a[0]++;if(pool==result.survivors)a[1]++;\n                if(c.trace!=null&&c.trace.routing!=null&&BoardRoutingR24.member(c.spec.ast)\n                        &&!BoardBlendR24.blend(c.spec.ast)){\n                    var q=c.trace.routing;\n                    roles[0]++;if(pool==result.survivors)roles[1]++;\n                    roles[2]+=q.eligible;roles[3]+=q.changed;\n                    roles[4]+=q.signals;roles[5]+=q.redirected;\n                    roles[6]+=q.saved;roles[7]+=q.lost;\n                }","                a[0]++;if(pool==result.survivors)a[1]++;");
            body=revert369(body,"        Map<String,int[]> reached=new TreeMap<>();\n        int[] roles=new int[8];","        Map<String,int[]> reached=new TreeMap<>();");
        }
        if("BoardReceiptR24".equals(name)){
            body=revert369(body,"    private static final class Half {\n        int issues,signals,hits,covered;\n        void add(BoardReceiptR24 b){\n            issues++;\n            if(!b.acted)return;\n            signals++;if(b.hit)hits++;\n            for(int i=0;i<10;i++)if(b.included(i,b.opened(i)-1))covered++;\n        }\n        double rate(){return 100.*hits/signals;}\n        double board(){return 10.*covered/signals;}\n        String describe(String title){\n            String text=title+\" \"+issues+\" 期\";\n            if(signals==0)return text+\"    无已结信号\";\n            return text+String.format(Locale.ROOT,\"    %d/%d    %.2f%%\\n十位平均 %.2f%%    选位差 %+.2f 点\",\n                    hits,signals,rate(),board(),rate()-board());\n        }\n    }\n    /** Fixed calendar split on verified issues, then measure the entire\n     * field only on the exact signal dates in each half. No future edit,\n     * replacement exposure, pending draw or estimated outcome. */\n    public static String contrast(java.util.List<BoardReceiptR24> list){\n        var ordered=new java.util.ArrayList<BoardReceiptR24>();\n        for(var b:list)if(b.settled)ordered.add(b);\n        ordered.sort(java.util.Comparator.comparingLong(b->b.ordinal));\n        var early=new Half();var late=new Half();\n        if(ordered.size()<2)return \"至少需要两期已核实的十位原件\";\n        for(int i=0;i<ordered.size();i++){\n            var x=ordered.get(i);\n            if(i!=0&&x.ordinal==ordered.get(i-1).ordinal)return \"期次重复，暂不比较\";\n            (i<ordered.size()/2?early:late).add(x);\n        }\n        String text=early.describe(\"前段\")+\"\\n\\n\"+late.describe(\"后段\");\n        if(early.signals==0||late.signals==0)return text+\"\\n\\n一段无信号，暂无差值\";\n        double hit=late.rate()-early.rate(),field=late.board()-early.board();\n        return text+String.format(Locale.ROOT,\n                \"\\n\\n原选命中率变化 %+.2f 点\\n同期十位平均变化 %+.2f 点\\n选位差变化 %+.2f 点\",hit,field,hit-field);\n    }\n    public String state(){","    public String state(){");
            body=revert369(body,"        ordinal=board.ordinal;issue=fact.issue;position=","        issue=fact.issue;position=");
            body=revert369(body,"    public final String issue;\n    private final long ordinal;","    public final String issue;");
        }
        if("PolicySpecR27".equals(name)){
            body=revert369(body,"BoardAdaptiveR24.member(ast)||BoardProcessR24.member(ast)||BoardRoutingR24.member(ast)","BoardAdaptiveR24.member(ast)||BoardProcessR24.member(ast)");
            body=revert369(body,"            m.put(\"forecastWarmup\",24L);\n            if(BoardRoutingR24.member(ast))m.put(\"positionChoice\",\"PAIRED_ROLE_ROUTING_1\");","            m.put(\"forecastWarmup\",24L);");
        }
        if("PreferenceDiscoveryR24".equals(name)){
            body=revert369(body,"        // The interaction and the right to use it were decided on\n        // disjoint TRAIN intervals. Only newly created formulas are\n        // equipped with the causal role contest. Old genes are immutable.\n        int gene=code(index(source),a,r,f)|BoardRoutingR24.MARK;\n        info.put(\"gene\",gene);info.put(\"roleContest\",\"PAIRED_ROLE_ROUTING_1\");","        int gene=code(index(source),a,r,f);");
        }
        if("FormulaDescriptionR24".equals(name)){
            body=revert369(body,"if(BoardProgramR24.kind(root.op))return (BoardRoutingR24.member(root)?\n                \"逐期比较十位的相对次序、联合次序和整盘结构变化。对照原选位，只有两种选择命中结果不同时才调整优先级。\":\"\")+\n                BoardProcessR24.detail(BoardPreferenceR24.base(root))+","if(BoardProgramR24.kind(root.op))return BoardProcessR24.detail(BoardPreferenceR24.base(root))+");
        }
        return body.getBytes(UTF_8);
    }
    @Test public void verifiedDuelAndGuardedRecoveryRemainPinned() throws Exception {
        Path root=R27TestSupport.root().toPath().resolve(ROOT+"strategyv2");
        String[][] reviewed={
                {"ReplayEvaluatorR27","3aaad42ff4704a599caa55ca06bf185285525ad184aa22a1927705509882faf1"},
                {"BoardPreferenceR24","84f02912e1a303b829631744fb3d47387d9de07a552a8c9a2bed8b699c12a1c3"},
                {"BoardFieldR24","58276eb34083bc20ce4e39bab0744fbd627d298e9e8e040ba15e3eebc8ab448a"},
                {"BoardProcessNoteR24","30d85896bbbb293d004f1a09dc82be12fe3302ac50e7ab0b799d17deebce4651"},
                {"BoardReceiptR24","a6ff66598e304c138639dbaa8de750317b2f4081190939227125ccecec382ec1"},
                {"PolicySpecR27","462e4096636d60905a73a06efaac6b3c68ab3cb803aff922bcac8bd81cd8fa6c"},
                {"PreferenceDiscoveryR24","97000763b35079352ff6a57d7289bf19c4c6d5966f3a0cc7faad46265764fa3b"},
                {"FormulaDescriptionR24","55132e9bf117f3a4bf814512beaef09347fc11cd17fcbab876ceee773ee35e5c"},
                {"ResearchPoolR27","963dccedf75646428145453cd51f3e608770ff2fe79842b1ad3553ea06fbb429"},
                {"LineageProgramsR24","4c5cc12359eb41b1828aae2400d24031300ef718563098d636abc83b07305d67"},
                {"BoardRoutingR24","8dd2d781e4899b2a1e1fcd77b704d4a79bf00f14bcd799aa5c0c3191678f2108"},
                {"StudyRecoveryR24","3dd46d53ed274ea41bc75632198d0ce2da4248982ffa2547beb98e8ca8ad034f"}
        };
        for(String[] x:reviewed){
            byte[] source=ReviewedDelta35Test.from414("strategyv2/"+x[0],Files.readAllBytes(root.resolve(x[0]+".java")));
            source=before414(x[0],source);
            source=before413(x[0],source);
            source=before412(x[0],source);
            source=before411(x[0],source);
            source=before410(x[0],source);
            source=before409(x[0],source);
            source=before408(x[0],source);
            source=before407(x[0],source);
            source=before406(x[0],source);
            source=before405(x[0],source);
            source=before404(x[0],source);
            source=before403(x[0],source);
            source=before402(x[0],source);
            source=before401(x[0],source);
            source=before400(x[0],source);
            source=before399(x[0],source);
            source=before398(x[0],source);
            source=before397(x[0],source);
            source=before396(x[0],source);
            source=before395(x[0],source);
            source=before394(x[0],source);
            source=before393(x[0],source);
            source=before392(x[0],source);
            source=before391(x[0],source);
            source=before390(x[0],source);
            source=before389(x[0],source);
            source=before388(x[0],source);
            source=before387(x[0],source);
            source=before386(x[0],source);
            source=before385(x[0],source);
            source=before384(x[0],source);
            source=before383(x[0],source);
            source=before382(x[0],source);
            source=before381(x[0],source);
            source=before380(x[0],source);
            source=before379(x[0],source);
            source=before378(x[0],source);
            source=before377(x[0],source);
            source=before376(x[0],source);
            source=before375(x[0],source);
            source=before374(x[0],source);
            assertEquals(x[0],x[1],StatsR27.sha256(source));
            source[source.length/2]^=1;
            assertNotEquals(x[1],StatsR27.sha256(source));
        }
    }

    private static byte[] before374(String name,byte[] src){
        String body=new String(src,UTF_8);
        if("ReplayEvaluatorR27".equals(name)){
            body=revert369(body,"if(t>=tr.auditFrom&&tr.order!=null)tr.order.add(","if(tr.order!=null)tr.order.add(");
            body=revert369(body,"if(t>=tr.auditFrom&&tr.routing!=null)tr.routing.count(","if(tr.routing!=null)tr.routing.count(");
            body=revert369(body,"        if(field!=null&&field.order!=null)tr.order=new BoardOrderAuditR24();\n        // The serving trace includes the fitting prefix for stateful\n        // training. Comparisons in a SELECT report start only after it.\n        tr.auditFrom=Math.max(from,trainingEnd);","        if(field!=null&&field.order!=null)tr.order=new BoardOrderAuditR24();");
            body=revert369(body,"        BoardOrderAuditR24 order;\n        int auditFrom;","        BoardOrderAuditR24 order;");
            body=revert369(body,"                if(tr.routing!=null)tr.routing.count(field,t,labels[t],pos,h,act);\n                if(tr.order!=null)tr.order.add(field,t,labels[t]);","                if(tr.routing!=null)tr.routing.count(field,t,labels[t],pos,h,act);");
            body=revert369(body,"            tr.routing=new BoardRoutingR24.Impact();\n        if(field!=null&&field.order!=null)tr.order=new BoardOrderAuditR24();","            tr.routing=new BoardRoutingR24.Impact();");
            body=revert369(body,"        BoardRoutingR24.Impact routing;\n        BoardOrderAuditR24 order;","        BoardRoutingR24.Impact routing;");
        }
        if("BoardFieldR24".equals(name)){
            body=revert369(body,"            if(ordered)((BoardOrderR24)alignment).choice.compare(q.order,rank);","            if(ordered){\n                q.order.before=best(q.order.unadjusted);\n                q.order.after=best(rank);\n            }");
            body=revert369(body,"        if(BoardOrderR24.member(n)&&!BoardBlendR24.blend(n))base+=8L*(end+2);\n        if(!BoardRoutingR24.member(n))return base;","        if(!BoardRoutingR24.member(n))return base;");
            body=revert369(body,"            tape.rows.capture(t,p,q.masks);\n            if(q.order!=null){\n                if(tape.order==null)tape.order=new BoardOrderAuditR24.Sketch(tape.position.length);\n                tape.order.put(q);\n            }","            tape.rows.capture(t,p,q.masks);");
            body=revert369(body,"            if(ordered){\n                q.order.before=best(q.order.unadjusted);\n                q.order.after=best(rank);\n            }\n            if(preference!=null)preference.predict(q,p,alpha,rank);\n            if(ordered)for(int i=0;i<K;i++)rank[i]=Math.max(-2.,rank[i]);","            if(preference!=null)preference.predict(q,p,alpha,rank);");
            body=revert369(body,"                    q.order.unadjusted[i]=m-s.share*risk;\n                    rank[i]=q.order.unadjusted[i]+s.adjusted[i];","                    rank[i]=m+s.adjusted[i]-s.share*risk;");
            body=revert369(body,"        byte[] originalSite;\n        BoardOrderAuditR24.Sketch order;","        byte[] originalSite;");
            body=revert369(body,"                if(ordered){\n                    var s=q.order.calibration;\n                    rank[i]=m+s.adjusted[i]-s.share*risk;\n                }else rank[i]=m+Math.min(0.,reliability)-risk;","                rank[i]=m+Math.min(0.,reliability)-risk;");
            body=revert369(body,"            boolean ordered=alignment instanceof BoardOrderR24;\n            boolean calibrated=local||ordered;","            boolean calibrated=local||alignment instanceof BoardOrderR24;");
            body=revert369(body,"boolean local=alignment instanceof BoardAdaptiveR24;\n            // Applying the scalar calibration again would change the\n            // marginals of the declared assignment distribution.\n            boolean calibrated=local||alignment instanceof BoardOrderR24;\n            double slope=calibrated?1.:0.;\n            if(!calibrated)","boolean local=alignment instanceof BoardAdaptiveR24;\n            double slope=local?1.:0.;\n            if(!local)");
            body=revert369(body,"else if(alignment instanceof BoardOrderR24)((BoardOrderR24)alignment).reveal(q,y,t);\n            else if(alignment!=null)alignment.learn(q,y);","else if(alignment!=null)alignment.learn(q,y);");
            body=revert369(body,"alignment=BoardOrderR24.OP.equals(law)?new BoardOrderR24():\n                    BoardProcessR24.supports(law)?","alignment=BoardProcessR24.supports(law)?");
            body=revert369(body,"        BoardContestR24.Snapshot contest;\n        BoardOrderR24.Receipt order;","        BoardContestR24.Snapshot contest;");
        }
        if("BoardGrowthR24".equals(name)){
            body=revert369(body,"||BoardOrderR24.OP.equals(law)||BoardProcessR24.supports(law)?32768L:","||BoardProcessR24.supports(law)?32768L:");
            body=revert369(body,"||BoardOrderR24.OP.equals(best.n.op)||BoardProcessR24.supports(best.n.op)?32768L:","||BoardProcessR24.supports(best.n.op)?32768L:");
            body=revert369(body,"||BoardProcessR24.supports(law)||BoardOrderR24.OP.equals(law))){","||BoardProcessR24.supports(law))){");
            body=revert369(body,"BoardOrderR24.OP.equals(law)||BoardProcessR24.supports(law)||BoardAdaptiveR24.supports(law)?98304L:","BoardProcessR24.supports(law)||BoardAdaptiveR24.supports(law)?98304L:");
        }
        if("BoardProgramR24".equals(name)){
            body=revert369(body,"String law=BoardOrderR24.OP.equals(n.op)?\"行列联合次序分配\":\n                BoardProcessR24.supports(n.op)?","String law=BoardProcessR24.supports(n.op)?");
            body=revert369(body,"||BoardProcessR24.supports(n.op)||BoardOrderR24.OP.equals(n.op))return a!=b;","||BoardProcessR24.supports(n.op))return a!=b;");
            body=revert369(body,"||BoardProcessR24.supports(op)||BoardOrderR24.OP.equals(op);}","||BoardProcessR24.supports(op);}");
            body=revert369(body,"if(BoardBlendR24.OP.equals(op))return \"I11\";\n        if(BoardOrderR24.OP.equals(op))return \"I05\";","if(BoardBlendR24.OP.equals(op))return \"I11\";");
            body=revert369(body,"BoardProcessR24.PRODUCT,BoardProcessR24.BRANCH,BoardOrderR24.OP};","BoardProcessR24.PRODUCT,BoardProcessR24.BRANCH};");
        }
        if("BoardProcessNoteR24".equals(name)){
            body=revert369(body,".append(segmented?\" 条\\n筛选段评分 \":\" 条\\n旧版训练及筛选合计评分 \")",".append(\" 条\\n评分 \")");
            body=revert369(body,"            boolean segmented=m.containsKey(\"siteContestScope\");\n            if(segmented)check(\"H_SELECT\".equals(m.get(\"siteContestScope\")));\n            out.append(\"\\n动态选位 · 历史送筛 \")","            out.append(\"\\n动态选位 · 历史送筛 \")");
            body=revert369(body,"            note.put(\"siteContest\",summary);\n            note.put(\"siteContestScope\",\"H_SELECT\");","            note.put(\"siteContest\",summary);");
            body=revert369(body,"        BoardOrderAuditR24.describe(out,m,ordered);\n        if(m.containsKey(\"siteContest\")){","        if(m.containsKey(\"siteContest\")){");
            body=revert369(body,"                check(fit<=10000L*proposals&&fit>=48L*proposals);\n                ordered=n;","                check(fit<=10000L*proposals&&fit>=48L*proposals);");
            body=revert369(body,"        int screened=0,survived=0,ordered=0;","        int screened=0,survived=0;");
            body=revert369(body,"        note.put(\"outcomes\",byLaw);\n        order.publish(note);","        note.put(\"outcomes\",byLaw);");
            body=revert369(body,"                a[0]++;if(pool==result.survivors)a[1]++;\n                if(c.trace!=null&&c.trace.order!=null&&BoardOrderR24.OP.equals(kind(c.spec)))\n                    order.collect(c.trace.order);","                a[0]++;if(pool==result.survivors)a[1]++;");
            body=revert369(body,"        int[] roles=new int[8];\n        var order=new BoardOrderAuditR24();","        int[] roles=new int[8];");
            body=revert369(body,"            if(BoardOrderR24.OP.equals(op)){\n                check(fit<=10000L*proposals&&fit>=48L*proposals);\n                lines.append(\"\\n行列联合分配 · 送筛 \").append(n).append(\" · 通过 \").append(kept);\n                if(proposals>0)lines.append(\"\\n形成本轮提案 \").append(proposals).append(\" 条 · 累计拟合 \").append(fit).append(\" 期次\");\n                continue;\n            }\n            if(!supports(op)){check(proposals==0&&fit==0);continue;}","            if(!supports(op)){check(proposals==0&&fit==0);continue;}");
            body=revert369(body,"if((!supports(op)&&!BoardOrderR24.OP.equals(op))||!m.containsKey(\"assignmentFit\"))continue;","if(!supports(op)||!m.containsKey(\"assignmentFit\"))continue;");
            body=revert369(body,"        if(selected.stream.alignment instanceof BoardOrderR24){\n            var model=(BoardOrderR24)selected.stream.alignment;\n            trial.put(\"assignmentFit\",model.updates);\n            trial.put(\"assignmentBasis\",BoardOrderR24.ABI);\n            trial.put(\"jointCells\",model.learned);\n            return;\n        }\n        if(!(selected.stream.alignment instanceof BoardProcessR24))return;","        if(!(selected.stream.alignment instanceof BoardProcessR24))return;");
        }
        if("PolicySpecR27".equals(name)){
            body=revert369(body,"up.put(\"rule\",BoardOrderR24.member(ast)?\"DELAYED_RANK_MATCHING_GRADIENT_1\":\"ENDPOINT_RIDGE_WITH_SITE_MIXTURE_V1\");","up.put(\"rule\",\"ENDPOINT_RIDGE_WITH_SITE_MIXTURE_V1\");");
            body=revert369(body,"||BoardRoutingR24.member(ast)||BoardOrderR24.member(ast));","||BoardRoutingR24.member(ast));");
            body=revert369(body,"if(BoardRoutingR24.member(ast))m.put(\"positionChoice\",\"PAIRED_ROLE_ROUTING_1\");\n            if(BoardOrderR24.member(ast))m.put(\"jointRanks\",BoardOrderR24.ABI);","if(BoardRoutingR24.member(ast))m.put(\"positionChoice\",\"PAIRED_ROLE_ROUTING_1\");");
        }
        if("PolicyAstR27".equals(name)){
            body=revert369(body,"            case BoardOrderR24.OP:\n            case BoardProcessR24.PRODUCT:case BoardProcessR24.BRANCH:","            case BoardProcessR24.PRODUCT:case BoardProcessR24.BRANCH:");
        }
        if("FormulaDescriptionR24".equals(name)){
            body=revert369(body,"逐期比较换位建议与原选，历史结果支持换位且近期没有转差时才采纳。","位置偏差只有在后续多期仍可复现时才用于选位。");
            body=revert369(body,"联合计算十个号码不重复的分配，揭晓后按整盘误差学习。先核对整盘分配能否优于等可能对照，位置偏差只有在后续多期仍可复现时才用于选位。","联合计算十个号码不重复的分配，揭晓后按整盘误差学习。");
            body=revert369(body,"(BoardOrderR24.OP.equals(BoardPreferenceR24.base(root))?\n                        \"比较号码在本位的次序、各位置对同一号码的竞争，以及四个时间尺度间的变化。联合计算十个号码不重复的分配，揭晓后按整盘误差学习。\":\"\")+\n                BoardProcessR24.detail(BoardPreferenceR24.base(root))+","BoardProcessR24.detail(BoardPreferenceR24.base(root))+");
        }
        if("EvolutionLoopR27".equals(name)){
            body=revert369(body,"null;\n                    if(\"I05\".equals(id))field=IdeaI05PermutationConsistencyR27.jointSlot(i,ordinary,generation);","\"I05\".equals(id)?BoardProgramR24.COMPATIBLE:null;");
        }
        return body.getBytes(UTF_8);
    }
    @Test public void assignmentCalibrationAndJournalRemainPinned() throws Exception {
        Path root=R27TestSupport.root().toPath().resolve(ROOT+"strategyv2");
        String[][] reviewed={
                {"ReplayEvaluatorR27","5b83ef8ab077de225f1fae8d1f96996c2e17a4e6ab7ce6f3ef5b9a0f7afe9545"},
                {"BoardFieldR24","a08dbbe5a85b5f8a60b0e60cb878c7b471cb5af59fe9d92707d85b0c9a2aa957"},
                {"BoardGrowthR24","fdb9a236d983748d6712a23af48ebca5a423737f193c97a7ab11b00bfd4f64b5"},
                {"BoardProgramR24","88f5701bb0bde4fa50b17dd724e31f3362458894737c515d9ac68472eb8a285c"},
                {"BoardProcessNoteR24","1b373eeff92a9f888e47c830d11415905207064b29487d81c39064baffd08e1f"},
                {"PolicySpecR27","ec653ab3181165381a2d092a67c57aa1218c508470ba329c103b5215a5ba22b1"},
                {"PolicyAstR27","a65a230aef094d4e40a6f02338bf62092ae8d013c4d3aeb458869b4225920695"},
                {"FormulaDescriptionR24","c47aa58aab2f79af48b457438406d4afdc3cb7a1a1006d075587b9c94201a0b6"},
                {"EvolutionLoopR27","b1bcc2d98d3d7c11ee2741ebcb1331b42e000e9d48da82bb1bc9e8190c116522"},
                {"EvolutionEvaluationR24","081dce0987abd056b95eb349a7aae149d87cd3c9ff65e3fd7b5aa77dcc2a842e"},
                {"IdeaI05PermutationConsistencyR27","13e30895842338db7a91fa9ccc58f42bf48e8b8f81a131f7a03f5407d8f54425"},
                {"BoardOrderR24","fb8d2e05cb21756c055a0d88e12cf8a374f520572ba3cfd1bae432bac08436da"},
                {"BoardOrderAuditR24","f7511d76c1b16283618e0c092566a8156bb8e245e087fd3615b0f0583209cf69"},
                {"BoardCalibrationR24","02f7e937bad1ffe573859c2eb4004d139d9fe0a80051cba4129a2c92006be11f"},
                {"BoardCorrectionR24","5562dd4ed13117e8f4dcc07f57393542ac04219f039a52e9447edca41c8916f8"}
        };
        for(String[] x:reviewed){
            byte[] source=ReviewedDelta35Test.from414("strategyv2/"+x[0],Files.readAllBytes(root.resolve(x[0]+".java")));
            source=before414(x[0],source);
            source=before413(x[0],source);
            source=before412(x[0],source);
            source=before411(x[0],source);
            source=before410(x[0],source);
            source=before409(x[0],source);
            source=before408(x[0],source);
            source=before407(x[0],source);
            source=before406(x[0],source);
            source=before405(x[0],source);
            source=before404(x[0],source);
            source=before403(x[0],source);
            source=before402(x[0],source);
            source=before401(x[0],source);
            source=before400(x[0],source);
            source=before399(x[0],source);
            source=before398(x[0],source);
            source=before397(x[0],source);
            source=before396(x[0],source);
            source=before395(x[0],source);
            source=before394(x[0],source);
            source=before393(x[0],source);
            source=before392(x[0],source);
            source=before391(x[0],source);
            source=before390(x[0],source);
            source=before389(x[0],source);
            source=before388(x[0],source);
            source=before387(x[0],source);
            source=before386(x[0],source);
            source=before385(x[0],source);
            source=before384(x[0],source);
            source=before383(x[0],source);
            source=before382(x[0],source);
            source=before381(x[0],source);
            source=before380(x[0],source);
            source=before379(x[0],source);
            source=before378(x[0],source);
            source=before377(x[0],source);
            source=before376(x[0],source);
            source=before375(x[0],source);
            assertEquals(x[0],x[1],StatsR27.sha256(source));
            source[source.length/2]^=1;
            assertNotEquals(x[1],StatsR27.sha256(source));
        }
    }

    private static byte[] before375(String name,byte[] src){
        String body=new String(src,UTF_8);
        if("BoardBlendR24".equals(name)){
            body=revert369(body,"a=new Stream(arm(n,0),d,input);b=new Stream(arm(n,1),d,input);","a=new Stream(arm(n,0),d);b=new Stream(arm(n,1),d);");
            body=revert369(body,"BoardBlendR24(Node n,ReplayDatasetR27 d){this(n,d,null);}\n    BoardBlendR24(Node n,ReplayDatasetR27 d,FeatureCacheR27 input){","BoardBlendR24(Node n,ReplayDatasetR27 d){");
            body=revert369(body,"leaf(BoardPreferenceR24.provider(code),a,b)","leaf(OPS[code],a,b)");
            body=revert369(body,"if(!BoardPreferenceR24.registered(code)||gene<0","if(code<0||code>=OPS.length||gene<0");
        }
        if("BoardFieldR24".equals(name)){
            body=revert369(body,"physical,receipts,p,rank,q.masks,shown,version);","physical,receipts,p,rank,q.masks,shown);");
            body=revert369(body,"            this(t,o,chosen,count,p,rank,k,a,-1);\n        }\n        Frame(int t,long o,int chosen,int count,double[] p,double[] rank,int[] k,double[] a,long session){\n            index=t;ordinal=o;selected=chosen;settled=count;modelVersion=session;","            index=t;ordinal=o;selected=chosen;settled=count;");
            body=revert369(body,"        final long ordinal;\n        final long modelVersion;","        final long ordinal;");
            body=revert369(body,"                // Releasing delayed publications can train many complete\n                // boards in one origin. Yield before removing the next.\n                if(wait.size()>1)CooperativeContinuationR26.poll();\n                Ticket q=wait.remove();","                Ticket q=wait.remove();");
            body=revert369(body,"var stream=new Stream(node,f.data,f);\n            Tape result=stream.run(labels,end,out,frozen);\n            if(!stream.current())throw new ModelSurfaceProviderR30.Blocked(\"PUBLICATION_CHANGED_DURING_BOARD\");\n            return result;","return new Stream(node,f.data).run(labels,end,out,frozen);");
            body=revert369(body,"if(BoardAssignmentR24.covers(n)&&!BoardBlendR24.blend(n))","if(BoardOrderR24.member(n)&&!BoardBlendR24.blend(n))");
            body=revert369(body,"            return receipts>=24&&(node.modelPositions==0||q.masks[0]!=0)?q:null;","            return receipts>=24?q:null;");
            body=revert369(body,"        int next,chosen=-1,consumed;\n        boolean current(){\n            return node.modelPositions==0||input!=null&&input.data==d&&input.modelSourceVersion()==version;\n        }","        int next,chosen=-1,consumed;");
            body=revert369(body,"        int forecast(Ticket q){\n            if(alignment instanceof BoardNeuralR24){\n                if(!current()||!((BoardNeuralR24)alignment).load(input,q.issued)||!current()){\n                    // The geometry may learn the arriving permutation. A\n                    // missing publication has no neural sample or action.\n                    Arrays.fill(p,Double.NaN);Arrays.fill(rank,Double.NaN);\n                    return -1;\n                }\n            }","        int forecast(Ticket q){");
            body=revert369(body,"if(ordered)((BoardAssignmentR24)alignment).choice","if(ordered)((BoardOrderR24)alignment).choice");
            body=revert369(body,"boolean ordered=alignment instanceof BoardAssignmentR24;","boolean ordered=alignment instanceof BoardOrderR24;");
            body=revert369(body,"alignment instanceof BoardAssignmentR24)((BoardAssignmentR24)alignment).reveal","alignment instanceof BoardOrderR24)((BoardOrderR24)alignment).reveal");
            body=revert369(body,"alignment=BoardNeuralR24.OP.equals(law)?new BoardNeuralR24():\n                    BoardOrderR24.OP.equals(law)?","alignment=BoardOrderR24.OP.equals(law)?");
            body=revert369(body,"new BoardBlendR24(node,d,input);","new BoardBlendR24(node,d);");
            body=revert369(body,"        final FeatureCacheR27 input;\n        final long version;\n        Stream(PolicyAstR27.Node n,ReplayDatasetR27 data){this(n,data,null);}\n        Stream(PolicyAstR27.Node n,ReplayDatasetR27 data,FeatureCacheR27 frame){\n            input=n.modelPositions==0?null:frame;\n            if(input!=null&&input.data!=data)throw new IllegalArgumentException(\"NEURAL_FIELD_HISTORY\");\n            version=input==null?-1:input.modelSourceVersion();\n            node=n;","        Stream(PolicyAstR27.Node n,ReplayDatasetR27 data){\n            node=n;");
            body=revert369(body,"        BoardOrderR24.Receipt order;\n        BoardNeuralR24.Evidence neural;","        BoardOrderR24.Receipt order;");
        }
        if("BoardGrowthR24".equals(name)){
            body=revert369(body,"                if((t&3)==0)CooperativeContinuationR26.poll();","                if((t&15)==0)CooperativeContinuationR26.poll();");
            body=revert369(body,"                if((t&1)==0)CooperativeContinuationR26.poll();","                if((t&7)==0)CooperativeContinuationR26.poll();");
            body=revert369(body,"||BoardAssignmentR24.kind(law)||BoardProcessR24.supports(law)?32768L","||BoardOrderR24.OP.equals(law)||BoardProcessR24.supports(law)?32768L");
            body=revert369(body,"BoardAssignmentR24.kind(best.n.op)","BoardOrderR24.OP.equals(best.n.op)");
            body=revert369(body,"||BoardAssignmentR24.kind(law))){","||BoardOrderR24.OP.equals(law))){");
            body=revert369(body,"BoardAssignmentR24.kind(law)||BoardProcessR24.supports(law)||BoardAdaptiveR24.supports(law)?98304L","BoardOrderR24.OP.equals(law)||BoardProcessR24.supports(law)||BoardAdaptiveR24.supports(law)?98304L");
            body=revert369(body,"new BoardFieldR24.Stream(program,c.data,c.cache);","new BoardFieldR24.Stream(program,c.data);");
            body=revert369(body,"list.add(new Proposal(n,c.data,c.cache));","list.add(new Proposal(n,c.data));");
            body=revert369(body,"                stream.forecast(ticket);\n                if(n.modelPositions!=0&&ticket.masks[0]==0){\n                    if(part<0)for(int h=0;h<stream.bank.length;h++)\n                        stream.bank[h].add(ticket,labels,0,false,false,h*K*K);\n                    return;\n                }","                stream.forecast(ticket);");
            body=revert369(body,"        Proposal(Node law,ReplayDatasetR27 d){this(law,d,null);}\n        Proposal(Node law,ReplayDatasetR27 d,FeatureCacheR27 cache){n=law;stream=new BoardFieldR24.Stream(n,d,cache);}","        Proposal(Node law,ReplayDatasetR27 d){n=law;stream=new BoardFieldR24.Stream(n,d);}");
        }
        if("BoardOrderR24".equals(name)){
            body=revert369(body,"        accept(q,a,y,t);","        if(a==null||a.issued!=q.issued||t<=q.issued||t<through)\n            throw new IllegalStateException(\"ORDER_RECEIPT\");\n        through=t;\n        calibration.reveal(q,a.calibration,y,t);\n        choice.settle(q,y,t);");
            body=revert369(body,"    @Override void reveal(Ticket q,int[] y,int t){","    @Override void learn(Ticket q,int[] y){reveal(q,y,q.issued+1);}\n    void reveal(Ticket q,int[] y,int t){");
            body=revert369(body,"        project(a,p);","        double normal=z.solve(potential,p);\n        System.arraycopy(p,0,a.forecast,0,CELL);\n        calibration.project(q.issued,a.calibration,normal,potential,p);\n        calibration.propose(a.calibration);");
            body=revert369(body,"    BoardOrderR24(){","    int updates,learned,through=-1;\n    BoardOrderR24(){");
            body=revert369(body,"    // Each level has a separate ageing clock. Changes between two","    final Partition z=new Partition();\n    final BoardCalibrationR24 calibration=new BoardCalibrationR24();\n    final BoardCorrectionR24 choice=new BoardCorrectionR24();\n    final double[] potential=new double[CELL];\n    // Each level has a separate ageing clock. Changes between two");
            body=revert369(body,"extends BoardAssignmentR24","extends BoardAlignmentR24");
        }
        if("BoardOriginalR24".equals(name)){
            body=revert369(body,"            if(BoardNeuralR24.member(spec.ast)&&!BoardPublicationR24.complete(db,policy,target,f.freeze,f.deadline))\n                return false;\n            var a=new LinkedHashMap<String,Object>();","            var a=new LinkedHashMap<String,Object>();");
        }
        if("BoardPairR24".equals(name)){
            body=revert369(body,"&&stream.d==c.data&&stream.current()&&\n                (stream.input==null||stream.input==c.cache)&&!lease.isClosed();","&&stream.d==c.data&&!lease.isClosed();");
            body=revert369(body,"new BoardFieldR24.Stream(r.parent.ast,c.data,c.cache);","new BoardFieldR24.Stream(r.parent.ast,c.data);");
        }
        if("BoardPreferenceR24".equals(name)){
            body=revert369(body,"return provider(law(node.ints[2]));","return OPS[law(node.ints[2])];");
            body=revert369(body,"        if(BoardNeuralR24.OP.equals(op))return BoardNeuralR24.CODE;\n        for(int i=0;i<OPS.length;i++)","        for(int i=0;i<OPS.length;i++)");
            body=revert369(body,"gene>=0&&registered(law(gene))","gene>=0&&law(gene)<OPS.length");
            body=revert369(body,"if(!registered(law)||left<0","if(law<0||law>=OPS.length||left<0");
            body=revert369(body,"    static boolean registered(int law){\n        return law>=0&&(law<OPS.length||law==BoardNeuralR24.CODE);\n    }\n    static String provider(int law){\n        return law==BoardNeuralR24.CODE?BoardNeuralR24.OP:OPS[law];\n    }\n    static int code(int law,","    static int code(int law,");
        }
        if("BoardProcessNoteR24".equals(name)){
            body=revert369(body,"ordered+=n;\n                lines.append(BoardNeuralR24.OP.equals(op)?\"\\nAtomNet 十位联选 · 送筛 \":\"\\n行列联合分配 · 送筛 \")","ordered=n;\n                lines.append(\"\\n行列联合分配 · 送筛 \")");
            body=revert369(body,"if(BoardAssignmentR24.kind(op)){","if(BoardOrderR24.OP.equals(op)){");
            body=revert369(body,"check(BoardBlendR24.OP.equals(op)||BoardNeuralR24.OP.equals(op)||Arrays.asList","check(BoardBlendR24.OP.equals(op)||Arrays.asList");
            body=revert369(body,"BoardProgramR24.OPS.length+2","BoardProgramR24.OPS.length+1");
            body=revert369(body,"!supports(op)&&!BoardAssignmentR24.kind(op)","!supports(op)&&!BoardOrderR24.OP.equals(op)");
            body=revert369(body,"BoardAssignmentR24.kind(kind(c.spec))","BoardOrderR24.OP.equals(kind(c.spec))");
            body=revert369(body,"trial.put(\"assignmentBasis\",model instanceof BoardNeuralR24?BoardNeuralR24.ABI:BoardOrderR24.ABI);","trial.put(\"assignmentBasis\",BoardOrderR24.ABI);");
            body=revert369(body,"(BoardAssignmentR24)selected.stream.alignment","(BoardOrderR24)selected.stream.alignment");
            body=revert369(body,"selected.stream.alignment instanceof BoardAssignmentR24","selected.stream.alignment instanceof BoardOrderR24");
        }
        if("BoardProgramR24".equals(name)){
            body=revert369(body,"String law=BoardNeuralR24.OP.equals(n.op)?\"神经网络与跨期路径联合分配\":\n                BoardOrderR24.OP.equals(n.op)?","String law=BoardOrderR24.OP.equals(n.op)?");
            body=revert369(body,"||BoardAssignmentR24.kind(op);","||BoardOrderR24.OP.equals(op);");
            body=revert369(body,"if(BoardOrderR24.OP.equals(op))return \"I05\";\n        if(BoardNeuralR24.OP.equals(op))return \"I08\";","if(BoardOrderR24.OP.equals(op))return \"I05\";");
        }
        if("EvolutionEvaluationR24".equals(name)){
            body=revert369(body,"v.trace.order==null||BoardAssignmentR24.covers(spec.ast)","v.trace.order==null||BoardOrderR24.member(spec.ast)");
        }
        if("EvolutionLoopR27".equals(name)){
            body=revert369(body,"while (births.size() < total) {\n            birthBoundaryR24(\"R24_BIRTH_FILL\");\n            IdeaFamilyR27 filler","while (births.size() < total) { IdeaFamilyR27 filler");
            body=revert369(body,"    // Hold all generator state on this continuation. A pause here neither\n    // replays the last proposal nor advances the durable generation cursor.\n    private static void birthBoundaryR24(String phase){\n        CooperativeContinuationR26.phase(phase);\n        CooperativeContinuationR26.poll();\n    }\n    void stepBirth() {","    void stepBirth() {");
            body=revert369(body,"        birthBoundaryR24(\"R24_BIRTH_BIND\");\n        ic.couplings.bind(births);ic.board.bind(births);","        ic.couplings.bind(births);ic.board.bind(births);");
            body=revert369(body,"        for (int i = 0; i < ex; i++) {\n            birthBoundaryR24(\"R24_BIRTH_EXPERT\");","        for (int i = 0; i < ex; i++) {");
            body=revert369(body,"        for (int i = fusionAttempt == null ? 0 : 1; i < fu; i++) {\n            birthBoundaryR24(\"R24_BIRTH_FUSION\");","        for (int i = fusionAttempt == null ? 0 : 1; i < fu; i++) {");
            body=revert369(body,"            for (int i = crossAttempt == null ? 0 : 1; i < cx; i++) {\n                birthBoundaryR24(\"R24_BIRTH_CROSS\");","            for (int i = crossAttempt == null ? 0 : 1; i < cx; i++) {");
            body=revert369(body,"            for (int i = 0; i < mut; i++) {\n                birthBoundaryR24(\"R24_BIRTH_MUTATION\");","            for (int i = 0; i < mut; i++) {");
            body=revert369(body,"        birthBoundaryR24(\"R24_BIRTH_PERMUTATION\");\n        List<PolicySpecR27> additional = permutation.reserve(ctx,generation,rest,lawPeers);","        List<PolicySpecR27> additional = permutation.reserve(ctx,generation,rest,lawPeers);");
            body=revert369(body,"        birthBoundaryR24(\"R24_BIRTH_INDUCTION\");\n        List<PolicySpecR27> learned=induction.reserve(ctx,generation,rest,gateMaxDepth,creation,cfg.creationPressure);","        List<PolicySpecR27> learned=induction.reserve(ctx,generation,rest,gateMaxDepth,creation,cfg.creationPressure);");
            body=revert369(body,"        birthBoundaryR24(\"R24_BIRTH_ALLOCATION\");\n        int familyBirths = births.size();","        int familyBirths = births.size();");
            body=revert369(body,"            for(int i=0;i<n;i++){\n                birthBoundaryR24(\"R24_BIRTH_GENERATOR\");","            for(int i=0;i<n;i++){");
            body=revert369(body,"        birthBoundaryR24(\"R24_BIRTH_PREPARATION\");\n        plans.prepare(ic,rng.state);","        plans.prepare(ic,rng.state);");
        }
        if("FormulaDescriptionR24".equals(name)){
            body=revert369(body,"(BoardNeuralR24.member(root)?\"同时读取同一期、同一版本的十行模型概率。结合四个时间尺度的迁移矩阵，计算一组号码不重复的联合分配。缺少任一行时暂停本期预测。\":\"\")+\n                (BoardOrderR24.OP.equals(BoardPreferenceR24.base(root))?","(BoardOrderR24.OP.equals(BoardPreferenceR24.base(root))?");
        }
        if("PolicyAstR27".equals(name)){
            body=revert369(body,"case BoardOrderR24.OP:case BoardNeuralR24.OP:","case BoardOrderR24.OP:");
            body=revert369(body,"int mask=BoardNeuralR24.encoded(op,this.ints)?BoardNeuralR24.ALL:op.equals(\"model_surface\")","int mask=op.equals(\"model_surface\")");
            body=revert369(body,"        LEAVES.put(BoardNeuralR24.OP,new Object[]{2,Type.PROB});\n        LEAVES.put(BoardPreferenceR24.OP","        LEAVES.put(BoardPreferenceR24.OP");
        }
        if("PolicySpecR27".equals(name)){
            body=revert369(body,"up.put(\"rule\",BoardNeuralR24.member(ast)?\"DELAYED_NEURAL_ASSIGNMENT_PATH_1\":BoardOrderR24.member(ast)?","up.put(\"rule\",BoardOrderR24.member(ast)?");
            body=revert369(body,"||BoardAssignmentR24.covers(ast));","||BoardOrderR24.member(ast));");
            body=revert369(body,"if(BoardNeuralR24.member(ast))m.put(\"jointAtomNet\",BoardNeuralR24.ABI);\n            if(BoardOrderR24.member(ast))m.put","if(BoardOrderR24.member(ast))m.put");
        }
        if("PreferenceDiscoveryR24".equals(name)){
            body=revert369(body,"new BoardFieldR24.Stream(original,d,c.cache);","new BoardFieldR24.Stream(original,d);");
        }
        return body.getBytes(UTF_8);
    }
    @Test public void neuralInputsAndJointDecisionProgressRemainPinned() throws Exception {
        Path root=R27TestSupport.root().toPath().resolve(ROOT+"strategyv2");
        String[][] reviewed={
                {"BoardArchiveR24","99b467bd3727113bbf54e5c4615e3d2d86553aad4b0095f98657da70da4d0481"},
                {"BoardAssignmentR24","f2dc598a951994d05f1fcdb4473c740f4507adc7c4b19af21102609be9866e12"},
                {"BoardBlendR24","41ba68db405bddb75bae86c11410ab31835750719256469833a7bb4157e9bfda"},
                {"BoardFieldR24","f2e058ff630c5933a853943b7dbcb9d18b384dde9d9a47aab2e4155795974b2b"},
                {"BoardGrowthR24","101fa5d5b7c2b1dff476aefac8fa36ecb97e5e25b0c7c04a13f40259a2f16cef"},
                {"BoardNeuralR24","1ece2b5e5bcbf9cd5f2f285c54479385555e3726b9f2d40a3c9ad402a4ac998e"},
                {"BoardOrderR24","333231f307eb64a1f9382a9ac6fb5af1c597f6186fe0457fbb009b939392b155"},
                {"BoardOriginalR24","5b5a9e4a27ed126a7aee2d6c50731cafcb4393d2ec68a21ddb7ebb3f41cefde3"},
                {"BoardPairR24","eba225a6b646398495800f4dbd548ceb6479dc7ecd52a7e1870bbfd385ad5fe8"},
                {"BoardPreferenceR24","a6b305544b9a6dc7e76d092debbc8508b9aac8a51845a05147c01d469abd62c5"},
                {"BoardProcessNoteR24","6d24ddc07d6f9f0ff171b6cf7432935dd7c2f7b1a23fa344bda8fa29e8609ed4"},
                {"BoardProgramR24","0c84462e713d36d1c01d3b4bfb0420072c20ecfd533fa2e3dd6fc105373c5727"},
                {"BoardPublicationR24","6eb719ae3ec7e60c7f477cf4d57eff12bbdefc6728fd39f02920e6a937f65b86"},
                {"CircuitPolicyR24","e268eb2d7f2a306fd6d8fd01900985ce77cd6d4218f15995ba4b4cf3c57384fa"},
                {"EvolutionEvaluationR24","d21682b8bf56319e59f6e935cc40382a6b8a855b4ae138e227b0d9fa8eb73bb5"},
                {"EvolutionLoopR27","c152fc7d2990c572105fb7d93857c96da3bcd7dc03ef293d579cb50abeafcc60"},
                {"FeatureCacheR27","177aa0e04761a2d74d503c322c0332c57ff6cff296202ed916f8e7589b620245"},
                {"FormulaDescriptionR24","b3e8bd56fc8a4259561a408649e5de763b476da5d72c9ddcf0a1b91a7aae15e6"},
                {"IdeaI08NeuralRepresentationR27","1f385c3c2bd7a0770678a7040ccdd733c3ae69a90c4134f76a22a73f366ad662"},
                {"LiveShadowsR27","f7fc4b39590875a9a0c81f303fa9119e923af7716f4a0b100ab58f6758076a90"},
                {"MatrixPolicyR24","c1659df2256b2b4ee0533ee9f04fdd7c0ba4d6cc42d479deca0f3075bc1114f0"},
                {"MatrixWarmR24","48ca218466e26e5e77dfead39c8d5156b322aa2adc7a333aea3a54a2ac478191"},
                {"ModelSurfaceProviderR30","c18f5824b9afc4e3e6d328e3cd0a7cd6d651d18d1c5dc67acab3320c1ccda348"},
                {"ModelSurfaceStoreR30","d7c9ad8fcd03dfbdc45fea0010e5b0ba75a7a7cabca7601a4dd6a7b847e6f043"},
                {"NeuralReadR24","82154159ddc4b962587f0dbd3bd1a15d25945d5875bfab0bdabb3151e9f5022a"},
                {"PolicyAstR27","d2d68aab3d0314d888dd0510e0e9b2f964c13e96184421d684caa074505c658c"},
                {"PolicySpecR27","55d0c51a1be446c035eb0c5873783ec079fe2c76aab5a9280404788a2b933c26"},
                {"PreferenceDiscoveryR24","603a092ad9e0e41328b7ecd48a13fda8548d114242a6f401878d25a08eafa2f5"},
                {"TrajectoryTreeR24","c06887104c6290007d8cc94476c4957be6d69981521e56143b4047e97e6200c9"}
        };
        for(String[] x:reviewed){
            byte[] source=ReviewedDelta35Test.from414("strategyv2/"+x[0],Files.readAllBytes(root.resolve(x[0]+".java")));
            source=before414(x[0],source);
            source=before413(x[0],source);
            source=before412(x[0],source);
            source=before411(x[0],source);
            source=before410(x[0],source);
            source=before409(x[0],source);
            source=before408(x[0],source);
            source=before407(x[0],source);
            source=before406(x[0],source);
            source=before405(x[0],source);
            source=before404(x[0],source);
            source=before403(x[0],source);
            source=before402(x[0],source);
            source=before401(x[0],source);
            source=before400(x[0],source);
            source=before399(x[0],source);
            source=before398(x[0],source);
            source=before397(x[0],source);
            source=before396(x[0],source);
            source=before395(x[0],source);
            source=before394(x[0],source);
            source=before393(x[0],source);
            source=before392(x[0],source);
            source=before391(x[0],source);
            source=before390(x[0],source);
            source=before389(x[0],source);
            source=before388(x[0],source);
            source=before387(x[0],source);
            source=before386(x[0],source);
            source=before385(x[0],source);
            source=before384(x[0],source);
            source=before383(x[0],source);
            source=before382(x[0],source);
            source=before381(x[0],source);
            source=before380(x[0],source);
            source=before379(x[0],source);
            source=before378(x[0],source);
            source=before377(x[0],source);
            source=before376(x[0],source);
            assertEquals(x[0],x[1],StatsR27.sha256(source));
            source[source.length/2]^=1;
            assertNotEquals(x[1],StatsR27.sha256(source));
        }
    }

    private static byte[] before376(String name,byte[] src){
        String body=new String(src,UTF_8);
        if("BoardActionStudyR24".equals(name)){
            body=revert369(body,"        try(var bytes=reservation.lease;var panel=new ReplayEvaluatorR27.RulePassR24(c,p,1.,true)){\n            var tape=panel.fieldRows();var baseline=panel.apply(p);\n            var fit=new Fit(rank,BoardContrastR24.member(p.ast));\n            trial.put(\"rankEligible\",rank);\n            for(int t=start;t<first;t++){\n","        try(var bytes=reservation.lease;var panel=new ReplayEvaluatorR27.RulePassR24(c,p,1.,true)){\n            var tape=panel.fieldRows();var baseline=panel.apply(p);var fit=new Fit();\n            for(int t=start;t<first;t++){\n");
            body=revert369(body,"                p.meta==null||p.meta.generation>=g.generation||g.stats.containsKey(KEY))return null;\n        long base=CreationBudgetR31.costUnits(p,n);\n        long estimate=base+(BoardOpportunityR24.COST+4096L)*n;\n        boolean rank=g.budget.quoteR24(estimate,estimate,false);\n        long units=rank?estimate:base+(COST+4096L)*n;\n        if(!g.budget.quoteR24(units,units,false)||!g.budget.reserveComparisonR24(\"I13\",units))return null;\n","                p.meta==null||p.meta.generation>=g.generation||g.stats.containsKey(KEY))return null;\n        long units=CreationBudgetR31.costUnits(p,n)+(COST+4096L)*n;\n        if(!g.budget.quoteR24(units,units,false)||!g.budget.reserveComparisonR24(\"I13\",units))return null;\n");
            body=revert369(body,"                    if(table.law==CONTEXT)table.observe(state,h-.30,1./K);\n                    // Only the selected position can supply the objective for\n                    // an action-ranking child. The other nine determine context.\n                    if(table.law==BoardOpportunityR24.KIND&&i==chosen)table.observe(state,h-.30,1.);\n                    if(table.law==CONTRAST&&i==chosen)table.observe(state,h-(double)total/K,1.);\n","                    if(table.law==CONTEXT)table.observe(state,h-.30,1./K);\n                    if(table.law==CONTRAST&&i==chosen)table.observe(state,h-(double)total/K,1.);\n");
            body=revert369(body,"        int count;\n        Fit(){this(false,false);}\n        Fit(boolean allowRank,boolean focus){\n            if(allowRank)for(int a=0;a<BoardRowsR24.N;a++)for(int b=a+1;b<BoardRowsR24.N;b++)\n                terms.add(new Table(BoardOpportunityR24.KIND,a,b));\n            if(allowRank&&focus)return;\n            for(int law=CONTEXT;law<=CHANGE;law++)\n","        int count;\n        Fit(){\n            for(int law=CONTEXT;law<=CHANGE;law++)\n");
        }
        if("BoardAssignmentR24".equals(name)){
            body=revert369(body,"    static boolean covers(PolicyAstR27.Node n){\n        return BoardOrderR24.member(n)||BoardNeuralR24.member(n)||BoardContrastR24.member(n);\n    }\n    static boolean kind(String name){\n        return BoardOrderR24.OP.equals(name)||BoardNeuralR24.OP.equals(name)||BoardContrastR24.OP.equals(name);\n    }\n","    static boolean covers(PolicyAstR27.Node n){\n        return BoardOrderR24.member(n)||BoardNeuralR24.member(n);\n    }\n    static boolean kind(String name){\n        return BoardOrderR24.OP.equals(name)||BoardNeuralR24.OP.equals(name);\n    }\n");
        }
        if("BoardFieldR24".equals(name)){
            body=revert369(body,"            if(capture){\n                double[] shown=alignment instanceof BoardContrastR24?((BoardContrastR24)alignment).weight:\n                        alignment instanceof BoardProcessR24?((BoardProcessR24)alignment).shares(alpha):alpha;\n                tape.last=new Frame(t,d.ordinals[t],physical,receipts,p,rank,q.masks,shown,version);\n","            if(capture){\n                double[] shown=alignment instanceof BoardProcessR24?((BoardProcessR24)alignment).shares(alpha):alpha;\n                tape.last=new Frame(t,d.ordinals[t],physical,receipts,p,rank,q.masks,shown,version);\n");
            body=revert369(body,"            if(!collect||d.causal.placeholder(t)||!d.legacyIdentityR31&&!d.recordedDrawKnownByR341(t,Long.MAX_VALUE)){\n                if(q.contrast!=null)q.contrast.issued=-1;\n                reusable.addLast(q);\n","            if(!collect||d.causal.placeholder(t)||!d.legacyIdentityR31&&!d.recordedDrawKnownByR341(t,Long.MAX_VALUE)){\n                reusable.addLast(q);\n");
            body=revert369(body,"            Arrays.fill(alpha,1./bank.length);\n            for(Ticket q:wait)if(q.contrast!=null)q.contrast.issued=-1;\n            reusable.addAll(wait);wait.clear();\n","            Arrays.fill(alpha,1./bank.length);\n            reusable.addAll(wait);wait.clear();\n");
            body=revert369(body,"            String law=BoardPreferenceR24.base(node);\n            alignment=BoardContrastR24.OP.equals(law)?new BoardContrastR24():\n                    BoardNeuralR24.OP.equals(law)?new BoardNeuralR24():\n                    BoardOrderR24.OP.equals(law)?new BoardOrderR24():\n","            String law=BoardPreferenceR24.base(node);\n            alignment=BoardNeuralR24.OP.equals(law)?new BoardNeuralR24():\n                    BoardOrderR24.OP.equals(law)?new BoardOrderR24():\n");
            body=revert369(body,"        BoardNeuralR24.Evidence neural;\n        BoardContrastR24.Stamp contrast;\n    }\n","        BoardNeuralR24.Evidence neural;\n    }\n");
        }
        if("BoardGrowthR24".equals(name)){
            body=revert369(body,"                    count[part]++;\n                    // This is sealed validation inside H_TRAIN. Discard\n                    // the prediction after scoring it, without a fit or\n                    // a second charge when the same scratch cell is reused.\n                    if(ticket.contrast!=null)ticket.contrast.issued=-1;\n                }\n","                    count[part]++;\n                }\n");
        }
        if("BoardPreferenceR24".equals(name)){
            body=revert369(body,"    static int index(String op){\n        if(BoardContrastR24.OP.equals(op))return BoardContrastR24.CODE;\n        if(BoardNeuralR24.OP.equals(op))return BoardNeuralR24.CODE;\n","    static int index(String op){\n        if(BoardNeuralR24.OP.equals(op))return BoardNeuralR24.CODE;\n");
            body=revert369(body,"    static boolean registered(int law){\n        return law>=0&&(law<OPS.length||law==BoardNeuralR24.CODE||law==BoardContrastR24.CODE);\n    }\n    static String provider(int law){\n        if(law==BoardContrastR24.CODE)return BoardContrastR24.OP;\n        return law==BoardNeuralR24.CODE?BoardNeuralR24.OP:OPS[law];\n","    static boolean registered(int law){\n        return law>=0&&(law<OPS.length||law==BoardNeuralR24.CODE);\n    }\n    static String provider(int law){\n        return law==BoardNeuralR24.CODE?BoardNeuralR24.OP:OPS[law];\n");
        }
        if("BoardProcessNoteR24".equals(name)){
            body=revert369(body,"                ordered+=n;\n                lines.append(BoardContrastR24.OP.equals(op)?\"\\n四尺度竞争网络 · 送筛 \":\n                        BoardNeuralR24.OP.equals(op)?\"\\nAtomNet 十位联选 · 送筛 \":\"\\n行列联合分配 · 送筛 \").append(n).append(\" · 通过 \").append(kept);\n                if(proposals>0)lines.append(\"\\n形成本轮提案 \").append(proposals).append(\" 条 · 累计拟合 \").append(fit).append(\" 期次\");\n","                ordered+=n;\n                lines.append(BoardNeuralR24.OP.equals(op)?\"\\nAtomNet 十位联选 · 送筛 \":\"\\n行列联合分配 · 送筛 \").append(n).append(\" · 通过 \").append(kept);\n                if(proposals>0)lines.append(\"\\n形成本轮提案 \").append(proposals).append(\" 条 · 累计拟合 \").append(fit).append(\" 期次\");\n");
            body=revert369(body,"        StringBuilder lines=new StringBuilder();\n        check(methods.size()<=BoardProgramR24.OPS.length+3);\n        for(var entry:methods.entrySet()){\n            String op=entry.getKey();\n            check(BoardBlendR24.OP.equals(op)||BoardNeuralR24.OP.equals(op)||BoardContrastR24.OP.equals(op)||Arrays.asList(BoardProgramR24.OPS).contains(op));\n            var a=list(entry.getValue(),7);check(a.size()==7);\n","        StringBuilder lines=new StringBuilder();\n        check(methods.size()<=BoardProgramR24.OPS.length+2);\n        for(var entry:methods.entrySet()){\n            String op=entry.getKey();\n            check(BoardBlendR24.OP.equals(op)||BoardNeuralR24.OP.equals(op)||Arrays.asList(BoardProgramR24.OPS).contains(op));\n            var a=list(entry.getValue(),7);check(a.size()==7);\n");
            body=revert369(body,"            trial.put(\"assignmentFit\",model.updates);\n            trial.put(\"assignmentBasis\",model instanceof BoardContrastR24?BoardContrastR24.ABI:\n                    model instanceof BoardNeuralR24?BoardNeuralR24.ABI:BoardOrderR24.ABI);\n            trial.put(\"jointCells\",model.learned);\n","            trial.put(\"assignmentFit\",model.updates);\n            trial.put(\"assignmentBasis\",model instanceof BoardNeuralR24?BoardNeuralR24.ABI:BoardOrderR24.ABI);\n            trial.put(\"jointCells\",model.learned);\n");
        }
        if("BoardProgramR24".equals(name)){
            body=revert369(body,"            return explain(underlying(n))+\" · 配对选位 \"+BoardPreferenceR24.formula(n.ints[2]);\n        String law=BoardContrastR24.OP.equals(n.op)?\"四尺度矩形竞争网络\":\n                BoardNeuralR24.OP.equals(n.op)?\"神经网络与跨期路径联合分配\":\n                BoardOrderR24.OP.equals(n.op)?\"行列联合次序分配\":\n","            return explain(underlying(n))+\" · 配对选位 \"+BoardPreferenceR24.formula(n.ints[2]);\n        String law=BoardNeuralR24.OP.equals(n.op)?\"神经网络与跨期路径联合分配\":\n                BoardOrderR24.OP.equals(n.op)?\"行列联合次序分配\":\n");
            body=revert369(body,"        if(!word(a)||!word(b))return false;\n        if(BoardSequenceR24.supports(n.op)||BoardAdaptiveR24.ORBIT.equals(n.op)||BoardProcessR24.supports(n.op)||BoardOrderR24.OP.equals(n.op)||BoardContrastR24.OP.equals(n.op))return a!=b;\n        if(POOL.equals(n.op))return a!=0&&a!=b;\n","        if(!word(a)||!word(b))return false;\n        if(BoardSequenceR24.supports(n.op)||BoardAdaptiveR24.ORBIT.equals(n.op)||BoardProcessR24.supports(n.op)||BoardOrderR24.OP.equals(n.op))return a!=b;\n        if(POOL.equals(n.op))return a!=0&&a!=b;\n");
            body=revert369(body,"        if(BoardOrderR24.OP.equals(op))return \"I05\";\n        if(BoardNeuralR24.OP.equals(op)||BoardContrastR24.OP.equals(op))return \"I08\";\n        if(BoardProcessR24.supports(op))return BoardProcessR24.source(op);\n","        if(BoardOrderR24.OP.equals(op))return \"I05\";\n        if(BoardNeuralR24.OP.equals(op))return \"I08\";\n        if(BoardProcessR24.supports(op))return BoardProcessR24.source(op);\n");
        }
        if("BoardTimingR24".equals(name)){
            body=revert369(body,"    }\n    private void retain(Record r,int t){\n        // No decision depends on the eventual reveal timestamp.\n        if(!field.holdLearning&&!d.causal.placeholder(t)&&(d.legacyIdentityR31||d.recordedDrawKnownByR341(t,Long.MAX_VALUE)))\n            pending.add(r);\n    }\n    boolean accept(boolean ranked,boolean reference){\n        if(opportunity!=null)return opportunity.decide(ranked,reference,learned);\n        if(learned<ScoreCalendarR24.MIN||localSupport==0.)return false;\n","    }\n    boolean accept(boolean ranked,boolean reference){\n        if(learned<ScoreCalendarR24.MIN||localSupport==0.)return false;\n");
            body=revert369(body,"        advantage=predicted-.30;\n        retain(r,t);\n        // Conservatively blend with the original ranking when local support\n","        advantage=predicted-.30;\n        // Do not let the reveal time of *this* issue enter today's decision.\n        if(!field.holdLearning&&!d.causal.placeholder(t)&&(d.legacyIdentityR31||d.recordedDrawKnownByR341(t,Long.MAX_VALUE)))\n            pending.add(r);\n        // Conservatively blend with the original ranking when local support\n");
            body=revert369(body,"        emitted=t;\n        Record r=new Record(t,d.legacyIdentityR31?t:d.knownAtR31[t]);\n        r.baseline=Math.min(1.,mass);\n        if(opportunity!=null){\n            double value=opportunity.issue(this,r,t);\n            retain(r,t);return value;\n        }\n        int bin=form.group(field.rows,t,site);\n        double total=0.,gain=0.,reliability=0.;\n","        emitted=t;\n        int bin=form.group(field.rows,t,site);\n        Record r=new Record(t,d.legacyIdentityR31?t:d.knownAtR31[t]);\n        r.baseline=Math.min(1.,mass);\n        double total=0.,gain=0.,reliability=0.;\n");
            body=revert369(body,"        if(!d.legacyIdentityR31&&now<=0)return;\n        if(opportunity==null)for(Bank b:bank)b.tick();\n        else opportunity.tick();\n        while(!pending.isEmpty()&&(d.legacyIdentityR31||pending.peek().due<=now)){\n            if(pending.size()>1)CooperativeContinuationR26.poll();\n            Record r=pending.remove();\n","        if(!d.legacyIdentityR31&&now<=0)return;\n        for(Bank b:bank)b.tick();\n        while(!pending.isEmpty()&&(d.legacyIdentityR31||pending.peek().due<=now)){\n            Record r=pending.remove();\n");
            body=revert369(body,"        check(then<t&&site>=0&&site<K);\n        if(opportunity!=null){\n            int number=labels[then][site];\n            check(number>=1&&number<=K);\n            int hit=(field.rows.members(then,site)>>>(number-1))&1;\n            opportunity.settle(this,q,hit,t-then-1);\n            learned++;\n            return;\n        }\n        Arrays.fill(successes,0.);Arrays.fill(support,0.);\n","        check(then<t&&site>=0&&site<K);\n        Arrays.fill(successes,0.);Arrays.fill(support,0.);\n");
            body=revert369(body,"    private void reset(){\n        opportunity=form.kind==BoardOpportunityR24.KIND?new BoardOpportunityR24():null;\n        learned=0;pending.clear();Arrays.fill(ownership,1./ownership.length);\n","    private void reset(){\n        learned=0;pending.clear();Arrays.fill(ownership,1./ownership.length);\n");
            body=revert369(body,"    final double[] ownership=new double[BoardFieldR24.SPANS.length];\n    BoardOpportunityR24 opportunity;\n    int learned,last=-1;\n","    final double[] ownership=new double[BoardFieldR24.SPANS.length];\n    int learned,last=-1;\n");
            body=revert369(body,"        double baseline;\n        BoardOpportunityR24.Issued rank;\n        Record(int issued,long at){t=issued;due=at;}\n","        double baseline;\n        Record(int issued,long at){t=issued;due=at;}\n");
            body=revert369(body,"    }\n    static final class Record {\n        final int t;\n","    }\n    private static final class Record {\n        final int t;\n");
            body=revert369(body,"            kind=code[1];a=code[2];b=code[3];\n            check((kind==BoardOpportunityR24.KIND||kind>=0&&kind<LABELS.length)&&a>=0&&a<b&&b<BoardRowsR24.N);\n        }\n        String label(){\n            String name=kind==BoardOpportunityR24.KIND?BoardOpportunityR24.LABEL:LABELS[kind];\n            return name+\" · \"+BoardRowsR24.AXES[a]+\" × \"+BoardRowsR24.AXES[b]+\n                    \" · 用已揭晓的十位结果动态学习，原选位置和三号码不变\";\n","            kind=code[1];a=code[2];b=code[3];\n            check(kind>=0&&kind<LABELS.length&&a>=0&&a<b&&b<BoardRowsR24.N);\n        }\n        String label(){\n            return LABELS[kind]+\" · \"+BoardRowsR24.AXES[a]+\" × \"+BoardRowsR24.AXES[b]+\n                    \" · 用已揭晓的十位结果动态学习，原选位置和三号码不变\";\n");
        }
        if("EvolutionLoopR27".equals(name)){
            body=revert369(body,"                            \"I09\".equals(id)?(ordinary==2&&(generation&1)==1?BoardProcessR24.PRODUCT:BoardAdaptiveR24.GRAPH):\n                            null;\n                    if(\"I08\".equals(id))field=IdeaI08NeuralRepresentationR27.jointSlot(i,ordinary,generation);\n                    if(\"I05\".equals(id))field=IdeaI05PermutationConsistencyR27.jointSlot(i,ordinary,generation);\n","                            \"I09\".equals(id)?(ordinary==2&&(generation&1)==1?BoardProcessR24.PRODUCT:BoardAdaptiveR24.GRAPH):\n                            \"I08\".equals(id)?BoardProgramR24.EXCHANGE:\n                            null;\n                    if(\"I05\".equals(id))field=IdeaI05PermutationConsistencyR27.jointSlot(i,ordinary,generation);\n");
        }
        if("FormulaDescriptionR24".equals(name)){
            body=revert369(body,"                \"逐期比较十位的相对次序、联合次序和整盘结构变化。对照原选位，只有两种选择命中结果不同时才调整优先级。\":\"\")+\n                (BoardContrastR24.member(root)?\"用 10、100、1000、4096 期半衰期学习十位关系。比较两个位置互换号码的差异，联合判断 100 个配对。开奖后按当期留存的网络状态学习，各窗口按贡献调整权重。\":\"\")+\n                (BoardNeuralR24.member(root)?\"同时读取同一期、同一版本的十行模型概率。结合四个时间尺度的迁移矩阵，计算一组号码不重复的联合分配。缺少任一行时暂停本期预测。\":\"\")+\n","                \"逐期比较十位的相对次序、联合次序和整盘结构变化。对照原选位，只有两种选择命中结果不同时才调整优先级。\":\"\")+\n                (BoardNeuralR24.member(root)?\"同时读取同一期、同一版本的十行模型概率。结合四个时间尺度的迁移矩阵，计算一组号码不重复的联合分配。缺少任一行时暂停本期预测。\":\"\")+\n");
        }
        if("IdeaI08NeuralRepresentationR27".equals(name)){
            body=revert369(body,"    static final String[] KINDS = {\"family\"};\n    // Use a paid, native board slot for a history-trained model even\n    // before there is an archived external network in H_TRAIN.\n    static String jointSlot(int slot,int ordinary,int generation){\n        if(slot==1)return ordinary==2&&(generation&1)==1?BoardProgramR24.EXCHANGE:BoardContrastR24.OP;\n        return slot==2?BoardProgramR24.EXCHANGE:null;\n    }\n    public String id() { return \"I08\"; }\n","    static final String[] KINDS = {\"family\"};\n    public String id() { return \"I08\"; }\n");
        }
        if("PolicyAstR27".equals(name)){
            body=revert369(body,"                        +OrbitSpectrumR24.explain(leaf(OrbitSpectrumR24.TRANSPORT,ActionSetR24.address(n,2),ActionSetR24.address(n,3)))+\"）\";\n            case BoardOrderR24.OP:case BoardNeuralR24.OP:case BoardContrastR24.OP:\n            case BoardProcessR24.PRODUCT:case BoardProcessR24.BRANCH:\n","                        +OrbitSpectrumR24.explain(leaf(OrbitSpectrumR24.TRANSPORT,ActionSetR24.address(n,2),ActionSetR24.address(n,3)))+\"）\";\n            case BoardOrderR24.OP:case BoardNeuralR24.OP:\n            case BoardProcessR24.PRODUCT:case BoardProcessR24.BRANCH:\n");
            body=revert369(body,"        LEAVES.put(BoardNeuralR24.OP,new Object[]{2,Type.PROB});\n        LEAVES.put(BoardContrastR24.OP,new Object[]{2,Type.PROB});\n        LEAVES.put(BoardPreferenceR24.OP,new Object[]{3,Type.PROB});\n","        LEAVES.put(BoardNeuralR24.OP,new Object[]{2,Type.PROB});\n        LEAVES.put(BoardPreferenceR24.OP,new Object[]{3,Type.PROB});\n");
        }
        if("PolicySpecR27".equals(name)){
            body=revert369(body,"            readout.put(\"surface\",\"ALL_TEN_DELAYED_ASSIGNMENT_K3_V1\");\n            up.put(\"rule\",BoardContrastR24.member(ast)?\"DELAYED_RECTANGLE_ADVICE_1\":BoardNeuralR24.member(ast)?\"DELAYED_NEURAL_ASSIGNMENT_PATH_1\":BoardOrderR24.member(ast)?\"DELAYED_RANK_MATCHING_GRADIENT_1\":\"ENDPOINT_RIDGE_WITH_SITE_MIXTURE_V1\");\n        }\n","            readout.put(\"surface\",\"ALL_TEN_DELAYED_ASSIGNMENT_K3_V1\");\n            up.put(\"rule\",BoardNeuralR24.member(ast)?\"DELAYED_NEURAL_ASSIGNMENT_PATH_1\":BoardOrderR24.member(ast)?\"DELAYED_RANK_MATCHING_GRADIENT_1\":\"ENDPOINT_RIDGE_WITH_SITE_MIXTURE_V1\");\n        }\n");
            body=revert369(body,"            if(BoardOrderR24.member(ast))m.put(\"jointRanks\",BoardOrderR24.ABI);\n            if(BoardContrastR24.member(ast))m.put(\"jointContrast\",BoardContrastR24.ABI);\n        }\n","            if(BoardOrderR24.member(ast))m.put(\"jointRanks\",BoardOrderR24.ABI);\n        }\n");
        }
        if("RuleProgramR24".equals(name)){
            body=revert369(body,"    int setCost(){\n        if(joint!=null)return joint.kind==BoardOpportunityR24.KIND?BoardOpportunityR24.COST:BoardTimingR24.COST;\n        return usesSetMotion()?ChoiceGeometryR24.MAX_WORK:usesTriples()?ChoiceGeometryR24.PRIOR_WORK:0;\n","    int setCost(){\n        if(joint!=null)return BoardTimingR24.COST;\n        return usesSetMotion()?ChoiceGeometryR24.MAX_WORK:usesTriples()?ChoiceGeometryR24.PRIOR_WORK:0;\n");
        }
        return body.getBytes(UTF_8);
    }
    @Test public void boardContrastPredictionsAndActionEstimatesRemainPinned() throws Exception {
        Path root=R27TestSupport.root().toPath().resolve(ROOT+"strategyv2");
        String[][] reviewed={
                {"BoardActionStudyR24","a0b4ea7b62a29d8f725280169337b484bcdd1bba25e8770b6166011cd38a27c5"},
                {"BoardAssignmentR24","d0b7b7be5fddaa8d1a387c8e38257fce06d754c70a2fe25d19062299906b9a1a"},
                {"BoardContrastR24","338f1efe228ed6cc309df7128a458b5dc54169ad34ec357f7e1a5688d65c9c67"},
                {"BoardFieldR24","a834f5cd124e754e3a27aff0353d741b851dd4496f6361ab15a63169d48f270c"},
                {"BoardGrowthR24","4ddd4de1cc99237e7d25f5a66ae54be92ed1a20bf758affd89d9913aeaed898d"},
                {"BoardOpportunityR24","6a3b10917ebab302877ca62fc49d4924a46e7f610ecc300eccfa8e14d9337582"},
                {"BoardPreferenceR24","00fe07a8c5a56999ca1deb7144bba796f2e52b1824a17e5269dbe688ec8fda71"},
                {"BoardProcessNoteR24","c03eb422a3506ae613bc7362695ca534fa3cf84dcf3996de9bf0d3b2541d249a"},
                {"BoardProgramR24","9c3f2cf6e118cc4446311f8e2c0b6fe8b55f325d2c54293538716ae1a79a97b7"},
                {"BoardTimingR24","996503f642d305ae12ee472c0c60af745010c9713b9c1a00c4c263fee5face9e"},
                {"EvolutionLoopR27","79ddbbb34ac8dd619d8711f4bca8dd97aee8593e9987b5898db1004786f18184"},
                {"FormulaDescriptionR24","07055697f8e6a5d6694a744a47ed59ae291a97d7ef5786514bd6d17ac8275289"},
                {"IdeaI08NeuralRepresentationR27","175b1cacd416f581050c234ea542fe55919a9f6ae3111395aed73f2c520a6328"},
                {"PolicyAstR27","5f02eefabf68b2e00ad6eabfa8df01fc32490203a208916953ec280a2d2fda7b"},
                {"PolicySpecR27","526a0f3a9fef4bbd0e6f16b28f6d10bc7d7d5f984164c1dfd415d2a3ec20b812"},
                {"RuleProgramR24","c19d3edf70c645c0686da28b6c6512f663918ab0f3c5bcd345a26d8a1a6f39a0"},
                {"WinEnvelopeR24","fc1e8db59be067fafa8a1f7ae9e1c0367f6fbe04d213d564e4472f4e1f23cf1c"}
        };
        for(String[] x:reviewed){
            byte[] source=ReviewedDelta35Test.from414("strategyv2/"+x[0],Files.readAllBytes(root.resolve(x[0]+".java")));
            source=before414(x[0],source);
            source=before413(x[0],source);
            source=before412(x[0],source);
            source=before411(x[0],source);
            source=before410(x[0],source);
            source=before409(x[0],source);
            source=before408(x[0],source);
            source=before407(x[0],source);
            source=before406(x[0],source);
            source=before405(x[0],source);
            source=before404(x[0],source);
            source=before403(x[0],source);
            source=before402(x[0],source);
            source=before401(x[0],source);
            source=before400(x[0],source);
            source=before399(x[0],source);
            source=before398(x[0],source);
            source=before397(x[0],source);
            source=before396(x[0],source);
            source=before395(x[0],source);
            source=before394(x[0],source);
            source=before393(x[0],source);
            source=before392(x[0],source);
            source=before391(x[0],source);
            source=before390(x[0],source);
            source=before389(x[0],source);
            source=before388(x[0],source);
            source=before387(x[0],source);
            source=before386(x[0],source);
            source=before385(x[0],source);
            source=before384(x[0],source);
            source=before383(x[0],source);
            source=before382(x[0],source);
            source=before381(x[0],source);
            source=before380(x[0],source);
            source=before379(x[0],source);
            source=before378(x[0],source);
            source=before377(x[0],source);
            assertEquals(x[0],x[1],StatsR27.sha256(source));
            source[source.length/2]^=1;
            assertNotEquals(x[1],StatsR27.sha256(source));
        }
    }

    private static byte[] before377(String name,byte[] src){
        String body=new String(src,UTF_8);
        if("BoardOriginalR24".equals(name)){
            body=revert369(body,"        if(spec.position!=0)return spec.position==pos&&!BoardProgramR24.root(spec)&&!proof.containsKey(ARCHIVE);\n        return original(proof,spec,policy,target,issue,pos,raw,a,b,c,deadline,revision,schema)!=null;\n    }\n    /** Reconstruct all ten rows from the certificate's existing bytes, with\n     * exactly the same ownership and clock checks as the settlement reader. */\n    static BoardFieldR24.Frame original(Map<String,Object> proof,PolicySpecR27 spec,String policy,\n            long target,String issue,int pos,byte[] raw,int a,int b,int c,long deadline,long revision,long schema){\n        if(!BoardProgramR24.contract(spec)||!(proof.get(ARCHIVE) instanceof Map))return null;\n        Map<?,?> m=(Map<?,?>)proof.get(ARCHIVE);\n        if(m.size()!=3||!(m.get(\"source\") instanceof String)||!(m.get(\"edges\") instanceof String))return null;\n        String source=(String)m.get(\"source\"),encoded=(String)m.get(\"edges\");\n        if(source.length()!=64||encoded.length()!=2*BYTES||schema<0||revision<0)return null;\n        byte[] data=LeagueOriginR24.bytes(encoded,BYTES);\n        if(!hex(data).equals(encoded)||\n                !bind(policy,target,issue,pos,raw,a,b,c,1,deadline,spec.policyHash(),source,revision,schema,data).equals(m.get(\"binding\")))\n            return null;\n        return unpack(data,target,pos,raw,a,b,c,1);\n    }\n","        if(spec.position!=0)return spec.position==pos&&!BoardProgramR24.root(spec)&&!proof.containsKey(ARCHIVE);\n        if(!BoardProgramR24.contract(spec)||!(proof.get(ARCHIVE) instanceof Map))return false;\n        Map<?,?> m=(Map<?,?>)proof.get(ARCHIVE);\n        if(m.size()!=3||!(m.get(\"source\") instanceof String)||!(m.get(\"edges\") instanceof String))return false;\n        String source=(String)m.get(\"source\"),encoded=(String)m.get(\"edges\");\n        if(source.length()!=64||encoded.length()!=2*BYTES||schema<0||revision<0)return false;\n        byte[] data=LeagueOriginR24.bytes(encoded,BYTES);\n        return hex(data).equals(encoded)&&unpack(data,target,pos,raw,a,b,c,1)!=null&&\n                bind(policy,target,issue,pos,raw,a,b,c,1,deadline,spec.policyHash(),source,revision,schema,data).equals(m.get(\"binding\"));\n    }\n");
        }
        if("MainlineFreezeProofR31".equals(name)){
            body=revert369(body,"        public final long targetOrdinal,deadlineAt,frozenAt,sourceRevision,sourceSchema,selectionFence;public final int position,n1,n2,n3;public final double selectedHitP;private final double[] probabilities;\n        final BoardActionSurfaceR24 surface;\n        Authority(Certificate c,Map<String,Object> p,String json,String hash,double[] probabilities){\n            policy=c.choice.policyHash;candidate=PREFIX+policy;choiceId=c.choice.choiceId;certificate=c.choice.certificateDigest;modelStateHash=c.choice.modelStateHash;modelHash=originalModel(c.model,modelStateHash);calibrationHash=text(c.calibration,\"calibrationSha256\");semanticAbi=c.semanticAbi;target=text(p,\"targetIssue\");targetOrdinal=number(p,\"targetOrdinal\");deadlineAt=number(p,\"deadlineAt\");frozenAt=number(p,\"frozenAt\");sourceRevision=c.choice.sourceRevision;sourceSchema=number(p,\"sourceSchema\");selectionFence=c.choice.selectionFence;position=Math.toIntExact(number(p,\"position\"));n1=Math.toIntExact(number(p,\"n1\"));n2=Math.toIntExact(number(p,\"n2\"));n3=Math.toIntExact(number(p,\"n3\"));selectedHitP=decimal(p,\"selectedHitP\");freezeHash=text(p,\"freezeHash\");recipe=json;proofHash=hash;this.probabilities=probabilities.clone();\n            surface=BoardActionSurfaceR24.read(p,c.spec,policy,targetOrdinal,target,position,this.probabilities,\n                    n1,n2,n3,deadlineAt,sourceRevision,sourceSchema);\n        }\n","        public final long targetOrdinal,deadlineAt,frozenAt,sourceRevision,sourceSchema,selectionFence;public final int position,n1,n2,n3;public final double selectedHitP;private final double[] probabilities;\n        Authority(Certificate c,Map<String,Object> p,String json,String hash,double[] probabilities){\n            policy=c.choice.policyHash;candidate=PREFIX+policy;choiceId=c.choice.choiceId;certificate=c.choice.certificateDigest;modelStateHash=c.choice.modelStateHash;modelHash=originalModel(c.model,modelStateHash);calibrationHash=text(c.calibration,\"calibrationSha256\");semanticAbi=c.semanticAbi;target=text(p,\"targetIssue\");targetOrdinal=number(p,\"targetOrdinal\");deadlineAt=number(p,\"deadlineAt\");frozenAt=number(p,\"frozenAt\");sourceRevision=c.choice.sourceRevision;sourceSchema=number(p,\"sourceSchema\");selectionFence=c.choice.selectionFence;position=Math.toIntExact(number(p,\"position\"));n1=Math.toIntExact(number(p,\"n1\"));n2=Math.toIntExact(number(p,\"n2\"));n3=Math.toIntExact(number(p,\"n3\"));selectedHitP=decimal(p,\"selectedHitP\");freezeHash=text(p,\"freezeHash\");recipe=json;proofHash=hash;this.probabilities=probabilities.clone();\n        }\n");
        }
        return body.getBytes(UTF_8);
    }
    @Test public void frozenActionSpaceRetainsEverySiteAndExactSelection() throws Exception {
        Path root=R27TestSupport.root().toPath().resolve(ROOT+"strategyv2");
        String[][] reviewed={
                {"BoardActionSurfaceR24","17693509eb1ec38b8592ae21b8549e3285f48ee2b927e0b05096e69de4301f99"},
                {"BoardOriginalR24","fc3e618034d447123c641c22d9a0b608f4f631d04692492338c2a647e05e6745"},
                {"MainlineAdapterR31","c7f3bd48fd25affd1259bb3a03b37a80fb721bd865d17cfbd7eb0f6212f3d936"},
                {"MainlineFreezeProofR31","9537622f1e54249243fe8515faaf75bb17f5620e38effb4e8f10ab8aeabd3049"}
        };
        for(String[] x:reviewed){
            byte[] source=ReviewedDelta35Test.from414("strategyv2/"+x[0],Files.readAllBytes(root.resolve(x[0]+".java")));
            source=before414(x[0],source);
            source=before413(x[0],source);
            source=before412(x[0],source);
            source=before411(x[0],source);
            source=before410(x[0],source);
            source=before409(x[0],source);
            source=before408(x[0],source);
            source=before407(x[0],source);
            source=before406(x[0],source);
            source=before405(x[0],source);
            source=before404(x[0],source);
            source=before403(x[0],source);
            source=before402(x[0],source);
            source=before401(x[0],source);
            source=before400(x[0],source);
            source=before399(x[0],source);
            source=before398(x[0],source);
            source=before397(x[0],source);
            source=before396(x[0],source);
            source=before395(x[0],source);
            source=before394(x[0],source);
            source=before393(x[0],source);
            source=before392(x[0],source);
            source=before391(x[0],source);
            source=before390(x[0],source);
            source=before389(x[0],source);
            source=before388(x[0],source);
            source=before387(x[0],source);
            source=before386(x[0],source);
            source=before385(x[0],source);
            source=before384(x[0],source);
            source=before383(x[0],source);
            source=before382(x[0],source);
            source=before381(x[0],source);
            source=before380(x[0],source);
            source=before379(x[0],source);
            source=before378(x[0],source);
            assertEquals(x[0],x[1],StatsR27.sha256(source));
            source[source.length/2]^=1;
            assertNotEquals(x[1],StatsR27.sha256(source));
        }
    }

    private static byte[] before378(String name,byte[] src){
        String body=new String(src,UTF_8);
        if("BoardAssignmentR24".equals(name)){
            body=revert369(body,"    static boolean covers(PolicyAstR27.Node n){\n        return BoardOrderR24.member(n)||BoardNeuralR24.member(n)||BoardContrastR24.member(n)||BoardMotifR24.member(n);\n    }\n    static boolean kind(String name){\n        return BoardOrderR24.OP.equals(name)||BoardNeuralR24.OP.equals(name)||BoardContrastR24.OP.equals(name)||BoardMotifR24.OP.equals(name);\n    }\n","    static boolean covers(PolicyAstR27.Node n){\n        return BoardOrderR24.member(n)||BoardNeuralR24.member(n)||BoardContrastR24.member(n);\n    }\n    static boolean kind(String name){\n        return BoardOrderR24.OP.equals(name)||BoardNeuralR24.OP.equals(name)||BoardContrastR24.OP.equals(name);\n    }\n");
        }
        if("BoardFieldR24".equals(name)){
            body=revert369(body,"        }\n        return (304L<<10)+21L*(end+2)+24576L*(peak+3)\n                +(motif?BoardMotifR24.EXTRA+BoardMotifR24.TICKET*(peak+3):0L);\n    }\n","        }\n        return (304L<<10)+21L*(end+2)+24576L*(peak+3);\n    }\n");
            body=revert369(body,"    }\n    static long bytes(ReplayDatasetR27 data,int end){return bytes(data,end,false);}\n    static long bytes(ReplayDatasetR27 data,int end,boolean motif){\n        // Only one prediction can be formed before the next visible\n","    }\n    static long bytes(ReplayDatasetR27 data,int end){\n        // Only one prediction can be formed before the next visible\n");
            body=revert369(body,"    static long bytes(PolicyAstR27.Node n,ReplayDatasetR27 data,int end){\n        long base=(BoardBlendR24.blend(n)?3L:1L)*bytes(data,end,BoardMotifR24.member(n));\n        if(BoardAssignmentR24.covers(n)&&!BoardBlendR24.blend(n))base+=8L*(end+2);\n","    static long bytes(PolicyAstR27.Node n,ReplayDatasetR27 data,int end){\n        long base=(BoardBlendR24.blend(n)?3L:1L)*bytes(data,end);\n        if(BoardAssignmentR24.covers(n)&&!BoardBlendR24.blend(n))base+=8L*(end+2);\n");
            body=revert369(body,"            if(capture){\n                double[] shown=alignment instanceof BoardMotifR24?((BoardMotifR24)alignment).weight:\n                        alignment instanceof BoardContrastR24?((BoardContrastR24)alignment).weight:\n                        alignment instanceof BoardProcessR24?((BoardProcessR24)alignment).shares(alpha):alpha;\n","            if(capture){\n                double[] shown=alignment instanceof BoardContrastR24?((BoardContrastR24)alignment).weight:\n                        alignment instanceof BoardProcessR24?((BoardProcessR24)alignment).shares(alpha):alpha;\n");
            body=revert369(body,"                if(q.contrast!=null)q.contrast.issued=-1;\n                if(q.motif!=null)q.motif.issued=-1;\n                reusable.addLast(q);\n","                if(q.contrast!=null)q.contrast.issued=-1;\n                reusable.addLast(q);\n");
            body=revert369(body,"            }\n            if(alignment instanceof BoardMotifR24)\n                ((BoardMotifR24)alignment).context(q,d.draws[t-1]);\n            if(alignment instanceof BoardProcessR24)\n","            }\n            if(alignment instanceof BoardProcessR24)\n");
            body=revert369(body,"            Arrays.fill(alpha,1./bank.length);\n            for(Ticket q:wait){\n                if(q.contrast!=null)q.contrast.issued=-1;\n                if(q.motif!=null)q.motif.issued=-1;\n            }\n            reusable.addAll(wait);wait.clear();\n","            Arrays.fill(alpha,1./bank.length);\n            for(Ticket q:wait)if(q.contrast!=null)q.contrast.issued=-1;\n            reusable.addAll(wait);wait.clear();\n");
            body=revert369(body,"            String law=BoardPreferenceR24.base(node);\n            alignment=BoardMotifR24.OP.equals(law)?new BoardMotifR24():\n                    BoardContrastR24.OP.equals(law)?new BoardContrastR24():\n                    BoardNeuralR24.OP.equals(law)?new BoardNeuralR24():\n","            String law=BoardPreferenceR24.base(node);\n            alignment=BoardContrastR24.OP.equals(law)?new BoardContrastR24():\n                    BoardNeuralR24.OP.equals(law)?new BoardNeuralR24():\n");
            body=revert369(body,"        BoardContrastR24.Stamp contrast;\n        BoardMotifR24.Stamp motif;\n    }\n","        BoardContrastR24.Stamp contrast;\n    }\n");
        }
        if("BoardGrowthR24".equals(name)){
            body=revert369(body,"                var grant=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,\n                        (768L<<10)+BoardFieldR24.bytes(parent.ast,c.data,end),()->Thread.currentThread().isInterrupted());\n                if(!grant.acquired())throw new MemoryBudgetR31.CapacityWait(grant.reason);\n","                var grant=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,\n                        (768L<<10)+BoardFieldR24.bytes(c.data,end),()->Thread.currentThread().isInterrupted());\n                if(!grant.acquired())throw new MemoryBudgetR31.CapacityWait(grant.reason);\n");
            body=revert369(body,"                }else if(parent==null)submit(list,law,0,0,null,null);\n                if(parent==null&&BoardMotifR24.OP.equals(law)){\n                    // A single path would collapse the partition. Compare\n                    // both directed compositions with the two original arms.\n                    submit(list,law,grow(u,b),grow(0,b),null,null);\n                    submit(list,law,grow(0,a),grow(grow(0,b),a),null,null);\n                }else{\n                    submit(list,law,grow(x,a),v,parent,other);\n                    submit(list,law,w,grow(y,b),parent,other);\n                }\n            }else if(other==null){\n","                }else if(parent==null)submit(list,law,0,0,null,null);\n                submit(list,law,grow(x,a),v,parent,other);\n                submit(list,law,w,grow(y,b),parent,other);\n            }else if(other==null){\n");
            body=revert369(body,"        if(!budget.quoteR24(units,units,false))return null;\n        // Up to three simultaneous designs and one independent preference fit.\n        long extra=BoardMotifR24.OP.equals(law)?4L*(BoardMotifR24.EXTRA+BoardMotifR24.TICKET):0L;\n        var claim=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,\n                (768L<<10)+BoardFieldR24.bytes(c.data,end)+extra,()->Thread.currentThread().isInterrupted());\n        if(!claim.acquired())throw new MemoryBudgetR31.CapacityWait(claim.reason);\n","        if(!budget.quoteR24(units,units,false))return null;\n        var claim=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,\n                (768L<<10)+BoardFieldR24.bytes(c.data,end),()->Thread.currentThread().isInterrupted());\n        if(!claim.acquired())throw new MemoryBudgetR31.CapacityWait(claim.reason);\n");
            body=revert369(body,"                    if(ticket.contrast!=null)ticket.contrast.issued=-1;\n                    if(ticket.motif!=null)ticket.motif.issued=-1;\n                }\n","                    if(ticket.contrast!=null)ticket.contrast.issued=-1;\n                }\n");
        }
        if("BoardPreferenceR24".equals(name)){
            body=revert369(body,"    static int index(String op){\n        if(BoardMotifR24.OP.equals(op))return BoardMotifR24.CODE;\n        if(BoardContrastR24.OP.equals(op))return BoardContrastR24.CODE;\n","    static int index(String op){\n        if(BoardContrastR24.OP.equals(op))return BoardContrastR24.CODE;\n");
            body=revert369(body,"    static boolean registered(int law){\n        return law>=0&&(law<OPS.length||law==BoardNeuralR24.CODE||law==BoardContrastR24.CODE||law==BoardMotifR24.CODE);\n    }\n    static String provider(int law){\n        if(law==BoardMotifR24.CODE)return BoardMotifR24.OP;\n        if(law==BoardContrastR24.CODE)return BoardContrastR24.OP;\n","    static boolean registered(int law){\n        return law>=0&&(law<OPS.length||law==BoardNeuralR24.CODE||law==BoardContrastR24.CODE);\n    }\n    static String provider(int law){\n        if(law==BoardContrastR24.CODE)return BoardContrastR24.OP;\n");
        }
        if("BoardProcessNoteR24".equals(name)){
            body=revert369(body,"                ordered+=n;\n                lines.append(BoardMotifR24.OP.equals(op)?\"\\n双路径交汇校正 · 送筛 \":\n                        BoardContrastR24.OP.equals(op)?\"\\n四尺度竞争网络 · 送筛 \":\n                        BoardNeuralR24.OP.equals(op)?\"\\nAtomNet 十位联选 · 送筛 \":\"\\n行列联合分配 · 送筛 \").append(n).append(\" · 通过 \").append(kept);\n","                ordered+=n;\n                lines.append(BoardContrastR24.OP.equals(op)?\"\\n四尺度竞争网络 · 送筛 \":\n                        BoardNeuralR24.OP.equals(op)?\"\\nAtomNet 十位联选 · 送筛 \":\"\\n行列联合分配 · 送筛 \").append(n).append(\" · 通过 \").append(kept);\n");
            body=revert369(body,"        StringBuilder lines=new StringBuilder();\n        check(methods.size()<=BoardProgramR24.OPS.length+4);\n        for(var entry:methods.entrySet()){\n            String op=entry.getKey();\n            check(BoardBlendR24.OP.equals(op)||BoardNeuralR24.OP.equals(op)||BoardContrastR24.OP.equals(op)||BoardMotifR24.OP.equals(op)||Arrays.asList(BoardProgramR24.OPS).contains(op));\n            var a=list(entry.getValue(),7);check(a.size()==7);\n","        StringBuilder lines=new StringBuilder();\n        check(methods.size()<=BoardProgramR24.OPS.length+3);\n        for(var entry:methods.entrySet()){\n            String op=entry.getKey();\n            check(BoardBlendR24.OP.equals(op)||BoardNeuralR24.OP.equals(op)||BoardContrastR24.OP.equals(op)||Arrays.asList(BoardProgramR24.OPS).contains(op));\n            var a=list(entry.getValue(),7);check(a.size()==7);\n");
            body=revert369(body,"            trial.put(\"assignmentFit\",model.updates);\n            trial.put(\"assignmentBasis\",model instanceof BoardMotifR24?BoardMotifR24.ABI:\n                    model instanceof BoardContrastR24?BoardContrastR24.ABI:\n                    model instanceof BoardNeuralR24?BoardNeuralR24.ABI:BoardOrderR24.ABI);\n","            trial.put(\"assignmentFit\",model.updates);\n            trial.put(\"assignmentBasis\",model instanceof BoardContrastR24?BoardContrastR24.ABI:\n                    model instanceof BoardNeuralR24?BoardNeuralR24.ABI:BoardOrderR24.ABI);\n");
        }
        if("BoardProgramR24".equals(name)){
            body=revert369(body,"            return explain(underlying(n))+\" · 配对选位 \"+BoardPreferenceR24.formula(n.ints[2]);\n        String law=BoardMotifR24.OP.equals(n.op)?\"双路径交汇与分层校正\":\n                BoardContrastR24.OP.equals(n.op)?\"四尺度矩形竞争网络\":\n                BoardNeuralR24.OP.equals(n.op)?\"神经网络与跨期路径联合分配\":\n","            return explain(underlying(n))+\" · 配对选位 \"+BoardPreferenceR24.formula(n.ints[2]);\n        String law=BoardContrastR24.OP.equals(n.op)?\"四尺度矩形竞争网络\":\n                BoardNeuralR24.OP.equals(n.op)?\"神经网络与跨期路径联合分配\":\n");
            body=revert369(body,"        if(!word(a)||!word(b))return false;\n        if(BoardMotifR24.OP.equals(n.op))return a!=0&&b!=0&&a!=b;\n        if(BoardSequenceR24.supports(n.op)||BoardAdaptiveR24.ORBIT.equals(n.op)||BoardProcessR24.supports(n.op)||BoardOrderR24.OP.equals(n.op)||BoardContrastR24.OP.equals(n.op))return a!=b;\n","        if(!word(a)||!word(b))return false;\n        if(BoardSequenceR24.supports(n.op)||BoardAdaptiveR24.ORBIT.equals(n.op)||BoardProcessR24.supports(n.op)||BoardOrderR24.OP.equals(n.op)||BoardContrastR24.OP.equals(n.op))return a!=b;\n");
            body=revert369(body,"        if(BoardBlendR24.OP.equals(op))return \"I11\";\n        if(BoardMotifR24.OP.equals(op))return \"I12\";\n        if(BoardOrderR24.OP.equals(op))return \"I05\";\n","        if(BoardBlendR24.OP.equals(op))return \"I11\";\n        if(BoardOrderR24.OP.equals(op))return \"I05\";\n");
        }
        if("EvolutionLoopR27".equals(name)){
            body=revert369(body,"                    if(\"I05\".equals(id))field=IdeaI05PermutationConsistencyR27.jointSlot(i,ordinary,generation);\n                    if(\"I12\".equals(id)&&IdeaI12LegacyAssetR27.jointSlot(i,ordinary,!ic.legacySeeds.isEmpty()))\n                        field=BoardMotifR24.OP;\n                    // Keep the native symbolic proposal. Alternate the two\n","                    if(\"I05\".equals(id))field=IdeaI05PermutationConsistencyR27.jointSlot(i,ordinary,generation);\n                    // Keep the native symbolic proposal. Alternate the two\n");
        }
        if("FormulaDescriptionR24".equals(name)){
            body=revert369(body,"                \"逐期比较十位的相对次序、联合次序和整盘结构变化。对照原选位，只有两种选择命中结果不同时才调整优先级。\":\"\")+\n                (BoardMotifR24.member(root)?\"把十位与各号码的来路沿两条历史路径展开，比较四至六个节点怎样交汇。扣掉号码互斥和上一级共有的影响，按已开奖的整盘误差更新 10、100、1000、4096 期四个尺度。\":\"\")+\n                (BoardContrastR24.member(root)?\"用 10、100、1000、4096 期半衰期学习十位关系。比较两个位置互换号码的差异，联合判断 100 个配对。开奖后按当期留存的网络状态学习，各窗口按贡献调整权重。\":\"\")+\n","                \"逐期比较十位的相对次序、联合次序和整盘结构变化。对照原选位，只有两种选择命中结果不同时才调整优先级。\":\"\")+\n                (BoardContrastR24.member(root)?\"用 10、100、1000、4096 期半衰期学习十位关系。比较两个位置互换号码的差异，联合判断 100 个配对。开奖后按当期留存的网络状态学习，各窗口按贡献调整权重。\":\"\")+\n");
        }
        if("PolicyAstR27".equals(name)){
            body=revert369(body,"                        +OrbitSpectrumR24.explain(leaf(OrbitSpectrumR24.TRANSPORT,ActionSetR24.address(n,2),ActionSetR24.address(n,3)))+\"）\";\n            case BoardOrderR24.OP:case BoardNeuralR24.OP:case BoardContrastR24.OP:case BoardMotifR24.OP:\n            case BoardProcessR24.PRODUCT:case BoardProcessR24.BRANCH:\n","                        +OrbitSpectrumR24.explain(leaf(OrbitSpectrumR24.TRANSPORT,ActionSetR24.address(n,2),ActionSetR24.address(n,3)))+\"）\";\n            case BoardOrderR24.OP:case BoardNeuralR24.OP:case BoardContrastR24.OP:\n            case BoardProcessR24.PRODUCT:case BoardProcessR24.BRANCH:\n");
            body=revert369(body,"        LEAVES.put(BoardNeuralR24.OP,new Object[]{2,Type.PROB});\n        LEAVES.put(BoardMotifR24.OP,new Object[]{2,Type.PROB});\n        LEAVES.put(BoardContrastR24.OP,new Object[]{2,Type.PROB});\n","        LEAVES.put(BoardNeuralR24.OP,new Object[]{2,Type.PROB});\n        LEAVES.put(BoardContrastR24.OP,new Object[]{2,Type.PROB});\n");
        }
        if("PolicySpecR27".equals(name)){
            body=revert369(body,"            readout.put(\"surface\",\"ALL_TEN_DELAYED_ASSIGNMENT_K3_V1\");\n            up.put(\"rule\",BoardMotifR24.member(ast)?\"DELAYED_PROJECTION_ADVICE_1\":BoardContrastR24.member(ast)?\"DELAYED_RECTANGLE_ADVICE_1\":BoardNeuralR24.member(ast)?\"DELAYED_NEURAL_ASSIGNMENT_PATH_1\":BoardOrderR24.member(ast)?\"DELAYED_RANK_MATCHING_GRADIENT_1\":\"ENDPOINT_RIDGE_WITH_SITE_MIXTURE_V1\");\n        }\n","            readout.put(\"surface\",\"ALL_TEN_DELAYED_ASSIGNMENT_K3_V1\");\n            up.put(\"rule\",BoardContrastR24.member(ast)?\"DELAYED_RECTANGLE_ADVICE_1\":BoardNeuralR24.member(ast)?\"DELAYED_NEURAL_ASSIGNMENT_PATH_1\":BoardOrderR24.member(ast)?\"DELAYED_RANK_MATCHING_GRADIENT_1\":\"ENDPOINT_RIDGE_WITH_SITE_MIXTURE_V1\");\n        }\n");
            body=revert369(body,"            if(BoardOrderR24.member(ast))m.put(\"jointRanks\",BoardOrderR24.ABI);\n            if(BoardMotifR24.member(ast))m.put(\"jointMotif\",BoardMotifR24.ABI);\n            if(BoardContrastR24.member(ast))m.put(\"jointContrast\",BoardContrastR24.ABI);\n","            if(BoardOrderR24.member(ast))m.put(\"jointRanks\",BoardOrderR24.ABI);\n            if(BoardContrastR24.member(ast))m.put(\"jointContrast\",BoardContrastR24.ABI);\n");
        }
        return body.getBytes(UTF_8);
    }
    @Test public void learnedJointPartitionScoreRetainsPermutationNullAndVerification() throws Exception {
        Path root=R27TestSupport.root().toPath().resolve(ROOT+"strategyv2");
        String[][] reviewed={
                {"BoardAssignmentR24","6d8c76fbad9d1ce333cf27219a0f17945ed8d016efaa46218f8b2b9c558fbd7d"},
                {"BoardFieldR24","f22fc90cbd46c3a8082de9dfc3f3e5f4ec70619144be9710ec991ecd4e297ac9"},
                {"BoardGrowthR24","decd6c7b59b7f49cab6ccf1a70a5ac412d65b0804576fed06738ff0e52c79d65"},
                {"BoardMotifR24","23745e258afe9dffbbc5563705775b771e0a1e6c3fde376da55d09d04a78c212"},
                {"BoardPreferenceR24","4d658273d7b128ba1e23f191cbc742e875ad00fbae5c45f9ae0c52a9f68f8fd6"},
                {"BoardProcessNoteR24","90457f373c2a925428587af583d58be39d993b09da285589a102c6c37560803d"},
                {"BoardProgramR24","f8ba8167dd8a890e7401e703cfea344d323f099bda20670866543cd2f3b0dbbb"},
                {"EvolutionLoopR27","93ab29d2f3ac1322d829286193aa3ef577d0f080184dc4b6b3254de1123bb2de"},
                {"FormulaDescriptionR24","5d569a253fa66c701caaa79287014615c7da0098ee12061f22b247479bae402f"},
                {"IdeaI12LegacyAssetR27","f08c191c99611371ca54d41467e0df7911cc438e6c8764ef49fbe6d86a490261"},
                {"PolicyAstR27","a306f9bb96a0278443268104369082de7eebe88edd17117038e5f57ca6d668ac"},
                {"PolicySpecR27","b990542ed3e40cd8d400ee9c780220a0d86d4f297fd81c54316cac0ff48015ac"}
        };
        for(String[] x:reviewed){
            byte[] source=ReviewedDelta35Test.from414("strategyv2/"+x[0],Files.readAllBytes(root.resolve(x[0]+".java")));
            source=before414(x[0],source);
            source=before413(x[0],source);
            source=before412(x[0],source);
            source=before411(x[0],source);
            source=before410(x[0],source);
            source=before409(x[0],source);
            source=before408(x[0],source);
            source=before407(x[0],source);
            source=before406(x[0],source);
            source=before405(x[0],source);
            source=before404(x[0],source);
            source=before403(x[0],source);
            source=before402(x[0],source);
            source=before401(x[0],source);
            source=before400(x[0],source);
            source=before399(x[0],source);
            source=before398(x[0],source);
            source=before397(x[0],source);
            source=before396(x[0],source);
            source=before395(x[0],source);
            source=before394(x[0],source);
            source=before393(x[0],source);
            source=before392(x[0],source);
            source=before391(x[0],source);
            source=before390(x[0],source);
            source=before389(x[0],source);
            source=before388(x[0],source);
            source=before387(x[0],source);
            source=before386(x[0],source);
            source=before385(x[0],source);
            source=before384(x[0],source);
            source=before383(x[0],source);
            source=before382(x[0],source);
            source=before381(x[0],source);
            source=before380(x[0],source);
            source=before379(x[0],source);
            assertEquals(x[0],x[1],StatsR27.sha256(source));
            source[source.length/2]^=1;
            assertNotEquals(x[1],StatsR27.sha256(source));
        }
    }

    private static byte[] before379(String name,byte[] src){
        String body=new String(src,UTF_8);
        if("BoardGrowthR24".equals(name)){
            body=revert369(body,"                        trial.put(\"cuts\",Arrays.asList(start,fit,split,end));\n                        var candidate=PreferenceDiscoveryR24.derive(c,parent.ast,start,fit,split,end,trial,true);\n                        var program=BoardActionPairR24.challenge(this,parent.ast,candidate,parent,\"I10\",\n                                split,support.cut(5,6),trial);\n                        if(!program.equals(parent.ast)&&used.add(program.toString())){\n","                        trial.put(\"cuts\",Arrays.asList(start,fit,split,end));\n                        var program=PreferenceDiscoveryR24.derive(c,parent.ast,start,fit,split,end,trial,true);\n                        if(!program.equals(parent.ast)&&used.add(program.toString())){\n");
            body=revert369(body,"                trial.put(\"readoutUnits\",readoutCost);\n                var candidate=PreferenceDiscoveryR24.attach(c,best.n,start,fit,freeze,end,trial);\n                program=BoardActionPairR24.challenge(this,best.n,candidate,null,family,freeze,late,trial);\n            }else trial.put(\"preferenceR24\",\"WAIT_BUDGET\");\n","                trial.put(\"readoutUnits\",readoutCost);\n                program=PreferenceDiscoveryR24.attach(c,best.n,start,fit,freeze,end,trial);\n            }else trial.put(\"preferenceR24\",\"WAIT_BUDGET\");\n");
        }
        if("BoardProcessNoteR24".equals(name)){
            body=revert369(body,"        BoardOrderAuditR24.describe(out,m,ordered);\n        BoardActionPairR24.append(out,m);\n        if(m.containsKey(\"siteContest\")){\n","        BoardOrderAuditR24.describe(out,m,ordered);\n        if(m.containsKey(\"siteContest\")){\n");
            body=revert369(body,"        }\n        var note=new LinkedHashMap<String,Object>();\n        BoardActionPairR24.publish(note,studies);\n        if(note.isEmpty()&&reached.isEmpty()&&!stats.containsKey(BoardFeedbackR24.KEY))return;\n        note.put(\"abi\",ABI);note.put(\"generation\",gen);note.put(\"dataset\",dataset);\n","        }\n        if(reached.isEmpty()&&!stats.containsKey(BoardFeedbackR24.KEY))return;\n        var note=new LinkedHashMap<String,Object>();\n        note.put(\"abi\",ABI);note.put(\"generation\",gen);note.put(\"dataset\",dataset);\n");
        }
        if("BoardReceiptR24".equals(name)){
            body=revert369(body,"    }\n    /** One verified original per issue, in the immutable order returned by\n     * the ledger. Signals without a result and deliberate abstentions never\n     * enter a hit-rate denominator. Other nine rows are diagnostics only. */\n    public static final class Positions {\n        public final int distinct,changes,signals,hits,waiting,abstained;\n        private final int[] count=new int[10],active=new int[10],won=new int[10],pending=new int[10];\n        private Positions(java.util.List<BoardReceiptR24> list){\n            int n=0,prior=0,switched=0,total=0,wins=0,open=0,skip=0;\n            var seen=new java.util.HashSet<Long>();\n            for(var b:list){\n                int i=b.position-1;\n                if(i<0||i>=10||!seen.add(b.ordinal))\n                    throw new IllegalArgumentException(\"R24_BOARD_DUPLICATE_OR_SITE\");\n                if(count[i]++==0)n++;\n                if(prior!=0&&prior!=b.position)switched++;\n                prior=b.position;\n                if(!b.acted){skip++;continue;}\n                if(!b.settled){pending[i]++;open++;continue;}\n                active[i]++;total++;\n                if(b.hit){won[i]++;wins++;}\n            }\n            distinct=n;changes=switched;signals=total;hits=wins;waiting=open;abstained=skip;\n        }\n        public int forecasts(int row){return count[row];}\n        public int actions(int row){return active[row];}\n        public int wins(int row){return won[row];}\n        public int waiting(int row){return pending[row];}\n        public String summary(){\n            return \"本页原选覆盖 \"+distinct+\"/10 位    相邻记录换位 \"+changes+\" 次\"+\n                    \"\\n已结信号 \"+signals+\"    命中 \"+hits+\"    待结 \"+waiting+\"    跳过 \"+abstained;\n        }\n    }\n    public static Positions positions(java.util.List<BoardReceiptR24> list){return new Positions(list);}\n    private static final class Half {\n","    }\n    private static final class Half {\n");
        }
        if("DiscoveryPagesR24".equals(name)){
            body=revert369(body,"    static boolean keep(String key){\n        if(BoardNominationR24.KEY.equals(key)||BoardTimingR24.KEY.equals(key)||BoardProcessNoteR24.KEY.equals(key))return true;\n        if(PathStudyR24.keep(key)||RankDestinationNoteR24.KEY.equals(key)||DiscoveryTurnR24.KEY.equals(key)||StableSelectionR24.KEY.equals(key)||ActionDriftLedgerR24.KEY.equals(key))return true;\n","    static boolean keep(String key){\n        if(BoardTimingR24.KEY.equals(key)||BoardProcessNoteR24.KEY.equals(key))return true;\n        if(PathStudyR24.keep(key)||RankDestinationNoteR24.KEY.equals(key)||DiscoveryTurnR24.KEY.equals(key)||StableSelectionR24.KEY.equals(key)||ActionDriftLedgerR24.KEY.equals(key))return true;\n");
        }
        if("EvolutionLoopR27".equals(name)){
            body=revert369(body,"        h.put(\"status\",pendingConfirmation == null ? \"INSUFFICIENT\" : \"FROZEN_PENDING_EXTERNAL\");\n        h.put(\"reason\",champion == null ? \"NO_CHAMPION\" : !offered ? \"NO_ALL_POSITION_NOMINATION\" :\n                pendingConfirmation == null ? \"HOLDOUT_UNAVAILABLE\" : \"AWAITING_INDEPENDENT_CONFIRMATION\");\n        if (pendingConfirmation != null) h.put(\"taskKey\",pendingConfirmation.key);\n","        h.put(\"status\",pendingConfirmation == null ? \"INSUFFICIENT\" : \"FROZEN_PENDING_EXTERNAL\");\n        h.put(\"reason\",champion == null ? \"NO_CHAMPION\" : pendingConfirmation == null ? \"HOLDOUT_UNAVAILABLE\" : \"AWAITING_INDEPENDENT_CONFIRMATION\");\n        if (pendingConfirmation != null) h.put(\"taskKey\",pendingConfirmation.key);\n");
            body=revert369(body,"    void stepHoldout() {\n        // A separate, already-owned comparison can still be replayed with\n        // its original scalar contract. Every running generation reaches\n        // this point at step six with a closed selection and a nomination.\n        boolean cohort=step==6||genStats.containsKey(StableSelectionR24.KEY)||genStats.containsKey(BoardNominationR24.KEY);\n        boolean offered=!cohort||BoardNominationR24.ready(this,genStats);\n        completeControlsR24();\n        pendingConfirmation=offered?FrozenConfirmationR30.freeze(this,clock.now()):null;\n        if (pendingConfirmation != null) creation.record(familyR31(champion), \"confirmQueued\", 1);\n","    void stepHoldout() {\n        completeControlsR24();\n        pendingConfirmation = FrozenConfirmationR30.freeze(this,clock.now());\n        if (pendingConfirmation != null) creation.record(familyR31(champion), \"confirmQueued\", 1);\n");
            body=revert369(body,"        StableSelectionR24.record(genStats,population,r,generation,ctx.data.datasetHash);\n        // Retain the complete stability table (including scalar controls)\n        // for research. Only a whole-board program may start a new challenge.\n        Member best=new BoardNominationR24.Decision(this).record(genStats);\n        if(best!=null&&(champion==null||!best.hash().equals(champion.policyHash()))){\n            previousChampion=champion;previousTau=championTau;\n            champion=best.spec;championTau=best.tau;\n        }\n        // The exploration restart counter still measures the original\n","        StableSelectionR24.record(genStats,population,r,generation,ctx.data.datasetHash);\n        if (!population.isEmpty()) { Member best = population.get(0); if (champion == null || !best.hash().equals(champion.policyHash())) { previousChampion = champion; previousTau = championTau; champion = best.spec; championTau = best.tau; } }\n        // The exploration restart counter still measures the original\n");
        }
        if("ResearchSheetR24".equals(name)){
            body=revert369(body,"        StableSelectionR24.append(text,r,gen,source);\n        BoardNominationR24.append(text,r,gen,source);\n        ActionDriftLedgerR24.append(text,r,gen,source);\n","        StableSelectionR24.append(text,r,gen,source);\n        ActionDriftLedgerR24.append(text,r,gen,source);\n");
            body=revert369(body,"    private static boolean any(Map<String,Object> m){\n        if(m.containsKey(BoardNominationR24.KEY)||m.containsKey(BoardTimingR24.KEY)||m.containsKey(BoardProcessNoteR24.KEY))return true;\n        if(m.containsKey(PathStudyR24.PLAN)||m.containsKey(PathStudyR24.RESULT)||m.containsKey(RankDestinationNoteR24.KEY)||m.containsKey(DiscoveryTurnR24.KEY)||m.containsKey(StableSelectionR24.KEY)||m.containsKey(ActionDriftLedgerR24.KEY))return true;\n","    private static boolean any(Map<String,Object> m){\n        if(m.containsKey(BoardTimingR24.KEY)||m.containsKey(BoardProcessNoteR24.KEY))return true;\n        if(m.containsKey(PathStudyR24.PLAN)||m.containsKey(PathStudyR24.RESULT)||m.containsKey(RankDestinationNoteR24.KEY)||m.containsKey(DiscoveryTurnR24.KEY)||m.containsKey(StableSelectionR24.KEY)||m.containsKey(ActionDriftLedgerR24.KEY))return true;\n");
        }
        return body.getBytes(UTF_8);
    }
    @Test public void jointArchiveGeneration379IsPinned() throws Exception {
        Path root=R27TestSupport.root().toPath().resolve(ROOT+"strategyv2");
        String[][] reviewed={
                {"BoardActionPairR24","e4869b4b1858eb9a47036198f165be80a1f2beab26c2379a69dd5145ae117683"},
                {"BoardGrowthR24","cbe8c1aba47935025be5b8c57d440e39ca071d3442d9b2bc5020ba7f2123f959"},
                {"BoardNominationR24","300ec1443f48bb1f2931d29e4673079742e36d2d261bdadec1861bf49c20beb5"},
                {"BoardProcessNoteR24","84041157950bb64beef8f1a216906b5075bf1ce675ccc472c505c80f5bb2d699"},
                {"BoardReceiptR24","72dde914a5bd4d492a4492a9f85d045fc69a127b06db0dfa321b42702bea7be7"},
                {"DiscoveryPagesR24","d7dfc9fde332611601af3355936ee7175e41341d7fdd95ab460772aceccbf000"},
                {"EvolutionLoopR27","d59ed0fd659ebd09a2f3ee72968ad603ab4bb3cc455aaf004b0ff3d40bc215f8"},
                {"ResearchSheetR24","85b4f0fe0930bc1d6caa6f37b536217c53f80c7bc7f2c4608f0d74b76f962a31"}
        };
        for(String[] x:reviewed){
            byte[] source=ReviewedDelta35Test.from414("strategyv2/"+x[0],Files.readAllBytes(root.resolve(x[0]+".java")));
            source=before414(x[0],source);
            source=before413(x[0],source);
            source=before412(x[0],source);
            source=before411(x[0],source);
            source=before410(x[0],source);
            source=before409(x[0],source);
            source=before408(x[0],source);
            source=before407(x[0],source);
            source=before406(x[0],source);
            source=before405(x[0],source);
            source=before404(x[0],source);
            source=before403(x[0],source);
            source=before402(x[0],source);
            source=before401(x[0],source);
            source=before400(x[0],source);
            source=before399(x[0],source);
            source=before398(x[0],source);
            source=before397(x[0],source);
            source=before396(x[0],source);
            source=before395(x[0],source);
            source=before394(x[0],source);
            source=before393(x[0],source);
            source=before392(x[0],source);
            source=before391(x[0],source);
            source=before390(x[0],source);
            source=before389(x[0],source);
            source=before388(x[0],source);
            source=before387(x[0],source);
            source=before386(x[0],source);
            source=before385(x[0],source);
            source=before384(x[0],source);
            source=before383(x[0],source);
            source=before382(x[0],source);
            source=before381(x[0],source);
            source=before380(x[0],source);
            assertEquals(x[0],x[1],StatsR27.sha256(source));
            source[source.length/2]^=1;
            assertNotEquals(x[1],StatsR27.sha256(source));
        }
    }

    private static byte[] before380(String name,byte[] src){
        String body=new String(src,UTF_8);
        if("BoardActionNoteR24".equals(name)){
            body=revert369(body,"        var right=block(text,data.get(1),end-mid,\"后段\");\n        boolean keep=renewal?BoardActionStudyR24.renew(left,right):BoardActionStudyR24.keep(left,right);\n        if(renewal)text.append(\"\\n要求两段各至少 24 次新旧信号，新规则均达 35%，段间差小于 3 个百分点\");\n        check(keep?\"PROPOSED\".equals(state)&&tested.equals(m.get(\"policy\")):\"VETO\".equals(state)&&!m.containsKey(\"policy\"));\n","        var right=block(text,data.get(1),end-mid,\"后段\");\n        boolean keep=BoardActionStudyR24.keep(left,right);\n        check(keep?\"PROPOSED\".equals(state)&&tested.equals(m.get(\"policy\")):\"VETO\".equals(state)&&!m.containsKey(\"policy\"));\n");
            body=revert369(body,"        text.append(\"\\n\").append(program.describe());\n        boolean renewal=program.joint.kind==BoardRenewalR24.KIND;\n        check(renewal==m.containsKey(\"renewal\"));\n        if(renewal){\n            var terms=list(m.get(\"renewal\"),3);\n            int boundary=n(terms.get(0),fit);\n            var early=motion(terms.get(1),program.joint,boundary-start);\n            var later=motion(terms.get(2),program.joint,fit-boundary);\n            var all=motion(m.get(\"question\"),program.joint,fit-start);\n            check(BoardRenewalR24.Discovery.direction(early)*BoardRenewalR24.Discovery.direction(later)>0.);\n            for(int i=0;i<4;i++){\n                check(early.n[i]+later.n[i]==all.n[i]);\n                check(close(early.success[i]+later.success[i],all.success[i]));\n            }\n            text.append(\"\\n两段迁移方向一致 · 对照同期开出的其余九位\")\n                    .append(\"\\n按十位候选重叠和位置关系变化，逐期更新各窗口权重\");\n        }\n        if(\"SAME_RULE\".equals(state)){\n","        text.append(\"\\n\").append(program.describe());\n        if(\"SAME_RULE\".equals(state)){\n");
            body=revert369(body,"    }\n    private static BoardActionStudyR24.Table motion(Object raw,BoardTimingR24.Form form,int length){\n        var row=list(JsonR27.parse(JsonR27.write(raw)),6);\n        var question=new BoardActionStudyR24.Table(BoardRenewalR24.KIND,form.a,form.b);\n        check(n(row.get(0),100)==question.law&&n(row.get(1),10)==form.a&&n(row.get(2),10)==form.b);\n        var counts=list(row.get(3),4);var sums=list(row.get(4),4);\n        double total=0.;\n        for(int j=0;j<4;j++){\n            double w=question.n[j]=finite(counts.get(j)),v=question.success[j]=finite(sums.get(j));\n            check(w>=8.&&w==Math.rint(w)&&Math.abs(v)<=w+1e-8);\n            total+=w;\n        }\n        check(total<=length&&close(question.evidence(),finite(row.get(5))));\n        return question;\n    }\n    static void append(StringBuilder text,Map<String,Object> record,int gen,String source){\n","    }\n    static void append(StringBuilder text,Map<String,Object> record,int gen,String source){\n");
        }
        if("BoardActionStudyR24".equals(name)){
            body=revert369(body,"            trial.put(\"tested\",next.policyHash());\n            boolean supported=best.law==BoardRenewalR24.KIND?renew(left,right):keep(left,right);\n            if(!supported){trial.put(\"state\",\"VETO\");return null;}\n            trial.put(\"state\",\"PROPOSED\");trial.put(\"policy\",next.policyHash());\n","            trial.put(\"tested\",next.policyHash());\n            if(!keep(left,right)){trial.put(\"state\",\"VETO\");return null;}\n            trial.put(\"state\",\"PROPOSED\");trial.put(\"policy\",next.policyHash());\n");
            body=revert369(body,"                if((t&31)==0)CooperativeContinuationR26.poll();\n                if(!g.allowed(t,first)||baseline.skipped[t])continue;\n                fit.add(tape,t,d.draws[t]);\n                if(change!=null&&t>start&&d.consecutive(t,1)&&!baseline.skipped[t-1]&&\n                        g.allowed(t,t<change.cut?change.cut:first))change.add(tape,t,d.draws[t]);\n            }\n            trial.put(\"samples\",fit.count);\n            var best=change==null?null:change.choose();\n            if(best==null)best=fit.nominate();\n            else trial.put(\"renewal\",Arrays.asList(change.cut,change.winner[0].record(),change.winner[1].record()));\n            if(best==null){trial.put(\"state\",\"NO_INTERACTION\");return null;}\n","                if((t&31)==0)CooperativeContinuationR26.poll();\n                if(g.allowed(t,first)&&!baseline.skipped[t])fit.add(tape,t,d.draws[t]);\n            }\n            trial.put(\"samples\",fit.count);\n            var best=fit.nominate();\n            if(best==null){trial.put(\"state\",\"NO_INTERACTION\");return null;}\n");
            body=revert369(body,"            var fit=new Fit(rank,BoardContrastR24.member(p.ast));\n            var change=rank?new BoardRenewalR24.Discovery(clock.cut(1,4)):null;\n            trial.put(\"rankEligible\",rank);\n","            var fit=new Fit(rank,BoardContrastR24.member(p.ast));\n            trial.put(\"rankEligible\",rank);\n");
            body=revert369(body,"        long base=CreationBudgetR31.costUnits(p,n);\n        long estimate=base+(Math.max(BoardOpportunityR24.COST,BoardRenewalR24.COST)+4096L)*n;\n        boolean rank=g.budget.quoteR24(estimate,estimate,false);\n","        long base=CreationBudgetR31.costUnits(p,n);\n        long estimate=base+(BoardOpportunityR24.COST+4096L)*n;\n        boolean rank=g.budget.quoteR24(estimate,estimate,false);\n");
            body=revert369(body,"    }\n    static boolean renew(Comparison middle,Comparison last){\n        if(!keep(middle,last))return false;\n        for(var c:Arrays.asList(middle,last)){\n            if(c.after<24||c.base<24||100*c.afterWins<WinEnvelopeR24.MIN*c.after||\n                    100*(c.afterWins-c.beforeWins)<=WinEnvelopeR24.MIN*(c.after-c.base))return false;\n        }\n        long gap=Math.abs((long)middle.afterWins*last.after-(long)last.afterWins*middle.after);\n        return 100*gap<3L*middle.after*last.after;\n    }\n    static boolean keep(Comparison middle,Comparison last){\n","    }\n    static boolean keep(Comparison middle,Comparison last){\n");
        }
        if("BoardNominationR24".equals(name)){
            body=revert369(body,"\n    static boolean contender(EvolutionLoopR27.Member m,EvalContextR27 c){\n        if(!BoardProgramR24.root(m.spec))return false;\n","\n    private static boolean contender(EvolutionLoopR27.Member m,EvalContextR27 c){\n        if(!BoardProgramR24.root(m.spec))return false;\n");
        }
        if("BoardTimingR24".equals(name)){
            body=revert369(body,"    boolean accept(boolean ranked,boolean reference){\n        if(renewal!=null)return renewal.decide(ranked,reference,learned,predicted);\n        if(opportunity!=null)return opportunity.decide(ranked,reference,learned);\n","    boolean accept(boolean ranked,boolean reference){\n        if(opportunity!=null)return opportunity.decide(ranked,reference,learned);\n");
            body=revert369(body,"        r.baseline=Math.min(1.,mass);\n        if(opportunity!=null||renewal!=null){\n            double value=renewal!=null?renewal.issue(this,r,t):opportunity.issue(this,r,t);\n            retain(r,t);return value;\n","        r.baseline=Math.min(1.,mass);\n        if(opportunity!=null){\n            double value=opportunity.issue(this,r,t);\n            retain(r,t);return value;\n");
            body=revert369(body,"        if(!d.legacyIdentityR31&&now<=0)return;\n        if(renewal!=null)renewal.tick();\n        else if(opportunity==null)for(Bank b:bank)b.tick();\n        else opportunity.tick();\n","        if(!d.legacyIdentityR31&&now<=0)return;\n        if(opportunity==null)for(Bank b:bank)b.tick();\n        else opportunity.tick();\n");
            body=revert369(body,"            int hit=(field.rows.members(then,site)>>>(number-1))&1;\n            if(renewal!=null)renewal.settle(this,q,hit,t-then-1);\n            else opportunity.settle(this,q,hit,t-then-1);\n            learned++;\n","            int hit=(field.rows.members(then,site)>>>(number-1))&1;\n            opportunity.settle(this,q,hit,t-then-1);\n            learned++;\n");
            body=revert369(body,"        check(then<t&&site>=0&&site<K);\n        if(opportunity!=null||renewal!=null){\n            int number=labels[then][site];\n","        check(then<t&&site>=0&&site<K);\n        if(opportunity!=null){\n            int number=labels[then][site];\n");
            body=revert369(body,"        opportunity=form.kind==BoardOpportunityR24.KIND?new BoardOpportunityR24():null;\n        renewal=form.kind==BoardRenewalR24.KIND?new BoardRenewalR24():null;\n        learned=0;pending.clear();Arrays.fill(ownership,1./ownership.length);\n","        opportunity=form.kind==BoardOpportunityR24.KIND?new BoardOpportunityR24():null;\n        learned=0;pending.clear();Arrays.fill(ownership,1./ownership.length);\n");
            body=revert369(body,"    BoardOpportunityR24 opportunity;\n    BoardRenewalR24 renewal;\n    int learned,last=-1;\n","    BoardOpportunityR24 opportunity;\n    int learned,last=-1;\n");
            body=revert369(body,"        BoardOpportunityR24.Issued rank;\n        BoardRenewalR24.Issued renewal;\n        Record(int issued,long at){t=issued;due=at;}\n","        BoardOpportunityR24.Issued rank;\n        Record(int issued,long at){t=issued;due=at;}\n");
            body=revert369(body,"            kind=code[1];a=code[2];b=code[3];\n            check((kind==BoardRenewalR24.KIND||kind==BoardOpportunityR24.KIND||kind>=0&&kind<LABELS.length)&&a>=0&&a<b&&b<BoardRowsR24.N);\n        }\n        String label(){\n            String name=kind==BoardRenewalR24.KIND?BoardRenewalR24.LABEL:\n                    kind==BoardOpportunityR24.KIND?BoardOpportunityR24.LABEL:LABELS[kind];\n            return name+\" · \"+BoardRowsR24.AXES[a]+\" × \"+BoardRowsR24.AXES[b]+\n","            kind=code[1];a=code[2];b=code[3];\n            check((kind==BoardOpportunityR24.KIND||kind>=0&&kind<LABELS.length)&&a>=0&&a<b&&b<BoardRowsR24.N);\n        }\n        String label(){\n            String name=kind==BoardOpportunityR24.KIND?BoardOpportunityR24.LABEL:LABELS[kind];\n            return name+\" · \"+BoardRowsR24.AXES[a]+\" × \"+BoardRowsR24.AXES[b]+\n");
        }
        if("RuleProgramR24".equals(name)){
            body=revert369(body,"    int setCost(){\n        if(joint!=null&&joint.kind==BoardRenewalR24.KIND)return BoardRenewalR24.COST;\n        if(joint!=null)return joint.kind==BoardOpportunityR24.KIND?BoardOpportunityR24.COST:BoardTimingR24.COST;\n","    int setCost(){\n        if(joint!=null)return joint.kind==BoardOpportunityR24.KIND?BoardOpportunityR24.COST:BoardTimingR24.COST;\n");
        }
        return body.getBytes(UTF_8);
    }
    @Test public void jointArchiveGeneration380IsPinned() throws Exception {
        Path root=R27TestSupport.root().toPath().resolve(ROOT+"strategyv2");
        String[][] reviewed={
                {"BoardActionNoteR24","244f140d39de525483708c7ea7c549293049b16586ceec4a065bd5bad2c52be0"},
                {"BoardActionStudyR24","ad0c1ab2887331e04aa7c1df738405a78c43440a6965914791a66a00c9529296"},
                {"BoardCoverageR24","19a0a713af4a98256954880c950d334e5acaaeace51c62f41a7ff9f725d25263"},
                {"BoardNominationR24","82242efed5433d2de164053cff7b8db97943cf124c5a72ce4871b9f0a1ce06c0"},
                {"BoardRenewalR24","d7afecc8a74afc90b453fb1d24d6fcb557185820612cb40305b9f7fdf12781e3"},
                {"BoardTimingR24","508d4eee1ec9b9eea1856c4d7f70db851fd048382dccc5acfa2eca00609ffaf3"},
                {"ObserverPublicationStoreR31","d1878fca9756be322142698ef358418318137bcaa6a0c382c22702e73ffa79f3"},
                {"ObserverTrajectoryR24","157cceb37be735f7bccc4148fae74f8655d6d8d615ed16d7d7689907fe151af5"},
                {"RuleProgramR24","fa22e873d9c2bc8ed7f1052ad2d0c62f20d8e639d1379bf506d569bd6b4d1f5c"}
        };
        for(String[] x:reviewed){
            byte[] source=ReviewedDelta35Test.from414("strategyv2/"+x[0],Files.readAllBytes(root.resolve(x[0]+".java")));
            source=before414(x[0],source);
            source=before413(x[0],source);
            source=before412(x[0],source);
            source=before411(x[0],source);
            source=before410(x[0],source);
            source=before409(x[0],source);
            source=before408(x[0],source);
            source=before407(x[0],source);
            source=before406(x[0],source);
            source=before405(x[0],source);
            source=before404(x[0],source);
            source=before403(x[0],source);
            source=before402(x[0],source);
            source=before401(x[0],source);
            source=before400(x[0],source);
            source=before399(x[0],source);
            source=before398(x[0],source);
            source=before397(x[0],source);
            source=before396(x[0],source);
            source=before395(x[0],source);
            source=before394(x[0],source);
            source=before393(x[0],source);
            source=before392(x[0],source);
            source=before391(x[0],source);
            source=before390(x[0],source);
            source=before389(x[0],source);
            source=before388(x[0],source);
            source=before387(x[0],source);
            source=before386(x[0],source);
            source=before385(x[0],source);
            source=before384(x[0],source);
            source=before383(x[0],source);
            source=before382(x[0],source);
            source=before381(x[0],source);
            assertEquals(x[0],x[1],StatsR27.sha256(source));
            source[source.length/2]^=1;
            assertNotEquals(x[1],StatsR27.sha256(source));
        }
    }

    private static byte[] before381(String name,byte[] src){
        String body=new String(src,UTF_8);
        return body.getBytes(UTF_8);
    }
    @Test public void jointArchiveGeneration381IsPinned() throws Exception {
        Path root=R27TestSupport.root().toPath().resolve(ROOT+"strategyv2");
        String[][] reviewed={
                {"ActionScopeR24","1bfb224d508ec946160e36be067a9ae065d185830168ca603e8eb1123b33f281"},
                {"ActiveIngredientsR24","32b94f544a66f07e480463a39fb35f68c80428dd9fdf15bdcc7deeddda320b4a"},
                {"AtomWorldR27","ed7bd6f2b4494d31634cddf5441e8ba6b866693c71d091be9c9cea652f907e23"},
                {"BoardIngredientsR24","17e2f5d0ae83dd8eccc09bfc1bf080f4c479ed5c73cb18af8432cedfbb7c4318"},
                {"BoardMatrixR24","a0e0bcba9e1da9a0bcfa308aadf54f2ef1a839791acf3a0f26d90727df122425"},
                {"BoardMoleculeR24","d2ee9f9cd5230fce3ad3a789a49009feb9b9021155ffdf59ab58a50f481b0680"},
                {"DerivedAtomR27","5d680113322d42032456a6d816add3620be0cb274696f690cfd23949751573b1"},
                {"IdeaFamilyR27","6c0364c6bb229db5a8a923e93d4ea19162aa49bb2db5c7539dc9ffb2d0ec7dd1"},
                {"MoleculeProofR24","c642c0a2f6028ddcbc553c7e6b5d283d383740ccebc532099e21cae9900eef20"},
                {"ResearchBytesR24","354e3746a1e2b88770be7fede53905a794871e5fbe9eac155cd63c7b5206b82d"},
                {"ResearchContextR30R1","31ea09059e0e1058e42862246886e5995b5685a28c7a4f5fbc6d51fbbf6c96c0"},
                {"ResearchObservatoryR30R1","07e1c0e70968f6400307ebde3db28cbe6d1262fdc7becaf8edf09641bd78dc8d"},
                {"ResearchRotationR24","e4a5ecaf6114d9f94330f666a0aee80b85d1c293aa01d4ca3c29786b66c5b75d"},
                {"ResearchSchemaR30R1","1adf50e64b5d048cfb040bad4ddbe7b86032c3594488f3f8553160e146466130"},
                {"RuntimeR27","02399a60393c897f3c90aadf5636192982b25c3838f9d6c5d420d4909c74732d"}
        };
        for(String[] x:reviewed){
            byte[] source=ReviewedDelta35Test.from414("strategyv2/"+x[0],Files.readAllBytes(root.resolve(x[0]+".java")));
            source=before414(x[0],source);
            source=before413(x[0],source);
            source=before412(x[0],source);
            source=before411(x[0],source);
            source=before410(x[0],source);
            source=before409(x[0],source);
            source=before408(x[0],source);
            source=before407(x[0],source);
            source=before406(x[0],source);
            source=before405(x[0],source);
            source=before404(x[0],source);
            source=before403(x[0],source);
            source=before402(x[0],source);
            source=before401(x[0],source);
            source=before400(x[0],source);
            source=before399(x[0],source);
            source=before398(x[0],source);
            source=before397(x[0],source);
            source=before396(x[0],source);
            source=before395(x[0],source);
            source=before394(x[0],source);
            source=before393(x[0],source);
            source=before392(x[0],source);
            source=before391(x[0],source);
            source=before390(x[0],source);
            source=before389(x[0],source);
            source=before388(x[0],source);
            source=before387(x[0],source);
            source=before386(x[0],source);
            source=before385(x[0],source);
            source=before384(x[0],source);
            source=before383(x[0],source);
            source=before382(x[0],source);
            assertEquals(x[0],x[1],StatsR27.sha256(source));
            source[source.length/2]^=1;
            assertNotEquals(x[1],StatsR27.sha256(source));
        }
    }

    private static byte[] before382(String name,byte[] src){
        String body=new String(src,UTF_8);
        if("BoardActionPairR24".equals(name)){
            body=revert369(body,"            check(from<mid&&mid<end&&mid-from==a.rows+a.missing&&end-mid==b.rows+b.missing);\n            boolean signal=p.containsKey(\"signalRepair\");\n            check(!signal||BoardSignalR24.ABI.equals(p.get(\"signalRepair\")));\n            check(retain(a,b,signal)==APPLIED.equals(state));\n            tested++;if(APPLIED.equals(state))accepted++;\n","            check(from<mid&&mid<end&&mid-from==a.rows+a.missing&&end-mid==b.rows+b.missing);\n            check(retain(a,b)==APPLIED.equals(state));\n            tested++;if(APPLIED.equals(state))accepted++;\n");
            body=revert369(body,"            paired.put(\"before\",left.values());paired.put(\"after\",right.values());\n            boolean ok=retain(left,right,signal);\n            paired.put(\"state\",ok?APPLIED:VETO);\n","            paired.put(\"before\",left.values());paired.put(\"after\",right.values());\n            boolean ok=retain(left,right);\n            paired.put(\"state\",ok?APPLIED:VETO);\n");
            body=revert369(body,"        paired.put(\"scope\",\"H_TRAIN\");paired.put(\"abi\",ABI);\n        boolean signal=BoardSignalR24.member(chosen);\n        if(signal)paired.put(\"signalRepair\",BoardSignalR24.ABI);\n        paired.put(\"original\",old.policyHash());paired.put(\"derived\",next.policyHash());\n","        paired.put(\"scope\",\"H_TRAIN\");paired.put(\"abi\",ABI);\n        paired.put(\"original\",old.policyHash());paired.put(\"derived\",next.policyHash());\n");
            body=revert369(body,"\n    static boolean retain(Window early,Window late,boolean signal){\n        if(!retain(early,late))return false;\n        if(!signal)return true;\n        // A new signal-conditioned repair needs its own positive bands.\n        // A less bad late segment or merely fewer attempts cannot pass.\n        long a=early.actions(),b=late.actions();\n        return 100L*early.childHits>=MIN*a&&100L*late.childHits>=MIN*b&&\n                100L*Math.abs(early.childHits*b-late.childHits*a)<3L*a*b;\n    }\n\n    static Window compare(BoardGrowthR24 g,ReplayEvaluatorR27.Trace parent,ReplayEvaluatorR27.Trace child,int start,int limit){\n","\n    static Window compare(BoardGrowthR24 g,ReplayEvaluatorR27.Trace parent,ReplayEvaluatorR27.Trace child,int start,int limit){\n");
        }
        if("BoardFieldR24".equals(name)){
            body=revert369(body,"        if(BoardAssignmentR24.covers(n)&&!BoardBlendR24.blend(n))base+=8L*(end+2);\n        if(BoardSignalR24.member(n))base+=(BoardBlendR24.blend(n)?2L:1L)*(24L<<10);\n        if(!BoardRoutingR24.member(n))return base;\n","        if(BoardAssignmentR24.covers(n)&&!BoardBlendR24.blend(n))base+=8L*(end+2);\n        if(!BoardRoutingR24.member(n))return base;\n");
            body=revert369(body,"                        alignment instanceof BoardProcessR24?((BoardProcessR24)alignment).shares(alpha):alpha;\n                tape.last=new Frame(t,d.ordinals[t],physical,receipts,p,rank,q.masks,shown,version,BoardReferenceR24.capture(q));\n            }\n","                        alignment instanceof BoardProcessR24?((BoardProcessR24)alignment).shares(alpha):alpha;\n                tape.last=new Frame(t,d.ordinals[t],physical,receipts,p,rank,q.masks,shown,version);\n            }\n");
            body=revert369(body,"            tape.position[t]=(byte)physical;tape.scored++;\n            if(preference!=null&&(q.signal!=null||preference.route!=null&&q.ballot!=null)){\n                if(tape.originalSite==null)tape.originalSite=new byte[tape.position.length];\n                int origin=q.signal==null?q.ballot.pick[BoardRoutingR24.ANCHOR]:q.signal.anchor;\n                tape.originalSite[t]=(byte)(origin+1);\n            }\n","            tape.position[t]=(byte)physical;tape.scored++;\n            if(preference!=null&&preference.route!=null&&q.ballot!=null){\n                if(tape.originalSite==null)tape.originalSite=new byte[tape.position.length];\n                tape.originalSite[t]=(byte)(q.ballot.pick[BoardRoutingR24.ANCHOR]+1);\n            }\n");
            body=revert369(body,"            if(ordered)((BoardAssignmentR24)alignment).choice.compare(q.order,rank);\n            if(preference!=null)preference.predict(q,p,alpha,rank,d.ordinals[q.issued]);\n            if(ordered)for(int i=0;i<K;i++)rank[i]=Math.max(-2.,rank[i]);\n","            if(ordered)((BoardAssignmentR24)alignment).choice.compare(q.order,rank);\n            if(preference!=null)preference.predict(q,p,alpha,rank);\n            if(ordered)for(int i=0;i<K;i++)rank[i]=Math.max(-2.,rank[i]);\n");
            body=revert369(body,"            Arrays.fill(q.masks,0);q.energy=0.;\n            // This ticket has left the pending queue or never entered it.\n            if(q.signal!=null)q.signal.time=-1;\n        }\n","            Arrays.fill(q.masks,0);q.energy=0.;\n        }\n");
            body=revert369(body,"        BoardRoutingR24.Ballot ballot;\n        BoardSignalR24.Stamp signal;\n        BoardContestR24.Snapshot contest;\n","        BoardRoutingR24.Ballot ballot;\n        BoardContestR24.Snapshot contest;\n");
            body=revert369(body,"        Frame(int t,long o,int chosen,int count,double[] p,double[] rank,int[] k,double[] a,long session){\n            this(t,o,chosen,count,p,rank,k,a,session,null);\n        }\n        Frame(int t,long o,int chosen,int count,double[] p,double[] rank,int[] k,double[] a,long session,\n              BoardReferenceR24 prior){\n            reference=prior;\n            index=t;ordinal=o;selected=chosen;settled=count;modelVersion=session;\n","        Frame(int t,long o,int chosen,int count,double[] p,double[] rank,int[] k,double[] a,long session){\n            index=t;ordinal=o;selected=chosen;settled=count;modelVersion=session;\n");
            body=revert369(body,"        final int[] masks;\n        final BoardReferenceR24 reference;\n        Frame(int t,long o,int chosen,int count,double[] p,double[] rank,int[] k,double[] a){\n","        final int[] masks;\n        Frame(int t,long o,int chosen,int count,double[] p,double[] rank,int[] k,double[] a){\n");
        }
        if("BoardGrowthR24".equals(name)){
            body=revert369(body,"                        if(!program.equals(parent.ast)&&used.add(program.toString())){\n                            String why=explain(program)+\" · 仅用原评分产生信号的日期学习十位差异，两段分开核对父策略和新策略\";\n                            var p=policy(program,IdeaFamilyR27.meta(\"I10\",\"REPAIR\",generation,rng.state,why,id));\n","                        if(!program.equals(parent.ast)&&used.add(program.toString())){\n                            String why=explain(program)+\" · 比较父策略原选位与另九位的可挽回失误和原有命中\";\n                            var p=policy(program,IdeaFamilyR27.meta(\"I10\",\"REPAIR\",generation,rng.state,why,id));\n");
            body=revert369(body,"            long units=(BoardAdaptiveR24.supports(law)||BoardAssignmentR24.kind(law)||BoardProcessR24.supports(law)?32768L:structured(law)?24576L:7168L)*n;\n            units+=(BoardSignalR24.member(parent.ast)?BoardSignalR24.WORK:512L)*n;\n            if(budget.quoteR24(units,units,false)){\n","            long units=(BoardAdaptiveR24.supports(law)||BoardAssignmentR24.kind(law)||BoardProcessR24.supports(law)?32768L:structured(law)?24576L:7168L)*n;\n            if(budget.quoteR24(units,units,false)){\n");
            body=revert369(body,"        // including the immutable equal-weight rival in the same pass.\n        long cost=(3L*BoardFieldR24.WORK+(BoardSignalR24.member(origin)?2L*BoardSignalR24.WORK:0))*n;\n        if(!budget.quoteR24(cost,cost,false))return null;\n","        // including the immutable equal-weight rival in the same pass.\n        long cost=3L*BoardFieldR24.WORK*n;\n        if(!budget.quoteR24(cost,cost,false))return null;\n");
        }
        if("BoardOriginalR24".equals(name)){
            body=revert369(body,"                if(!page.accepts(item)){page.valid.remove(f.issue);continue;}\n                if(receipts!=null)receipts.add(new BoardReceiptR24(frame,item,BoardReferenceR24.read(q,frame.selected)));\n                if(page.last==null){page.last=frame;page.latest=f.issue;}\n","                if(!page.accepts(item)){page.valid.remove(f.issue);continue;}\n                if(receipts!=null)receipts.add(new BoardReceiptR24(frame,item));\n                if(page.last==null){page.last=frame;page.latest=f.issue;}\n");
            body=revert369(body,"        for(RankedResultR24.Observation x:rows)wanted.put(x.issue,x);\n        try(Cursor q=db.rawQuery(BoardReferenceR24.withReference(db,SELECT)+\"AND f.target_ordinal<? ORDER BY f.target_ordinal DESC LIMIT ?\",\n                new String[]{id,String.valueOf(before),String.valueOf(rows.size())},cancel)){\n","        for(RankedResultR24.Observation x:rows)wanted.put(x.issue,x);\n        try(Cursor q=db.rawQuery(SELECT+\"AND f.target_ordinal<? ORDER BY f.target_ordinal DESC LIMIT ?\",\n                new String[]{id,String.valueOf(before),String.valueOf(rows.size())},cancel)){\n");
            body=revert369(body,"                policy,source,rev,schema,data,proof,id,t,issue,deadline,site,a,b,c,act,raw);\n        if(f.reference!=null)f.reference.append(q,id,t,proof,site);\n    }\n","                policy,source,rev,schema,data,proof,id,t,issue,deadline,site,a,b,c,act,raw);\n    }\n");
        }
        if("BoardPreferenceR24".equals(name)){
            body=revert369(body,"        for(int i=0;i<K;i++)if((q.masks[i]&(1<<(label[i]-1)))!=0)hits|=1<<i;\n        if(signal!=null)signal.settle(q,hits,t);\n        double mean=Integer.bitCount(hits)/(double)K;\n","        for(int i=0;i<K;i++)if((q.masks[i]&(1<<(label[i]-1)))!=0)hits|=1<<i;\n        double mean=Integer.bitCount(hits)/(double)K;\n");
            body=revert369(body,"        if(route!=null)route.predict(q,basis.v,r.x,rank);\n        if(signal!=null)signal.predict(q,ordinal,p,r.x,rank);\n    }\n","        if(route!=null)route.predict(q,basis.v,r.x,rank);\n    }\n");
            body=revert369(body,"    void predict(Ticket q,double[] p,double[] alpha,double[] rank){\n        predict(q,p,alpha,rank,q.issued);\n    }\n    void predict(Ticket q,double[] p,double[] alpha,double[] rank,long ordinal){\n        if(q.duel==null)q.duel=new Receipt();\n","    void predict(Ticket q,double[] p,double[] alpha,double[] rank){\n        if(q.duel==null)q.duel=new Receipt();\n");
            body=revert369(body,"        this.gene=gene;\n        signal=BoardSignalR24.tagged(gene)?new BoardSignalR24():null;\n        route=signal==null&&BoardRoutingR24.enabled(gene)?new BoardRoutingR24.Learner():null;\n        for(int i=0;i<models.length;i++)models[i]=new Fit(SPANS[i]);\n","        this.gene=gene;\n        route=BoardRoutingR24.enabled(gene)?new BoardRoutingR24.Learner():null;\n        for(int i=0;i<models.length;i++)models[i]=new Fit(SPANS[i]);\n");
            body=revert369(body,"    final BoardRoutingR24.Learner route;\n    final BoardSignalR24 signal;\n    final double[] candidate=new double[K],response=new double[K],gain=new double[K],mix=new double[LEVELS];\n","    final BoardRoutingR24.Learner route;\n    final double[] candidate=new double[K],response=new double[K],gain=new double[K],mix=new double[LEVELS];\n");
            body=revert369(body,"    static String formula(int gene){\n        return (BoardSignalR24.tagged(gene)?\"同日条件选位 · \":BoardRoutingR24.enabled(gene)?\"动态次序竞选 · \":\"\")+COMPOSE[mode(gene)]+\"(\"+FACTORS[left(gene)]+\"，\"+FACTORS[right(gene)]+\")\";\n    }\n","    static String formula(int gene){\n        return (BoardRoutingR24.enabled(gene)?\"动态次序竞选 · \":\"\")+COMPOSE[mode(gene)]+\"(\"+FACTORS[left(gene)]+\"，\"+FACTORS[right(gene)]+\")\";\n    }\n");
        }
        if("BoardReceiptR24".equals(name)){
            body=revert369(body,"        for(int i=0;i<10;i++)if(included(i,opened(i)-1))n++;\n        String text=\"十位中有 \"+n+\" 位的候选包含对应开奖号\";\n        if(reference==null||!acted||reference.prior==position)return text;\n        int j=reference.prior-1;\n        return text+\"\\n换位前第 \"+(j+1)+\" 位\"+(included(j,opened(j)-1)?\"命中\":\"未中\")+\"，仅作对照\";\n    }\n","        for(int i=0;i<10;i++)if(included(i,opened(i)-1))n++;\n        return \"十位中有 \"+n+\" 位的候选包含对应开奖号\";\n    }\n");
            body=revert369(body,"    public int opened(int row){return permutation==null?0:permutation[row];}\n    public String prior(){\n        if(reference==null)return \"\";\n        String role=reference.kind==BoardReferenceR24.SIGNAL?\"同日比较\":\n                reference.kind==BoardReferenceR24.ROLE?\"次序比较\":\n                reference.kind==BoardReferenceR24.ORDER?\"校正前\":\"配对前\";\n        return \"\\n\"+role+\"    \"+(reference.prior==position?\"保留第 \"+position+\" 位\":\n                \"第 \"+reference.prior+\" 位 → 第 \"+position+\" 位\")+\n                (reference.kind==BoardReferenceR24.SIGNAL?\"    同时过线 \"+Integer.bitCount(reference.admissible)+\" 位\":\"\");\n    }\n    /** Restrict to verified signals with an actual sealed alternative.\n     * Include retained sites in both denominators. An exact comparison\n     * always uses the same result date and candidate masks for both sides.\n     */\n    public static String changes(java.util.List<BoardReceiptR24> list){\n        int all=0,n=0,before=0,after=0,switched=0,saved=0,lost=0,both=0;\n        var seen=new java.util.HashSet<Long>();\n        for(var b:list){\n            if(!b.settled||!b.acted)continue;\n            if(!seen.add(b.ordinal))return \"期次重复，暂停对照\";\n            all++;\n            if(b.reference==null)continue;\n            int j=b.reference.prior-1;\n            boolean original=b.included(j,b.opened(j)-1);\n            n++;\n            if(original)before++;\n            if(b.hit)after++;\n            if(b.position==j+1)continue;\n            switched++;\n            if(!original&&b.hit)saved++;\n            if(original&&!b.hit)lost++;\n            if(original&&b.hit)both++;\n        }\n        if(n==0)return all==0?\"暂无已结信号\":\"本页 \"+all+\" 次已结信号没有换位前原件\";\n        return String.format(Locale.ROOT,\"同一期换位对照    %d/%d 次有原件\\n\"+\n                \"调整前 %d/%d    %.2f%%\\n最终选择 %d/%d    %.2f%%    %+.2f 点\\n\"+\n                \"保留 %d 次    换位 %d 次\\n挽回 %d    丢失 %d    同中 %d    同失 %d\",\n                n,all,before,n,100.*before/n,after,n,100.*after/n,100.*(after-before)/n,\n                n-switched,switched,saved,lost,both,switched-saved-lost-both);\n    }\n    public String comparison(){\n","    public int opened(int row){return permutation==null?0:permutation[row];}\n    public String comparison(){\n");
            body=revert369(body,"    private final int[] selected,permutation;\n    private final BoardReferenceR24 reference;\n    BoardReceiptR24(BoardFieldR24.Frame board,RankedResultR24.Observation fact){\n        this(board,fact,board.reference);\n    }\n    BoardReceiptR24(BoardFieldR24.Frame board,RankedResultR24.Observation fact,BoardReferenceR24 earlier){\n        reference=earlier!=null&&earlier.valid(board.selected)?earlier:null;\n        ordinal=board.ordinal;issue=fact.issue;position=board.selected;feedback=board.settled;\n","    private final int[] selected,permutation;\n    BoardReceiptR24(BoardFieldR24.Frame board,RankedResultR24.Observation fact){\n        ordinal=board.ordinal;issue=fact.issue;position=board.selected;feedback=board.settled;\n");
        }
        if("BoardRoutingR24".equals(name)){
            body=revert369(body,"    static boolean enabled(int gene){return (gene&MARK)==MARK;}\n    static int original(int gene){\n        if(BoardSignalR24.tagged(gene))return gene^(MARK|BoardSignalR24.MARK);\n        return enabled(gene)?gene^MARK:gene;\n    }\n\n","    static boolean enabled(int gene){return (gene&MARK)==MARK;}\n    static int original(int gene){return enabled(gene)?gene^MARK:gene;}\n\n");
        }
        if("FormulaDescriptionR24".equals(name)){
            body=revert369(body,"                \"两个模型独立学习十位分配，根据先前预测的误差和分歧逐期更新融合比例。合成后统一选一位，和双亲及等权对照比较。\";\n        if(BoardProgramR24.kind(root.op))return (BoardSignalR24.member(root)?\n                \"同日条件选位。先看原选位能否产生信号，再比较同时过线的位置。开奖后按十位中实际命中的位置组合学习。短期和长期都支持才换位。\":BoardRoutingR24.member(root)?\n                \"逐期比较十位的相对次序、联合次序和整盘结构变化。对照原选位，只有两种选择命中结果不同时才调整优先级。\":\"\")+\n","                \"两个模型独立学习十位分配，根据先前预测的误差和分歧逐期更新融合比例。合成后统一选一位，和双亲及等权对照比较。\";\n        if(BoardProgramR24.kind(root.op))return (BoardRoutingR24.member(root)?\n                \"逐期比较十位的相对次序、联合次序和整盘结构变化。对照原选位，只有两种选择命中结果不同时才调整优先级。\":\"\")+\n");
        }
        if("PolicySpecR27".equals(name)){
            body=revert369(body,"            m.put(\"forecastWarmup\",24L);\n            if(BoardRoutingR24.member(ast))m.put(\"positionChoice\",BoardSignalR24.member(ast)?BoardSignalR24.ABI:\"PAIRED_ROLE_ROUTING_1\");\n            if(BoardNeuralR24.member(ast))m.put(\"jointAtomNet\",BoardNeuralR24.ABI);\n","            m.put(\"forecastWarmup\",24L);\n            if(BoardRoutingR24.member(ast))m.put(\"positionChoice\",\"PAIRED_ROLE_ROUTING_1\");\n            if(BoardNeuralR24.member(ast))m.put(\"jointAtomNet\",BoardNeuralR24.ABI);\n");
        }
        if("PreferenceDiscoveryR24".equals(name)){
            body=revert369(body,"        // equipped with the causal role contest. Old genes are immutable.\n        int gene=code(index(source),a,r,f)|BoardRoutingR24.MARK|(repair?BoardSignalR24.MARK:0);\n        info.put(\"gene\",gene);info.put(\"roleContest\",repair?BoardSignalR24.ABI:\"PAIRED_ROLE_ROUTING_1\");\n        info.put(\"state\",\"DERIVED\");info.put(\"formula\",formula(gene));\n","        // equipped with the causal role contest. Old genes are immutable.\n        int gene=code(index(source),a,r,f)|BoardRoutingR24.MARK;\n        info.put(\"gene\",gene);info.put(\"roleContest\",\"PAIRED_ROLE_ROUTING_1\");\n        info.put(\"state\",\"DERIVED\");info.put(\"formula\",formula(gene));\n");
            body=revert369(body,"            var q=stream.advance(c.labels,t,t+1<end);\n            if(repair){\n                if(t>0&&!d.consecutive(t,1))clock=new BoardSignalR24.Clock();\n                if(q==null||stream.chosen<0||!clock.take(d.ordinals[t],clock.mass(stream.p,stream.chosen)))continue;\n            }\n            if(t<fit||q==null||!d.causal.label(t)||d.causal.placeholder(t))continue;\n","            var q=stream.advance(c.labels,t,t+1<end);\n            if(t<fit||q==null||!d.causal.label(t)||d.causal.placeholder(t))continue;\n");
            body=revert369(body,"        var stream=new BoardFieldR24.Stream(original,d,c.cache);\n        BoardSignalR24.Clock clock=repair?new BoardSignalR24.Clock():null;\n        if(repair)info.put(\"calendar\",\"PRE_DRAW_PARENT_SCORE_QUANTILE\");\n        var b=new Basis();double[] y=new double[K],term=new double[K];\n","        var stream=new BoardFieldR24.Stream(original,d,c.cache);\n        var b=new Basis();double[] y=new double[K],term=new double[K];\n");
        }
        return body.getBytes(UTF_8);
    }
    @Test public void jointArchiveGeneration382IsPinned() throws Exception {
        Path root=R27TestSupport.root().toPath().resolve(ROOT+"strategyv2");
        String[][] reviewed={
                {"BoardActionPairR24","d46637423136c958668d93b81bfb6b5fbf30530e46d5bd5227661d461a0ec474"},
                {"BoardFieldR24","09c512708ac6a922beebfb3147df5e234c36037b25e02adfb32ef1b638699e8a"},
                {"BoardGrowthR24","6706670ffd65437a436ae308f066ed7a3b749eadd4c034ee87227afe89846f0b"},
                {"BoardOriginalR24","61a7aa44394132b25085dce06f05523e8670751438b5eba28db6b7d5b63d6052"},
                {"BoardPreferenceR24","6ed63d7973d36d36a9eaa6b8f5e12d9202475a2a8537c35334dfe709efdab521"},
                {"BoardReceiptR24","4239a4d223417b7b1e4867c81ffda38df90f140ce080e5fdc2794f2d67dbcf6e"},
                {"BoardReferenceR24","6587fa4088c4daa7eac7fb1f0161b2b8d734fa7dd870490a3d977d61b3b9cf18"},
                {"BoardRoutingR24","f9876e29aa79781489ce00bf2fb184fe58b603a5d303012891bad6ba0f0ec1c8"},
                {"BoardSignalR24","320129f16c19d2c39d1254966a4895be3b239db345813e524120462089a5a33a"},
                {"CreationBudgetR31","92fef1b2f9c6495574dcc7eca99ae0d8cd82ced9613be7bf126ceb5139f6d3a4"},
                {"FormulaDescriptionR24","a6b0fed1bfaaf1655c633897b9ff68daa6980ae78dd5aed302673210a5601156"},
                {"PolicySpecR27","44a6b18da08b0f86389ab40e81911bed2795874ba521b7853e93c53d813dc555"},
                {"PreferenceDiscoveryR24","c14e619bdb518075fe8b64f636618b7903e102f6d42614c81c5aa1a84b333918"},
                {"SchemaR27","a0fd5dc1155e25b37e9a9b1ead4b92770c53107be6d0a5345c4a9dfc5390b4e6"}
        };
        for(String[] x:reviewed){
            byte[] source=ReviewedDelta35Test.from414("strategyv2/"+x[0],Files.readAllBytes(root.resolve(x[0]+".java")));
            source=before414(x[0],source);
            source=before413(x[0],source);
            source=before412(x[0],source);
            source=before411(x[0],source);
            source=before410(x[0],source);
            source=before409(x[0],source);
            source=before408(x[0],source);
            source=before407(x[0],source);
            source=before406(x[0],source);
            source=before405(x[0],source);
            source=before404(x[0],source);
            source=before403(x[0],source);
            source=before402(x[0],source);
            source=before401(x[0],source);
            source=before400(x[0],source);
            source=before399(x[0],source);
            source=before398(x[0],source);
            source=before397(x[0],source);
            source=before396(x[0],source);
            source=before395(x[0],source);
            source=before394(x[0],source);
            source=before393(x[0],source);
            source=before392(x[0],source);
            source=before391(x[0],source);
            source=before390(x[0],source);
            source=before389(x[0],source);
            source=before388(x[0],source);
            source=before387(x[0],source);
            source=before386(x[0],source);
            source=before385(x[0],source);
            source=before384(x[0],source);
            source=before383(x[0],source);
            assertEquals(x[0],x[1],StatsR27.sha256(source));
            source[source.length/2]^=1;
            assertNotEquals(x[1],StatsR27.sha256(source));
        }
    }

    private static byte[] before383(String name,byte[] src){
        String body=new String(src,UTF_8);
        if("BoardActionPairR24".equals(name)){
            body=revert369(body,"                .append(\" 次 · 不可比 \").append(gaps).append(\" 次\");\n        if(summary.containsKey(MATCHED)){\n            var q=list(summary.get(MATCHED),7);check(BoardMatchedR24.ABI.equals(q.get(0)));\n            int programs=val(q,1,n),total=0;int[] reasons=new int[5];\n            check(programs>0);\n            for(int i=0;i<5;i++){reasons[i]=val(q,2+i,10000*programs-total);total+=reasons[i];}\n            check(reasons[4]<=switched);\n            text.append(\"\\n同日换位对照 · \").append(programs).append(\" 条 · 同时出号 \").append(total)\n                    .append(\" 次\\n只有原位过线 \").append(reasons[0]).append(\" · 仍在积累 \").append(reasons[1])\n                    .append(\"\\n支持原位 \").append(reasons[2]).append(\" · 证据不足 \").append(reasons[3])\n                    .append(\" · 实际改选 \").append(reasons[4]);\n        }\n        if(deferred>0)text.append(\"\\n未执行对照 \").append(deferred).append(\" 条 · 沿用原选位\");\n","                .append(\" 次 · 不可比 \").append(gaps).append(\" 次\");\n        if(deferred>0)text.append(\"\\n未执行对照 \").append(deferred).append(\" 条 · 沿用原选位\");\n");
            body=revert369(body,"        }\n        if(locked>0)summary.put(MATCHED,Arrays.asList(BoardMatchedR24.ABI,locked,reasons[0],reasons[1],reasons[2],reasons[3],reasons[4]));\n        if(tested+wait>0)summary.put(KEY,Arrays.asList(ABI,tested,accepted,wait,switched,rescued,lost,added,removed,skipped));\n","        }\n        if(tested+wait>0)summary.put(KEY,Arrays.asList(ABI,tested,accepted,wait,switched,rescued,lost,added,removed,skipped));\n");
            body=revert369(body,"            check(!signal||BoardSignalR24.ABI.equals(p.get(\"signalRepair\")));\n            boolean matched=p.containsKey(\"sameDate\");\n            check(!matched||!signal&&BoardMatchedR24.ABI.equals(p.get(\"sameDate\")));\n            if(matched){\n                a.unpack(p.get(\"earlyDecision\"));b.unpack(p.get(\"lateDecision\"));locked++;\n                for(int j=0;j<5;j++)reasons[j]+=a.reasons[j]+b.reasons[j];\n            }else check(!p.containsKey(\"earlyDecision\")&&!p.containsKey(\"lateDecision\"));\n            check((matched?sameDate(a,b):retain(a,b,signal))==APPLIED.equals(state));\n            tested++;if(APPLIED.equals(state))accepted++;\n","            check(!signal||BoardSignalR24.ABI.equals(p.get(\"signalRepair\")));\n            check(retain(a,b,signal)==APPLIED.equals(state));\n            tested++;if(APPLIED.equals(state))accepted++;\n");
            body=revert369(body,"        int tested=0,accepted=0,wait=0,rescued=0,lost=0,added=0,removed=0,skipped=0,switched=0;\n        int[] reasons=new int[5];int locked=0;\n        for(Object raw:(List<?>)trials){\n","        int tested=0,accepted=0,wait=0,rescued=0,lost=0,added=0,removed=0,skipped=0,switched=0;\n        for(Object raw:(List<?>)trials){\n");
            body=revert369(body,"            paired.put(\"before\",left.values());paired.put(\"after\",right.values());\n            if(matched){\n                paired.put(\"earlyDecision\",left.decisions());paired.put(\"lateDecision\",right.decisions());\n            }\n            boolean ok=matched?sameDate(left,right):retain(left,right,signal);\n            paired.put(\"state\",ok?APPLIED:VETO);\n","            paired.put(\"before\",left.values());paired.put(\"after\",right.values());\n            boolean ok=retain(left,right,signal);\n            paired.put(\"state\",ok?APPLIED:VETO);\n");
            body=revert369(body,"        paired.put(\"scope\",\"H_TRAIN\");paired.put(\"abi\",ABI);\n        boolean matched=BoardMatchedR24.root(chosen);\n        if(matched){\n            if(!BoardMatchedR24.supported(old)||!BoardMatchedR24.restore(chosen).equals(old.ast))\n                throw new IllegalArgumentException(\"R24_MATCHED_PAIR_IDENTITY\");\n            paired.put(\"sameDate\",BoardMatchedR24.ABI);\n        }\n        boolean signal=BoardSignalR24.member(chosen);\n","        paired.put(\"scope\",\"H_TRAIN\");paired.put(\"abi\",ABI);\n        boolean signal=BoardSignalR24.member(chosen);\n");
            body=revert369(body,"            w.add(parent.act[t],child.act[t],i!=j,parent.hit[t],child.hit[t]);\n            if(parent.act[t]&&child.act[t]&&child.switchReasons!=null){\n                int code=child.switchReasons[t];\n                if(code<1||code>5||(code==5)!=(i!=j))throw new IllegalArgumentException(\"R24_MATCHED_REASON\");\n                w.reasons[code-1]++;\n            }\n        }\n","            w.add(parent.act[t],child.act[t],i!=j,parent.hit[t],child.hit[t]);\n        }\n");
            body=revert369(body,"\n    static boolean identical(Window w){\n        return w.unmatched==0&&w.added==0&&w.removed==0&&w.childHits-w.nativeHits==w.rescued-w.lost;\n    }\n    static boolean sameDate(Window a,Window b){\n        return identical(a)&&identical(b)&&retain(a,b,true);\n    }\n    static Window compare(BoardGrowthR24 g,ReplayEvaluatorR27.Trace parent,ReplayEvaluatorR27.Trace child,int start,int limit){\n","\n    static Window compare(BoardGrowthR24 g,ReplayEvaluatorR27.Trace parent,ReplayEvaluatorR27.Trace child,int start,int limit){\n");
            body=revert369(body,"\n    static final String MATCHED=\"sameDateChoiceR24\";\n    static final class Window {\n        final int[] reasons=new int[5];\n        List<Integer> decisions(){return Arrays.asList(reasons[0],reasons[1],reasons[2],reasons[3],reasons[4]);}\n        void unpack(Object raw){\n            var source=list(raw,5);int total=0;\n            for(int i=0;i<5;i++){reasons[i]=val(source,i,both-total);total+=reasons[i];}\n            check(total==both&&reasons[4]==switched);\n        }\n        int rows,missing,both,switched,rescued,lost,added,addedHits,removed,removedHits;\n","\n    static final class Window {\n        int rows,missing,both,switched,rescued,lost,added,addedHits,removed,removedHits;\n");
        }
        if("BoardActionStudyR24".equals(name)){
            body=revert369(body,"        int start=c.split.trainFrom,end=c.split.trainTo,n=end-start;\n        if(n<600||c.labels!=d.draws||ReplayEvaluatorR27.allowedRowsR24(end)!=end||p==null||BoardMatchedR24.root(p.ast)||\n                !BoardProgramR24.root(p)||!BoardProgramR24.contract(p)||PolicyContractR30.controlOnly(p)||\n","        int start=c.split.trainFrom,end=c.split.trainTo,n=end-start;\n        if(n<600||c.labels!=d.draws||ReplayEvaluatorR27.allowedRowsR24(end)!=end||\n                !BoardProgramR24.root(p)||!BoardProgramR24.contract(p)||PolicyContractR30.controlOnly(p)||\n");
            body=revert369(body,"            PolicySpecR27 p=owners.get((start+k)%owners.size()).spec;\n            if(p==null||p.meta==null||p.meta.generation>=g.generation||!BoardProgramR24.root(p)||BoardMatchedR24.root(p.ast)||\n                    !BoardProgramR24.contract(p)||PolicyContractR30.controlOnly(p))continue;\n","            PolicySpecR27 p=owners.get((start+k)%owners.size()).spec;\n            if(p==null||p.meta==null||p.meta.generation>=g.generation||!BoardProgramR24.root(p)||\n                    !BoardProgramR24.contract(p)||PolicyContractR30.controlOnly(p))continue;\n");
        }
        if("BoardFieldR24".equals(name)){
            body=revert369(body,"        if(BoardAssignmentR24.covers(n)&&!BoardBlendR24.blend(n))base+=8L*(end+2);\n        if(BoardMatchedR24.member(n))base+=(BoardBlendR24.blend(n)?2L:1L)*((48L<<10)+10L*(end+2));\n        if(BoardSignalR24.member(n))base+=(BoardBlendR24.blend(n)?2L:1L)*(24L<<10);\n","        if(BoardAssignmentR24.covers(n)&&!BoardBlendR24.blend(n))base+=8L*(end+2);\n        if(BoardSignalR24.member(n))base+=(BoardBlendR24.blend(n)?2L:1L)*(24L<<10);\n");
            body=revert369(body,"            tape.position[t]=(byte)physical;tape.scored++;\n            if(match!=null){\n                if(tape.parentScore==null){\n                    tape.parentScore=new double[tape.position.length];\n                    tape.reasons=new byte[tape.position.length];\n                }\n                tape.reasons[t]=q.signal.reason;\n                tape.parentScore[t]=q.signal.originalMass;\n            }\n            if(q.signal!=null||preference!=null&&preference.route!=null&&q.ballot!=null){\n                if(tape.originalSite==null)tape.originalSite=new byte[tape.position.length];\n","            tape.position[t]=(byte)physical;tape.scored++;\n            if(preference!=null&&(q.signal!=null||preference.route!=null&&q.ballot!=null)){\n                if(tape.originalSite==null)tape.originalSite=new byte[tape.position.length];\n");
            body=revert369(body,"            if(ordered)for(int i=0;i<K;i++)rank[i]=Math.max(-2.,rank[i]);\n            if(match!=null)match.predict(q,p,rank,d.ordinals[q.issued]);\n            return best(rank);\n","            if(ordered)for(int i=0;i<K;i++)rank[i]=Math.max(-2.,rank[i]);\n            return best(rank);\n");
            body=revert369(body,"            }\n            if(match!=null)match.settle(q,y,t);\n            if(preference!=null)preference.settle(q,y,t);\n","            }\n            if(preference!=null)preference.settle(q,y,t);\n");
            body=revert369(body,"                    BoardSequenceR24.supports(law)?new BoardSequenceR24(law):BoardAlignmentR24.create(underlying(node));\n            match=BoardMatchedR24.root(node)?new BoardMatchedR24():null;\n            var source=match==null?node:BoardMatchedR24.restore(node);\n            preference=BoardPreferenceR24.OP.equals(source.op)?new BoardPreferenceR24(source.ints[2]):null;\n            for(int h=0;h<bank.length;h++)bank[h]=new View(SPANS[h]);\n","                    BoardSequenceR24.supports(law)?new BoardSequenceR24(law):BoardAlignmentR24.create(underlying(node));\n            preference=BoardPreferenceR24.OP.equals(node.op)?new BoardPreferenceR24(node.ints[2]):null;\n            for(int h=0;h<bank.length;h++)bank[h]=new View(SPANS[h]);\n");
            body=revert369(body,"        BoardPreferenceR24 preference;\n        BoardMatchedR24 match;\n        BoardBlendR24 fusion;\n","        BoardPreferenceR24 preference;\n        BoardBlendR24 fusion;\n");
            body=revert369(body,"        byte[] originalSite;\n        double[] parentScore;\n        byte[] reasons;\n        BoardOrderAuditR24.Sketch order;\n","        byte[] originalSite;\n        BoardOrderAuditR24.Sketch order;\n");
        }
        if("BoardGrowthR24".equals(name)){
            body=revert369(body,"                        trial.put(\"cuts\",Arrays.asList(start,fit,split,end));\n                        if(matched)trial.put(\"readout\",BoardMatchedR24.ABI);\n                        var candidate=matched?BoardMatchedR24.offer(parent):\n                                PreferenceDiscoveryR24.derive(c,parent.ast,start,fit,split,end,trial,true);\n                        var program=BoardActionPairR24.challenge(this,parent.ast,candidate,parent,\"I10\",\n","                        trial.put(\"cuts\",Arrays.asList(start,fit,split,end));\n                        var candidate=PreferenceDiscoveryR24.derive(c,parent.ast,start,fit,split,end,trial,true);\n                        var program=BoardActionPairR24.challenge(this,parent.ast,candidate,parent,\"I10\",\n");
            body=revert369(body,"            units+=(BoardSignalR24.member(parent.ast)?BoardSignalR24.WORK:512L)*n;\n            boolean matched=BoardMatchedR24.supported(parent);\n            // The matched trial plans the calendar here and charges both\n            // forecast streams exactly once in BoardActionPairR24.\n            if(matched)units=128L*n;\n            else if(BoardMatchedR24.root(parent.ast))units+=16384L*n;\n            if(budget.quoteR24(units,units,false)){\n","            units+=(BoardSignalR24.member(parent.ast)?BoardSignalR24.WORK:512L)*n;\n            if(budget.quoteR24(units,units,false)){\n");
            body=revert369(body,"        // including the immutable equal-weight rival in the same pass.\n        long cost=(3L*BoardFieldR24.WORK+(BoardSignalR24.member(origin)?2L*BoardSignalR24.WORK:0)+\n                (BoardMatchedR24.member(origin)?32768L:0))*n;\n        if(!budget.quoteR24(cost,cost,false))return null;\n","        // including the immutable equal-weight rival in the same pass.\n        long cost=(3L*BoardFieldR24.WORK+(BoardSignalR24.member(origin)?2L*BoardSignalR24.WORK:0))*n;\n        if(!budget.quoteR24(cost,cost,false))return null;\n");
        }
        if("BoardPairR24".equals(name)){
            body=revert369(body,"        double mass=probabilities[order[0]]+probabilities[order[1]]+probabilities[order[2]];\n        boolean act=BoardMatchedR24.root(r.parent.ast)?\n                BoardMatchedR24.choose(selector,d.ordinals[t],probabilities,mass,q.signal.originalMass):\n                selector.step(d.ordinals[t],mass,probabilities);\n        if(!d.causal.label(t)||d.causal.placeholder(t)||\n","        double mass=probabilities[order[0]]+probabilities[order[1]]+probabilities[order[2]];\n        boolean act=selector.step(d.ordinals[t],mass,probabilities);\n        if(!d.causal.label(t)||d.causal.placeholder(t)||\n");
        }
        if("BoardPreferenceR24".equals(name)){
            body=revert369(body,"    static String formula(int gene){\n        if(BoardMatchedR24.marked(gene))return BoardMatchedR24.formula(gene);\n        return (BoardSignalR24.tagged(gene)?\"同日条件选位 · \":BoardRoutingR24.enabled(gene)?\"动态次序竞选 · \":\"\")+COMPOSE[mode(gene)]+\"(\"+FACTORS[left(gene)]+\"，\"+FACTORS[right(gene)]+\")\";\n","    static String formula(int gene){\n        return (BoardSignalR24.tagged(gene)?\"同日条件选位 · \":BoardRoutingR24.enabled(gene)?\"动态次序竞选 · \":\"\")+COMPOSE[mode(gene)]+\"(\"+FACTORS[left(gene)]+\"，\"+FACTORS[right(gene)]+\")\";\n");
            body=revert369(body,"    static int mode(int gene){return (gene>>>11)&3;}\n    static int law(int gene){\n        if(BoardMatchedR24.marked(gene))return BoardMatchedR24.plain(gene)?gene&255:law(gene&BoardMatchedR24.RAW);\n        return (gene&7)|((BoardRoutingR24.original(gene)>>>13)<<3);}\n    static boolean validGene(int gene){\n        if(BoardMatchedR24.marked(gene))return BoardMatchedR24.valid(gene);\n        int a=left(gene),b=right(gene),f=mode(gene);\n","    static int mode(int gene){return (gene>>>11)&3;}\n    static int law(int gene){return (gene&7)|((BoardRoutingR24.original(gene)>>>13)<<3);}\n    static boolean validGene(int gene){\n        int a=left(gene),b=right(gene),f=mode(gene);\n");
        }
        if("BoardProgramR24".equals(name)){
            body=revert369(body,"        if(!root(p))return p.position>=1&&p.position<=K&&!present(p.ast)&&!BoardTimingR24.uses(p);\n        if(BoardMatchedR24.root(p.ast)&&p.rule!=PolicySpecR27.Rule.SCORE_QUANTILE)return false;\n        boolean known=p.rule==PolicySpecR27.Rule.SCORE_QUANTILE&&p.program==null||\n","        if(!root(p))return p.position>=1&&p.position<=K&&!present(p.ast)&&!BoardTimingR24.uses(p);\n        boolean known=p.rule==PolicySpecR27.Rule.SCORE_QUANTILE&&p.program==null||\n");
        }
        if("BoardRoutingR24".equals(name)){
            body=revert369(body,"        if(BoardBlendR24.blend(n))return member(BoardBlendR24.arm(n,0))||member(BoardBlendR24.arm(n,1));\n        return n!=null&&BoardPreferenceR24.OP.equals(n.op)&&n.ints.length==3&&(enabled(n.ints[2])||BoardMatchedR24.root(n))&&BoardPreferenceR24.validGene(n.ints[2]);\n    }\n","        if(BoardBlendR24.blend(n))return member(BoardBlendR24.arm(n,0))||member(BoardBlendR24.arm(n,1));\n        return n!=null&&BoardPreferenceR24.OP.equals(n.op)&&n.ints.length==3&&enabled(n.ints[2])&&BoardPreferenceR24.validGene(n.ints[2]);\n    }\n");
        }
        if("BoardSignalR24".equals(name)){
            body=revert369(body,"        if(s.reference){\n            for(int h=0;h<H;h++)scales[h].update(t,s.design==null?q.duel.x:s.design,s,h,hits,conditional);\n            if(s.design==null||Integer.bitCount(s.eligible)>=2)signals++;\n        }\n","        if(s.reference){\n            for(int h=0;h<H;h++)scales[h].update(t,q.duel.x,s,h,hits,conditional);\n            signals++;\n        }\n");
            body=revert369(body,"        }\n        s.submitted=matched?s.reference:submitted.take(ordinal,masses[s.chosen]);\n        if(s.chosen!=s.anchor&&(!s.reference||!s.submitted||((s.eligible>>>s.chosen)&1)==0))\n","        }\n        s.submitted=submitted.take(ordinal,masses[s.chosen]);\n        if(s.chosen!=s.anchor&&(!s.reference||!s.submitted||((s.eligible>>>s.chosen)&1)==0))\n");
            body=revert369(body,"                    if(best(rank)!=pick)throw new IllegalStateException(\"R24_SIGNAL_TIE\");\n                    s.chosen=pick;s.reason=5;switches++;\n                }\n","                    if(best(rank)!=pick)throw new IllegalStateException(\"R24_SIGNAL_TIE\");\n                    s.chosen=pick;switches++;\n                }\n");
            body=revert369(body,"            }\n            s.reason=(byte)(Integer.bitCount(s.eligible)<2?1:signals<24?2:pick==s.anchor?3:4);\n            if(pick>=0&&pick!=s.anchor&&fast&&slow&&signals>=24&&rank[pick]>-2.+1.e-10){\n","            }\n            if(pick>=0&&pick!=s.anchor&&fast&&slow&&signals>=24&&rank[pick]>-2.+1.e-10){\n");
            body=revert369(body,"        double first=masses[s.anchor]=original.mass(p,s.anchor);\n        s.originalMass=first;\n        s.reference=original.preview(ordinal,first);\n        var comparison=matched?original:submitted;\n        if(s.reference&&comparison.preview(ordinal,first)){\n            for(int i=0;i<K;i++){\n                if(i!=s.anchor)masses[i]=original.mass(p,i);\n                if(comparison.preview(ordinal,masses[i]))s.eligible|=1<<i;\n            }\n        }\n        original.take(ordinal,first);\n        Arrays.fill(vote,0.);\n        if(s.reference){\n            // Predict from the whole field. On matched trials score only\n            // alternatives that qualify against the same calendar.\n            for(int h=0;h<H;h++){\n","        double first=masses[s.anchor]=original.mass(p,s.anchor);\n        s.reference=original.take(ordinal,first);\n        if(s.reference&&submitted.preview(ordinal,first)){\n            for(int i=0;i<K;i++){\n                if(i!=s.anchor)masses[i]=original.mass(p,i);\n                if(submitted.preview(ordinal,masses[i]))s.eligible|=1<<i;\n            }\n        }\n        Arrays.fill(vote,0.);\n        if(s.reference){\n            // Keep the full ten-row likelihood even when there is no\n            // alternate admissible action on this particular date.\n            for(int h=0;h<H;h++){\n");
            body=revert369(body,"        if(s.time>=0)throw new IllegalStateException(\"R24_SIGNAL_REUSE\");\n        s.time=q.issued;s.reference=false;s.submitted=false;s.eligible=0;s.reason=0;\n        s.anchor=s.chosen=best(rank);s.alternative=-1;\n","        if(s.time>=0)throw new IllegalStateException(\"R24_SIGNAL_REUSE\");\n        s.time=q.issued;s.reference=false;s.submitted=false;s.eligible=0;\n        s.anchor=s.chosen=best(rank);s.alternative=-1;\n");
            body=revert369(body,"    void predict(Ticket q,long ordinal,double[] p,double[] x,double[] rank){\n        predict(q,ordinal,p,x,rank,false);\n    }\n    void predict(Ticket q,long ordinal,double[] p,double[] x,double[] rank,boolean matched){\n        if(q.signal==null)q.signal=new Stamp();\n","    void predict(Ticket q,long ordinal,double[] p,double[] x,double[] rank){\n        if(q.signal==null)q.signal=new Stamp();\n");
            body=revert369(body,"            }\n            int scope=s.design!=null?s.eligible:(1<<K)-1;\n            hits&=scope;\n            if(hits==0||hits==scope)return;\n            evidence+=f*model.score(s.logits,h*K,hits,scope);mass+=f;\n            for(int j=0;j<WIDTH;j++){\n","            }\n            if(hits==0||hits==(1<<K)-1)return;\n            evidence+=f*model.score(s.logits,h*K,hits);mass+=f;\n            for(int j=0;j<WIDTH;j++){\n");
            body=revert369(body,"                if(!Double.isFinite(v)||Math.abs(v)>8.)throw new IllegalArgumentException(\"R24_SIGNAL_LOGIT\");\n                double e=exp[i]=((scope>>>i)&1)==0?0.:StrictMath.exp(v);\n                if(((hits>>>i)&1)!=0)win+=v;\n","                if(!Double.isFinite(v)||Math.abs(v)>8.)throw new IllegalArgumentException(\"R24_SIGNAL_LOGIT\");\n                double e=exp[i]=StrictMath.exp(v);\n                if(((hits>>>i)&1)!=0)win+=v;\n");
            body=revert369(body,"        double score(double[] z,int off,int hits){\n            return score(z,off,hits,(1<<K)-1);\n        }\n        double score(double[] z,int off,int hits,int scope){\n            if(hits<0||hits>=(1<<K)||scope<0||scope>=(1<<K))throw new IllegalArgumentException(\"R24_SIGNAL_SET\");\n            // The scope is sealed before the draw. A structurally useful\n            // row may contextualize a decision without being selectable.\n            hits&=scope;\n            int k=Integer.bitCount(hits),n=Integer.bitCount(scope);\n            if(k==0||k==n){\n                for(int i=0;i<K;i++)marginal[i]=(hits>>>i)&1;\n                return 0.;\n            }\n            double win=0.,uniform=1.;\n            for(int i=1;i<=k;i++)uniform*=((double)(n+1-i))/i;\n            left[0]=1.;\n","        double score(double[] z,int off,int hits){\n            if(hits<0||hits>=(1<<K))throw new IllegalArgumentException(\"R24_SIGNAL_SET\");\n            int k=Integer.bitCount(hits);\n            if(k==0||k==K){Arrays.fill(marginal,k==0?0.:1.);return 0.;}\n            double win=0.,uniform=1.;\n            for(int i=1;i<=k;i++)uniform*=((double)(D-i))/i;\n            left[0]=1.;\n");
            body=revert369(body,"        boolean reference,submitted;\n        double[] design;\n        double originalMass;\n        byte reason;\n    }\n","        boolean reference,submitted;\n    }\n");
        }
        if("CreationBudgetR31".equals(name)){
            body=revert369(body,"                if(BoardProgramR24.kind(node.op))size+=(BoardBlendR24.blend(node)?3L:1L)*BoardFieldR24.WORK;\n                if(BoardMatchedR24.member(node))size+=(BoardBlendR24.blend(node)?2L:1L)*(BoardSignalR24.WORK+4096L);\n                if(BoardSignalR24.member(node))size+=(BoardBlendR24.blend(node)?2L:1L)*BoardSignalR24.WORK;\n","                if(BoardProgramR24.kind(node.op))size+=(BoardBlendR24.blend(node)?3L:1L)*BoardFieldR24.WORK;\n                if(BoardSignalR24.member(node))size+=(BoardBlendR24.blend(node)?2L:1L)*BoardSignalR24.WORK;\n");
        }
        if("FormulaDescriptionR24".equals(name)){
            body=revert369(body,"                \"两个模型独立学习十位分配，根据先前预测的误差和分歧逐期更新融合比例。合成后统一选一位，和双亲及等权对照比较。\";\n        if(BoardProgramR24.kind(root.op))return (BoardMatchedR24.root(root)?\n                \"沿用父公式的信号日期。比较十位之间相互占用候选号码的概率和经第三位传递的影响。只有同时过线且长短期都支持，才在当期换位。\":BoardSignalR24.member(root)?\n                \"同日条件选位。先看原选位能否产生信号，再比较同时过线的位置。开奖后按十位中实际命中的位置组合学习。短期和长期都支持才换位。\":BoardRoutingR24.member(root)?\n","                \"两个模型独立学习十位分配，根据先前预测的误差和分歧逐期更新融合比例。合成后统一选一位，和双亲及等权对照比较。\";\n        if(BoardProgramR24.kind(root.op))return (BoardSignalR24.member(root)?\n                \"同日条件选位。先看原选位能否产生信号，再比较同时过线的位置。开奖后按十位中实际命中的位置组合学习。短期和长期都支持才换位。\":BoardRoutingR24.member(root)?\n");
        }
        if("LineageProgramsR24".equals(name)){
            body=revert369(body,"            drop(\"REMOVE_READOUT\",BoardProgramR24.underlying(s.ast));\n            if(BoardMatchedR24.root(s.ast))drop(\"REMOVE_ROLE_CONTEST\",BoardMatchedR24.restore(s.ast));\n            else if(BoardRoutingR24.member(s.ast))\n                drop(\"REMOVE_ROLE_CONTEST\",leaf(BoardPreferenceR24.OP,s.ast.ints[0],s.ast.ints[1],\n","            drop(\"REMOVE_READOUT\",BoardProgramR24.underlying(s.ast));\n            if(BoardRoutingR24.member(s.ast))\n                drop(\"REMOVE_ROLE_CONTEST\",leaf(BoardPreferenceR24.OP,s.ast.ints[0],s.ast.ints[1],\n");
        }
        if("PolicySpecR27".equals(name)){
            body=revert369(body,"            m.put(\"forecastWarmup\",24L);\n            if(BoardRoutingR24.member(ast))m.put(\"positionChoice\",BoardMatchedR24.member(ast)?BoardMatchedR24.ABI:BoardSignalR24.member(ast)?BoardSignalR24.ABI:\"PAIRED_ROLE_ROUTING_1\");\n            if(BoardNeuralR24.member(ast))m.put(\"jointAtomNet\",BoardNeuralR24.ABI);\n","            m.put(\"forecastWarmup\",24L);\n            if(BoardRoutingR24.member(ast))m.put(\"positionChoice\",BoardSignalR24.member(ast)?BoardSignalR24.ABI:\"PAIRED_ROLE_ROUTING_1\");\n            if(BoardNeuralR24.member(ast))m.put(\"jointAtomNet\",BoardNeuralR24.ABI);\n");
        }
        if("ReplayEvaluatorR27".equals(name)){
            body=revert369(body,"                }\n                double k3mass=p[order[0]]+p[order[1]]+p[order[2]];\n                selected=BoardMatchedR24.root(spec.ast)?\n                        BoardMatchedR24.choose(selector,data.ordinals[t],p,k3mass,field.parentScore[t]):\n                        selector.step(data.ordinals[t],k3mass,p);\n            }\n","                }\n                selected=selector.step(data.ordinals[t],p[order[0]]+p[order[1]]+p[order[2]],p);\n            }\n");
            body=revert369(body,"        if(field!=null&&field.order!=null)tr.order=new BoardOrderAuditR24();\n        if(field!=null&&field.reasons!=null&&BoardMatchedR24.root(spec.ast))\n            tr.switchReasons=Arrays.copyOf(field.reasons,to);\n        // The serving trace includes the fitting prefix for stateful\n","        if(field!=null&&field.order!=null)tr.order=new BoardOrderAuditR24();\n        // The serving trace includes the fitting prefix for stateful\n");
            body=revert369(body,"        BoardRoutingR24.Impact routing;\n        byte[] switchReasons;\n        BoardOrderAuditR24 order;\n","        BoardRoutingR24.Impact routing;\n        BoardOrderAuditR24 order;\n");
        }
        return body.getBytes(UTF_8);
    }
    @Test public void jointArchiveGeneration383IsPinned() throws Exception {
        Path root=R27TestSupport.root().toPath().resolve(ROOT+"strategyv2");
        String[][] reviewed={
                {"BoardActionPairR24","b792cbc10af24222c5cf52fa27cb04a3f01d5f637bb4ce840a62f4eb62cb86ad"},
                {"BoardActionStudyR24","01c973b432d1c1f07374bb8fdc98d8cdb2d485e352d66c4d43eeedbf2f64162a"},
                {"BoardFieldR24","ff0c09202e01b111120fc65677b9f5c685e3eb2bf241f601d492271dd08e5ea3"},
                {"BoardGrowthR24","e2a19c6cee48c3e8e74331b9cdf6ccdde5c53db77d1c55d564de26737b6b57b2"},
                {"BoardMatchedR24","c35816bc016cacf08a21e79c43c653aef34e5d4efae0e4b81b56fbd073080918"},
                {"BoardPairR24","53ed1c991db9ad0aacc5b2556d64490f2c150df0aa793579d2ad26374d7aa41a"},
                {"BoardPreferenceR24","82816c3116bcb95dae5f0bd8a6beedd401b3f2f761571460e036561e5652f159"},
                {"BoardProgramR24","3f2d214ea9dd45b679f33474af3f8cd879981b2f98ae62bcb752140714657c63"},
                {"BoardRoutingR24","f4e69e590beaf9f2f49669b09205f64ed0f2f36bd4fd46043923cba369bd7196"},
                {"BoardSignalR24","04810cb7e26f1e7e68bd635c2c43c208aa4debc28e1509397a9e32343066a3a7"},
                {"CreationBudgetR31","3e02900d998ba72e52c82e33d6a7991d86ef11f176a3561553f5ef88dd1aa476"},
                {"FormulaDescriptionR24","b9a2e2e8a93b68805edbdbc0c8fd600ab42002be8130e3e731552a648d73fb22"},
                {"LineageProgramsR24","af10623e719f7caff2346d7c0524158e970f655db9711586162e57ab1de22672"},
                {"PolicySpecR27","3c6e2d6f55bf25b867eba75d362c995b3629995ed25b5a024121f1b1d33e032b"},
                {"ReplayEvaluatorR27","6b23fc1b78903a3e6cb9ffae6326f50c98667cbd30576dec9013118c40d35490"}
        };
        for(String[] x:reviewed){
            byte[] source=ReviewedDelta35Test.from414("strategyv2/"+x[0],Files.readAllBytes(root.resolve(x[0]+".java")));
            source=before414(x[0],source);
            source=before413(x[0],source);
            source=before412(x[0],source);
            source=before411(x[0],source);
            source=before410(x[0],source);
            source=before409(x[0],source);
            source=before408(x[0],source);
            source=before407(x[0],source);
            source=before406(x[0],source);
            source=before405(x[0],source);
            source=before404(x[0],source);
            source=before403(x[0],source);
            source=before402(x[0],source);
            source=before401(x[0],source);
            source=before400(x[0],source);
            source=before399(x[0],source);
            source=before398(x[0],source);
            source=before397(x[0],source);
            source=before396(x[0],source);
            source=before395(x[0],source);
            source=before394(x[0],source);
            source=before393(x[0],source);
            source=before392(x[0],source);
            source=before391(x[0],source);
            source=before390(x[0],source);
            source=before389(x[0],source);
            source=before388(x[0],source);
            source=before387(x[0],source);
            source=before386(x[0],source);
            source=before385(x[0],source);
            source=before384(x[0],source);
            assertEquals(x[0],x[1],StatsR27.sha256(source));
            source[source.length/2]^=1;
            assertNotEquals(x[1],StatsR27.sha256(source));
        }
    }

    private static byte[] before384(String name,byte[] src){
        String body=new String(src,UTF_8);
        if("BoardAssignmentR24".equals(name)){
            body=revert369(body,"    static boolean covers(PolicyAstR27.Node n){\n        return BoardCohortR24.member(n)||BoardOrderR24.member(n)||BoardNeuralR24.member(n)||BoardContrastR24.member(n)||BoardMotifR24.member(n);\n    }\n    static boolean kind(String name){\n        return BoardCohortR24.OP.equals(name)||BoardOrderR24.OP.equals(name)||BoardNeuralR24.OP.equals(name)||BoardContrastR24.OP.equals(name)||BoardMotifR24.OP.equals(name);\n    }\n","    static boolean covers(PolicyAstR27.Node n){\n        return BoardOrderR24.member(n)||BoardNeuralR24.member(n)||BoardContrastR24.member(n)||BoardMotifR24.member(n);\n    }\n    static boolean kind(String name){\n        return BoardOrderR24.OP.equals(name)||BoardNeuralR24.OP.equals(name)||BoardContrastR24.OP.equals(name)||BoardMotifR24.OP.equals(name);\n    }\n");
        }
        if("BoardFieldR24".equals(name)){
            body=revert369(body,"        return (304L<<10)+21L*(end+2)+24576L*(peak+3)\n                +(cohort?BoardCohortR24.EXTRA+BoardCohortR24.TICKET*(peak+3):0L)\n                +(motif?BoardMotifR24.EXTRA+BoardMotifR24.TICKET*(peak+3):0L);\n","        return (304L<<10)+21L*(end+2)+24576L*(peak+3)\n                +(motif?BoardMotifR24.EXTRA+BoardMotifR24.TICKET*(peak+3):0L);\n");
            body=revert369(body,"    static long bytes(ReplayDatasetR27 data,int end){return bytes(data,end,false);}\n    static long bytes(ReplayDatasetR27 data,int end,boolean motif){return bytes(data,end,motif,false);}\n    static long bytes(ReplayDatasetR27 data,int end,boolean motif,boolean cohort){\n        // Only one prediction can be formed before the next visible\n","    static long bytes(ReplayDatasetR27 data,int end){return bytes(data,end,false);}\n    static long bytes(ReplayDatasetR27 data,int end,boolean motif){\n        // Only one prediction can be formed before the next visible\n");
            body=revert369(body,"    static long bytes(PolicyAstR27.Node n,ReplayDatasetR27 data,int end){\n        long base=(BoardBlendR24.blend(n)?3L:1L)*bytes(data,end,BoardMotifR24.member(n),BoardCohortR24.member(n));\n        if(BoardAssignmentR24.covers(n)&&!BoardBlendR24.blend(n))base+=8L*(end+2);\n","    static long bytes(PolicyAstR27.Node n,ReplayDatasetR27 data,int end){\n        long base=(BoardBlendR24.blend(n)?3L:1L)*bytes(data,end,BoardMotifR24.member(n));\n        if(BoardAssignmentR24.covers(n)&&!BoardBlendR24.blend(n))base+=8L*(end+2);\n");
            body=revert369(body,"            if(capture){\n                double[] shown=alignment instanceof BoardCohortR24?((BoardCohortR24)alignment).weight:\n                        alignment instanceof BoardMotifR24?((BoardMotifR24)alignment).weight:\n                        alignment instanceof BoardContrastR24?((BoardContrastR24)alignment).weight:\n","            if(capture){\n                double[] shown=alignment instanceof BoardMotifR24?((BoardMotifR24)alignment).weight:\n                        alignment instanceof BoardContrastR24?((BoardContrastR24)alignment).weight:\n");
            body=revert369(body,"                if(q.motif!=null)q.motif.issued=-1;\n                if(q.cohort!=null)q.cohort.issued=-1;\n                reusable.addLast(q);\n","                if(q.motif!=null)q.motif.issued=-1;\n                reusable.addLast(q);\n");
            body=revert369(body,"            }\n            if(alignment instanceof BoardCohortR24)\n                ((BoardCohortR24)alignment).context(q,d.draws[t-1]);\n            if(alignment instanceof BoardMotifR24)\n","            }\n            if(alignment instanceof BoardMotifR24)\n");
            body=revert369(body,"                if(q.motif!=null)q.motif.issued=-1;\n                if(q.cohort!=null)q.cohort.issued=-1;\n            }\n","                if(q.motif!=null)q.motif.issued=-1;\n            }\n");
            body=revert369(body,"            String law=BoardPreferenceR24.base(node);\n            alignment=BoardCohortR24.OP.equals(law)?new BoardCohortR24():\n                    BoardMotifR24.OP.equals(law)?new BoardMotifR24():\n                    BoardContrastR24.OP.equals(law)?new BoardContrastR24():\n","            String law=BoardPreferenceR24.base(node);\n            alignment=BoardMotifR24.OP.equals(law)?new BoardMotifR24():\n                    BoardContrastR24.OP.equals(law)?new BoardContrastR24():\n");
            body=revert369(body,"        BoardContrastR24.Stamp contrast;\n        BoardCohortR24.Stamp cohort;\n        BoardMotifR24.Stamp motif;\n","        BoardContrastR24.Stamp contrast;\n        BoardMotifR24.Stamp motif;\n");
        }
        if("BoardGrowthR24".equals(name)){
            body=revert369(body,"            int a=links.get(first).signed(),b=links.get((first+1)%links.size()).signed();\n            if(cohortCue!=0){\n                if(b==cohortCue)b=a;\n                a=cohortCue;trial.put(\"subsetLag\",cohortCue);\n            }\n            // A feedback question may enter one already paid comparison.\n","            int a=links.get(first).signed(),b=links.get((first+1)%links.size()).signed();\n            // A feedback question may enter one already paid comparison.\n");
            body=revert369(body,"        // Up to three simultaneous designs and one independent preference fit.\n        long extra=BoardCohortR24.OP.equals(law)?4L*(BoardCohortR24.EXTRA+BoardCohortR24.TICKET):\n                BoardMotifR24.OP.equals(law)?4L*(BoardMotifR24.EXTRA+BoardMotifR24.TICKET):0L;\n        var claim=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,\n","        // Up to three simultaneous designs and one independent preference fit.\n        long extra=BoardMotifR24.OP.equals(law)?4L*(BoardMotifR24.EXTRA+BoardMotifR24.TICKET):0L;\n        var claim=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,\n");
            body=revert369(body,"    PolicySpecR27 create(StatsR27.SplitMix rng,PolicySpecR27 parent,PolicySpecR27 other,String law){\n        return create(rng,parent,other,law,0);\n    }\n    PolicySpecR27 cohort(StatsR27.SplitMix rng,int cue){\n        if(Math.abs((long)cue)>MAX_LAG)throw new IllegalArgumentException(\"COHORT_ARGUMENT\");\n        return create(rng,null,null,BoardCohortR24.OP,cue);\n    }\n    private PolicySpecR27 create(StatsR27.SplitMix rng,PolicySpecR27 parent,PolicySpecR27 other,String law,int cohortCue){\n        if(parent!=null&&BoardBlendR24.blend(parent.ast)||other!=null&&BoardBlendR24.blend(other.ast))return null;\n","    PolicySpecR27 create(StatsR27.SplitMix rng,PolicySpecR27 parent,PolicySpecR27 other,String law){\n        if(parent!=null&&BoardBlendR24.blend(parent.ast)||other!=null&&BoardBlendR24.blend(other.ast))return null;\n");
            body=revert369(body,"                    if(ticket.contrast!=null)ticket.contrast.issued=-1;\n                    if(ticket.cohort!=null)ticket.cohort.issued=-1;\n                    if(ticket.motif!=null)ticket.motif.issued=-1;\n","                    if(ticket.contrast!=null)ticket.contrast.issued=-1;\n                    if(ticket.motif!=null)ticket.motif.issued=-1;\n");
        }
        if("BoardPreferenceR24".equals(name)){
            body=revert369(body,"    static int index(String op){\n        if(BoardCohortR24.OP.equals(op))return BoardCohortR24.CODE;\n        if(BoardMotifR24.OP.equals(op))return BoardMotifR24.CODE;\n","    static int index(String op){\n        if(BoardMotifR24.OP.equals(op))return BoardMotifR24.CODE;\n");
            body=revert369(body,"    static boolean registered(int law){\n        return law>=0&&(law<OPS.length||law==BoardNeuralR24.CODE||law==BoardContrastR24.CODE||law==BoardMotifR24.CODE||law==BoardCohortR24.CODE);\n    }\n    static String provider(int law){\n        if(law==BoardCohortR24.CODE)return BoardCohortR24.OP;\n        if(law==BoardMotifR24.CODE)return BoardMotifR24.OP;\n","    static boolean registered(int law){\n        return law>=0&&(law<OPS.length||law==BoardNeuralR24.CODE||law==BoardContrastR24.CODE||law==BoardMotifR24.CODE);\n    }\n    static String provider(int law){\n        if(law==BoardMotifR24.CODE)return BoardMotifR24.OP;\n");
        }
        if("BoardProcessNoteR24".equals(name)){
            body=revert369(body,"                ordered+=n;\n                lines.append(BoardCohortR24.OP.equals(op)?\"\\n十位分组迁移 · 送筛 \":\n                        BoardMotifR24.OP.equals(op)?\"\\n双路径交汇校正 · 送筛 \":\n                        BoardContrastR24.OP.equals(op)?\"\\n四尺度竞争网络 · 送筛 \":\n","                ordered+=n;\n                lines.append(BoardMotifR24.OP.equals(op)?\"\\n双路径交汇校正 · 送筛 \":\n                        BoardContrastR24.OP.equals(op)?\"\\n四尺度竞争网络 · 送筛 \":\n");
            body=revert369(body,"        StringBuilder lines=new StringBuilder();\n        check(methods.size()<=BoardProgramR24.OPS.length+5);\n        for(var entry:methods.entrySet()){\n            String op=entry.getKey();\n            check(BoardBlendR24.OP.equals(op)||BoardNeuralR24.OP.equals(op)||BoardContrastR24.OP.equals(op)||BoardCohortR24.OP.equals(op)||BoardMotifR24.OP.equals(op)||Arrays.asList(BoardProgramR24.OPS).contains(op));\n            var a=list(entry.getValue(),7);check(a.size()==7);\n","        StringBuilder lines=new StringBuilder();\n        check(methods.size()<=BoardProgramR24.OPS.length+4);\n        for(var entry:methods.entrySet()){\n            String op=entry.getKey();\n            check(BoardBlendR24.OP.equals(op)||BoardNeuralR24.OP.equals(op)||BoardContrastR24.OP.equals(op)||BoardMotifR24.OP.equals(op)||Arrays.asList(BoardProgramR24.OPS).contains(op));\n            var a=list(entry.getValue(),7);check(a.size()==7);\n");
            body=revert369(body,"            trial.put(\"assignmentFit\",model.updates);\n            trial.put(\"assignmentBasis\",model instanceof BoardCohortR24?BoardCohortR24.ABI:\n                    model instanceof BoardMotifR24?BoardMotifR24.ABI:\n                    model instanceof BoardContrastR24?BoardContrastR24.ABI:\n","            trial.put(\"assignmentFit\",model.updates);\n            trial.put(\"assignmentBasis\",model instanceof BoardMotifR24?BoardMotifR24.ABI:\n                    model instanceof BoardContrastR24?BoardContrastR24.ABI:\n");
        }
        if("BoardProgramR24".equals(name)){
            body=revert369(body,"            return explain(underlying(n))+\" · 配对选位 \"+BoardPreferenceR24.formula(n.ints[2]);\n        String law=BoardCohortR24.OP.equals(n.op)?\"二元与三元组联合迁移\":\n                BoardMotifR24.OP.equals(n.op)?\"双路径交汇与分层校正\":\n                BoardContrastR24.OP.equals(n.op)?\"四尺度矩形竞争网络\":\n","            return explain(underlying(n))+\" · 配对选位 \"+BoardPreferenceR24.formula(n.ints[2]);\n        String law=BoardMotifR24.OP.equals(n.op)?\"双路径交汇与分层校正\":\n                BoardContrastR24.OP.equals(n.op)?\"四尺度矩形竞争网络\":\n");
            body=revert369(body,"        if(!word(a)||!word(b))return false;\n        if(BoardCohortR24.OP.equals(n.op))return a!=b;\n        if(BoardMotifR24.OP.equals(n.op))return a!=0&&b!=0&&a!=b;\n","        if(!word(a)||!word(b))return false;\n        if(BoardMotifR24.OP.equals(n.op))return a!=0&&b!=0&&a!=b;\n");
            body=revert369(body,"        if(BoardBlendR24.OP.equals(op))return \"I11\";\n        if(BoardCohortR24.OP.equals(op))return \"I05\";\n        if(BoardMotifR24.OP.equals(op))return \"I12\";\n","        if(BoardBlendR24.OP.equals(op))return \"I11\";\n        if(BoardMotifR24.OP.equals(op))return \"I12\";\n");
        }
        if("FormulaDescriptionR24".equals(name)){
            body=revert369(body,"                \"逐期比较十位的相对次序、联合次序和整盘结构变化。对照原选位，只有两种选择命中结果不同时才调整优先级。\":\"\")+\n                (BoardCohortR24.member(root)?\"比较整盘 45 对、120 组三位的迁移，扣掉较低阶关系。分别在 10、100、1000、4096 期半衰期上学习，同时比较十位，逐期按开奖修正。\":\"\")+\n                (BoardMotifR24.member(root)?\"把十位与各号码的来路沿两条历史路径展开，比较四至六个节点怎样交汇。扣掉号码互斥和上一级共有的影响，按已开奖的整盘误差更新 10、100、1000、4096 期四个尺度。\":\"\")+\n","                \"逐期比较十位的相对次序、联合次序和整盘结构变化。对照原选位，只有两种选择命中结果不同时才调整优先级。\":\"\")+\n                (BoardMotifR24.member(root)?\"把十位与各号码的来路沿两条历史路径展开，比较四至六个节点怎样交汇。扣掉号码互斥和上一级共有的影响，按已开奖的整盘误差更新 10、100、1000、4096 期四个尺度。\":\"\")+\n");
        }
        if("IdeaFamilyR27".equals(name)){
            body=revert369(body,"        PolicySpecR27 spec = generate(rng, ctx);\n        // An unfunded or unsupported whole-board subset has no executable.\n        // Keep its slot and rejection reason for the ordinary birth gate.\n        // No annotation, replacement formula or null-policy registration.\n        if(spec==null&&ctx!=null&&ctx.board!=null&&this instanceof IdeaI05PermutationConsistencyR27)return null;\n        // Register the correct clock at birth only. An existing parent,\n","        PolicySpecR27 spec = generate(rng, ctx);\n        // Register the correct clock at birth only. An existing parent,\n");
        }
        if("IdeaI05PermutationConsistencyR27".equals(name)){
            body=revert369(body,"    public PolicySpecR27 generate(StatsR27.SplitMix r, IdeaFamilyR27.Context ctx) {\n        if(ctx!=null&&ctx.board!=null){\n            // Never preselect a physical target for a new production subset.\n            // A missing comparison can defer the birth, never qualify a scalar.\n            return ctx.couplings==null?ctx.board.cohort(r,0):ctx.couplings.subsets.joint(ctx.board,r);\n        }\n        // Standalone legacy contexts remain reproducible.\n        int tp = IdeaFamilyR27.Grow.pos(r);\n","    public PolicySpecR27 generate(StatsR27.SplitMix r, IdeaFamilyR27.Context ctx) {\n        int tp = IdeaFamilyR27.Grow.pos(r);\n");
            body=revert369(body,"    static int gen(IdeaFamilyR27.Context ctx) { return ctx == null ? 0 : ctx.generation; }\n    // Slot zero goes to the subset learner below. The additional whole-board\n    // seat is deterministic in real, shuffled and resumed generations.\n","    static int gen(IdeaFamilyR27.Context ctx) { return ctx == null ? 0 : ctx.generation; }\n    // Preserve one native subset proposal. The additional whole-board\n    // seat is deterministic in real, shuffled and resumed generations.\n");
        }
        if("PolicyAstR27".equals(name)){
            body=revert369(body,"                        +OrbitSpectrumR24.explain(leaf(OrbitSpectrumR24.TRANSPORT,ActionSetR24.address(n,2),ActionSetR24.address(n,3)))+\"）\";\n            case BoardOrderR24.OP:case BoardNeuralR24.OP:case BoardContrastR24.OP:case BoardMotifR24.OP:case BoardCohortR24.OP:\n            case BoardProcessR24.PRODUCT:case BoardProcessR24.BRANCH:\n","                        +OrbitSpectrumR24.explain(leaf(OrbitSpectrumR24.TRANSPORT,ActionSetR24.address(n,2),ActionSetR24.address(n,3)))+\"）\";\n            case BoardOrderR24.OP:case BoardNeuralR24.OP:case BoardContrastR24.OP:case BoardMotifR24.OP:\n            case BoardProcessR24.PRODUCT:case BoardProcessR24.BRANCH:\n");
            body=revert369(body,"        LEAVES.put(BoardNeuralR24.OP,new Object[]{2,Type.PROB});\n        LEAVES.put(BoardCohortR24.OP,new Object[]{2,Type.PROB});\n        LEAVES.put(BoardMotifR24.OP,new Object[]{2,Type.PROB});\n","        LEAVES.put(BoardNeuralR24.OP,new Object[]{2,Type.PROB});\n        LEAVES.put(BoardMotifR24.OP,new Object[]{2,Type.PROB});\n");
        }
        if("PolicySpecR27".equals(name)){
            body=revert369(body,"            readout.put(\"surface\",\"ALL_TEN_DELAYED_ASSIGNMENT_K3_V1\");\n            up.put(\"rule\",BoardCohortR24.member(ast)?\"DELAYED_SUBSET_RIDGE_1\":BoardMotifR24.member(ast)?\"DELAYED_PROJECTION_ADVICE_1\":BoardContrastR24.member(ast)?\"DELAYED_RECTANGLE_ADVICE_1\":BoardNeuralR24.member(ast)?\"DELAYED_NEURAL_ASSIGNMENT_PATH_1\":BoardOrderR24.member(ast)?\"DELAYED_RANK_MATCHING_GRADIENT_1\":\"ENDPOINT_RIDGE_WITH_SITE_MIXTURE_V1\");\n        }\n","            readout.put(\"surface\",\"ALL_TEN_DELAYED_ASSIGNMENT_K3_V1\");\n            up.put(\"rule\",BoardMotifR24.member(ast)?\"DELAYED_PROJECTION_ADVICE_1\":BoardContrastR24.member(ast)?\"DELAYED_RECTANGLE_ADVICE_1\":BoardNeuralR24.member(ast)?\"DELAYED_NEURAL_ASSIGNMENT_PATH_1\":BoardOrderR24.member(ast)?\"DELAYED_RANK_MATCHING_GRADIENT_1\":\"ENDPOINT_RIDGE_WITH_SITE_MIXTURE_V1\");\n        }\n");
            body=revert369(body,"            if(BoardOrderR24.member(ast))m.put(\"jointRanks\",BoardOrderR24.ABI);\n            if(BoardCohortR24.member(ast))m.put(\"jointSubsets\",BoardCohortR24.ABI);\n            if(BoardMotifR24.member(ast))m.put(\"jointMotif\",BoardMotifR24.ABI);\n","            if(BoardOrderR24.member(ast))m.put(\"jointRanks\",BoardOrderR24.ABI);\n            if(BoardMotifR24.member(ast))m.put(\"jointMotif\",BoardMotifR24.ABI);\n");
        }
        return body.getBytes(UTF_8);
    }
    @Test public void jointArchiveGeneration384IsPinned() throws Exception {
        Path root=R27TestSupport.root().toPath().resolve(ROOT+"strategyv2");
        String[][] reviewed={
                {"BoardAssignmentR24","bb9cd901c766550450913ba3f0e6c2a7226f8bc813a721babdcde5137ffe53bc"},
                {"BoardCohortR24","f648c1f7c820d92976a2e49dbae450286bb1a41080de940e81c02a3ac4bf053f"},
                {"BoardFieldR24","a2b774fe7ffb79d5fbfab0e8ff2ac511c6d2e3031f63b96970cd13a0e5e257a2"},
                {"BoardGrowthR24","19027be1328f517604c21d1ae7687d03d4fc5b4afa79e4dc0aafb4f2a3115131"},
                {"BoardPreferenceR24","ed440dfacbbef4a41fe1a4f208aadd055ac160558e1ddd1c9d9849e28a346d81"},
                {"BoardProcessNoteR24","43d55ab54e8807f3a01eebe9fe70c365331b61eef90a4aa4712d976256b6f657"},
                {"BoardProgramR24","073c574372e9aba35cb727eb4321272312daff7b7f509452eea34bfc90df767d"},
                {"CohortDiscoveryR24","a7daed3ed99a82a6a8e19db5b682c6c27c6e37e242e5a228d9984ad5b0b89cdd"},
                {"FormulaDescriptionR24","5ea148fc61bcdc6ba743dcc5d4a6846c5b62c716a5cf9908e3fcb706bbc6fa36"},
                {"IdeaFamilyR27","c60a2e6a33640ddc6d44a3b36590096b3e681173a73417e3711d1c454e5f9a70"},
                {"IdeaI05PermutationConsistencyR27","501970dbef6183f1b23553f1becc087ea4829d5c175204875a11e94853d209cc"},
                {"PolicyAstR27","3b34e8775c9f3dd7fc6969879674c9703596852bff5783660173358d7c9b377f"},
                {"PolicySpecR27","7ebd45cffa1864e209ee68f44568a6ffe9efe319aafd7b0601eba12d1015ddb7"},
                {"SubsetGrowthR24","e1413f55e93b1065866b46760833c9f0649eb4be9b34cab085faaa59dac37571"}
        };
        for(String[] x:reviewed){
            byte[] source=ReviewedDelta35Test.from414("strategyv2/"+x[0],Files.readAllBytes(root.resolve(x[0]+".java")));
            source=before414(x[0],source);
            source=before413(x[0],source);
            source=before412(x[0],source);
            source=before411(x[0],source);
            source=before410(x[0],source);
            source=before409(x[0],source);
            source=before408(x[0],source);
            source=before407(x[0],source);
            source=before406(x[0],source);
            source=before405(x[0],source);
            source=before404(x[0],source);
            source=before403(x[0],source);
            source=before402(x[0],source);
            source=before401(x[0],source);
            source=before400(x[0],source);
            source=before399(x[0],source);
            source=before398(x[0],source);
            source=before397(x[0],source);
            source=before396(x[0],source);
            source=before395(x[0],source);
            source=before394(x[0],source);
            source=before393(x[0],source);
            source=before392(x[0],source);
            source=before391(x[0],source);
            source=before390(x[0],source);
            source=before389(x[0],source);
            source=before388(x[0],source);
            source=before387(x[0],source);
            source=before386(x[0],source);
            source=before385(x[0],source);
            assertEquals(x[0],x[1],StatsR27.sha256(source));
            source[source.length/2]^=1;
            assertNotEquals(x[1],StatsR27.sha256(source));
        }
    }

    private static byte[] before385(String name,byte[] src){
        String body=new String(src,UTF_8);
        if("BoardGrowthR24".equals(name)){
            body=revert369(body,"                int w=other==null?x:other.ast.ints[0];\n                if(parent==null&&(pair!=null||BoardSequenceR24.supports(law)||BoardAdaptiveR24.ORBIT.equals(law)||BoardProcessR24.supports(law)||BoardAssignmentR24.kind(law))){\n                    // Include a composed path induced from two distinct\n","                int w=other==null?x:other.ast.ints[0];\n                if(parent==null&&(BoardSequenceR24.supports(law)||BoardAdaptiveR24.ORBIT.equals(law)||BoardProcessR24.supports(law)||BoardAssignmentR24.kind(law))){\n                    // Include a composed path induced from two distinct\n");
            body=revert369(body,"            boolean fromField=false;\n            if(pair==null&&field!=null&&generation>0&&parent==null&&BoardAdaptiveR24.LOCAL.equals(law)&&\n                    !stats.containsKey(BoardFeedbackR24.KEY)&&c.labels==c.data.draws&&\n","            boolean fromField=false;\n            if(field!=null&&generation>0&&parent==null&&BoardAdaptiveR24.LOCAL.equals(law)&&\n                    !stats.containsKey(BoardFeedbackR24.KEY)&&c.labels==c.data.draws&&\n");
            body=revert369(body,"            }\n            if(pair!=null){\n                a=pair.row;b=pair.column;\n                trial.put(\"pairedPaths\",Arrays.asList(a,b));\n            }\n            // A feedback question may enter one already paid comparison.\n","            }\n            // A feedback question may enter one already paid comparison.\n");
            body=revert369(body,"        if(Math.abs((long)cue)>MAX_LAG)throw new IllegalArgumentException(\"COHORT_ARGUMENT\");\n        return create(rng,null,null,BoardCohortR24.OP,cue,null);\n    }\n    PolicySpecR27 coupled(StatsR27.SplitMix rng,String law,FieldAxesR24.Selection pair){\n        if(!BoardAdaptiveR24.LOCAL.equals(law)&&!BoardAdaptiveR24.ORBIT.equals(law))\n            throw new IllegalArgumentException(\"FIELD_AXES_LAW\");\n        return create(rng,null,null,law,0,pair);\n    }\n    private PolicySpecR27 create(StatsR27.SplitMix rng,PolicySpecR27 parent,PolicySpecR27 other,String law,int cohortCue,FieldAxesR24.Selection pair){\n        if(parent!=null&&BoardBlendR24.blend(parent.ast)||other!=null&&BoardBlendR24.blend(other.ast))return null;\n","        if(Math.abs((long)cue)>MAX_LAG)throw new IllegalArgumentException(\"COHORT_ARGUMENT\");\n        return create(rng,null,null,BoardCohortR24.OP,cue);\n    }\n    private PolicySpecR27 create(StatsR27.SplitMix rng,PolicySpecR27 parent,PolicySpecR27 other,String law,int cohortCue){\n        if(parent!=null&&BoardBlendR24.blend(parent.ast)||other!=null&&BoardBlendR24.blend(other.ast))return null;\n");
            body=revert369(body,"    PolicySpecR27 create(StatsR27.SplitMix rng,PolicySpecR27 parent,PolicySpecR27 other,String law){\n        return create(rng,parent,other,law,0,null);\n    }\n","    PolicySpecR27 create(StatsR27.SplitMix rng,PolicySpecR27 parent,PolicySpecR27 other,String law){\n        return create(rng,parent,other,law,0);\n    }\n");
        }
        if("BoardReceiptR24".equals(name)){
            body=revert369(body,"        actual=settled?fact.actual:0;hit=settled&&acted&&fact.hit==1;\n    }\n    /** Compare only the scores in the sealed predraw original. Never use a\n     * revealed outcome, a current model or a freshly recomputed alternative.\n     * Equal non-leading scores are shown in physical order for readability. */\n    public int[] ranking(){\n        int[] order=new int[10];\n        for(int i=0;i<10;i++){\n            int j=i;\n            while(j>0&&score[order[j-1]]<score[i]){\n                order[j]=order[j-1];j--;\n            }\n            order[j]=i;\n        }\n        return order;\n    }\n    private double total(int row){return BoardFieldR24.mass(values,10*row,selected[row]);}\n    public String margin(){\n        int[] order=ranking();\n        int winner=order[0],second=order[1];\n        if(winner!=position-1||!Double.isFinite(score[winner])||!(score[winner]-score[second]>1e-12))\n            return \"无法核实原选评分\";\n        double diff=score[winner]-score[second];\n        String delta=diff<.0001?\"不足 0.0001\":String.format(Locale.ROOT,\"%.4f\",diff);\n        int top=0;\n        for(int i=1;i<10;i++)if(total(i)>total(top))top=i;\n        String why=total(top)-total(winner)>1e-12?\n                \"有其他位置的三号概率和更高\":\"三号概率和也居首\";\n        return \"十位已评分 · 领先次高 \"+delta+\"\\n\"+why+\"，按最终评分选位\";\n    }\n    public String rankingLine(int row){\n        boolean restricted=reference!=null&&reference.kind==BoardReferenceR24.SIGNAL;\n        String note=restricted?((reference.admissible&(1<<row))!=0?\" · 过线\":\" · 未过线\"):\"\";\n        return String.format(Locale.ROOT,\"第 %d 位    %s%s%s\\n评分 %+.5f    三号概率和 %.2f%%\",\n                row+1,members(row),row+1==position?\" · 原选\":\"\",note,score[row],100.*total(row));\n    }\n","        actual=settled?fact.actual:0;hit=settled&&acted&&fact.hit==1;\n    }\n");
        }
        if("EvolutionLoopR27".equals(name)){
            body=revert369(body,"                    if(i==2&&\"I09\".equals(id))field=BoardProcessR24.PRODUCT;\n                    PolicySpecR27 created=i==1?ic.couplings.additional(id):null;\n                    if(created==null&&field!=null)created=ic.board.create(rng,null,null,field);\n                    if(i==1&&\"I13\".equals(id))created=BoardActionStudyR24.propose(ic.board,population);\n                    if(created==null&&field==null){\n                        // The only slot of the legacy family is always a\n                        // trainable ten-site descendant. The exact imported\n                        // comparison may coexist when a second slot exists.\n                        ic.compareOriginalR24=\"I12\".equals(id)&&i==0&&ordinary>1;\n                        try{created=researchContext==null?FAMILIES[f].propose(rng,ic):researchContext.proposeFamilyR31(FAMILIES[f],rng,ic);}\n                        finally{ic.compareOriginalR24=false;}\n                    }\n                    if(ic.sampling!=null)ic.sampling.finish(created);\n","                    if(i==2&&\"I09\".equals(id))field=BoardProcessR24.PRODUCT;\n                    PolicySpecR27 created=field==null?null:ic.board.create(rng,null,null,field);\n                    if(i==1&&\"I13\".equals(id))created=BoardActionStudyR24.propose(ic.board,population);\n                    if(created==null)created=researchContext==null?FAMILIES[f].propose(rng,ic):researchContext.proposeFamilyR31(FAMILIES[f],rng,ic);\n                    if(ic.sampling!=null)ic.sampling.finish(created);\n");
            body=revert369(body,"                            null;\n                    if(\"I08\".equals(id)){\n                        field=IdeaI08NeuralRepresentationR27.jointSlot(i,ordinary,generation);\n                        if(i==1&&ic.board.laws.contains(BoardContrastR24.OP))field=BoardProgramR24.EXCHANGE;\n                    }\n                    if(\"I05\".equals(id))field=IdeaI05PermutationConsistencyR27.jointSlot(i,ordinary,generation);\n","                            null;\n                    if(\"I08\".equals(id))field=IdeaI08NeuralRepresentationR27.jointSlot(i,ordinary,generation);\n                    if(\"I05\".equals(id))field=IdeaI05PermutationConsistencyR27.jointSlot(i,ordinary,generation);\n");
        }
        if("IdeaFamilyR27".equals(name)){
            body=revert369(body,"        BoardGrowthR24 board;\n        boolean compareOriginalR24;\n        public ResearchContextR30R1 research;\n","        BoardGrowthR24 board;\n        public ResearchContextR30R1 research;\n");
            body=revert369(body,"        PolicySpecR27 spec = generate(rng, ctx);\n        // An unfunded or unsupported whole-board proposal has no executable.\n        // Keep its slot and rejection reason for the ordinary birth gate.\n        // No annotation, replacement formula or null-policy registration.\n        if(spec==null&&ctx!=null&&ctx.board!=null&&(this instanceof IdeaI01FrequencyReversionR27\n                ||this instanceof IdeaI02GapCycleR27||this instanceof IdeaI03TransitionChainR27\n                ||this instanceof IdeaI04CrossPositionR27||this instanceof IdeaI05PermutationConsistencyR27\n                ||this instanceof IdeaI06RegimeSwitchR27||this instanceof IdeaI07FragmentRetrievalR27\n                ||this instanceof IdeaI08NeuralRepresentationR27||this instanceof IdeaI09SymbolicFormulaR27\n                ||this instanceof IdeaI12LegacyAssetR27))return null;\n        // Register the correct clock at birth only. An existing parent,\n","        PolicySpecR27 spec = generate(rng, ctx);\n        // An unfunded or unsupported whole-board subset has no executable.\n        // Keep its slot and rejection reason for the ordinary birth gate.\n        // No annotation, replacement formula or null-policy registration.\n        if(spec==null&&ctx!=null&&ctx.board!=null&&this instanceof IdeaI05PermutationConsistencyR27)return null;\n        // Register the correct clock at birth only. An existing parent,\n");
        }
        if("IdeaI08NeuralRepresentationR27".equals(name)){
            body=revert369(body,"            }\n            return ctx.board.create(r,null,null,BoardContrastR24.OP);\n        }\n        // Standalone legacy comparisons do not own the board training ledger.\n        int tp = IdeaFamilyR27.Grow.pos(r);\n        if(BoardNeuralR24.available(ctx)&&r.chance(.5)){\n            // One canonical seed, never ten differently labelled copies.\n","            }\n            // One canonical seed, never ten differently labelled copies.\n");
            body=revert369(body,"    public PolicySpecR27 generate(StatsR27.SplitMix r, IdeaFamilyR27.Context ctx) {\n        if(ctx!=null&&ctx.board!=null){\n            // Keep an actual archived network when its early training and\n            // both disjoint validation intervals can be replayed. One\n            // publication, a partial field and a future model cannot do so.\n            // The native contrast network has its own evidence and inputs.\n            if(BoardNeuralR24.available(ctx)){\n                var trained=ctx.board.create(r,null,null,BoardNeuralR24.OP);\n","    public PolicySpecR27 generate(StatsR27.SplitMix r, IdeaFamilyR27.Context ctx) {\n        int tp = IdeaFamilyR27.Grow.pos(r);\n        if(BoardNeuralR24.available(ctx)&&r.chance(.5)){\n            if(ctx.board!=null){\n                var trained=ctx.board.create(r,null,null,BoardNeuralR24.OP);\n");
        }
        if("IdeaI12LegacyAssetR27".equals(name)){
            body=revert369(body,"    public PolicySpecR27 generate(StatsR27.SplitMix r, IdeaFamilyR27.Context ctx) {\n        if(ctx!=null&&ctx.board!=null&&(ctx.legacySeeds.isEmpty()||!ctx.compareOriginalR24))\n            return ctx.board.create(r,null,null,BoardMotifR24.OP);\n        if (ctx != null && !ctx.legacySeeds.isEmpty() && (ctx.board!=null||r.chance(0.5))) {\n            PolicySpecR27 s = ctx.legacySeeds.get(r.nextInt(ctx.legacySeeds.size()));\n","    public PolicySpecR27 generate(StatsR27.SplitMix r, IdeaFamilyR27.Context ctx) {\n        if (ctx != null && !ctx.legacySeeds.isEmpty() && r.chance(0.5)) {\n            PolicySpecR27 s = ctx.legacySeeds.get(r.nextInt(ctx.legacySeeds.size()));\n");
        }
        return body.getBytes(UTF_8);
    }
    @Test public void jointArchiveGeneration385IsPinned() throws Exception {
        Path root=R27TestSupport.root().toPath().resolve(ROOT+"strategyv2");
        String[][] reviewed={
                {"BoardGrowthR24","ee9ca97f032254e3bbf78d74a1fe23b0b2081773db523cee90d9b179bdb1cd59"},
                {"BoardReceiptR24","e03d47143d273dceb133c69c8b37ae017de446cbf1a420bab117d687b5741736"},
                {"CouplingGrowthR24","57d3451dae1263a848a3d5fe5eba9b3085bedbe6ef3ac81459cfd17f158c36d7"},
                {"EvolutionLoopR27","7ccdd0ee993c1290afaae88844f4198429a7d6c956c3035a5d8c13b29e940738"},
                {"FieldAxesR24","d3421c36d87566243745ecef38d8969e4e76d5b98d3bb1b44f84b917ce3e9198"},
                {"FieldDuelR24","beeafc3b45f0a659bdf28a02ab393301875bf3c7949e767eaf5f89348b6a55f0"},
                {"IdeaFamilyR27","97e9a88118e00164fc513e60950360f51651efcc94a64ea040a847fdb3485dae"},
                {"IdeaI01FrequencyReversionR27","ec7385eee469ff17e7146190a7750ee3be65a463a3181327bc0dba1b055b9f9a"},
                {"IdeaI02GapCycleR27","b86d4a73d04f85e5ca1b8036b3addfd8e046ce82aa37f68ce2862e3f451e9bc1"},
                {"IdeaI03TransitionChainR27","cbaddedad5a9584e762bfa639894bcba8dc89d45ff28d098a62c0596483a7ccf"},
                {"IdeaI04CrossPositionR27","c5f86731a388ae4f500fef8bbae0c8ff6331c77ef12aad6d43670b6dfc876f9b"},
                {"IdeaI06RegimeSwitchR27","9d3e69648bb103374d653c19f0c683a179468f3aac1300777b109b130c30c4ea"},
                {"IdeaI07FragmentRetrievalR27","47159c947b96af4ad289f86f2e3e21a029b34e1570321cd9e1c5cc0b60e4052d"},
                {"IdeaI08NeuralRepresentationR27","49ac232cc2bd18655bc87b9ec508e9e63b04ec89199bda80b6ebd7e4da108ffe"},
                {"IdeaI09SymbolicFormulaR27","b6083d81afd2c5a7738e64f914ae535486a133ec23299ff9a533c7d58570b2db"},
                {"IdeaI12LegacyAssetR27","7d3e51664b4210063b3b0d5fd1faefed7b93e770ec290c93cd6f4e1a7541689e"}
        };
        for(String[] x:reviewed){
            byte[] source=ReviewedDelta35Test.from414("strategyv2/"+x[0],Files.readAllBytes(root.resolve(x[0]+".java")));
            source=before414(x[0],source);
            source=before413(x[0],source);
            source=before412(x[0],source);
            source=before411(x[0],source);
            source=before410(x[0],source);
            source=before409(x[0],source);
            source=before408(x[0],source);
            source=before407(x[0],source);
            source=before406(x[0],source);
            source=before405(x[0],source);
            source=before404(x[0],source);
            source=before403(x[0],source);
            source=before402(x[0],source);
            source=before401(x[0],source);
            source=before400(x[0],source);
            source=before399(x[0],source);
            source=before398(x[0],source);
            source=before397(x[0],source);
            source=before396(x[0],source);
            source=before395(x[0],source);
            source=before394(x[0],source);
            source=before393(x[0],source);
            source=before392(x[0],source);
            source=before391(x[0],source);
            source=before390(x[0],source);
            source=before389(x[0],source);
            source=before388(x[0],source);
            source=before387(x[0],source);
            source=before386(x[0],source);
            assertEquals(x[0],x[1],StatsR27.sha256(source));
            source[source.length/2]^=1;
            assertNotEquals(x[1],StatsR27.sha256(source));
        }
    }

    private static byte[] before386(String name,byte[] src){
        String body=new String(src,UTF_8);
        if("BoardGrowthR24".equals(name)){
            body=revert369(body,"                for(int j=0;j<links.size()&&program==null;j++){\n                    int edge=links.get((j+seed)%links.size());\n                    int[] v=old.ints.clone();int axis=j%2;v[axis]=grow(v[axis],edge);\n","                for(int j=0;j<links.size()&&program==null;j++){\n                    int edge=links.get((j+seed)%links.size()).signed();\n                    int[] v=old.ints.clone();int axis=j%2;v[axis]=grow(v[axis],edge);\n");
            body=revert369(body,"            int first=Math.floorMod(generation+slot,links.size());\n            int a=links.get(first),b=links.get((first+1)%links.size());\n            if(cohortCue!=0){\n","            int first=Math.floorMod(generation+slot,links.size());\n            int a=links.get(first).signed(),b=links.get((first+1)%links.size()).signed();\n            if(cohortCue!=0){\n");
            body=revert369(body,"            trial.put(\"positions\",1023);trial.put(\"cuts\",Arrays.asList(start,fit,freeze,late,end));\n            trial.put(\"availability\",cuts.audit);\n            trial.put(\"domain\",law==null?\"GENERAL\":law);\n","            trial.put(\"positions\",1023);trial.put(\"cuts\",Arrays.asList(start,fit,freeze,late,end));\n            trial.put(\"availability\",support.audit());\n            trial.put(\"domain\",law==null?\"GENERAL\":law);\n");
            body=revert369(body,"            if(!budget.reserveComparisonR24(family,units))return null;\n            if(cuts==null)cuts=new Cuts(new BoardCalendarR24(c,start,end,MAX_LAG+1,24));\n            int fit=cuts.fit,freeze=cuts.freeze,late=cuts.late;\n            int slot=0;\n","            if(!budget.reserveComparisonR24(family,units))return null;\n            var support=new BoardCalendarR24(c,start,end,MAX_LAG+1,24);\n            int fit=support.cut(1,4),freeze=support.cut(2,3),late=support.cut(5,6);\n            int slot=0;\n");
            body=revert369(body,"        available.sort(Comparator.comparingDouble(Dependency::score).reversed().thenComparingInt(z->z.lag));\n        var order=new ArrayList<Integer>(available.size());\n        for(Dependency edge:available)order.add(edge.signed());\n        var result=Collections.unmodifiableList(order);\n        edgeOrders.put(key,result);\n        return result;\n    }\n","        available.sort(Comparator.comparingDouble(Dependency::score).reversed().thenComparingInt(z->z.lag));\n        return available;\n    }\n");
            body=revert369(body,"    }\n    // One instance belongs to one generation, its label permutation and\n    // a pinned input. Share only the *ordering* of fully computed training\n    // relationships. No model, fitted readout or pending outcome is shared.\n    private final Map<Long,List<Integer>> edgeOrders=new HashMap<>();\n    private Cuts cuts;\n    private static final class Cuts {\n        final int fit,freeze,late;\n        final List<Object> audit;\n        Cuts(BoardCalendarR24 calendar){\n            fit=calendar.cut(1,4);freeze=calendar.cut(2,3);late=calendar.cut(5,6);\n            audit=Collections.unmodifiableList(calendar.audit());\n        }\n    }\n    List<Integer> relationships(int start,int limit){\n        if(start<c.split.trainFrom||start>=limit||limit>c.split.trainTo||\n                ReplayEvaluatorR27.allowedRowsR24(limit)!=limit)\n            throw new IllegalArgumentException(\"R24_RELATION_SCOPE\");\n        CooperativeContinuationR26.poll();\n        long key=((long)start<<32)|(limit&0xffffffffL);\n        var prior=edgeOrders.get(key);\n        if(prior!=null)return prior;\n        Dependency[] lags=new Dependency[MAX_LAG];\n","    }\n    List<Dependency> relationships(int start,int limit){\n        Dependency[] lags=new Dependency[MAX_LAG];\n");
        }
        return body.getBytes(UTF_8);
    }
    @Test public void jointArchiveGeneration386IsPinned() throws Exception {
        Path root=R27TestSupport.root().toPath().resolve(ROOT+"strategyv2");
        String[][] reviewed={
                {"BoardGrowthR24","f50542fe535468348e08a0b113f23c5604ec5f3c0043ad377a61c60f58e10f8d"},
                {"TrainingReadR24","0f8bb5d3ff498a5fab65ba3ec1ef4683cbff2c6c11189c7e3f169e097fc8503b"}
        };
        for(String[] x:reviewed){
            byte[] source=ReviewedDelta35Test.from414("strategyv2/"+x[0],Files.readAllBytes(root.resolve(x[0]+".java")));
            source=before414(x[0],source);
            source=before413(x[0],source);
            source=before412(x[0],source);
            source=before411(x[0],source);
            source=before410(x[0],source);
            source=before409(x[0],source);
            source=before408(x[0],source);
            source=before407(x[0],source);
            source=before406(x[0],source);
            source=before405(x[0],source);
            source=before404(x[0],source);
            source=before403(x[0],source);
            source=before402(x[0],source);
            source=before401(x[0],source);
            source=before400(x[0],source);
            source=before399(x[0],source);
            source=before398(x[0],source);
            source=before397(x[0],source);
            source=before396(x[0],source);
            source=before395(x[0],source);
            source=before394(x[0],source);
            source=before393(x[0],source);
            source=before392(x[0],source);
            source=before391(x[0],source);
            source=before390(x[0],source);
            source=before389(x[0],source);
            source=before388(x[0],source);
            source=before387(x[0],source);
            assertEquals(x[0],x[1],StatsR27.sha256(source));
            source[source.length/2]^=1;
            assertNotEquals(x[1],StatsR27.sha256(source));
        }
    }

    private static byte[] before387(String name,byte[] src){
        String body=new String(src,UTF_8);
        if("BoardGrowthR24".equals(name)){
            body=revert369(body,"    static final String COMBINE=\"R24_CONDITIONAL_FIELD_PAIR\";\n    PolicySpecR27 combine(StatsR27.SplitMix rng,PolicySpecR27 parent,PolicySpecR27 other){\n        if(!root(parent)||parent.meta==null||parent.meta.generation>=generation||!contract(parent)||\n","    static final String COMBINE=\"R24_CONDITIONAL_FIELD_PAIR\";\n    private PolicySpecR27 combine(StatsR27.SplitMix rng,PolicySpecR27 parent,PolicySpecR27 other){\n        if(!root(parent)||parent.meta==null||parent.meta.generation>=generation||!contract(parent)||\n");
        }
        if("DiscoveryPagesR24".equals(name)){
            body=revert369(body,"    static boolean keep(String key){\n        if(BoardParentsR24.KEY.equals(key)||BoardNominationR24.KEY.equals(key)||BoardTimingR24.KEY.equals(key)||BoardProcessNoteR24.KEY.equals(key))return true;\n        if(PathStudyR24.keep(key)||RankDestinationNoteR24.KEY.equals(key)||DiscoveryTurnR24.KEY.equals(key)||StableSelectionR24.KEY.equals(key)||ActionDriftLedgerR24.KEY.equals(key))return true;\n","    static boolean keep(String key){\n        if(BoardNominationR24.KEY.equals(key)||BoardTimingR24.KEY.equals(key)||BoardProcessNoteR24.KEY.equals(key))return true;\n        if(PathStudyR24.keep(key)||RankDestinationNoteR24.KEY.equals(key)||DiscoveryTurnR24.KEY.equals(key)||StableSelectionR24.KEY.equals(key)||ActionDriftLedgerR24.KEY.equals(key))return true;\n");
        }
        if("EvolutionLoopR27".equals(name)){
            body=revert369(body,"                    if(created==null&&field!=null)created=ic.board.create(rng,null,null,field);\n                    // Prefer a measured diagnosis even for a single slot.\n                    // A vetoed trial cannot quietly turn into a fixed-site child.\n                    boolean diagnosed=i==0&&parentsR24.supports(id);\n                    if(diagnosed)created=parentsR24.propose(id,rng);\n                    if(i==1&&\"I13\".equals(id)&&!parentsR24.supports(id))\n                        created=BoardActionStudyR24.propose(ic.board,population);\n                    if(!diagnosed&&created==null&&field==null){\n                        // The only slot of the legacy family is always a\n","                    if(created==null&&field!=null)created=ic.board.create(rng,null,null,field);\n                    if(i==1&&\"I13\".equals(id))created=BoardActionStudyR24.propose(ic.board,population);\n                    if(created==null&&field==null){\n                        // The only slot of the legacy family is always a\n");
            body=revert369(body,"        ic.couplings=new CouplingGrowthR24(ctx,creation,generation,gateMaxDepth,genStats,population);\n        BoardParentsR24 parentsR24=new BoardParentsR24(ic.board,population);\n        Map<String,Integer> generatedByFamily=new LinkedHashMap<>();\n","        ic.couplings=new CouplingGrowthR24(ctx,creation,generation,gateMaxDepth,genStats,population);\n        Map<String,Integer> generatedByFamily=new LinkedHashMap<>();\n");
        }
        if("ResearchSheetR24".equals(name)){
            body=revert369(body,"        BoardProcessNoteR24.append(text,r,gen,source);\n        BoardParentsR24.append(text,r,gen,source);\n        BoardActionNoteR24.append(text,r,gen,source);\n","        BoardProcessNoteR24.append(text,r,gen,source);\n        BoardActionNoteR24.append(text,r,gen,source);\n");
            body=revert369(body,"    private static boolean any(Map<String,Object> m){\n        if(m.containsKey(BoardParentsR24.KEY)||m.containsKey(BoardNominationR24.KEY)||m.containsKey(BoardTimingR24.KEY)||m.containsKey(BoardProcessNoteR24.KEY))return true;\n        if(m.containsKey(PathStudyR24.PLAN)||m.containsKey(PathStudyR24.RESULT)||m.containsKey(RankDestinationNoteR24.KEY)||m.containsKey(DiscoveryTurnR24.KEY)||m.containsKey(StableSelectionR24.KEY)||m.containsKey(ActionDriftLedgerR24.KEY))return true;\n","    private static boolean any(Map<String,Object> m){\n        if(m.containsKey(BoardNominationR24.KEY)||m.containsKey(BoardTimingR24.KEY)||m.containsKey(BoardProcessNoteR24.KEY))return true;\n        if(m.containsKey(PathStudyR24.PLAN)||m.containsKey(PathStudyR24.RESULT)||m.containsKey(RankDestinationNoteR24.KEY)||m.containsKey(DiscoveryTurnR24.KEY)||m.containsKey(StableSelectionR24.KEY)||m.containsKey(ActionDriftLedgerR24.KEY))return true;\n");
        }
        return body.getBytes(UTF_8);
    }
    @Test public void jointArchiveGeneration387IsPinned() throws Exception {
        Path root=R27TestSupport.root().toPath().resolve(ROOT+"strategyv2");
        String[][] reviewed={
                {"AtomNetRuntimeR30","350f39b6c744d52b4d2700b80973658459265bd8a8fd9c690b1862f638d57458"},
                {"BoardGrowthR24","764631f9a456fd47116388185df1a942e485a7a328bf9789033645d9b6d40186"},
                {"BoardParentsR24","3876b4b5908f01ab3862b2e720a32f20d09e87acae5ed96f4d8b48c8b164025b"},
                {"DiscoveryPagesR24","2005de9ba68e5be193dbf43c115e2cff08d7673c6ddc7efa1fd646460c275725"},
                {"EvolutionLoopR27","88bd0ccfa4fcf640d819b8a2f236bc7775810aa565f36f61e3a902f9d319057c"},
                {"ResearchSheetR24","178a2ab55dda9b75a5d00de09d2a35b5df71e533f7134cedf570aa1c5bf55490"}
        };
        for(String[] x:reviewed){
            byte[] source=ReviewedDelta35Test.from414("strategyv2/"+x[0],Files.readAllBytes(root.resolve(x[0]+".java")));
            source=before414(x[0],source);
            source=before413(x[0],source);
            source=before412(x[0],source);
            source=before411(x[0],source);
            source=before410(x[0],source);
            source=before409(x[0],source);
            source=before408(x[0],source);
            source=before407(x[0],source);
            source=before406(x[0],source);
            source=before405(x[0],source);
            source=before404(x[0],source);
            source=before403(x[0],source);
            source=before402(x[0],source);
            source=before401(x[0],source);
            source=before400(x[0],source);
            source=before399(x[0],source);
            source=before398(x[0],source);
            source=before397(x[0],source);
            source=before396(x[0],source);
            source=before395(x[0],source);
            source=before394(x[0],source);
            source=before393(x[0],source);
            source=before392(x[0],source);
            source=before391(x[0],source);
            source=before390(x[0],source);
            source=before389(x[0],source);
            source=before388(x[0],source);
            assertEquals(x[0],x[1],StatsR27.sha256(source));
            source[source.length/2]^=1;
            assertNotEquals(x[1],StatsR27.sha256(source));
        }
    }

    private static byte[] before388(String name,byte[] src){
        String body=new String(src,UTF_8);
        if("BoardAssignmentR24".equals(name)){
            body=revert369(body,"    static boolean covers(PolicyAstR27.Node n){\n        return BoardInnovationR24.member(n)||BoardCohortR24.member(n)||BoardOrderR24.member(n)||BoardNeuralR24.member(n)||BoardContrastR24.member(n)||BoardMotifR24.member(n);\n    }\n    static boolean kind(String name){\n        return BoardInnovationR24.OP.equals(name)||BoardCohortR24.OP.equals(name)||BoardOrderR24.OP.equals(name)||BoardNeuralR24.OP.equals(name)||BoardContrastR24.OP.equals(name)||BoardMotifR24.OP.equals(name);\n    }\n","    static boolean covers(PolicyAstR27.Node n){\n        return BoardCohortR24.member(n)||BoardOrderR24.member(n)||BoardNeuralR24.member(n)||BoardContrastR24.member(n)||BoardMotifR24.member(n);\n    }\n    static boolean kind(String name){\n        return BoardCohortR24.OP.equals(name)||BoardOrderR24.OP.equals(name)||BoardNeuralR24.OP.equals(name)||BoardContrastR24.OP.equals(name)||BoardMotifR24.OP.equals(name);\n    }\n");
        }
        if("BoardFieldR24".equals(name)){
            body=revert369(body,"        return (304L<<10)+21L*(end+2)+24576L*(peak+3)\n                +(innovation?BoardInnovationR24.EXTRA+BoardInnovationR24.TICKET*(peak+3):0L)\n                +(cohort?BoardCohortR24.EXTRA+BoardCohortR24.TICKET*(peak+3):0L)\n","        return (304L<<10)+21L*(end+2)+24576L*(peak+3)\n                +(cohort?BoardCohortR24.EXTRA+BoardCohortR24.TICKET*(peak+3):0L)\n");
            body=revert369(body,"    static long bytes(ReplayDatasetR27 data,int end,boolean motif,boolean cohort){\n        return bytes(data,end,motif,cohort,false);\n    }\n    static long bytes(ReplayDatasetR27 data,int end,boolean motif,boolean cohort,boolean innovation){\n        // Only one prediction can be formed before the next visible\n","    static long bytes(ReplayDatasetR27 data,int end,boolean motif,boolean cohort){\n        // Only one prediction can be formed before the next visible\n");
            body=revert369(body,"    static long bytes(PolicyAstR27.Node n,ReplayDatasetR27 data,int end){\n        long base=(BoardBlendR24.blend(n)?3L:1L)*bytes(data,end,BoardMotifR24.member(n),BoardCohortR24.member(n),BoardInnovationR24.member(n));\n        if(BoardAssignmentR24.covers(n)&&!BoardBlendR24.blend(n))base+=8L*(end+2);\n","    static long bytes(PolicyAstR27.Node n,ReplayDatasetR27 data,int end){\n        long base=(BoardBlendR24.blend(n)?3L:1L)*bytes(data,end,BoardMotifR24.member(n),BoardCohortR24.member(n));\n        if(BoardAssignmentR24.covers(n)&&!BoardBlendR24.blend(n))base+=8L*(end+2);\n");
            body=revert369(body,"            if(capture){\n                double[] shown=alignment instanceof BoardInnovationR24?((BoardInnovationR24)alignment).share:\n                        alignment instanceof BoardCohortR24?((BoardCohortR24)alignment).weight:\n                        alignment instanceof BoardMotifR24?((BoardMotifR24)alignment).weight:\n","            if(capture){\n                double[] shown=alignment instanceof BoardCohortR24?((BoardCohortR24)alignment).weight:\n                        alignment instanceof BoardMotifR24?((BoardMotifR24)alignment).weight:\n");
            body=revert369(body,"                if(q.cohort!=null)q.cohort.issued=-1;\n                if(q.innovation!=null)q.innovation.issued=-1;\n                reusable.addLast(q);\n","                if(q.cohort!=null)q.cohort.issued=-1;\n                reusable.addLast(q);\n");
            body=revert369(body,"                if(q.cohort!=null)q.cohort.issued=-1;\n                if(q.innovation!=null)q.innovation.issued=-1;\n            }\n","                if(q.cohort!=null)q.cohort.issued=-1;\n            }\n");
            body=revert369(body,"            String law=BoardPreferenceR24.base(node);\n            alignment=BoardInnovationR24.OP.equals(law)?new BoardInnovationR24():\n                    BoardCohortR24.OP.equals(law)?new BoardCohortR24():\n                    BoardMotifR24.OP.equals(law)?new BoardMotifR24():\n","            String law=BoardPreferenceR24.base(node);\n            alignment=BoardCohortR24.OP.equals(law)?new BoardCohortR24():\n                    BoardMotifR24.OP.equals(law)?new BoardMotifR24():\n");
            body=revert369(body,"        BoardContrastR24.Stamp contrast;\n        BoardInnovationR24.Stamp innovation;\n        BoardCohortR24.Stamp cohort;\n","        BoardContrastR24.Stamp contrast;\n        BoardCohortR24.Stamp cohort;\n");
        }
        if("BoardGrowthR24".equals(name)){
            body=revert369(body,"            String law=BoardPreferenceR24.base(parent.ast);\n            long units=(BoardInnovationR24.OP.equals(law)?BoardInnovationR24.COST:BoardAdaptiveR24.supports(law)||BoardAssignmentR24.kind(law)||BoardProcessR24.supports(law)?32768L:structured(law)?24576L:7168L)*n;\n            units+=(BoardSignalR24.member(parent.ast)?BoardSignalR24.WORK:512L)*n;\n","            String law=BoardPreferenceR24.base(parent.ast);\n            long units=(BoardAdaptiveR24.supports(law)||BoardAssignmentR24.kind(law)||BoardProcessR24.supports(law)?32768L:structured(law)?24576L:7168L)*n;\n            units+=(BoardSignalR24.member(parent.ast)?BoardSignalR24.WORK:512L)*n;\n");
            body=revert369(body,"        // including the immutable equal-weight rival in the same pass.\n        long cost=(3L*(BoardInnovationR24.member(origin)?BoardInnovationR24.COST:BoardFieldR24.WORK)+(BoardSignalR24.member(origin)?2L*BoardSignalR24.WORK:0)+\n                (BoardMatchedR24.member(origin)?32768L:0))*n;\n","        // including the immutable equal-weight rival in the same pass.\n        long cost=(3L*BoardFieldR24.WORK+(BoardSignalR24.member(origin)?2L*BoardSignalR24.WORK:0)+\n                (BoardMatchedR24.member(origin)?32768L:0))*n;\n");
            body=revert369(body,"            trial.put(\"program\",program.toString());\n            trial.putAll(best.training);\n            issued.put(program,trial);used.add(best.n.toString());used.add(program.toString());laws.add(best.n.op);\n","            trial.put(\"program\",program.toString());\n            BoardProcessNoteR24.measured(trial,best);\n            issued.put(program,trial);used.add(best.n.toString());used.add(program.toString());laws.add(best.n.op);\n");
            body=revert369(body,"            // grant keeps the original, already measured assignment law.\n            long readoutCost=(BoardInnovationR24.OP.equals(best.n.op)?BoardInnovationR24.COST:BoardAdaptiveR24.supports(best.n.op)||BoardAssignmentR24.kind(best.n.op)||BoardProcessR24.supports(best.n.op)?32768L:structured(best.n.op)?24576L:7168L)*n;\n            if(fromField)trial.put(\"observationPathWon\",best.n.ints[0]==grow(0,a));\n","            // grant keeps the original, already measured assignment law.\n            long readoutCost=(BoardAdaptiveR24.supports(best.n.op)||BoardAssignmentR24.kind(best.n.op)||BoardProcessR24.supports(best.n.op)?32768L:structured(best.n.op)?24576L:7168L)*n;\n            if(fromField)trial.put(\"observationPathWon\",best.n.ints[0]==grow(0,a));\n");
            body=revert369(body,"            }\n            best=BoardRaceR24.select(list,best,laws,trial);\n            if(best==null){trial.put(\"state\",\"NOT_ENOUGH_CONNECTED_EDGES\");return null;}\n","            }\n            if(best==null){trial.put(\"state\",\"NOT_ENOUGH_CONNECTED_EDGES\");return null;}\n");
            body=revert369(body,"            for(var q:list)depth=Math.max(depth,need(q.n));\n            for(var q:list)BoardRaceR24.measure(this,q,fit,freeze,late,end,depth);\n            trial.put(\"paths\",Arrays.asList(a,b));\n","            for(var q:list)depth=Math.max(depth,need(q.n));\n            for(int t=fit;t<end;t++){\n                if((t&1)==0)CooperativeContinuationR26.poll();\n                if(visible(c.data,t,depth)<depth||!allowed(t,t<freeze?freeze:t<late?late:end))continue;\n                if(law!=null&&t<freeze&&!c.data.legacyIdentityR31&&\n                        !c.data.recordedDrawKnownByR341(t,c.data.causal.before(t+1)))continue;\n                for(var q:list)q.observe(t,c.labels[t],t<freeze?-1:t<late?0:1);\n            }\n            trial.put(\"paths\",Arrays.asList(a,b));\n");
            body=revert369(body,"                        parent.policyHash().equals(other.policyHash())))return null;\n        long work=BoardInnovationR24.OP.equals(law)?BoardInnovationR24.COST:BoardFieldR24.WORK;\n        long units=2L*(law==null?5L:3L)*work*n;\n        if(!budget.quoteR24(units,units,false))return null;\n        // Run the arms sequentially. Reserve one full delayed stream\n        // plus both receipts per candidate per scheduled draw.\n        var claim=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,\n                (512L<<10)+40L*n+BoardFieldR24.bytes(c.data,end,BoardMotifR24.OP.equals(law),\n                    BoardCohortR24.OP.equals(law),BoardInnovationR24.OP.equals(law)),()->Thread.currentThread().isInterrupted());\n        if(!claim.acquired())throw new MemoryBudgetR31.CapacityWait(claim.reason);\n","                        parent.policyHash().equals(other.policyHash())))return null;\n        long units=(law==null?16384L:BoardAssignmentR24.kind(law)||BoardProcessR24.supports(law)||BoardAdaptiveR24.supports(law)?98304L:49152L)*n;\n        if(!budget.quoteR24(units,units,false))return null;\n        // Up to three simultaneous designs and one independent preference fit.\n        long extra=BoardCohortR24.OP.equals(law)?4L*(BoardCohortR24.EXTRA+BoardCohortR24.TICKET):\n                BoardMotifR24.OP.equals(law)?4L*(BoardMotifR24.EXTRA+BoardMotifR24.TICKET):0L;\n        var claim=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,\n                (768L<<10)+BoardFieldR24.bytes(c.data,end)+extra,()->Thread.currentThread().isInterrupted());\n        if(!claim.acquired())throw new MemoryBudgetR31.CapacityWait(claim.reason);\n");
            body=revert369(body,"        for(var q:list)if(n.equals(q.n))return;\n        list.add(new Proposal(n));\n    }\n","        for(var q:list)if(n.equals(q.n))return;\n        list.add(new Proposal(n,c.data,c.cache));\n    }\n");
            body=revert369(body,"        final Node n;\n        final Map<String,Object> training=new LinkedHashMap<>();\n        final double[] gain=new double[2];\n        final int[] count=new int[2];\n        BoardRaceR24.Lane lane,fixed;\n        int train;\n        Proposal(Node law){n=law;}\n        double score(){\n","        final Node n;\n        final BoardFieldR24.Stream stream;\n        final BoardFieldR24.Ticket ticket=new BoardFieldR24.Ticket();\n        final BoardFieldR24.View fitted=new BoardFieldR24.View(4096);\n        final double[] gain=new double[2];\n        final int[] count=new int[2];\n        int train;\n        Proposal(Node law,ReplayDatasetR27 d){this(law,d,null);}\n        Proposal(Node law,ReplayDatasetR27 d,FeatureCacheR27 cache){n=law;stream=new BoardFieldR24.Stream(n,d,cache);}\n        void observe(int t,int[] labels,int part){\n            stream.coordinate(ticket,t);\n            if(stream.alignment!=null){\n                if(part<0)for(var b:stream.bank)b.tick();\n                stream.forecast(ticket);\n                if(n.modelPositions!=0&&ticket.masks[0]==0){\n                    if(part<0)for(int h=0;h<stream.bank.length;h++)\n                        stream.bank[h].add(ticket,labels,0,false,false,h*K*K);\n                    return;\n                }\n                if(part<0){\n                    stream.alignment.learn(ticket,labels);\n                    for(int h=0;h<stream.bank.length;h++)stream.bank[h].add(ticket,labels,0,false,false,h*K*K);\n                    train++;\n                }else{\n                    for(int i=0;i<K;i++)gain[part]+=StrictMath.log(K*stream.p[i*K+labels[i]-1])/K;\n                    count[part]++;\n                    // This is sealed validation inside H_TRAIN. Discard\n                    // the prediction after scoring it, without a fit or\n                    // a second charge when the same scratch cell is reused.\n                    if(ticket.contrast!=null)ticket.contrast.issued=-1;\n                    if(ticket.cohort!=null)ticket.cohort.issued=-1;\n                    if(ticket.motif!=null)ticket.motif.issued=-1;\n                }\n                return;\n            }\n            if(part<0){\n                fitted.add(ticket,labels,0,stream.relation,stream.pool,0);train++;\n            }else{\n                fitted.distribution(ticket,stream.relation,stream.pool,0);\n                double delta=0.;\n                for(int i=0;i<K;i++)delta+=StrictMath.log(K*ticket.predictions[i*K+labels[i]-1]);\n                gain[part]+=delta/K;count[part]++;\n            }\n        }\n        double score(){\n");
        }
        if("BoardPreferenceR24".equals(name)){
            body=revert369(body,"    static int index(String op){\n        if(BoardInnovationR24.OP.equals(op))return BoardInnovationR24.CODE;\n        if(BoardCohortR24.OP.equals(op))return BoardCohortR24.CODE;\n","    static int index(String op){\n        if(BoardCohortR24.OP.equals(op))return BoardCohortR24.CODE;\n");
            body=revert369(body,"    static boolean registered(int law){\n        return law>=0&&(law<OPS.length||law==BoardNeuralR24.CODE||law==BoardContrastR24.CODE||law==BoardMotifR24.CODE||law==BoardCohortR24.CODE||law==BoardInnovationR24.CODE);\n    }\n    static String provider(int law){\n        if(law==BoardInnovationR24.CODE)return BoardInnovationR24.OP;\n        if(law==BoardCohortR24.CODE)return BoardCohortR24.OP;\n","    static boolean registered(int law){\n        return law>=0&&(law<OPS.length||law==BoardNeuralR24.CODE||law==BoardContrastR24.CODE||law==BoardMotifR24.CODE||law==BoardCohortR24.CODE);\n    }\n    static String provider(int law){\n        if(law==BoardCohortR24.CODE)return BoardCohortR24.OP;\n");
        }
        if("BoardProcessNoteR24".equals(name)){
            body=revert369(body,"        BoardActionPairR24.append(out,m);\n        BoardRaceR24.append(out,m);\n        if(m.containsKey(\"siteContest\")){\n","        BoardActionPairR24.append(out,m);\n        if(m.containsKey(\"siteContest\")){\n");
            body=revert369(body,"                ordered+=n;\n                lines.append(BoardInnovationR24.OP.equals(op)?\"\\n双向误差矩阵 · 送筛 \":\n                        BoardCohortR24.OP.equals(op)?\"\\n十位分组迁移 · 送筛 \":\n                        BoardMotifR24.OP.equals(op)?\"\\n双路径交汇校正 · 送筛 \":\n","                ordered+=n;\n                lines.append(BoardCohortR24.OP.equals(op)?\"\\n十位分组迁移 · 送筛 \":\n                        BoardMotifR24.OP.equals(op)?\"\\n双路径交汇校正 · 送筛 \":\n");
            body=revert369(body,"        StringBuilder lines=new StringBuilder();\n        check(methods.size()<=BoardProgramR24.OPS.length+6);\n        for(var entry:methods.entrySet()){\n            String op=entry.getKey();\n            check(BoardInnovationR24.OP.equals(op)||BoardBlendR24.OP.equals(op)||BoardNeuralR24.OP.equals(op)||BoardContrastR24.OP.equals(op)||BoardCohortR24.OP.equals(op)||BoardMotifR24.OP.equals(op)||Arrays.asList(BoardProgramR24.OPS).contains(op));\n            var a=list(entry.getValue(),7);check(a.size()==7);\n","        StringBuilder lines=new StringBuilder();\n        check(methods.size()<=BoardProgramR24.OPS.length+5);\n        for(var entry:methods.entrySet()){\n            String op=entry.getKey();\n            check(BoardBlendR24.OP.equals(op)||BoardNeuralR24.OP.equals(op)||BoardContrastR24.OP.equals(op)||BoardCohortR24.OP.equals(op)||BoardMotifR24.OP.equals(op)||Arrays.asList(BoardProgramR24.OPS).contains(op));\n            var a=list(entry.getValue(),7);check(a.size()==7);\n");
            body=revert369(body,"        var note=new LinkedHashMap<String,Object>();\n        BoardRaceR24.publish(note,studies);\n        BoardActionPairR24.publish(note,studies);\n","        var note=new LinkedHashMap<String,Object>();\n        BoardActionPairR24.publish(note,studies);\n");
            body=revert369(body,"        }\n        if(!(selected.alignment instanceof BoardProcessR24))return;\n        var learner=(BoardProcessR24)selected.alignment;\n        trial.put(\"assignmentFit\",learner.updates);\n","        }\n        if(!(selected.stream.alignment instanceof BoardProcessR24))return;\n        var learner=(BoardProcessR24)selected.stream.alignment;\n        trial.put(\"assignmentFit\",learner.updates);\n");
            body=revert369(body,"    static final String KEY=\"jointMethods372\",ABI=\"R24_JOINT_PROCESS_RECEIPT_1\";\n    static void measured(Map<String,Object> trial,BoardFieldR24.Stream selected){\n        if(selected.alignment instanceof BoardAssignmentR24){\n            var model=(BoardAssignmentR24)selected.alignment;\n            trial.put(\"assignmentFit\",model.updates);\n            trial.put(\"assignmentBasis\",model instanceof BoardInnovationR24?BoardInnovationR24.ABI:\n                    model instanceof BoardCohortR24?BoardCohortR24.ABI:\n                    model instanceof BoardMotifR24?BoardMotifR24.ABI:\n","    static final String KEY=\"jointMethods372\",ABI=\"R24_JOINT_PROCESS_RECEIPT_1\";\n    static void measured(Map<String,Object> trial,BoardGrowthR24.Proposal selected){\n        if(selected.stream.alignment instanceof BoardAssignmentR24){\n            var model=(BoardAssignmentR24)selected.stream.alignment;\n            trial.put(\"assignmentFit\",model.updates);\n            trial.put(\"assignmentBasis\",model instanceof BoardCohortR24?BoardCohortR24.ABI:\n                    model instanceof BoardMotifR24?BoardMotifR24.ABI:\n");
        }
        if("BoardProgramR24".equals(name)){
            body=revert369(body,"            return explain(underlying(n))+\" · 配对选位 \"+BoardPreferenceR24.formula(n.ints[2]);\n        String law=BoardInnovationR24.OP.equals(n.op)?\"双向误差矩阵学习\":\n                BoardCohortR24.OP.equals(n.op)?\"二元与三元组联合迁移\":\n                BoardMotifR24.OP.equals(n.op)?\"双路径交汇与分层校正\":\n","            return explain(underlying(n))+\" · 配对选位 \"+BoardPreferenceR24.formula(n.ints[2]);\n        String law=BoardCohortR24.OP.equals(n.op)?\"二元与三元组联合迁移\":\n                BoardMotifR24.OP.equals(n.op)?\"双路径交汇与分层校正\":\n");
            body=revert369(body,"        if(!word(a)||!word(b))return false;\n        if(BoardCohortR24.OP.equals(n.op)||BoardInnovationR24.OP.equals(n.op))return a!=b;\n        if(BoardMotifR24.OP.equals(n.op))return a!=0&&b!=0&&a!=b;\n","        if(!word(a)||!word(b))return false;\n        if(BoardCohortR24.OP.equals(n.op))return a!=b;\n        if(BoardMotifR24.OP.equals(n.op))return a!=0&&b!=0&&a!=b;\n");
        }
        if("CreationBudgetR31".equals(name)){
            body=revert369(body,"                if(ReceiptStreamR24.kind(node.op))size+=ReceiptStreamR24.WORK;\n                if(BoardProgramR24.kind(node.op))size+=(BoardBlendR24.blend(node)?3L:1L)*\n                        (BoardInnovationR24.member(node)?BoardInnovationR24.COST:BoardFieldR24.WORK);\n                if(BoardMatchedR24.member(node))size+=(BoardBlendR24.blend(node)?2L:1L)*(BoardSignalR24.WORK+4096L);\n","                if(ReceiptStreamR24.kind(node.op))size+=ReceiptStreamR24.WORK;\n                if(BoardProgramR24.kind(node.op))size+=(BoardBlendR24.blend(node)?3L:1L)*BoardFieldR24.WORK;\n                if(BoardMatchedR24.member(node))size+=(BoardBlendR24.blend(node)?2L:1L)*(BoardSignalR24.WORK+4096L);\n");
        }
        if("EvolutionLoopR27".equals(name)){
            body=revert369(body,"                            \"I02\".equals(id)?BoardAdaptiveR24.ORBIT:\n                            \"I04\".equals(id)?BoardInnovationR24.OP:\n                            \"I06\".equals(id)?BoardProcessR24.BRANCH:\n","                            \"I02\".equals(id)?BoardAdaptiveR24.ORBIT:\n                            \"I06\".equals(id)?BoardProcessR24.BRANCH:\n");
        }
        if("FormulaDescriptionR24".equals(name)){
            body=revert369(body,"                \"逐期比较十位的相对次序、联合次序和整盘结构变化。对照原选位，只有两种选择命中结果不同时才调整优先级。\":\"\")+\n                (BoardInnovationR24.member(root)?\"每期先算十个位置与十个号码的联合分配。开奖后把实际分配减去原预测，分 10、100、1000、4096 期半衰期累积误差。学习误差怎样在位置间、号码间传递，再联合重算一百格。\":\"\")+\n                (BoardCohortR24.member(root)?\"比较整盘 45 对、120 组三位的迁移，扣掉较低阶关系。分别在 10、100、1000、4096 期半衰期上学习，同时比较十位，逐期按开奖修正。\":\"\")+\n","                \"逐期比较十位的相对次序、联合次序和整盘结构变化。对照原选位，只有两种选择命中结果不同时才调整优先级。\":\"\")+\n                (BoardCohortR24.member(root)?\"比较整盘 45 对、120 组三位的迁移，扣掉较低阶关系。分别在 10、100、1000、4096 期半衰期上学习，同时比较十位，逐期按开奖修正。\":\"\")+\n");
        }
        if("PolicyAstR27".equals(name)){
            body=revert369(body,"                        +OrbitSpectrumR24.explain(leaf(OrbitSpectrumR24.TRANSPORT,ActionSetR24.address(n,2),ActionSetR24.address(n,3)))+\"）\";\n            case BoardOrderR24.OP:case BoardNeuralR24.OP:case BoardContrastR24.OP:case BoardMotifR24.OP:case BoardCohortR24.OP:case BoardInnovationR24.OP:\n            case BoardProcessR24.PRODUCT:case BoardProcessR24.BRANCH:\n","                        +OrbitSpectrumR24.explain(leaf(OrbitSpectrumR24.TRANSPORT,ActionSetR24.address(n,2),ActionSetR24.address(n,3)))+\"）\";\n            case BoardOrderR24.OP:case BoardNeuralR24.OP:case BoardContrastR24.OP:case BoardMotifR24.OP:case BoardCohortR24.OP:\n            case BoardProcessR24.PRODUCT:case BoardProcessR24.BRANCH:\n");
            body=revert369(body,"        LEAVES.put(BoardNeuralR24.OP,new Object[]{2,Type.PROB});\n        LEAVES.put(BoardInnovationR24.OP,new Object[]{2,Type.PROB});\n        LEAVES.put(BoardCohortR24.OP,new Object[]{2,Type.PROB});\n","        LEAVES.put(BoardNeuralR24.OP,new Object[]{2,Type.PROB});\n        LEAVES.put(BoardCohortR24.OP,new Object[]{2,Type.PROB});\n");
        }
        if("PolicySpecR27".equals(name)){
            body=revert369(body,"            readout.put(\"surface\",\"ALL_TEN_DELAYED_ASSIGNMENT_K3_V1\");\n            up.put(\"rule\",BoardInnovationR24.member(ast)?\"DELAYED_TWO_SIDED_GRADIENT_1\":BoardCohortR24.member(ast)?\"DELAYED_SUBSET_RIDGE_1\":BoardMotifR24.member(ast)?\"DELAYED_PROJECTION_ADVICE_1\":BoardContrastR24.member(ast)?\"DELAYED_RECTANGLE_ADVICE_1\":BoardNeuralR24.member(ast)?\"DELAYED_NEURAL_ASSIGNMENT_PATH_1\":BoardOrderR24.member(ast)?\"DELAYED_RANK_MATCHING_GRADIENT_1\":\"ENDPOINT_RIDGE_WITH_SITE_MIXTURE_V1\");\n        }\n","            readout.put(\"surface\",\"ALL_TEN_DELAYED_ASSIGNMENT_K3_V1\");\n            up.put(\"rule\",BoardCohortR24.member(ast)?\"DELAYED_SUBSET_RIDGE_1\":BoardMotifR24.member(ast)?\"DELAYED_PROJECTION_ADVICE_1\":BoardContrastR24.member(ast)?\"DELAYED_RECTANGLE_ADVICE_1\":BoardNeuralR24.member(ast)?\"DELAYED_NEURAL_ASSIGNMENT_PATH_1\":BoardOrderR24.member(ast)?\"DELAYED_RANK_MATCHING_GRADIENT_1\":\"ENDPOINT_RIDGE_WITH_SITE_MIXTURE_V1\");\n        }\n");
            body=revert369(body,"            if(BoardOrderR24.member(ast))m.put(\"jointRanks\",BoardOrderR24.ABI);\n            if(BoardInnovationR24.member(ast))m.put(\"jointInnovation\",BoardInnovationR24.ABI);\n            if(BoardCohortR24.member(ast))m.put(\"jointSubsets\",BoardCohortR24.ABI);\n","            if(BoardOrderR24.member(ast))m.put(\"jointRanks\",BoardOrderR24.ABI);\n            if(BoardCohortR24.member(ast))m.put(\"jointSubsets\",BoardCohortR24.ABI);\n");
        }
        return body.getBytes(UTF_8);
    }
    @Test public void jointArchiveGeneration388IsPinned() throws Exception {
        Path root=R27TestSupport.root().toPath().resolve(ROOT+"strategyv2");
        String[][] reviewed={
                {"BoardAssignmentR24","09962e897fdebaef30c6baa4f4a1cc4e993c90108d04e36bf61abda8f0357bc6"},
                {"BoardFieldR24","d909cffa1db90af6164e1724d4d4a6486398bb54dd490d9935d453e754d8ff99"},
                {"BoardGrowthR24","49c4c698f307bc19db92847c0044f84bf1ab0e99f792763a52b55c21167219c2"},
                {"BoardInnovationR24","e18781c54e346bb52cf742ab6a991726c6e701fcd45bf5f4ab66195d843ef44e"},
                {"BoardPreferenceR24","df69b1cf897494477cc372d34aaefd927d35f731e33667e12027bd92fd80cd52"},
                {"BoardProcessNoteR24","5a496a4b64f052b8cbe8bd6e2811de529ce6dc92e3495b4b8f7eaf47b131dc47"},
                {"BoardProgramR24","8762deb2d28387ceaa1c940953b84cf6032f56232d87bf90a8c986a7e85fc65c"},
                {"BoardRaceR24","cfe09e92963dc0aa9a0b4a3b4177b97e0ab8c8e4e98e96258e6ef6e7a6b0d793"},
                {"CreationBudgetR31","a4f9707d57f6290dbaab2168ac0e96d764f5b8bc09d815931fe173dc29b09b3e"},
                {"EvolutionLoopR27","ce03130b615bfa7b7a6823a43d2fba7d2ed4e9f740e35581052601d10b414e34"},
                {"FormulaDescriptionR24","8890c058713f555dfc62f86c5e566f8856992ef1b96a85cc1b8aac1da4639efb"},
                {"PolicyAstR27","6529d15e4a859ae0dad49a7d53d895825934fe3568f140b11abde723d05999e4"},
                {"PolicySpecR27","24b2ff1970756f0812c33fb5efd71c8cae515c98d27dc3b978614a8554b6e074"}
        };
        for(String[] x:reviewed){
            byte[] source=ReviewedDelta35Test.from414("strategyv2/"+x[0],Files.readAllBytes(root.resolve(x[0]+".java")));
            source=before414(x[0],source);
            source=before413(x[0],source);
            source=before412(x[0],source);
            source=before411(x[0],source);
            source=before410(x[0],source);
            source=before409(x[0],source);
            source=before408(x[0],source);
            source=before407(x[0],source);
            source=before406(x[0],source);
            source=before405(x[0],source);
            source=before404(x[0],source);
            source=before403(x[0],source);
            source=before402(x[0],source);
            source=before401(x[0],source);
            source=before400(x[0],source);
            source=before399(x[0],source);
            source=before398(x[0],source);
            source=before397(x[0],source);
            source=before396(x[0],source);
            source=before395(x[0],source);
            source=before394(x[0],source);
            source=before393(x[0],source);
            source=before392(x[0],source);
            source=before391(x[0],source);
            source=before390(x[0],source);
            source=before389(x[0],source);
            assertEquals(x[0],x[1],StatsR27.sha256(source));
            source[source.length/2]^=1;
            assertNotEquals(x[1],StatsR27.sha256(source));
        }
    }

    private static byte[] before389(String name,byte[] src){
        String body=new String(src,UTF_8);
        if("BoardGrowthR24".equals(name)){
            body=revert369(body,"            if(best==null){trial.put(\"state\",\"NOT_ENOUGH_CONNECTED_EDGES\");return null;}\n            if(transfer!=null){\n                if(extra!=null)transfer.state=best==extra?\"ACCEPT\":\"HOLD\";\n                trial.put(BoardTransferR24.KEY,transfer.freeze());\n            }\n            String[] sources=parent==null?new String[0]:other==null?new String[]{parent.policyHash()}:\n","            if(best==null){trial.put(\"state\",\"NOT_ENOUGH_CONNECTED_EDGES\");return null;}\n            String[] sources=parent==null?new String[0]:other==null?new String[]{parent.policyHash()}:\n");
            body=revert369(body,"                report.add(Arrays.asList(q.n.toString(),q.train,q.count[0],q.count[1],q.gain[0],q.gain[1]));\n                // Only the ordinary candidates choose the reference. A\n                // discovery must win a separate paired action comparison.\n                if(q==extra||!Double.isFinite(value))continue;\n                boolean fresh=!laws.contains(q.n.op),oldFresh=best!=null&&!laws.contains(best.n.op);\n","                report.add(Arrays.asList(q.n.toString(),q.train,q.count[0],q.count[1],q.gain[0],q.gain[1]));\n                if(!Double.isFinite(value))continue;\n                boolean fresh=!laws.contains(q.n.op),oldFresh=best!=null&&!laws.contains(best.n.op);\n");
            body=revert369(body,"            if(list.isEmpty()){trial.put(\"state\",\"NO_DISTINCT_PROPOSAL\");return null;}\n            BoardTransferR24.Plan transfer=null;Proposal extra=null;\n            if(parent==null&&BoardInnovationR24.OP.equals(law)&&pair==null&&cohortCue==0){\n                transfer=BoardTransferR24.nominate(this,links,a,b,start,fit,trial);\n                if(transfer!=null&&\"PROPOSED\".equals(transfer.state)){\n                    int prior=list.size();\n                    submit(list,law,grow(0,transfer.lag),grow(0,b),null,null);\n                    if(list.size()==prior)transfer.state=\"DUPLICATE\";\n                    else{\n                        long comparison=2L*BoardInnovationR24.COST*n;\n                        if(!budget.quoteR24(comparison,comparison,false)||!budget.reserveComparisonR24(family,comparison)){\n                            list.remove(prior);transfer.state=\"WAIT_BUDGET\";\n                        }else{\n                            trial.put(\"relationReplayUnits\",comparison);\n                            extra=list.get(prior);\n                            transfer.program=extra.n.toString();\n                        }\n                    }\n                }\n            }\n            int depth=1;\n","            if(list.isEmpty()){trial.put(\"state\",\"NO_DISTINCT_PROPOSAL\");return null;}\n            int depth=1;\n");
        }
        if("BoardProcessNoteR24".equals(name)){
            body=revert369(body,"        BoardRaceR24.append(out,m);\n        BoardTurnR24.append(out,m,gen,source);\n        if(m.containsKey(BoardTransferR24.KEY)){\n            var p=BoardTransferR24.read(m.get(BoardTransferR24.KEY));\n            out.append(\"\\n十位跨期关联 · 发现段测试 \").append(p.tested()).append(\" 个其他间隔，\")\n                    .append(p.eligible()).append(\" 个跨尺度重复\\n\")\n                    .append(\"回溯 \").append(p.lag).append(\" 期 · \").append(BoardTransferR24.status(p));\n        }\n        if(m.containsKey(\"siteContest\")){\n","        BoardRaceR24.append(out,m);\n        if(m.containsKey(\"siteContest\")){\n");
            body=revert369(body,"        BoardRaceR24.publish(note,studies);\n        BoardTransferR24.publish(note,studies);\n        BoardActionPairR24.publish(note,studies);\n","        BoardRaceR24.publish(note,studies);\n        BoardActionPairR24.publish(note,studies);\n");
        }
        if("BoardRaceR24".equals(name)){
            body=revert369(body,"        note.put(KEY,Arrays.asList(ABI,\"H_TRAIN\",counts));\n        BoardTurnR24.publish(note,source);\n    }\n","        note.put(KEY,Arrays.asList(ABI,\"H_TRAIN\",counts));\n    }\n");
            body=revert369(body,"        }\n        BoardTurnR24.save(note,held==null?BoardTurnR24.read(best):held,blocked);\n        return best;\n","        }\n        return best;\n");
            body=revert369(body,"            if(!q.lane.superiorTo(original.lane))continue;\n            var effect=BoardTurnR24.read(q);\n            if(BoardTurnR24.harm(effect)){blocked++;continue;}\n            if(best==original||q.lane.minimumGain()>best.lane.minimumGain()){best=q;held=effect;}\n        }\n","            if(!q.lane.superiorTo(original.lane))continue;\n            if(best==original||q.lane.minimumGain()>best.lane.minimumGain())best=q;\n        }\n");
            body=revert369(body,"        Proposal best=original;\n        int tested=0,blocked=0;\n        BoardTurnR24.Half[] held=null;\n        for(var q:list){\n","        Proposal best=original;\n        int tested=0;\n        for(var q:list){\n");
        }
        if("DiscoveryPagesR24".equals(name)){
            body=revert369(body,"        return read(db,cancel,generation,source,bytes,null);\n    }\n    static Map<String,Object> board(SQLiteDatabase db,CancellationSignal cancel,int id,String source,long bytes){\n        return DiscoverySectionsR24.board(id,source,part->read(db,cancel,id,source,bytes,part));\n    }\n","        return read(db,cancel,generation,source,bytes,null);\n    }\n");
        }
        if("ResearchSheetR24".equals(name)){
            body=revert369(body,"        if(!any(r)){check(!r.containsKey(KEY));return \"\";}\n        requireSeal(r);\n        StringBuilder text=new StringBuilder();\n","        if(!any(r)){check(!r.containsKey(KEY));return \"\";}\n        check(pin(r).equals(r.get(KEY)));\n        StringBuilder text=new StringBuilder();\n");
            body=revert369(body,"        return hash(Arrays.asList(DOMAIN,false,selected));\n    }\n    static void requireSeal(Map<String,Object> record){\n        check(pin(record).equals(record.get(KEY)));\n    }\n","        return hash(Arrays.asList(DOMAIN,false,selected));\n    }\n");
        }
        return body.getBytes(UTF_8);
    }
    @Test public void jointArchiveGeneration389IsPinned() throws Exception {
        Path root=R27TestSupport.root().toPath().resolve(ROOT+"strategyv2");
        String[][] reviewed={
                {"BoardGrowthR24","33c3b93fa7aa700277123246fb0c1a7da328eee9ca4e03b617c959d487f7e6ce"},
                {"BoardProcessNoteR24","b7d6a94f055aa626c07e3e00500366418890f5ed3bbfd9b54f59a3bfc1229d0a"},
                {"BoardRaceR24","7a51bcb91e172855cd2d51c1a37678eda47fadbca206f344693572fc35460374"},
                {"BoardTransferR24","b4c28af838528b2456374b0c78c87b2e26b4136a756550dffb44387e7944c099"},
                {"BoardTurnR24","8f6b0420b305a249fd51518c6c385fa88dab69a693e3f373921c8e9f4b020c95"},
                {"BoardTurnStoreR24","89ebf7a56e789558eb386dabe18900b7f2b4cec11f5f14bef80e0458933788bf"},
                {"DiscoveryPagesR24","ca344d615fc5678c38e0199dd090394c1e0cde419f80e4e475aab8bc3b7a898c"},
                {"DiscoverySectionsR24","79d8bfb3593e8292b7294cc3862c50e6982775972747b144d1a21a454b903992"},
                {"ResearchSheetR24","24576c6ec9126e39704fc1315e248f88644aa0f069e1b1b3dcb608906868a6bd"}
        };
        for(String[] x:reviewed){
            byte[] source=ReviewedDelta35Test.from414("strategyv2/"+x[0],Files.readAllBytes(root.resolve(x[0]+".java")));
            source=before414(x[0],source);
            source=before413(x[0],source);
            source=before412(x[0],source);
            source=before411(x[0],source);
            source=before410(x[0],source);
            source=before409(x[0],source);
            source=before408(x[0],source);
            source=before407(x[0],source);
            source=before406(x[0],source);
            source=before405(x[0],source);
            source=before404(x[0],source);
            source=before403(x[0],source);
            source=before402(x[0],source);
            source=before401(x[0],source);
            source=before400(x[0],source);
            source=before399(x[0],source);
            source=before398(x[0],source);
            source=before397(x[0],source);
            source=before396(x[0],source);
            source=before395(x[0],source);
            source=before394(x[0],source);
            source=before393(x[0],source);
            source=before392(x[0],source);
            source=before391(x[0],source);
            source=before390(x[0],source);
            assertEquals(x[0],x[1],StatsR27.sha256(source));
            source[source.length/2]^=1;
            assertNotEquals(x[1],StatsR27.sha256(source));
        }
    }

    private static byte[] before390(String name,byte[] src){
        String body=new String(src,UTF_8);
        return body.getBytes(UTF_8);
    }
    @Test public void jointArchiveGeneration390IsPinned() throws Exception {
        Path root=R27TestSupport.root().toPath().resolve(ROOT+"strategyv2");
        String[][] reviewed={
                {"AtomNetR27","1ab6333ba5e51decafa6fb4ecf06ad48c975a449d3aac015cd123010d8205956"},
                {"AtomNetSessionR30","772044e0c9f5c949d6d9efbdcc0c87c0582242f44e2cb9c7112634e1c158677b"},
                {"AtomNetTrainerR27","9ccce0d625e728d292a862abfddeeaed83a269b28bf2c805c91ea8db3416a0ed"},
                {"AtomWireR24","d0a2e828fa98aaf054b0d97a39214c0e2bfc11495e34c7338528695eaaed5d87"},
                {"ModelArtifactR29","463b8ae74061d384e8c57feb32d22566a4304ed2f2c45bd5875c337bad5a5ebf"}
        };
        for(String[] x:reviewed){
            byte[] source=ReviewedDelta35Test.from414("strategyv2/"+x[0],Files.readAllBytes(root.resolve(x[0]+".java")));
            source=before414(x[0],source);
            source=before413(x[0],source);
            source=before412(x[0],source);
            source=before411(x[0],source);
            source=before410(x[0],source);
            source=before409(x[0],source);
            source=before408(x[0],source);
            source=before407(x[0],source);
            source=before406(x[0],source);
            source=before405(x[0],source);
            source=before404(x[0],source);
            source=before403(x[0],source);
            source=before402(x[0],source);
            source=before401(x[0],source);
            source=before400(x[0],source);
            source=before399(x[0],source);
            source=before398(x[0],source);
            source=before397(x[0],source);
            source=before396(x[0],source);
            source=before395(x[0],source);
            source=before394(x[0],source);
            source=before393(x[0],source);
            source=before392(x[0],source);
            source=before391(x[0],source);
            assertEquals(x[0],x[1],StatsR27.sha256(source));
            source[source.length/2]^=1;
            assertNotEquals(x[1],StatsR27.sha256(source));
        }
    }

    private static byte[] before391(String name,byte[] src){
        String body=new String(src,UTF_8);
        if("BoardGrowthR24".equals(name)){
            body=revert369(body,"            }\n            // Keep the ordinary same-date baseline. A new ordered word must\n            // additionally beat it on held-out full-field loss in both bands.\n            if(composition!=null&&extra!=null&&!OrderedMovementR24.improves(extra,best))\n                list.remove(extra);\n            best=BoardRaceR24.select(list,best,laws,trial);\n            if(best==null){trial.put(\"state\",\"NOT_ENOUGH_CONNECTED_EDGES\");return null;}\n            if(composition!=null){\n                if(extra!=null)outcome=best==extra?OrderedMovementR24.APPLIED:OrderedMovementR24.HELD;\n                trial.put(OrderedMovementR24.KEY,OrderedMovementR24.encode(composition,law,outcome,attempt));\n            }\n            if(transfer!=null){\n","            }\n            best=BoardRaceR24.select(list,best,laws,trial);\n            if(best==null){trial.put(\"state\",\"NOT_ENOUGH_CONNECTED_EDGES\");return null;}\n            if(transfer!=null){\n");
            body=revert369(body,"            for(var q:list)depth=Math.max(depth,need(q.n));\n            OrderedMovementR24.Plan composition=null;\n            String outcome=\"\",attempt=\"\";\n            if(parent==null&&extra==null&&pair==null&&cohortCue==0&&OrderedMovementR24.accepts(law)){\n                composition=ordered.obtain(this,family,start,fit,depth,trial);\n                if(composition!=null){\n                    if(composition.proposed==0)outcome=OrderedMovementR24.NO_PATH;\n                    else if(!composition.held())outcome=OrderedMovementR24.VETO;\n                    else if(depth(composition.proposed)>depth)outcome=OrderedMovementR24.DEPTH;\n                    else{\n                        int prior=list.size();\n                        submit(list,law,composition.proposed,0,null,null);\n                        if(list.size()==prior)outcome=OrderedMovementR24.DUPLICATE;\n                        else{\n                            long value=2L*work*n;\n                            if(!budget.quoteR24(value,value,false)||!budget.reserveComparisonR24(family,value)){\n                                list.remove(prior);outcome=OrderedMovementR24.BUDGET;\n                            }else{\n                                extra=list.get(prior);attempt=extra.n.toString();\n                                trial.put(\"wordReplayUnits\",value);\n                            }\n                        }\n                    }\n                }\n            }\n            for(var q:list)BoardRaceR24.measure(this,q,fit,freeze,late,end,depth);\n","            for(var q:list)depth=Math.max(depth,need(q.n));\n            for(var q:list)BoardRaceR24.measure(this,q,fit,freeze,late,end,depth);\n");
            body=revert369(body,"    private Cuts cuts;\n    private final OrderedMovementR24.Study ordered=new OrderedMovementR24.Study();\n    private static final class Cuts {\n","    private Cuts cuts;\n    private static final class Cuts {\n");
        }
        if("BoardOriginalR24".equals(name)){
            body=revert369(body,"        }\n        /** Most recent authenticated selection in this page. Never guess\n         * a site from the policy's all-board domain or a settled winner. */\n        public String head(){\n            if(last==null)return \"\";\n            return latest+\" 期 · 第 \"+last.selected+\" 位 · \"+(valid.get(latest).act==1?\"观察信号\":\"原定跳过\")+\n                    \"\\n冻结前已用 \"+last.settled+\" 期反馈\";\n        }\n        public String detail(){\n","        }\n        public String detail(){\n");
        }
        if("BoardProcessNoteR24".equals(name)){
            body=revert369(body,"        BoardRaceR24.append(out,m);\n        OrderedMovementR24.append(out,m);\n        BoardTurnR24.append(out,m,gen,source);\n","        BoardRaceR24.append(out,m);\n        BoardTurnR24.append(out,m,gen,source);\n");
            body=revert369(body,"        BoardTransferR24.publish(note,studies);\n        OrderedMovementR24.publish(note,studies);\n        BoardActionPairR24.publish(note,studies);\n","        BoardTransferR24.publish(note,studies);\n        BoardActionPairR24.publish(note,studies);\n");
        }
        if("BoardReceiptR24".equals(name)){
            body=revert369(body,"                row+1,members(row),row+1==position?\" · 原选\":\"\",note,score[row],100.*total(row));\n    }\n    /** Values copied from the frozen prediction, before this result.\n     * A timeline must not average them using the later hit or skip. */\n    public double horizonWeight(int index){\n        if(index<0||index>=4||scale.length!=4)throw new IllegalArgumentException(\"R24_SCALE_RANGE\");\n        return scale[index];\n    }\n","                row+1,members(row),row+1==position?\" · 原选\":\"\",note,score[row],100.*total(row));\n    }\n");
        }
        if("FormulaDescriptionR24".equals(name)){
            body=revert369(body,"        board=BoardProgramR24.root(p);\n        contextLength=board?BoardProgramR24.need(p.ast):0;\n        position=p.position;pathWindow=ForecastWindowR24.tracked(p.ast);\n","        board=BoardProgramR24.root(p);\n        position=p.position;pathWindow=ForecastWindowR24.tracked(p.ast);\n");
            body=revert369(body,"    public final int position;\n    /** Number of consecutive visible permutations needed at prediction.\n     * This is neither the training sample count nor the longest memory. */\n    public final int contextLength;\n    public String mechanismTitle(){\n        int sep=caption.indexOf(\" · \");\n        return board&&sep>0?caption.substring(0,sep):caption;\n    }\n    public String timeBasis(){\n        if(!board)return \"\";\n        return \"输入需连续 \"+contextLength+\" 期 · 映射间隔只用于定位历史排列。\"\n                +\"\\n学习按 10、100、1000、4096 期四个时间尺度更新。尺度不等于已有样本数。\";\n    }\n    public final boolean board;\n","    public final int position;\n    public final boolean board;\n");
        }
        return body.getBytes(UTF_8);
    }
    @Test public void jointArchiveGeneration391IsPinned() throws Exception {
        Path root=R27TestSupport.root().toPath().resolve(ROOT+"strategyv2");
        String[][] reviewed={
                {"BoardGrowthR24","c069afba9cf78de49954bea33540ef9ededb03875de3156afc5250fd7112729d"},
                {"BoardOriginalR24","8bd3c1654879d118122a43cb8d731535ecb5736975172c7f4e267f95b24bccb9"},
                {"BoardProcessNoteR24","93b2162b52f7f817c2174c5ba27a080fb49353a07c7d63806e7ea95b6935a963"},
                {"BoardReceiptR24","3566df8fc669bfee746a6dbb1d14984a502720294e7e5f2e0c9eda2cddbde130"},
                {"FormulaDescriptionR24","ce82d71aae2ffdad6e7dbbbf4e743ef2e67b9d544d59f9b88842f9b93a2b302a"},
                {"OrderedMovementR24","33da9f06210a7f95dcef46b4cb91cd3d977c25fd457aa5d41650a27fdcec6fac"}
        };
        for(String[] x:reviewed){
            byte[] source=ReviewedDelta35Test.from414("strategyv2/"+x[0],Files.readAllBytes(root.resolve(x[0]+".java")));
            source=before414(x[0],source);
            source=before413(x[0],source);
            source=before412(x[0],source);
            source=before411(x[0],source);
            source=before410(x[0],source);
            source=before409(x[0],source);
            source=before408(x[0],source);
            source=before407(x[0],source);
            source=before406(x[0],source);
            source=before405(x[0],source);
            source=before404(x[0],source);
            source=before403(x[0],source);
            source=before402(x[0],source);
            source=before401(x[0],source);
            source=before400(x[0],source);
            source=before399(x[0],source);
            source=before398(x[0],source);
            source=before397(x[0],source);
            source=before396(x[0],source);
            source=before395(x[0],source);
            source=before394(x[0],source);
            source=before393(x[0],source);
            source=before392(x[0],source);
            assertEquals(x[0],x[1],StatsR27.sha256(source));
            source[source.length/2]^=1;
            assertNotEquals(x[1],StatsR27.sha256(source));
        }
    }

    private static byte[] before392(String name,byte[] src){
        String body=new String(src,UTF_8);
        return body.getBytes(UTF_8);
    }
    @Test public void jointArchiveGeneration392IsPinned() throws Exception {
        Path root=R27TestSupport.root().toPath().resolve(ROOT+"strategyv2");
        String[][] reviewed={
                {"AtomNetPublicationR31","f496373c1f7ce16c6deef481961c3e78fa0b7399e3613df54559cbbcad79e808"},
                {"CheckpointArtifactsR26","296c238246994007bfb58c4dad7a7fde9f5c6374c042d45bb07ad80789040e3d"},
                {"ChunkedCheckpointR26","29aecb2aef13bc673234ec3c0252fff4d3b58f30e8221860cac7ec7a848446e1"}
        };
        for(String[] x:reviewed){
            byte[] source=ReviewedDelta35Test.from414("strategyv2/"+x[0],Files.readAllBytes(root.resolve(x[0]+".java")));
            source=before414(x[0],source);
            source=before413(x[0],source);
            source=before412(x[0],source);
            source=before411(x[0],source);
            source=before410(x[0],source);
            source=before409(x[0],source);
            source=before408(x[0],source);
            source=before407(x[0],source);
            source=before406(x[0],source);
            source=before405(x[0],source);
            source=before404(x[0],source);
            source=before403(x[0],source);
            source=before402(x[0],source);
            source=before401(x[0],source);
            source=before400(x[0],source);
            source=before399(x[0],source);
            source=before398(x[0],source);
            source=before397(x[0],source);
            source=before396(x[0],source);
            source=before395(x[0],source);
            source=before394(x[0],source);
            source=before393(x[0],source);
            assertEquals(x[0],x[1],StatsR27.sha256(source));
            source[source.length/2]^=1;
            assertNotEquals(x[1],StatsR27.sha256(source));
        }
    }

    private static byte[] before393(String name,byte[] src){
        String body=new String(src,UTF_8);
        if("BoardActionPairR24".equals(name)){
            body=revert369(body,"                    .append(\" · 实际改选 \").append(reasons[4]);\n            if(summary.containsKey(SITE)){\n                var c=list(summary.get(SITE),6);check(SiteContrastR24.ABI.equals(c.get(0)));\n                int count=val(c,1,programs),kept=val(c,2,Math.min(count,ok));\n                int changed=val(c,3,reasons[4]),up=val(c,4,Math.min(changed,plus));\n                int down=val(c,5,Math.min(changed-up,minus));\n                check(count>0&&up>=2*kept&&ok-kept<=n-count&&\n                        plus-up+minus-down<=switched-changed);\n                text.append(\"\\n其中四窗位置修正 \").append(count).append(\" 条 · 两段通过 \").append(kept)\n                        .append(\"\\n换位 \").append(changed).append(\" 次 · 挽回 \").append(up).append(\" · 丢失 \").append(down);\n            }\n        }\n","                    .append(\" · 实际改选 \").append(reasons[4]);\n        }\n");
            body=revert369(body,"    static void append(StringBuilder text,Map<String,Object> summary){\n        if(!summary.containsKey(KEY)){check(!summary.containsKey(SITE));return;}\n        check(!summary.containsKey(SITE)||summary.containsKey(MATCHED));\n        var s=list(summary.get(KEY),10);\n","    static void append(StringBuilder text,Map<String,Object> summary){\n        if(!summary.containsKey(KEY))return;\n        var s=list(summary.get(KEY),10);\n");
            body=revert369(body,"        }\n        if(sites>0)summary.put(SITE,Arrays.asList(SiteContrastR24.ABI,sites,approved,changes,gain,debit));\n        if(locked>0)summary.put(MATCHED,Arrays.asList(BoardMatchedR24.ABI,locked,reasons[0],reasons[1],reasons[2],reasons[3],reasons[4]));\n","        }\n        if(locked>0)summary.put(MATCHED,Arrays.asList(BoardMatchedR24.ABI,locked,reasons[0],reasons[1],reasons[2],reasons[3],reasons[4]));\n");
            body=revert369(body,"            check(!matched||!signal&&BoardMatchedR24.ABI.equals(p.get(\"sameDate\")));\n            if(centered){\n                sites++;if(APPLIED.equals(state))approved++;\n                changes+=a.switched+b.switched;gain+=a.rescued+b.rescued;debit+=a.lost+b.lost;\n            }\n            if(matched){\n","            check(!matched||!signal&&BoardMatchedR24.ABI.equals(p.get(\"sameDate\")));\n            if(matched){\n");
            body=revert369(body,"                    \"H_TRAIN\".equals(trial.get(\"scope\"))&&((Number)trial.get(\"positions\")).intValue()==1023);\n            boolean centered=p.containsKey(\"siteBaseline\");\n            check(centered==trial.containsKey(\"siteBaseline\"));\n            if(centered)check(SiteContrastR24.ABI.equals(p.get(\"siteBaseline\"))&&\n                    SiteContrastR24.ABI.equals(trial.get(\"siteBaseline\"))&&BoardMatchedR24.ABI.equals(p.get(\"sameDate\")));\n            String state=String.valueOf(p.get(\"state\"));\n","                    \"H_TRAIN\".equals(trial.get(\"scope\"))&&((Number)trial.get(\"positions\")).intValue()==1023);\n            String state=String.valueOf(p.get(\"state\"));\n");
            body=revert369(body,"        int[] reasons=new int[5];int locked=0;\n        int sites=0,approved=0,changes=0,gain=0,debit=0;\n        for(Object raw:(List<?>)trials){\n","        int[] reasons=new int[5];int locked=0;\n        for(Object raw:(List<?>)trials){\n");
            body=revert369(body,"            paired.put(\"sameDate\",BoardMatchedR24.ABI);\n            if(SiteContrastR24.root(chosen))paired.put(\"siteBaseline\",SiteContrastR24.ABI);\n        }\n","            paired.put(\"sameDate\",BoardMatchedR24.ABI);\n        }\n");
            body=revert369(body,"\n    static final String SITE=\"siteInnovationR24\";\n    static final String MATCHED=\"sameDateChoiceR24\";\n","\n    static final String MATCHED=\"sameDateChoiceR24\";\n");
        }
        if("BoardFieldR24".equals(name)){
            body=revert369(body,"        if(BoardAssignmentR24.covers(n)&&!BoardBlendR24.blend(n))base+=8L*(end+2);\n        base+=SiteContrastR24.arms(n)*(SiteContrastR24.HEAP+64L*(end+2));\n        if(BoardMatchedR24.member(n))base+=(BoardBlendR24.blend(n)?2L:1L)*((48L<<10)+10L*(end+2));\n","        if(BoardAssignmentR24.covers(n)&&!BoardBlendR24.blend(n))base+=8L*(end+2);\n        if(BoardMatchedR24.member(n))base+=(BoardBlendR24.blend(n)?2L:1L)*((48L<<10)+10L*(end+2));\n");
            body=revert369(body,"                    BoardSequenceR24.supports(law)?new BoardSequenceR24(law):BoardAlignmentR24.create(underlying(node));\n            match=BoardMatchedR24.root(node)?new BoardMatchedR24(SiteContrastR24.root(node)):null;\n            var source=match==null?node:BoardMatchedR24.restore(node);\n","                    BoardSequenceR24.supports(law)?new BoardSequenceR24(law):BoardAlignmentR24.create(underlying(node));\n            match=BoardMatchedR24.root(node)?new BoardMatchedR24():null;\n            var source=match==null?node:BoardMatchedR24.restore(node);\n");
        }
        if("BoardGrowthR24".equals(name)){
            body=revert369(body,"                        if(matched)trial.put(\"readout\",BoardMatchedR24.ABI);\n                        // Commit to one question before inspecting either validation block.\n                        // A measured site shift or an AtomNet parent calls for removal of\n                        // persistent location effects. Do not retry the other design on veto.\n                        boolean centered=matched&&(diagnosedSite||BoardNeuralR24.member(parent.ast));\n                        if(centered)trial.put(\"siteBaseline\",SiteContrastR24.ABI);\n                        var candidate=matched?BoardMatchedR24.offer(parent,centered):\n                                PreferenceDiscoveryR24.derive(c,parent.ast,start,fit,split,end,trial,true);\n","                        if(matched)trial.put(\"readout\",BoardMatchedR24.ABI);\n                        var candidate=matched?BoardMatchedR24.offer(parent):\n                                PreferenceDiscoveryR24.derive(c,parent.ast,start,fit,split,end,trial,true);\n");
            body=revert369(body,"            if(matched)units=128L*n;\n            else if(BoardMatchedR24.root(parent.ast))units+=(16384L+SiteContrastR24.arms(parent.ast)*SiteContrastR24.WORK)*n;\n            if(budget.quoteR24(units,units,false)){\n","            if(matched)units=128L*n;\n            else if(BoardMatchedR24.root(parent.ast))units+=16384L*n;\n            if(budget.quoteR24(units,units,false)){\n");
            body=revert369(body,"    PolicySpecR27 repair(StatsR27.SplitMix rng,PolicySpecR27 parent){\n        return repair(rng,parent,false);\n    }\n    PolicySpecR27 repair(StatsR27.SplitMix rng,PolicySpecR27 parent,boolean diagnosedSite){\n        if(!root(parent)||!contract(parent)||parent.meta==null||parent.meta.generation>=generation)return null;\n","    PolicySpecR27 repair(StatsR27.SplitMix rng,PolicySpecR27 parent){\n        if(!root(parent)||!contract(parent)||parent.meta==null||parent.meta.generation>=generation)return null;\n");
        }
        if("BoardMatchedR24".equals(name)){
            body=revert369(body,"        int i=best(rank);\n        if(centered!=null)centered.features(ordinal,q.masks,p,q.mass,s.design);\n        else if(i>=0)features(q,p,i,s.design);\n        model.predict(q,ordinal,p,s.design,rank,true);\n","        int i=best(rank);\n        if(i>=0)features(q,p,i,s.design);\n        model.predict(q,ordinal,p,s.design,rank,true);\n");
            body=revert369(body,"        if(!valid(g))throw new IllegalArgumentException(\"R24_MATCHED_GENE\");\n        String title=SiteContrastR24.enabled(g)?\"同日换位 · 四窗位置偏差与跨位交换\":\"同日换位 · 互换压力与两步传导\";\n        return title+(plain(g)?\"\":\" · 保留\"+BoardPreferenceR24.formula(g&RAW));\n    }\n\n    final SiteContrastR24 centered;\n    BoardMatchedR24(){this(false);}\n    BoardMatchedR24(boolean use){\n        centered=use?new SiteContrastR24():null;\n        model=new BoardSignalR24(use);\n    }\n    final BoardSignalR24 model;\n    final double[] edges=new double[CELL],next=new double[CELL],frontier=new double[K];\n","        if(!valid(g))throw new IllegalArgumentException(\"R24_MATCHED_GENE\");\n        return \"同日换位 · 互换压力与两步传导\"+(plain(g)?\"\":\" · 保留\"+BoardPreferenceR24.formula(g&RAW));\n    }\n\n    final BoardSignalR24 model=new BoardSignalR24();\n    final double[] edges=new double[CELL],next=new double[CELL],frontier=new double[K];\n");
            body=revert369(body,"        int g=BoardPreferenceR24.OP.equals(n.op)?n.ints[2]:PLAIN|BoardPreferenceR24.index(n.op);\n        if(centered)g|=SiteContrastR24.FLAG;\n        Node out=leaf(BoardPreferenceR24.OP,n.ints[0],n.ints[1],MARK|g);\n","        int g=BoardPreferenceR24.OP.equals(n.op)?n.ints[2]:PLAIN|BoardPreferenceR24.index(n.op);\n        Node out=leaf(BoardPreferenceR24.OP,n.ints[0],n.ints[1],MARK|g);\n");
            body=revert369(body,"    }\n    static Node offer(PolicySpecR27 p){return offer(p,false);}\n    static Node offer(PolicySpecR27 p,boolean centered){\n        if(!supported(p))throw new IllegalArgumentException(\"R24_NOT_MATCHED_PARENT\");\n","    }\n    static Node offer(PolicySpecR27 p){\n        if(!supported(p))throw new IllegalArgumentException(\"R24_NOT_MATCHED_PARENT\");\n");
            body=revert369(body,"        if(!marked(g)||g<0)return false;\n        if(SiteContrastR24.enabled(g))g^=SiteContrastR24.FLAG;\n        if(plain(g))return g==(MARK|PLAIN|(g&255))&&BoardPreferenceR24.registered(g&255);\n","        if(!marked(g)||g<0)return false;\n        if(plain(g))return g==(MARK|PLAIN|(g&255))&&BoardPreferenceR24.registered(g&255);\n");
        }
        if("BoardParentsR24".equals(name)){
            body=revert369(body,"        PolicySpecR27 p;\n        if(id.equals(\"I10\"))p=growth.repair(rng,repair,true);\n        else if(id.equals(\"I11\"))p=growth.combine(rng,left,right);\n","        PolicySpecR27 p;\n        if(id.equals(\"I10\"))p=growth.repair(rng,repair);\n        else if(id.equals(\"I11\"))p=growth.combine(rng,left,right);\n");
        }
        if("BoardSignalR24".equals(name)){
            body=revert369(body,"        if(s==null||s.time!=q.issued||t<=s.time)throw new IllegalStateException(\"R24_SIGNAL_RECEIPT\");\n        if(s.reference||allRows){\n            for(int h=0;h<H;h++){\n                double full=scales[h].update(t,s.design==null?q.duel.x:s.design,s,h,hits,conditional,allRows);\n                if(allRows)confidence.logGain[h]=full;\n            }\n            if(s.reference&&(s.design==null||Integer.bitCount(s.eligible)>=2))signals++;\n            if(allRows&&hits!=0&&hits!=(1<<K)-1){\n                confidence.observe(t,s.time,s.siteBelief);\n                completeFits++;\n            }\n        }\n","        if(s==null||s.time!=q.issued||t<=s.time)throw new IllegalStateException(\"R24_SIGNAL_RECEIPT\");\n        if(s.reference){\n            for(int h=0;h<H;h++)scales[h].update(t,s.design==null?q.duel.x:s.design,s,h,hits,conditional);\n            if(s.design==null||Integer.bitCount(s.eligible)>=2)signals++;\n        }\n");
            body=revert369(body,"            boolean fast=false,slow=false;\n            for(int h=0;h<H;h++)if(pick>=0&&s.picks[h]==pick&&scales[h].support()>0.&&\n                    (!allRows||SiteContrastR24.Confidence.reliability(s.siteBelief,h)>0.)){\n                if(h<2)fast=true;else slow=true;\n","            boolean fast=false,slow=false;\n            for(int h=0;h<H;h++)if(pick>=0&&s.picks[h]==pick&&scales[h].support()>0.){\n                if(h<2)fast=true;else slow=true;\n");
            body=revert369(body,"                int i=scales[h].issue(q.issued,x,s,h,utility);\n                if(i>=0)vote[i]+=scales[h].support()*(allRows?SiteContrastR24.Confidence.reliability(s.siteBelief,h):1.);\n            }\n","                int i=scales[h].issue(q.issued,x,s,h,utility);\n                if(i>=0)vote[i]+=scales[h].support();\n            }\n");
            body=revert369(body,"        original.take(ordinal,first);\n        if(!s.reference)learningOnly(q.issued,x,s);\n        Arrays.fill(vote,0.);\n","        original.take(ordinal,first);\n        Arrays.fill(vote,0.);\n");
            body=revert369(body,"        Arrays.fill(s.picks,-1);\n        if(allRows){\n            if(s.siteBelief==null)s.siteBelief=new double[H+1];\n            confidence.freeze(q.issued,s.siteBelief);\n        }\n        if(s.anchor<0){learningOnly(q.issued,x,s);return;}\n        double first=masses[s.anchor]=original.mass(p,s.anchor);\n","        Arrays.fill(s.picks,-1);\n        if(s.anchor<0)return;\n        double first=masses[s.anchor]=original.mass(p,s.anchor);\n");
            body=revert369(body,"    int signals,switches,settled;\n    final boolean allRows;\n    final SiteContrastR24.Confidence confidence;\n    int completeFits;\n    BoardSignalR24(){this(false);}\n    BoardSignalR24(boolean whole){\n        allRows=whole;\n        confidence=whole?new SiteContrastR24.Confidence():null;\n        for(int j=0;j<H;j++)scales[j]=new Scale(SPANS[j]);\n    }\n    private void learningOnly(int issued,double[] x,Stamp s){\n        if(!allRows)return;\n        if(s.reference||s.eligible!=0||s.design!=x||x==null)throw new IllegalStateException(\"R24_SIGNAL_SCOPE\");\n        for(int h=0;h<H;h++){\n            if(scales[h].issue(issued,x,s,h,utility)>=0)throw new IllegalStateException(\"R24_SIGNAL_NO_ACT\");\n        }\n    }\n","    int signals,switches,settled;\n    BoardSignalR24(){\n        for(int j=0;j<H;j++)scales[j]=new Scale(SPANS[j]);\n    }\n");
            body=revert369(body,"            }\n            return full;\n        }\n","            }\n        }\n");
            body=revert369(body,"            int scope=s.design!=null?s.eligible:(1<<K)-1;\n            int eligibleHits=hits&scope;\n            if(s.reference&&eligibleHits!=0&&eligibleHits!=scope){\n                evidence+=f*model.score(s.logits,h*K,eligibleHits,scope);mass+=f;\n            }else if(!allRows)return 0.;\n            double full=0.;\n            if(allRows){\n                if(hits==0||hits==(1<<K)-1)return 0.;\n                full=model.score(s.logits,h*K,hits);\n            }else hits=eligibleHits;\n            for(int j=0;j<WIDTH;j++){\n","            int scope=s.design!=null?s.eligible:(1<<K)-1;\n            hits&=scope;\n            if(hits==0||hits==scope)return;\n            evidence+=f*model.score(s.logits,h*K,hits,scope);mass+=f;\n            for(int j=0;j<WIDTH;j++){\n");
            body=revert369(body,"            int i=s.picks[h];\n            if(s.reference&&i>=0&&i!=s.anchor){\n                int delta=((hits>>>i)&1)-((hits>>>s.anchor)&1);\n","            int i=s.picks[h];\n            if(i>=0&&i!=s.anchor){\n                int delta=((hits>>>i)&1)-((hits>>>s.anchor)&1);\n");
            body=revert369(body,"        }\n        // Score the proposed exchange only on its original eligible set.\n        // An optional second calculation fits the model from the entire\n        // revealed assignment. Only the former may add decision evidence.\n        double update(int t,double[] x,Stamp s,int h,int hits,Conditional model,boolean allRows){\n            age(t);\n","        }\n        void update(int t,double[] x,Stamp s,int h,int hits,Conditional model){\n            age(t);\n");
            body=revert369(body,"        boolean reference,submitted;\n        double[] design,siteBelief;\n        double originalMass;\n","        boolean reference,submitted;\n        double[] design;\n        double originalMass;\n");
        }
        if("CreationBudgetR31".equals(name)){
            body=revert369(body,"                        (BoardInnovationR24.member(node)?BoardInnovationR24.COST:BoardFieldR24.WORK);\n                size+=SiteContrastR24.arms(node)*SiteContrastR24.WORK;\n                if(BoardMatchedR24.member(node))size+=(BoardBlendR24.blend(node)?2L:1L)*(BoardSignalR24.WORK+4096L);\n","                        (BoardInnovationR24.member(node)?BoardInnovationR24.COST:BoardFieldR24.WORK);\n                if(BoardMatchedR24.member(node))size+=(BoardBlendR24.blend(node)?2L:1L)*(BoardSignalR24.WORK+4096L);\n");
        }
        if("FormulaDescriptionR24".equals(name)){
            body=revert369(body,"                \"两个模型独立学习十位分配，根据先前预测的误差和分歧逐期更新融合比例。合成后统一选一位，和双亲及等权对照比较。\";\n        if(BoardProgramR24.kind(root.op))return (SiteContrastR24.root(root)?\n                \"先扣除各位置平常的评分，再比较本期的变化和号码竞争。基准按 10、100、1000、4096 期半衰期更新。开奖后用全部十位学习，降低近期失效窗口的影响。保留原出号日期，两个位置都过线、短期和长期都支持才换位。\":BoardMatchedR24.root(root)?\n                \"沿用父公式的信号日期。比较十位之间相互占用候选号码的概率和经第三位传递的影响。只有同时过线且长短期都支持，才在当期换位。\":BoardSignalR24.member(root)?\n","                \"两个模型独立学习十位分配，根据先前预测的误差和分歧逐期更新融合比例。合成后统一选一位，和双亲及等权对照比较。\";\n        if(BoardProgramR24.kind(root.op))return (BoardMatchedR24.root(root)?\n                \"沿用父公式的信号日期。比较十位之间相互占用候选号码的概率和经第三位传递的影响。只有同时过线且长短期都支持，才在当期换位。\":BoardSignalR24.member(root)?\n");
        }
        if("PolicySpecR27".equals(name)){
            body=revert369(body,"            if(BoardRoutingR24.member(ast))m.put(\"positionChoice\",BoardMatchedR24.member(ast)?BoardMatchedR24.ABI:BoardSignalR24.member(ast)?BoardSignalR24.ABI:\"PAIRED_ROLE_ROUTING_1\");\n            if(SiteContrastR24.arms(ast)>0)m.put(\"siteBaseline\",SiteContrastR24.ABI);\n            if(BoardNeuralR24.member(ast))m.put(\"jointAtomNet\",BoardNeuralR24.ABI);\n","            if(BoardRoutingR24.member(ast))m.put(\"positionChoice\",BoardMatchedR24.member(ast)?BoardMatchedR24.ABI:BoardSignalR24.member(ast)?BoardSignalR24.ABI:\"PAIRED_ROLE_ROUTING_1\");\n            if(BoardNeuralR24.member(ast))m.put(\"jointAtomNet\",BoardNeuralR24.ABI);\n");
        }
        return body.getBytes(UTF_8);
    }
    @Test public void jointArchiveGeneration393IsPinned() throws Exception {
        Path root=R27TestSupport.root().toPath().resolve(ROOT+"strategyv2");
        String[][] reviewed={
                {"BoardActionPairR24","c999f19440da629a45e9cf2cd0a0467c22dffe7267f015b6aa53d131203f6d34"},
                {"BoardFieldR24","976b822e70a9858b0e898bf78dbc924c57fbd2e6356e374643c39f0d49da8bd4"},
                {"BoardGrowthR24","6013aa62877ef10b115d8a89a094d101ed6da96a50d468e639974532a3c0270d"},
                {"BoardMatchedR24","476258b5a56229f16eb43f48400d82b5267ff2007348713ab79a5ee594df1039"},
                {"BoardParentsR24","51f8a421cbc443054837aa2af5443d2726b67ab1f031987e603a0fb5174616ca"},
                {"BoardSignalR24","34ea125033955dec370166baade134da2b7b93b0e24ef5cd25ca80dabfbd37d6"},
                {"CreationBudgetR31","5652268a4c1ae72e1d7e53933f686a65cbe76fc9a5da62bba5ce72f074a910f3"},
                {"FormulaDescriptionR24","ff5a54b8187b6fa7f55a60b7b03b12cc3fdb541d88f8f22d2cd220d00913f025"},
                {"NetworkBoardR24","0094095fbd43d1540d99c5b1f4b70d1c4f56fca8b321cf233c63246a1c2ecd3b"},
                {"PolicySpecR27","73963cc2ae7703d200ef83a6d197bbdbb006ae2b93a2e3a41f94d841151193e6"},
                {"SiteContrastR24","2b1040f4f7847e12bde0073a6d32f4fb0a8deb3c6c39232bca93f78658d1c01f"}
        };
        for(String[] x:reviewed){
            byte[] source=ReviewedDelta35Test.from414("strategyv2/"+x[0],Files.readAllBytes(root.resolve(x[0]+".java")));
            source=before414(x[0],source);
            source=before413(x[0],source);
            source=before412(x[0],source);
            source=before411(x[0],source);
            source=before410(x[0],source);
            source=before409(x[0],source);
            source=before408(x[0],source);
            source=before407(x[0],source);
            source=before406(x[0],source);
            source=before405(x[0],source);
            source=before404(x[0],source);
            source=before403(x[0],source);
            source=before402(x[0],source);
            source=before401(x[0],source);
            source=before400(x[0],source);
            source=before399(x[0],source);
            source=before398(x[0],source);
            source=before397(x[0],source);
            source=before396(x[0],source);
            source=before395(x[0],source);
            source=before394(x[0],source);
            assertEquals(x[0],x[1],StatsR27.sha256(source));
            source[source.length/2]^=1;
            assertNotEquals(x[1],StatsR27.sha256(source));
        }
    }

    private static byte[] before394(String name,byte[] src){
        String body=new String(src,UTF_8);
        if("AtomNetRuntimeR30".equals(name)){
            body=revert369(body,"        ModelSurfaceProviderR30.FrozenModelRef modelRef=forecastModelR32(rt,state);\n        if(modelRef==null)return;\n        var pending=AtomTrafficR24.pending(w.ro,modelRef.trainedThroughOrdinal,System.currentTimeMillis());\n        if(pending==null)return;\n        long targetOrdinal=pending.ordinal,deadline=pending.deadline;\n        String target=pending.target;\n        long revision=SchemaR27.liveSourceRevision(w.ro),schema=SchemaR27.liveSourceSchemaVersion(w.ro);\n        if(revision<0||schema<0||!SchemaR27.liveSourceTriggersValid(w.ro))return;\n        ReplayDatasetR27 recent=StoreR27.loadDataset(w.ro,AtomReplayR27.HISTORY+64);\n        if(!pending.sameSource(recent))return;\n        long decision=System.currentTimeMillis();\n        if(decision>=deadline-LiveShadowsR27.FREEZE_MARGIN_MS||modelRef.availableAt>decision)return;\n        ReplayDatasetR27 slot=recent.append(new ReplayDatasetR27.Row(target,targetOrdinal,new int[]{1,2,3,4,5,6,7,8,9,10},\n","        ModelSurfaceProviderR30.FrozenModelRef modelRef=forecastModelR32(rt,state);\n        if(modelRef==null||recent.size()<AtomReplayR27.MIN_ROWS)return;\n        long targetOrdinal=recent.ordinals[recent.size()-1]+1,deadline=RuntimeR27.latestOpen(w.ro)+60_000L;\n        if(modelRef.trainedThroughOrdinal>=targetOrdinal||System.currentTimeMillis()>=deadline-LiveShadowsR27.FREEZE_MARGIN_MS)return;\n        String target=TargetIssueResolver.fromSequenceOrdinalSU1(targetOrdinal);\n        try(Cursor c=w.ro.rawQuery(\"SELECT count(*) FROM r30_atomnet_forecast WHERE target_issue=?\",new String[]{target})){if(c.moveToFirst()&&c.getLong(0)!=0)return;}\n        long revision=SchemaR27.liveSourceRevision(w.ro),schema=SchemaR27.liveSourceSchemaVersion(w.ro);\n        if(revision<0||schema<0||!SchemaR27.liveSourceTriggersValid(w.ro))return;\n        recent=StoreR27.loadDataset(w.ro,AtomReplayR27.HISTORY+64);\n        if(recent.size()==0||recent.ordinals[recent.size()-1]+1!=targetOrdinal)return;\n        long decision=System.currentTimeMillis();\n        if(decision>=deadline-LiveShadowsR27.FREEZE_MARGIN_MS||modelRef.availableAt>decision||recent.rejectedRows!=0)return;\n        ReplayDatasetR27 slot=recent.append(new ReplayDatasetR27.Row(target,targetOrdinal,new int[]{1,2,3,4,5,6,7,8,9,10},\n");
            body=revert369(body,"    }\n    static void forecast(RuntimeR27 rt,ResearchPoolR27.Worker w,AtomNetSessionR30 state)throws Exception{\n        // Only a model published after a complete issue may be consumed. The learner can independently be\n","    }\n    static void forecast(RuntimeR27 rt,ResearchPoolR27.Worker w,AtomNetSessionR30 state,ReplayDatasetR27 recent)throws Exception{\n        // Only a model published after a complete issue may be consumed. The learner can independently be\n");
            body=revert369(body,"        }\n        if(forecastModelR32(rt,next)!=null)forecast(rt,w,next);\n        return ResearchPoolR27.Outcome.progress(n,++rt.atomUnitsR30);\n","        }\n        if(forecastModelR32(rt,next)!=null)forecast(rt,w,next,StoreR27.loadDataset(w.ro,AtomReplayR27.HISTORY+64));\n        return ResearchPoolR27.Outcome.progress(n,++rt.atomUnitsR30);\n");
            body=revert369(body,"            AtomPredrawR24.Inputs frozen=AtomPredrawR24.load(w.ro,next,label);\n            ReplayDatasetR27 recent=AtomTrafficR24.labelRows(w.ro,label,frozen);\n            if(recent==null)return ResearchPoolR27.Outcome.idle(\"ONLINE_LABEL_SOURCE_CHANGED\",next.trainer.onlineSteps,-1);\n            int t=recent.size()-1;\n            if(frozen==null){\n","            AtomPredrawR24.Inputs frozen=AtomPredrawR24.load(w.ro,next,label);\n            if(frozen==null){\n");
            body=revert369(body,"            label.window.require(ordinal,label.seen);\n            if(label.settledAt>now||label.seen>now)return ResearchPoolR27.Outcome.idle(\n","            label.window.require(ordinal,label.seen);\n            ReplayDatasetR27 recent=StoreR27.loadDatasetThrough(w.ro,AtomReplayR27.HISTORY+1,label.issue);\n            int t=recent.size()-1;\n            if(t<0||!label.issue.equals(recent.issues[t])||label.seen!=recent.knownAtR31[t]\n                    ||label.open!=recent.openTimeR31[t])return ResearchPoolR27.Outcome.idle(\"ONLINE_LABEL_SOURCE_CHANGED\",next.trainer.onlineSteps,-1);\n            if(label.settledAt>now||label.seen>now)return ResearchPoolR27.Outcome.idle(\n");
            body=revert369(body,"            // Partial positions and validation do not prevent this independent read-only consumer.\n            if(forecastModelR32(rt,saved)!=null)forecast(rt,w,saved);\n        }\n","            // Partial positions and validation do not prevent this independent read-only consumer.\n            if(forecastModelR32(rt,saved)!=null)forecast(rt,w,saved,StoreR27.loadDataset(w.ro,AtomReplayR27.HISTORY+64));\n        }\n");
        }
        if("NetworkBoardR24".equals(name)){
            body=revert369(body,"        }\n        String result=\"SELECT d.first_seen_at,d.draw_hash_v2,d.n1,d.n2,d.n3,d.n4,d.n5,d.n6,d.n7,d.n8,d.n9,d.n10,\"\n                +\"s.settlement_hash,s.completed_at,s.status FROM draws d JOIN \"\n                +com.ethk3.novaonepro.DbHelper.TABLE_R36_SETTLEMENT_TASK+\" s ON s.target_issue=d.issue AND s.draw_issue=d.issue \"\n                +\"AND s.draw_hash=d.draw_hash_v2 WHERE d.dirty=0 AND d.issue=? AND d.open_time=? AND s.status=?\";\n        try(Cursor c=db.rawQuery(result,new String[]{r.issue,\"\"+deadline,SettlementTaskStoreR36.COMPLETED},signal)){\n            if(!c.moveToFirst()){\n                check(r.confirmed==0);\n                r.linked=true;\n                return;\n            }\n            var label=new OnlineResearchWindowR30R1.Label(r.issue,deadline,c.getLong(0),w,c.getString(1),\n                    c.getString(12),c.getLong(13),c.getString(14));\n            check(label.authoritative()&&label.seen>w.registeredAt);\n            if(r.confirmed!=0)check(settled==label.settledAt&&label.settlementHash.equals(receipt));\n            for(int i=0;i<10;i++){\n                check(!c.isNull(i+2));\n                if(i<r.confirmed)check(opened[i]==c.getInt(i+2));\n                opened[i]=c.getInt(i+2);\n            }\n            check(!c.moveToNext()&&AtomTrafficR24.matches(label,opened));\n            if(r.confirmed==10){\n                check(mask==1023);\n                AtomCalibrationR24.restore(db,ns,label,v);\n                r.observed=opened[v.chosen];\n            }\n            r.resultKnown=true;\n            r.linked=true;\n","        }\n        if(r.confirmed<10){r.linked=true;return;}\n        check(mask==1023);\n        try(Cursor c=db.rawQuery(\"SELECT first_seen_at,draw_hash_v2,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10 FROM draws \"\n                +\"WHERE dirty=0 AND issue=? AND open_time=?\",new String[]{r.issue,\"\"+deadline},signal)){\n            check(c.moveToFirst());\n            var label=new OnlineResearchWindowR30R1.Label(r.issue,deadline,c.getLong(0),w,c.getString(1),receipt,settled,\n                    SettlementTaskStoreR36.COMPLETED);\n            check(label.authoritative()&&OnlineResearchWindowR30R1.matchesSettledLabel(db,label));\n            for(int i=0;i<10;i++)check(opened[i]==c.getInt(i+2));\n            check(!c.moveToNext());\n            AtomCalibrationR24.restore(db,ns,label,v);\n            r.observed=opened[v.chosen];\n            r.linked=true;\n");
            body=revert369(body,"        var w=OnlineResearchWindowR30R1.find(db,ns,t);\n        if(w==null){\n            // A source correction can invalidate an entire registered run.\n            // Keep distinct the older installation that never stored the run.\n            try(Cursor absent=db.rawQuery(\"SELECT 1 FROM r30r1_analysis_run WHERE run_id=? LIMIT 1\",\n                    new String[]{window},signal)){\n                check(!absent.moveToFirst());\n            }\n            return r;\n        }\n        check(w.id.equals(window)&&w.registeredAt<=cutoff);\n        r.role=t<w.first+720?\"CALIBRATION\":\"RESEARCH_CHECK\";\n","        var w=OnlineResearchWindowR30R1.find(db,ns,t);\n        if(w==null||!w.id.equals(window)||w.registeredAt>cutoff)return r;\n        r.role=t<w.first+720?\"CALIBRATION\":\"RESEARCH_CHECK\";\n");
            body=revert369(body,"                    +\"cutoff,latest_known,frozen_at,deadline,history,clock,manifest,depth,chosen_position,\"\n                    +\"CASE WHEN length(inputs)<=20000 THEN inputs END,receipt FROM r24_atom_predraw \"\n                    +\"WHERE namespace=? ORDER BY ordinal DESC LIMIT 60\";\n            String owner=namespace(db,signal);\n            try(Cursor c=db.rawQuery(sql,new String[]{owner},signal)){\n                while(c.moveToNext()){\n                    signal.throwIfCanceled();\n                    check(Objects.equals(owner,c.getString(0)));\n                    scanned++;\n","                    +\"cutoff,latest_known,frozen_at,deadline,history,clock,manifest,depth,chosen_position,\"\n                    +\"CASE WHEN length(inputs)<=20000 THEN inputs END,receipt FROM r24_atom_predraw ORDER BY rowid DESC LIMIT 60\";\n            String owner=null;\n            try(Cursor c=db.rawQuery(sql,null,signal)){\n                while(c.moveToNext()){\n                    signal.throwIfCanceled();\n                    if(owner==null)owner=c.getString(0);\n                    if(!Objects.equals(owner,c.getString(0)))continue;\n                    scanned++;\n");
            body=revert369(body,"    }\n    private static String namespace(SQLiteDatabase db,CancellationSignal signal){\n        // Loading a new training batch must not attribute an older model's results\n        // to that batch, even if an archive copy was written more recently.\n        if(table(db,\"r33_atomnet_progress_head\",signal)){\n            try(Cursor c=db.rawQuery(\"SELECT dataset_hash FROM r33_atomnet_progress_head WHERE owner=?\",\n                    new String[]{AtomNetSessionR30.OWNER},signal)){\n                if(c.moveToFirst()){\n                    check(c.getString(0)!=null&&c.getString(0).matches(\"[0-9a-f]{64}\"));\n                    return c.getString(0);\n                }\n            }\n        }\n        try(Cursor c=db.rawQuery(\"SELECT namespace FROM r24_atom_predraw ORDER BY rowid DESC LIMIT 1\",null,signal)){\n            return c.moveToFirst()?c.getString(0):\"\";\n        }\n    }\n    public static Page read(SQLiteDatabase db,CancellationSignal signal){\n","    }\n    public static Page read(SQLiteDatabase db,CancellationSignal signal){\n");
            body=revert369(body,"            if(!linked)return \"暂缺登记凭证\";\n            if(confirmed==0)return resultKnown?\"已开奖 · 等待十位反馈\":\"等待开奖结算\";\n            if(confirmed<10)return \"已回写 \"+confirmed+\"/10 位\";\n","            if(!linked)return \"暂缺登记凭证\";\n            if(confirmed==0)return \"等待反馈\";\n            if(confirmed<10)return \"已回写 \"+confirmed+\"/10 位\";\n");
            body=revert369(body,"        private String role=\"\";\n        private boolean linked,resultKnown;\n        public int feedback(){return confirmed;}\n","        private String role=\"\";\n        private boolean linked;\n        public int feedback(){return confirmed;}\n");
        }
        return body.getBytes(UTF_8);
    }
    @Test public void jointArchiveGeneration394IsPinned() throws Exception {
        Path root=R27TestSupport.root().toPath().resolve(ROOT+"strategyv2");
        String[][] reviewed={
                {"AtomNetRuntimeR30","fb46127a4979d20c55f5ae9fe9753b377382cca9b18edcb706f74ba987e0d676"},
                {"AtomTrafficR24","322108dd3e8084aea095cf31e7170a394c79a9bb8d5e9715ab4601e25134a5b6"},
                {"NetworkBoardR24","c24e1622a62fa3ea4d8fbfa9f8edfc1b31cb0f96ffe20e484b5f39190266c346"}
        };
        for(String[] x:reviewed){
            byte[] source=ReviewedDelta35Test.from414("strategyv2/"+x[0],Files.readAllBytes(root.resolve(x[0]+".java")));
            source=before414(x[0],source);
            source=before413(x[0],source);
            source=before412(x[0],source);
            source=before411(x[0],source);
            source=before410(x[0],source);
            source=before409(x[0],source);
            source=before408(x[0],source);
            source=before407(x[0],source);
            source=before406(x[0],source);
            source=before405(x[0],source);
            source=before404(x[0],source);
            source=before403(x[0],source);
            source=before402(x[0],source);
            source=before401(x[0],source);
            source=before400(x[0],source);
            source=before399(x[0],source);
            source=before398(x[0],source);
            source=before397(x[0],source);
            source=before396(x[0],source);
            source=before395(x[0],source);
            assertEquals(x[0],x[1],StatsR27.sha256(source));
            source[source.length/2]^=1;
            assertNotEquals(x[1],StatsR27.sha256(source));
        }
    }

    private static byte[] before395(String name,byte[] src){
        String body=new String(src,UTF_8);
        if("BoardActionPairR24".equals(name)){
            body=revert369(body,"                        .append(\"\\n换位 \").append(changed).append(\" 次 · 挽回 \").append(up).append(\" · 丢失 \").append(down);\n                if(summary.containsKey(PermutationCreditR24.KEY)){\n                    var r=list(summary.get(PermutationCreditR24.KEY),6);\n                    check(PermutationCreditR24.ABI.equals(r.get(0)));\n                    int assessed=val(r,1,count),retained=val(r,2,Math.min(assessed,kept));\n                    int shift=val(r,3,Math.min(changed,assessed*10000));\n                    int saved=val(r,4,Math.min(up,shift)),harm=val(r,5,Math.min(down,shift-saved));\n                    check(assessed>0&&saved>=2*retained&&kept-retained<=count-assessed&&\n                            up-saved>=2*(kept-retained)&&up-saved+down-harm<=changed-shift&&\n                            changed-shift<=10000*(count-assessed));\n                    text.append(\"\\n其中按号码唯一分配核对 \").append(assessed)\n                            .append(\" 条 · 两段通过 \").append(retained)\n                            .append(\"\\n换位 \").append(shift).append(\" 次 · 挽回 \").append(saved)\n                            .append(\" · 丢失 \").append(harm);\n                }\n            }\n","                        .append(\"\\n换位 \").append(changed).append(\" 次 · 挽回 \").append(up).append(\" · 丢失 \").append(down);\n            }\n");
            body=revert369(body,"    static void append(StringBuilder text,Map<String,Object> summary){\n        check(!summary.containsKey(PermutationCreditR24.KEY)||summary.containsKey(SITE));\n        if(!summary.containsKey(KEY)){check(!summary.containsKey(SITE));return;}\n","    static void append(StringBuilder text,Map<String,Object> summary){\n        if(!summary.containsKey(KEY)){check(!summary.containsKey(SITE));return;}\n");
            body=revert369(body,"        }\n        if(assignments>0)summary.put(PermutationCreditR24.KEY,\n                Arrays.asList(PermutationCreditR24.ABI,assignments,retained,shift,saved,harm));\n        if(sites>0)summary.put(SITE,Arrays.asList(SiteContrastR24.ABI,sites,approved,changes,gain,debit));\n","        }\n        if(sites>0)summary.put(SITE,Arrays.asList(SiteContrastR24.ABI,sites,approved,changes,gain,debit));\n");
            body=revert369(body,"                changes+=a.switched+b.switched;gain+=a.rescued+b.rescued;debit+=a.lost+b.lost;\n                if(credit){\n                    assignments++;if(APPLIED.equals(state))retained++;\n                    shift+=a.switched+b.switched;saved+=a.rescued+b.rescued;harm+=a.lost+b.lost;\n                }\n            }\n","                changes+=a.switched+b.switched;gain+=a.rescued+b.rescued;debit+=a.lost+b.lost;\n            }\n");
            body=revert369(body,"                    SiteContrastR24.ABI.equals(trial.get(\"siteBaseline\"))&&BoardMatchedR24.ABI.equals(p.get(\"sameDate\")));\n            boolean credit=p.containsKey(PermutationCreditR24.KEY);\n            check(credit==trial.containsKey(PermutationCreditR24.KEY));\n            if(credit)check(centered&&PermutationCreditR24.ABI.equals(p.get(PermutationCreditR24.KEY))&&\n                    PermutationCreditR24.ABI.equals(trial.get(PermutationCreditR24.KEY)));\n            String state=String.valueOf(p.get(\"state\"));\n","                    SiteContrastR24.ABI.equals(trial.get(\"siteBaseline\"))&&BoardMatchedR24.ABI.equals(p.get(\"sameDate\")));\n            String state=String.valueOf(p.get(\"state\"));\n");
            body=revert369(body,"        int sites=0,approved=0,changes=0,gain=0,debit=0;\n        int assignments=0,retained=0,shift=0,saved=0,harm=0;\n        for(Object raw:(List<?>)trials){\n","        int sites=0,approved=0,changes=0,gain=0,debit=0;\n        for(Object raw:(List<?>)trials){\n");
            body=revert369(body,"            if(SiteContrastR24.root(chosen))paired.put(\"siteBaseline\",SiteContrastR24.ABI);\n            if(PermutationCreditR24.root(chosen))paired.put(PermutationCreditR24.KEY,PermutationCreditR24.ABI);\n        }\n","            if(SiteContrastR24.root(chosen))paired.put(\"siteBaseline\",SiteContrastR24.ABI);\n        }\n");
        }
        if("BoardFieldR24".equals(name)){
            body=revert369(body,"        if(BoardAssignmentR24.covers(n)&&!BoardBlendR24.blend(n))base+=8L*(end+2);\n        base+=PermutationCreditR24.arms(n)*PermutationCreditR24.HEAP;\n        base+=SiteContrastR24.arms(n)*(SiteContrastR24.HEAP+64L*(end+2));\n","        if(BoardAssignmentR24.covers(n)&&!BoardBlendR24.blend(n))base+=8L*(end+2);\n        base+=SiteContrastR24.arms(n)*(SiteContrastR24.HEAP+64L*(end+2));\n");
            body=revert369(body,"                    BoardSequenceR24.supports(law)?new BoardSequenceR24(law):BoardAlignmentR24.create(underlying(node));\n            match=BoardMatchedR24.root(node)?new BoardMatchedR24(SiteContrastR24.root(node),PermutationCreditR24.root(node)):null;\n            var source=match==null?node:BoardMatchedR24.restore(node);\n","                    BoardSequenceR24.supports(law)?new BoardSequenceR24(law):BoardAlignmentR24.create(underlying(node));\n            match=BoardMatchedR24.root(node)?new BoardMatchedR24(SiteContrastR24.root(node)):null;\n            var source=match==null?node:BoardMatchedR24.restore(node);\n");
        }
        if("BoardGrowthR24".equals(name)){
            body=revert369(body,"                        if(!program.equals(parent.ast)&&used.add(program.toString())){\n                            String why=explain(program)+(permutations?\n                                    \" · 十位训练按合法排列核对换位收益，两个分离时段均与原公式同日比较\":\n                                    centered?\" · 用全盘更新位置偏差，仅在同日过线位置间比较，两段分别核对\":\n                                    \" · 仅用原评分产生信号的日期学习十位差异，两段分开核对父策略和新策略\");\n                            var p=policy(program,IdeaFamilyR27.meta(\"I10\",\"REPAIR\",generation,rng.state,why,id));\n","                        if(!program.equals(parent.ast)&&used.add(program.toString())){\n                            String why=explain(program)+\" · 仅用原评分产生信号的日期学习十位差异，两段分开核对父策略和新策略\";\n                            var p=policy(program,IdeaFamilyR27.meta(\"I10\",\"REPAIR\",generation,rng.state,why,id));\n");
            body=revert369(body,"                        if(centered)trial.put(\"siteBaseline\",SiteContrastR24.ABI);\n                        if(permutations)trial.put(PermutationCreditR24.KEY,PermutationCreditR24.ABI);\n                        var candidate=matched?BoardMatchedR24.offer(parent,centered,permutations):\n                                PreferenceDiscoveryR24.derive(c,parent.ast,start,fit,split,end,trial,true);\n","                        if(centered)trial.put(\"siteBaseline\",SiteContrastR24.ABI);\n                        var candidate=matched?BoardMatchedR24.offer(parent,centered):\n                                PreferenceDiscoveryR24.derive(c,parent.ast,start,fit,split,end,trial,true);\n");
            body=revert369(body,"            if(matched)units=128L*n;\n            else if(BoardMatchedR24.root(parent.ast))units+=(16384L+SiteContrastR24.arms(parent.ast)*SiteContrastR24.WORK+\n                    PermutationCreditR24.arms(parent.ast)*PermutationCreditR24.WORK)*n;\n            if(budget.quoteR24(units,units,false)){\n","            if(matched)units=128L*n;\n            else if(BoardMatchedR24.root(parent.ast))units+=(16384L+SiteContrastR24.arms(parent.ast)*SiteContrastR24.WORK)*n;\n            if(budget.quoteR24(units,units,false)){\n");
            body=revert369(body,"    PolicySpecR27 repair(StatsR27.SplitMix rng,PolicySpecR27 parent,boolean diagnosedSite){\n        return repair(rng,parent,diagnosedSite,false);\n    }\n    PolicySpecR27 repair(StatsR27.SplitMix rng,PolicySpecR27 parent,boolean diagnosedSite,boolean permutations){\n        if(permutations&&(!diagnosedSite||!BoardMatchedR24.supported(parent)))\n            throw new IllegalArgumentException(\"R24_CREDIT_DIAGNOSIS\");\n        if(!root(parent)||!contract(parent)||parent.meta==null||parent.meta.generation>=generation)return null;\n","    PolicySpecR27 repair(StatsR27.SplitMix rng,PolicySpecR27 parent,boolean diagnosedSite){\n        if(!root(parent)||!contract(parent)||parent.meta==null||parent.meta.generation>=generation)return null;\n");
            body=revert369(body,"        long cost=(3L*(BoardInnovationR24.member(origin)?BoardInnovationR24.COST:BoardFieldR24.WORK)+(BoardSignalR24.member(origin)?2L*BoardSignalR24.WORK:0)+\n                (BoardMatchedR24.member(origin)?32768L:0)+PermutationCreditR24.arms(origin)*PermutationCreditR24.WORK)*n;\n        if(!budget.quoteR24(cost,cost,false))return null;\n","        long cost=(3L*(BoardInnovationR24.member(origin)?BoardInnovationR24.COST:BoardFieldR24.WORK)+(BoardSignalR24.member(origin)?2L*BoardSignalR24.WORK:0)+\n                (BoardMatchedR24.member(origin)?32768L:0))*n;\n        if(!budget.quoteR24(cost,cost,false))return null;\n");
        }
        if("BoardMatchedR24".equals(name)){
            body=revert369(body,"        for(int i=0;i<K;i++)if((q.masks[i]&(1<<(y[i]-1)))!=0)seen|=1<<i;\n        model.settle(q,seen,t,y);\n    }\n","        for(int i=0;i<K;i++)if((q.masks[i]&(1<<(y[i]-1)))!=0)seen|=1<<i;\n        model.settle(q,seen,t);\n    }\n");
            body=revert369(body,"    BoardMatchedR24(){this(false);}\n    BoardMatchedR24(boolean use){this(use,false);}\n    BoardMatchedR24(boolean use,boolean permutations){\n        centered=use?new SiteContrastR24():null;\n        model=new BoardSignalR24(use,permutations);\n    }\n","    BoardMatchedR24(){this(false);}\n    BoardMatchedR24(boolean use){\n        centered=use?new SiteContrastR24():null;\n        model=new BoardSignalR24(use);\n    }\n");
            body=revert369(body,"        if(!valid(g))throw new IllegalArgumentException(\"R24_MATCHED_GENE\");\n        String title=PermutationCreditR24.tagged(g)?\"十位换位 · 三位置合法分配\":SiteContrastR24.enabled(g)?\"同日换位 · 四窗位置偏差与跨位交换\":\"同日换位 · 互换压力与两步传导\";\n        return title+(plain(g)?\"\":\" · 保留\"+BoardPreferenceR24.formula(parentGene(g)));\n    }\n","        if(!valid(g))throw new IllegalArgumentException(\"R24_MATCHED_GENE\");\n        String title=SiteContrastR24.enabled(g)?\"同日换位 · 四窗位置偏差与跨位交换\":\"同日换位 · 互换压力与两步传导\";\n        return title+(plain(g)?\"\":\" · 保留\"+BoardPreferenceR24.formula(g&RAW));\n    }\n");
            body=revert369(body,"        return plain(g)?leaf(BoardPreferenceR24.provider(g&255),n.ints[0],n.ints[1]):\n                leaf(BoardPreferenceR24.OP,n.ints[0],n.ints[1],parentGene(g));\n    }\n","        return plain(g)?leaf(BoardPreferenceR24.provider(g&255),n.ints[0],n.ints[1]):\n                leaf(BoardPreferenceR24.OP,n.ints[0],n.ints[1],g&RAW);\n    }\n");
            body=revert369(body,"        if(centered)g|=SiteContrastR24.FLAG;\n        if(permutations)g|=PermutationCreditR24.FLAG;\n        Node out=leaf(BoardPreferenceR24.OP,n.ints[0],n.ints[1],MARK|g);\n","        if(centered)g|=SiteContrastR24.FLAG;\n        Node out=leaf(BoardPreferenceR24.OP,n.ints[0],n.ints[1],MARK|g);\n");
            body=revert369(body,"    static Node offer(PolicySpecR27 p){return offer(p,false);}\n    static Node offer(PolicySpecR27 p,boolean centered){return offer(p,centered,false);}\n    static Node offer(PolicySpecR27 p,boolean centered,boolean permutations){\n        if(permutations&&!centered)throw new IllegalArgumentException(\"R24_CREDIT_BASE\");\n        if(!supported(p))throw new IllegalArgumentException(\"R24_NOT_MATCHED_PARENT\");\n","    static Node offer(PolicySpecR27 p){return offer(p,false);}\n    static Node offer(PolicySpecR27 p,boolean centered){\n        if(!supported(p))throw new IllegalArgumentException(\"R24_NOT_MATCHED_PARENT\");\n");
            body=revert369(body,"    static boolean plain(int g){return (g&PLAIN)==PLAIN;}\n    static int parentGene(int g){return (g&RAW)&~PermutationCreditR24.FLAG;}\n    static boolean valid(int g){\n        if(!marked(g)||g<0)return false;\n        if(PermutationCreditR24.tagged(g))g^=PermutationCreditR24.FLAG;\n        if(SiteContrastR24.enabled(g))g^=SiteContrastR24.FLAG;\n","    static boolean plain(int g){return (g&PLAIN)==PLAIN;}\n    static boolean valid(int g){\n        if(!marked(g)||g<0)return false;\n        if(SiteContrastR24.enabled(g))g^=SiteContrastR24.FLAG;\n");
        }
        if("BoardParentsR24".equals(name)){
            body=revert369(body,"            }\n            if(\"I10\".equals(id)&&m.containsKey(\"I10Overlap\")){\n                var v=list(m.get(\"I10Overlap\"),6);\n                check(v.size()==6&&q.get(0).equals(v.get(0)));\n                int a=amount(v.get(1),n/6),b=amount(v.get(2),a);\n                int c=amount(v.get(3),n/3-n/6),d=amount(v.get(4),c);\n                boolean crossed=b>0&&d>0;\n                check((crossed?PermutationCreditR24.ABI:SiteContrastR24.ABI).equals(v.get(5)));\n                text.append(\"\\n训练前段 · 不同位置同日出号且重码 \").append(b).append('/').append(a)\n                        .append(\" → \").append(d).append('/').append(c)\n                        .append(crossed?\" · 提议按合法分配核对\":\" · 提议四窗偏差核对\");\n            }\n            Object result=m.get(id+\"Result\");\n","            }\n            Object result=m.get(id+\"Result\");\n");
            body=revert369(body,"                .append(\"\\n每组用相邻的两个窗口比较，各取 \").append(Arrays.toString(widths(n))).append(\" 期\");\n        if(m.containsKey(\"I10Overlap\"))check(m.containsKey(\"I10\"));\n        for(String id:new String[]{\"I10\",\"I11\",\"I13\"})if(m.containsKey(id)){\n","                .append(\"\\n每组用相邻的两个窗口比较，各取 \").append(Arrays.toString(widths(n))).append(\" 期\");\n        for(String id:new String[]{\"I10\",\"I11\",\"I13\"})if(m.containsKey(id)){\n");
            body=revert369(body,"        PolicySpecR27 p;\n        if(id.equals(\"I10\"))p=growth.repair(rng,repair,true,permutationStudy);\n        else if(id.equals(\"I11\"))p=growth.combine(rng,left,right);\n","        PolicySpecR27 p;\n        if(id.equals(\"I10\"))p=growth.repair(rng,repair,true);\n        else if(id.equals(\"I11\"))p=growth.combine(rng,left,right);\n");
            body=revert369(body,"            }\n        }\n        if(changed!=null&&BoardMatchedR24.supported(repair)){\n            int[] overlap=crossings(changed.m,candidates,start,end);\n            permutationStudy=overlap[1]>0&&overlap[3]>0;\n            entry.put(\"I10Overlap\",Arrays.asList(repair.policyHash(),overlap[0],overlap[1],overlap[2],overlap[3],\n                    permutationStudy?PermutationCreditR24.ABI:SiteContrastR24.ABI));\n        }\n","            }\n        }\n");
            body=revert369(body,"                if(score>location&&blendable(p)){\n                    changed=path;repair=p;location=score;entry.put(\"I10\",w.note(p));\n                }\n","                if(score>location&&blendable(p)){\n                    repair=p;location=score;entry.put(\"I10\",w.note(p));\n                }\n");
            body=revert369(body,"        entry.put(\"from\",start);entry.put(\"to\",end);entry.put(\"units\",units);\n        Path anchor=null,changed=null;double location=0.,pressure=0.;\n        for(var member:candidates){\n","        entry.put(\"from\",start);entry.put(\"to\",end);entry.put(\"units\",units);\n        Path anchor=null;double location=0.,pressure=0.;\n        for(var member:candidates){\n");
            body=revert369(body,"    }\n    // Compare only the submitted choices in the opening third of TRAIN.\n    // One crossing per date at most. Never inspect the realized numbers,\n    // later score bands, future labels or an observer's current position.\n    static int[] crossings(EvolutionLoopR27.Member selected,List<EvolutionLoopR27.Member> pool,int start,int end){\n        int[] n=new int[4];\n        int length=(end-start)/3;\n        for(int j=0;j<length;j++){\n            if((j&31)==0)CooperativeContinuationR26.poll();\n            int at=start+j,base=claim(selected,at);\n            if(base<=0)continue;\n            int best=-1;\n            for(var peer:pool){\n                if(peer==selected)continue;\n                int other=claim(peer,at);\n                if(other<=0||(base>>>11)==(other>>>11))continue;\n                best=Math.max(best,Integer.bitCount(base&other&1023));\n                if(best==3)break;\n            }\n            if(best<0)continue;\n            int i=j<length/2?0:2;\n            n[i]++;if(best>0)n[i+1]++;\n        }\n        return n;\n    }\n    boolean permutationStudy;\n    BoardParentsR24(BoardGrowthR24 g,List<EvolutionLoopR27.Member> previous){\n","    }\n    BoardParentsR24(BoardGrowthR24 g,List<EvolutionLoopR27.Member> previous){\n");
        }
        if("BoardPreferenceR24".equals(name)){
            body=revert369(body,"    static int law(int gene){\n        if(BoardMatchedR24.marked(gene))return BoardMatchedR24.plain(gene)?gene&255:law(BoardMatchedR24.parentGene(gene));\n        return (gene&7)|((BoardRoutingR24.original(gene)>>>13)<<3);}\n","    static int law(int gene){\n        if(BoardMatchedR24.marked(gene))return BoardMatchedR24.plain(gene)?gene&255:law(gene&BoardMatchedR24.RAW);\n        return (gene&7)|((BoardRoutingR24.original(gene)>>>13)<<3);}\n");
        }
        if("BoardSignalR24".equals(name)){
            body=revert369(body,"    }\n    void settle(Ticket q,int hits,int t){settle(q,hits,t,null);}\n    void settle(Ticket q,int hits,int t,int[] y){\n        var s=q.signal;\n        if(s==null||s.time!=q.issued||t<=s.time)throw new IllegalStateException(\"R24_SIGNAL_RECEIPT\");\n        if(permutations!=null)permutations.reveal(q,y,hits);\n        if(s.reference||allRows){\n            for(int h=0;h<H;h++){\n                double full=scales[h].update(t,s.design==null?q.duel.x:s.design,s,h,hits,conditional,allRows,permutations);\n                if(allRows)confidence.logGain[h]=full;\n            }\n            if(s.reference&&(s.design==null||Integer.bitCount(s.eligible)>=2)&&\n                    (permutations==null||permutations.eligible.informative>0))signals++;\n            if(allRows&&hits!=0&&hits!=(1<<K)-1&&(permutations==null||permutations.full.informative>0)){\n                confidence.observe(t,s.time,s.siteBelief);\n","    }\n    void settle(Ticket q,int hits,int t){\n        var s=q.signal;\n        if(s==null||s.time!=q.issued||t<=s.time)throw new IllegalStateException(\"R24_SIGNAL_RECEIPT\");\n        if(s.reference||allRows){\n            for(int h=0;h<H;h++){\n                double full=scales[h].update(t,s.design==null?q.duel.x:s.design,s,h,hits,conditional,allRows);\n                if(allRows)confidence.logGain[h]=full;\n            }\n            if(s.reference&&(s.design==null||Integer.bitCount(s.eligible)>=2))signals++;\n            if(allRows&&hits!=0&&hits!=(1<<K)-1){\n                confidence.observe(t,s.time,s.siteBelief);\n");
            body=revert369(body,"    final SiteContrastR24.Confidence confidence;\n    final PermutationCreditR24 permutations;\n    int completeFits;\n    BoardSignalR24(){this(false);}\n    BoardSignalR24(boolean whole){this(whole,false);}\n    BoardSignalR24(boolean whole,boolean credit){\n        if(credit&&!whole)throw new IllegalArgumentException(\"R24_CREDIT_SCOPE\");\n        permutations=credit?new PermutationCreditR24():null;\n        allRows=whole;\n","    final SiteContrastR24.Confidence confidence;\n    int completeFits;\n    BoardSignalR24(){this(false);}\n    BoardSignalR24(boolean whole){\n        allRows=whole;\n");
            body=revert369(body,"                double g=0.;\n                for(int k=0;k<K;k++)g+=x[j*K+k]*(joint==null?\n                        ((hits>>>k)&1)-model.marginal[k]:joint.full.gradient[h*K+k]);\n                squares[j]+=f*g*g;\n","                double g=0.;\n                for(int k=0;k<K;k++)g+=x[j*K+k]*(((hits>>>k)&1)-model.marginal[k]);\n                squares[j]+=f*g*g;\n");
            body=revert369(body,"                if(hits==0||hits==(1<<K)-1)return 0.;\n                if(joint!=null&&joint.full.informative==0)return 0.;\n                full=joint==null?model.score(s.logits,h*K,hits):joint.full.gain[h];\n            }else hits=eligibleHits;\n","                if(hits==0||hits==(1<<K)-1)return 0.;\n                full=model.score(s.logits,h*K,hits);\n            }else hits=eligibleHits;\n");
            body=revert369(body,"            if(s.reference&&eligibleHits!=0&&eligibleHits!=scope){\n                if(joint==null){\n                    evidence+=f*model.score(s.logits,h*K,eligibleHits,scope);mass+=f;\n                }else if(joint.eligible.informative>0){\n                    // The action calendar is frozen. All-site training can never add\n                    // evidence from an ineligible position to this exchange.\n                    evidence+=f*joint.eligible.gain[h];mass+=f;\n                }\n            }else if(!allRows)return 0.;\n","            if(s.reference&&eligibleHits!=0&&eligibleHits!=scope){\n                evidence+=f*model.score(s.logits,h*K,eligibleHits,scope);mass+=f;\n            }else if(!allRows)return 0.;\n");
            body=revert369(body,"        double update(int t,double[] x,Stamp s,int h,int hits,Conditional model,boolean allRows){\n            return update(t,x,s,h,hits,model,allRows,null);\n        }\n        double update(int t,double[] x,Stamp s,int h,int hits,Conditional model,boolean allRows,\n                PermutationCreditR24 joint){\n            age(t);\n","        double update(int t,double[] x,Stamp s,int h,int hits,Conditional model,boolean allRows){\n            age(t);\n");
        }
        if("CreationBudgetR31".equals(name)){
            body=revert369(body,"                size+=SiteContrastR24.arms(node)*SiteContrastR24.WORK;\n                size+=PermutationCreditR24.arms(node)*PermutationCreditR24.WORK;\n                if(BoardMatchedR24.member(node))size+=(BoardBlendR24.blend(node)?2L:1L)*(BoardSignalR24.WORK+4096L);\n","                size+=SiteContrastR24.arms(node)*SiteContrastR24.WORK;\n                if(BoardMatchedR24.member(node))size+=(BoardBlendR24.blend(node)?2L:1L)*(BoardSignalR24.WORK+4096L);\n");
        }
        if("FormulaDescriptionR24".equals(name)){
            body=revert369(body,"                \"两个模型独立学习十位分配，根据先前预测的误差和分歧逐期更新融合比例。合成后统一选一位，和双亲及等权对照比较。\";\n        if(BoardProgramR24.kind(root.op))return (PermutationCreditR24.root(root)?\n                \"每期十位联选。开奖后固定其余七位，比较每组三位的合法号码分配。相同命中数下无法换位的组合不计优势。整盘只更新一次，四窗学习与原位同日比较，保留原出号日期。\":SiteContrastR24.root(root)?\n                \"先扣除各位置平常的评分，再比较本期的变化和号码竞争。基准按 10、100、1000、4096 期半衰期更新。开奖后用全部十位学习，降低近期失效窗口的影响。保留原出号日期，两个位置都过线、短期和长期都支持才换位。\":BoardMatchedR24.root(root)?\n","                \"两个模型独立学习十位分配，根据先前预测的误差和分歧逐期更新融合比例。合成后统一选一位，和双亲及等权对照比较。\";\n        if(BoardProgramR24.kind(root.op))return (SiteContrastR24.root(root)?\n                \"先扣除各位置平常的评分，再比较本期的变化和号码竞争。基准按 10、100、1000、4096 期半衰期更新。开奖后用全部十位学习，降低近期失效窗口的影响。保留原出号日期，两个位置都过线、短期和长期都支持才换位。\":BoardMatchedR24.root(root)?\n");
        }
        if("PolicySpecR27".equals(name)){
            body=revert369(body,"            if(SiteContrastR24.arms(ast)>0)m.put(\"siteBaseline\",SiteContrastR24.ABI);\n            if(PermutationCreditR24.arms(ast)>0)m.put(PermutationCreditR24.KEY,PermutationCreditR24.ABI);\n            if(BoardNeuralR24.member(ast))m.put(\"jointAtomNet\",BoardNeuralR24.ABI);\n","            if(SiteContrastR24.arms(ast)>0)m.put(\"siteBaseline\",SiteContrastR24.ABI);\n            if(BoardNeuralR24.member(ast))m.put(\"jointAtomNet\",BoardNeuralR24.ABI);\n");
        }
        return body.getBytes(UTF_8);
    }
    @Test public void jointArchiveGeneration395IsPinned() throws Exception {
        Path root=R27TestSupport.root().toPath().resolve(ROOT+"strategyv2");
        String[][] reviewed={
                {"BoardActionPairR24","9a7aa896a48e41626a9394b6a208d8681c78479ff74929b765b6082924364980"},
                {"BoardFieldR24","89f7e1737a9738d947211c60c22f941b258e6008c45d8622de9c152cba081caa"},
                {"BoardGrowthR24","8608ffe79c8df7eb78c38fdeb09ed43789593f03fdbaa98de83287758228482e"},
                {"BoardMatchedR24","a9be4644bbcb1ef19ef94725d7a9143ee42f02263022f324ab81453a52f5e4a9"},
                {"BoardParentsR24","43ce47a4abb1ebaf1ce1c4c85bed1f1ed120503f07516f2518a42f682722cbc2"},
                {"BoardPreferenceR24","6a9a287d27b58218627ff1d46f105306ab6edbe22793e9ea5f6c032b052733b5"},
                {"BoardSignalR24","37b9729fdb1d8ded6f425f9c947911a4546499ecbb7df00f232667f8a74d5aad"},
                {"CreationBudgetR31","b43e1d808ba63e0c19392f192b5c2d30d88937ce8450c2d902f32b77395e39d8"},
                {"FormulaDescriptionR24","0a815dd91521d6157e160745f0f5f7417804e61d8e4f8208834babba3fbaff79"},
                {"PermutationCreditR24","3c106513ccd4a2493170802195de4da0d12ff58de1e93c9e10270af86f3d89c1"},
                {"PolicySpecR27","cc06c96c18fa8dbaca7592a4c6cacdae61660d715662795be27bd1163d9f2f80"}
        };
        for(String[] x:reviewed){
            byte[] source=ReviewedDelta35Test.from414("strategyv2/"+x[0],Files.readAllBytes(root.resolve(x[0]+".java")));
            source=before414(x[0],source);
            source=before413(x[0],source);
            source=before412(x[0],source);
            source=before411(x[0],source);
            source=before410(x[0],source);
            source=before409(x[0],source);
            source=before408(x[0],source);
            source=before407(x[0],source);
            source=before406(x[0],source);
            source=before405(x[0],source);
            source=before404(x[0],source);
            source=before403(x[0],source);
            source=before402(x[0],source);
            source=before401(x[0],source);
            source=before400(x[0],source);
            source=before399(x[0],source);
            source=before398(x[0],source);
            source=before397(x[0],source);
            source=before396(x[0],source);
            assertEquals(x[0],x[1],StatsR27.sha256(source));
            source[source.length/2]^=1;
            assertNotEquals(x[1],StatsR27.sha256(source));
        }
    }

    private static byte[] before396(String name,byte[] src){
        String body=new String(src,UTF_8);
        if("BoardGrowthR24".equals(name)){
            body=revert369(body,"                }else{\n                    // The third lane is already priced above. For a motif\n                    // from a parent using two identity axes, neither single\n                    // extension forms a legal motif. Offer a paired extension.\n                    if(expert)submit(list,law,grow(x,a),grow(y,b),parent,null);\n                    submit(list,law,grow(x,a),v,parent,other);\n","                }else{\n                    submit(list,law,grow(x,a),v,parent,other);\n");
            body=revert369(body,"            int x=parent==null?0:parent.ast.ints[0],y=parent==null?0:parent.ast.ints[1];\n            if(expert&&BoardBlendR24.blend(parent.ast)){\n                x=BoardBlendR24.arm(parent.ast,0).ints[0];\n                y=BoardBlendR24.arm(parent.ast,1).ints[1];\n            }\n            List<Proposal> list=new ArrayList<>();\n","            int x=parent==null?0:parent.ast.ints[0],y=parent==null?0:parent.ast.ints[1];\n            List<Proposal> list=new ArrayList<>();\n");
            body=revert369(body,"    private PolicySpecR27 create(StatsR27.SplitMix rng,PolicySpecR27 parent,PolicySpecR27 other,String law,int cohortCue,FieldAxesR24.Selection pair){\n        return create(rng,parent,other,law,cohortCue,pair,false);\n    }\n    // Use the same funded training, selection and replay as ordinary offspring.\n    // A blend contains two programs. Its leading integers are encoding tags,\n    // not historical coordinates. Take one complete axis from each arm.\n    PolicySpecR27 expert(StatsR27.SplitMix rng,PolicySpecR27 parent,String law){\n        if(!root(parent)||!contract(parent)||PolicyContractR30.controlOnly(parent)||!structured(law))return null;\n        return create(rng,parent,null,law,0,null,true);\n    }\n    private PolicySpecR27 create(StatsR27.SplitMix rng,PolicySpecR27 parent,PolicySpecR27 other,String law,int cohortCue,FieldAxesR24.Selection pair,boolean expert){\n        if(!expert&&parent!=null&&BoardBlendR24.blend(parent.ast)||other!=null&&BoardBlendR24.blend(other.ast))return null;\n        if(law!=null&&!structured(law))throw new IllegalArgumentException(\"R24_BOARD_PROVIDER\");\n","    private PolicySpecR27 create(StatsR27.SplitMix rng,PolicySpecR27 parent,PolicySpecR27 other,String law,int cohortCue,FieldAxesR24.Selection pair){\n        if(parent!=null&&BoardBlendR24.blend(parent.ast)||other!=null&&BoardBlendR24.blend(other.ast))return null;\n        if(law!=null&&!structured(law))throw new IllegalArgumentException(\"R24_BOARD_PROVIDER\");\n");
        }
        return body.getBytes(UTF_8);
    }
    @Test public void jointArchiveGeneration396IsPinned() throws Exception {
        Path root=R27TestSupport.root().toPath().resolve(ROOT+"strategyv2");
        String[][] reviewed={
                {"BoardGrowthR24","3db4cf2cee099d5ced4acc9e967d214e22521dcf9d959ecd22405a27ef41c88e"},
                {"ExpertBoardR24","8e7c3113a16f37b581fb4be6c7ad132fd9e7ee7f41349d90040285aa23d8d417"},
                {"ExpertChoicesR24","57897ede03b4e8d221ab9c0e1a51f06360852c015047d69ca44ebc4698169c0c"},
                {"ExpertFieldGainR24","9745abb461c72649a09feac392569f7967669607d1053d36812a7506d2a440f0"},
                {"ExpertOriginR24","2e3c71ebd8ad92ccfac3dc3794f727a68a199fbb93b774575ae136d46b9e8483"},
                {"ExpertPageR24","c05953516577f207ef7915905cdfdec311ff5c0950ba9a60558830681191c2a8"},
                {"ExpertProposalsR27","80e12c6cd23b9aeb761a7ee8fc49b0bc602d26b61ff2d9636d4b2f7355ba7cdb"}
        };
        for(String[] x:reviewed){
            byte[] source=ReviewedDelta35Test.from414("strategyv2/"+x[0],Files.readAllBytes(root.resolve(x[0]+".java")));
            source=before414(x[0],source);
            source=before413(x[0],source);
            source=before412(x[0],source);
            source=before411(x[0],source);
            source=before410(x[0],source);
            source=before409(x[0],source);
            source=before408(x[0],source);
            source=before407(x[0],source);
            source=before406(x[0],source);
            source=before405(x[0],source);
            source=before404(x[0],source);
            source=before403(x[0],source);
            source=before402(x[0],source);
            source=before401(x[0],source);
            source=before400(x[0],source);
            source=before399(x[0],source);
            source=before398(x[0],source);
            source=before397(x[0],source);
            assertEquals(x[0],x[1],StatsR27.sha256(source));
            source[source.length/2]^=1;
            assertNotEquals(x[1],StatsR27.sha256(source));
        }
    }

    private static byte[] before397(String name,byte[] src){
        String body=new String(src,UTF_8);
        if("BoardFieldR24".equals(name)){
            body=revert369(body,"        }\n        return peak;\n    }\n    private static long storage(int end,int peak,boolean motif,boolean cohort,boolean innovation){\n        return (304L<<10)+21L*(end+2)+24576L*(peak+3)\n","        }\n        return (304L<<10)+21L*(end+2)+24576L*(peak+3)\n");
            body=revert369(body,"    static long bytes(ReplayDatasetR27 data,int end,boolean motif,boolean cohort,boolean innovation){\n        return storage(end,outstanding(data,end),motif,cohort,innovation);\n    }\n    private static int outstanding(ReplayDatasetR27 data,int end){\n        // Only one prediction can be formed before the next visible\n","    static long bytes(ReplayDatasetR27 data,int end,boolean motif,boolean cohort,boolean innovation){\n        // Only one prediction can be formed before the next visible\n");
            body=revert369(body,"    static long bytes(PolicyAstR27.Node n,ReplayDatasetR27 data,int end){\n        return new WindowCost(data,end).bytes(n);\n    }\n    // All programs warmed for a particular immutable training prefix\n    // have the same schedule of outstanding labels. Compute it once.\n    static final class WindowCost {\n        private final int end,peak;\n        WindowCost(ReplayDatasetR27 d,int n){end=n;peak=outstanding(d,n);}\n        long bytes(PolicyAstR27.Node n){return programBytes(n,end,peak);}\n    }\n    private static long programBytes(PolicyAstR27.Node n,int end,int peak){\n        long base=(BoardBlendR24.blend(n)?3L:1L)*storage(end,peak,BoardMotifR24.member(n),BoardCohortR24.member(n),BoardInnovationR24.member(n));\n        if(BoardAssignmentR24.covers(n)&&!BoardBlendR24.blend(n))base+=8L*(end+2);\n","    static long bytes(PolicyAstR27.Node n,ReplayDatasetR27 data,int end){\n        long base=(BoardBlendR24.blend(n)?3L:1L)*bytes(data,end,BoardMotifR24.member(n),BoardCohortR24.member(n),BoardInnovationR24.member(n));\n        if(BoardAssignmentR24.covers(n)&&!BoardBlendR24.blend(n))base+=8L*(end+2);\n");
        }
        if("ExpertBoardR24".equals(name)){
            body=revert369(body,"    static String familyLaw(String id,PolicyAstR27.Node parent){\n        String old=parent==null?null:BoardBlendR24.blend(parent)?BoardBlendR24.OP:BoardPreferenceR24.base(parent);\n        switch(id){\n","    static String familyLaw(String id,PolicyAstR27.Node parent){\n        String old=BoardBlendR24.blend(parent)?BoardBlendR24.OP:BoardPreferenceR24.base(parent);\n        switch(id){\n");
        }
        if("ExpertOriginR24".equals(name)){
            body=revert369(body,"        if(src.get(\"failureProfile\")!=null&&!parents.contains(src.get(\"contextChampionR24\")))return false;\n        if(src.containsKey(ExpertSeedR24.KEY))\n            return ordinary(p,expert)&&ExpertSeedR24.receipt(src,p,expert);\n        if(parents.isEmpty()){\n            if(BoardProgramR24.root(p)&&!imported(p))return false;\n            boolean legacy=imported(p);\n","        if(src.get(\"failureProfile\")!=null&&!parents.contains(src.get(\"contextChampionR24\")))return false;\n        if(parents.isEmpty()){\n            boolean legacy=imported(p);\n");
            body=revert369(body,"    static boolean parameterDraft(PolicySpecR27 s){\n        return !BoardProgramR24.root(s)&&(ordinary(s,\"E11\")||ordinary(s,\"E12\"))&&s.meta.parents.isEmpty();\n    }\n","    static boolean parameterDraft(PolicySpecR27 s){\n        return (ordinary(s,\"E11\")||ordinary(s,\"E12\"))&&s.meta.parents.isEmpty();\n    }\n");
        }
        if("ExpertPageR24".equals(name)){
            body=revert369(body,"                record.put(\"contextChampionR24\",src.get(\"contextChampionR24\"));\n                if(src.containsKey(ExpertSeedR24.KEY)){\n                    record.put(\"position\",p.position);\n                    record.put(ExpertSeedR24.KEY,src.get(ExpertSeedR24.KEY));\n                }\n                // A no-parent proposal has no baseline for single-parent\n","                record.put(\"contextChampionR24\",src.get(\"contextChampionR24\"));\n                // A no-parent proposal has no baseline for single-parent\n");
        }
        if("ExpertProposalsR27".equals(name)){
            body=revert369(body,"            return ExpertBoardR24.propose(expert,cluster,ctx,r);\n        if(ctx.board!=null&&ExpertBoardR24.executable(expert))\n            return ExpertSeedR24.propose(expert,cluster,ctx,r);\n        int tp = champ == null ? IdeaFamilyR27.Grow.pos(r) : champ.position;\n","            return ExpertBoardR24.propose(expert,cluster,ctx,r);\n        int tp = champ == null ? IdeaFamilyR27.Grow.pos(r) : champ.position;\n");
        }
        if("MatrixWarmR24".equals(name)){
            body=revert369(body,"        }\n        if(building.isEmpty()){prefix=null;spent=0;windowCost=null;releaseInput();}\n        return done;\n","        }\n        if(building.isEmpty()){prefix=null;spent=0;releaseInput();}\n        return done;\n");
            body=revert369(body,"                // This is a cache, not a claim on critical-path capacity.\n                // A large blend can exceed the remaining cache allowance\n                // while a later single program still fits. Keep insertion\n                // priority, but don't strand that row or a partial draft.\n                if(bytes>budget.heapLimitR24()/8-spent){denied++;continue;}\n                var admit=budget.tryAcquire(\"live-matrix-fit\",MemoryBudgetR31.Kind.FEATURE_CACHE,\n                        bytes,()->Thread.currentThread().isInterrupted());\n                if(!admit.acquired()){\n                    denied++;\n                    if(admit.reason==MemoryBudgetR31.WaitReason.DECLARED_CAPACITY)continue;\n                    break;\n                }\n                boolean retained=false;\n","                // This is a cache, not a claim on critical-path capacity.\n                if(spent+bytes>budget.heapLimitR24()/8){denied++;break;}\n                var admit=budget.tryAcquire(\"live-matrix-fit\",MemoryBudgetR31.Kind.FEATURE_CACHE,\n                        bytes,()->Thread.currentThread().isInterrupted());\n                if(!admit.acquired()){denied++;break;}\n                boolean retained=false;\n");
            body=revert369(body,"            Node root=entry.getValue().node;\n            if(BoardProgramR24.kind(root.op)&&windowCost==null)\n                windowCost=new BoardFieldR24.WindowCost(prefix,n);\n            long bytes=(BoardProgramR24.kind(root.op)?windowCost.bytes(root)+80L*(n+2):\n                    transport(root)?ActionSetR24.bytes(root.op,n+2)+252L*(n+2):\n","            Node root=entry.getValue().node;\n            long bytes=(BoardProgramR24.kind(root.op)?BoardFieldR24.bytes(root,prefix,n)+80L*(n+2):\n                    transport(root)?ActionSetR24.bytes(root.op,n+2)+252L*(n+2):\n");
            body=revert369(body,"        }\n        requests.clear();prefix=null;spent=0;windowCost=null;\n        // Retain the input reservation until all consumers finish.\n","        }\n        requests.clear();prefix=null;spent=0;\n        // Retain the input reservation until all consumers finish.\n");
            body=revert369(body,"        releaseReady();dispose(building);requests.clear();\n        actual=null;prefix=null;frame=null;scope=null;spent=0;windowCost=null;\n        if(inputLease!=null){inputLease.close();inputLease=null;}\n","        releaseReady();dispose(building);requests.clear();\n        actual=null;prefix=null;frame=null;scope=null;spent=0;\n        if(inputLease!=null){inputLease.close();inputLease=null;}\n");
            body=revert369(body,"    private long spent;\n    private BoardFieldR24.WindowCost windowCost;\n    private volatile long staged,resumed,reused,misses,invalidated,denied;\n","    private long spent;\n    private volatile long staged,resumed,reused,misses,invalidated,denied;\n");
        }
        return body.getBytes(UTF_8);
    }
    @Test public void jointArchiveGeneration397IsPinned() throws Exception {
        Path root=R27TestSupport.root().toPath().resolve(ROOT+"strategyv2");
        String[][] reviewed={
                {"BoardFieldR24","29c59f2ae8d020daaee75bf64d763d34c6951fdf636b8e582da525dcd49836fe"},
                {"ExpertBoardR24","8aa7e496b5b99b69fdd978b82a6560631e8c234307a5b1cca670df7a0aac922a"},
                {"ExpertOriginR24","9f5a8f7739620a91d0d9b6b75936e348ca12c95fb605002c7980ccec0fce7b05"},
                {"ExpertPageR24","cf9debbcd0d1e3ddb2509db23f174b19a942ce516b85b13dd568072c1e15bbac"},
                {"ExpertProposalsR27","13512659760ecf5cf9273a468858073ec09ac8e0b64c934ebbfa751308a1a37b"},
                {"ExpertSeedR24","59116ec6e2612669d20c03b83f4ffb06a38b5fddff8898b5875467265c853570"},
                {"MatrixWarmR24","6902bce8a68098aaed74325ff52f5de9108a405050567fd3616a55c271853b54"}
        };
        for(String[] x:reviewed){
            byte[] source=ReviewedDelta35Test.from414("strategyv2/"+x[0],Files.readAllBytes(root.resolve(x[0]+".java")));
            source=before414(x[0],source);
            source=before413(x[0],source);
            source=before412(x[0],source);
            source=before411(x[0],source);
            source=before410(x[0],source);
            source=before409(x[0],source);
            source=before408(x[0],source);
            source=before407(x[0],source);
            source=before406(x[0],source);
            source=before405(x[0],source);
            source=before404(x[0],source);
            source=before403(x[0],source);
            source=before402(x[0],source);
            source=before401(x[0],source);
            source=before400(x[0],source);
            source=before399(x[0],source);
            source=before398(x[0],source);
            assertEquals(x[0],x[1],StatsR27.sha256(source));
            source[source.length/2]^=1;
            assertNotEquals(x[1],StatsR27.sha256(source));
        }
    }

    private static byte[] before398(String name,byte[] src){
        String body=new String(src,UTF_8);
        if("BoardFieldR24".equals(name)){
            body=revert369(body,"    static long bytes(ReplayDatasetR27 data,int end,boolean motif,boolean cohort,boolean innovation){\n        // Before a path is chosen assume the least restrictive lookback.\n        return storage(end,new BoardQueueR24(data,end).peak(1),motif,cohort,innovation);\n    }\n","    static long bytes(ReplayDatasetR27 data,int end,boolean motif,boolean cohort,boolean innovation){\n        return storage(end,outstanding(data,end),motif,cohort,innovation);\n    }\n    private static int outstanding(ReplayDatasetR27 data,int end){\n        // Only one prediction can be formed before the next visible\n        // result when lag one is required. Additional outstanding rows\n        // with a late receipt receive a separate conservative charge.\n        // Count concurrent outstanding receipts, not every delay that\n        // ever occurred. Include the currently issuing ticket and the\n        // two rows added after a checked warm prefix.\n        int peak=0;\n        if(!data.legacyIdentityR31){\n            var delayed=new PriorityQueue<Long>();\n            for(int t=0;t<end;t++){\n                long cutoff=data.causal.before(t);\n                while(!delayed.isEmpty()&&delayed.peek()<=cutoff)delayed.remove();\n                if(data.recordedDrawKnownByR341(t,Long.MAX_VALUE))delayed.add(data.knownAtR31[t]);\n                peak=Math.max(peak,delayed.size());\n            }\n        }\n        return peak;\n    }\n");
            body=revert369(body,"    }\n    // Compute the timing envelope once for every lag depth, independently\n    // of outcomes, then charge the actual child programs and merge state.\n    static final class WindowCost {\n        private final int end;\n        private final BoardQueueR24 queue;\n        WindowCost(ReplayDatasetR27 d,int n){end=n;queue=new BoardQueueR24(d,n);}\n        long bytes(PolicyAstR27.Node n){\n            int peak=queue.peak(need(n));\n            if(BoardBlendR24.blend(n)){\n                // The combiner waits for both arms. It does not contain\n                // a third copy of either endpoint's learner. Each arm owns\n                // its own feedback queue, even when parents have different\n                // lag requirements. Keep a separate full combiner reserve.\n                return storage(end,peak,false,false,false)\n                        +bytes(BoardBlendR24.arm(n,0))+bytes(BoardBlendR24.arm(n,1));\n            }\n            long base=storage(end,peak,BoardMotifR24.member(n),BoardCohortR24.member(n),BoardInnovationR24.member(n));\n            if(BoardAssignmentR24.covers(n))base+=8L*(end+2);\n            base+=PermutationCreditR24.arms(n)*PermutationCreditR24.HEAP;\n            base+=SiteContrastR24.arms(n)*(SiteContrastR24.HEAP+64L*(end+2));\n            if(BoardMatchedR24.member(n))base+=(48L<<10)+10L*(end+2);\n            if(BoardSignalR24.member(n))base+=24L<<10;\n            if(BoardRoutingR24.member(n))base+=48L<<10;\n            return base;\n        }\n    }\n","    }\n    // All programs warmed for a particular immutable training prefix\n    // have the same schedule of outstanding labels. Compute it once.\n    static final class WindowCost {\n        private final int end,peak;\n        WindowCost(ReplayDatasetR27 d,int n){end=n;peak=outstanding(d,n);}\n        long bytes(PolicyAstR27.Node n){return programBytes(n,end,peak);}\n    }\n    private static long programBytes(PolicyAstR27.Node n,int end,int peak){\n        long base=(BoardBlendR24.blend(n)?3L:1L)*storage(end,peak,BoardMotifR24.member(n),BoardCohortR24.member(n),BoardInnovationR24.member(n));\n        if(BoardAssignmentR24.covers(n)&&!BoardBlendR24.blend(n))base+=8L*(end+2);\n        base+=PermutationCreditR24.arms(n)*PermutationCreditR24.HEAP;\n        base+=SiteContrastR24.arms(n)*(SiteContrastR24.HEAP+64L*(end+2));\n        if(BoardMatchedR24.member(n))base+=(BoardBlendR24.blend(n)?2L:1L)*((48L<<10)+10L*(end+2));\n        if(BoardSignalR24.member(n))base+=(BoardBlendR24.blend(n)?2L:1L)*(24L<<10);\n        if(!BoardRoutingR24.member(n))return base;\n        // Two competing parents may own disjoint histories. The per-ticket\n        // reserve already includes the stored keys, positions and centering.\n        return base+(BoardBlendR24.blend(n)?2L:1L)*(48L<<10);\n    }\n");
            body=revert369(body,"            }\n            if(!collect||!BoardQueueR24.receivable(d,t)){\n                if(q.contrast!=null)q.contrast.issued=-1;\n","            }\n            if(!collect||d.causal.placeholder(t)||!d.legacyIdentityR31&&!d.recordedDrawKnownByR341(t,Long.MAX_VALUE)){\n                if(q.contrast!=null)q.contrast.issued=-1;\n");
            body=revert369(body,"            long cutoff=d.causal.before(t);\n            if(BoardQueueR24.reset(d,t,lastCutoff,cutoff))reset();\n            lastCutoff=cutoff;\n","            long cutoff=d.causal.before(t);\n            if(t>0&&(!d.consecutive(t,1)||!d.legacyIdentityR31&&(lastCutoff<=0||cutoff<=lastCutoff)))reset();\n            lastCutoff=cutoff;\n");
        }
        return body.getBytes(UTF_8);
    }
    @Test public void jointArchiveGeneration398IsPinned() throws Exception {
        Path root=R27TestSupport.root().toPath().resolve(ROOT+"strategyv2");
        String[][] reviewed={
                {"BirthGateR27","c984766e3a102152c6228bc2f7c625f60d8ba63cf7bfcc22d7065e30cf52338b"},
                {"BoardFieldR24","d0c9bf6d68daf17b330dab822b140b2a206d175ecceb23b2b4209cae30b9f6ff"},
                {"BoardQueueR24","231274b2be8f35b77dd4da2e776175bf3959fd411d5da3b8adbea472404bad19"}
        };
        for(String[] x:reviewed){
            byte[] source=ReviewedDelta35Test.from414("strategyv2/"+x[0],Files.readAllBytes(root.resolve(x[0]+".java")));
            source=before414(x[0],source);
            source=before413(x[0],source);
            source=before412(x[0],source);
            source=before411(x[0],source);
            source=before410(x[0],source);
            source=before409(x[0],source);
            source=before408(x[0],source);
            source=before407(x[0],source);
            source=before406(x[0],source);
            source=before405(x[0],source);
            source=before404(x[0],source);
            source=before403(x[0],source);
            source=before402(x[0],source);
            source=before401(x[0],source);
            source=before400(x[0],source);
            source=before399(x[0],source);
            assertEquals(x[0],x[1],StatsR27.sha256(source));
            source[source.length/2]^=1;
            assertNotEquals(x[1],StatsR27.sha256(source));
        }
    }

    private static byte[] before399(String name,byte[] src){
        String body=new String(src,UTF_8);
        if("BirthGateR27".equals(name)){
            body=revert369(body,"        long state = 160L+(RuleProgramR24.uses(spec)?8192:0);\n        if(BoardFilterR24.uses(spec)){\n            int depth=BoardProgramR24.need(ast);\n            state+=BoardFilterR24.BYTES+BoardFilterR24.PER_RECORD*(3L+new BoardQueueR24(cache.data,probeTo).peak(depth));\n        }\n        for (PolicyAstR27.Node n : PolicyAstR27.nodes(ast)) if (RankTableR24.OP.equals(n.op)) state+=RankTableR24.BYTES;\n","        long state = 160L+(RuleProgramR24.uses(spec)?8192:0);\n        for (PolicyAstR27.Node n : PolicyAstR27.nodes(ast)) if (RankTableR24.OP.equals(n.op)) state+=RankTableR24.BYTES;\n");
        }
        if("BoardActionNoteR24".equals(name)){
            body=revert369(body,"        var right=block(text,data.get(1),end-mid,\"后段\");\n        boolean absolute=strict||renewal;\n        boolean keep=absolute?BoardActionStudyR24.renew(left,right):BoardActionStudyR24.keep(left,right);\n        if(absolute){\n            if(left.after>0&&right.after>0){\n                double l=100.*left.afterWins/left.after,r=100.*right.afterWins/right.after;\n                text.append(String.format(Locale.ROOT,\"\\n新规则 %.2f%% → %.2f%% · 相差 %.2f 个百分点\",l,r,Math.abs(l-r)));\n            }\n            text.append(\"\\n要求两段各至少 24 次新旧信号，新规则均达 35%，段间差小于 3 个百分点\")\n                    .append(\"\\n两段均需改善超过 35% 基线的命中数，且命中率不能下降\");\n        }else text.append(\"\\n旧版记录 · 按当时的相对改善条件复核，不授予资格\");\n        check(keep?\"PROPOSED\".equals(state)&&tested.equals(m.get(\"policy\")):\"VETO\".equals(state)&&!m.containsKey(\"policy\"));\n","        var right=block(text,data.get(1),end-mid,\"后段\");\n        boolean keep=renewal?BoardActionStudyR24.renew(left,right):BoardActionStudyR24.keep(left,right);\n        if(renewal)text.append(\"\\n要求两段各至少 24 次新旧信号，新规则均达 35%，段间差小于 3 个百分点\");\n        check(keep?\"PROPOSED\".equals(state)&&tested.equals(m.get(\"policy\")):\"VETO\".equals(state)&&!m.containsKey(\"policy\"));\n");
            body=revert369(body,"        check(renewal==m.containsKey(\"renewal\"));\n        boolean decline=program.joint.kind==BoardFilterR24.KIND;\n        check(decline==m.containsKey(BoardDeclineR24.KEY)&&(!decline||strict));\n        if(decline)BoardDeclineR24.describe(text,m,start,fit,program.joint);\n        if(renewal){\n","        check(renewal==m.containsKey(\"renewal\"));\n        if(renewal){\n");
            body=revert369(body,"                .append(\"\\n用前段 \").append(count(m,\"samples\",fit-start)).append(\" 期提出条件\");\n        if(m.containsKey(BoardDeclineR24.SCREEN)){\n            check(strict);BoardDeclineR24.screen(text,m,start,fit);\n        }\n        if(\"NO_INTERACTION\".equals(state)){\n            check(!m.containsKey(\"policy\")&&!m.containsKey(\"code\")&&!m.containsKey(BoardDeclineR24.KEY));\n            text.append(\" · 各组证据不足\");return;\n","                .append(\"\\n用前段 \").append(count(m,\"samples\",fit-start)).append(\" 期提出条件\");\n        if(\"NO_INTERACTION\".equals(state)){\n            check(!m.containsKey(\"policy\")&&!m.containsKey(\"code\"));\n            text.append(\" · 各组证据不足\");return;\n");
            body=revert369(body,"        var m=row(record.get(KEY));\n        boolean strict=BoardActionStudyR24.VERSION.equals(m.get(\"abi\"));\n        check((strict||BoardActionStudyR24.LEGACY.equals(m.get(\"abi\")))&&source.equals(m.get(\"dataset\"))\n                &&count(m,\"generation\",Integer.MAX_VALUE)==gen&&\"I13\".equals(m.get(\"family\"))\n","        var m=row(record.get(KEY));\n        check(BoardActionStudyR24.VERSION.equals(m.get(\"abi\"))&&source.equals(m.get(\"dataset\"))\n                &&count(m,\"generation\",Integer.MAX_VALUE)==gen&&\"I13\".equals(m.get(\"family\"))\n");
            body=revert369(body,"    }\n    static BoardActionStudyR24.Table motion(Object raw,BoardTimingR24.Form form,int length){\n        var row=list(JsonR27.parse(JsonR27.write(raw)),6);\n        var question=new BoardActionStudyR24.Table(form.kind,form.a,form.b);\n        check(n(row.get(0),100)==question.law&&n(row.get(1),10)==form.a&&n(row.get(2),10)==form.b);\n","    }\n    private static BoardActionStudyR24.Table motion(Object raw,BoardTimingR24.Form form,int length){\n        var row=list(JsonR27.parse(JsonR27.write(raw)),6);\n        var question=new BoardActionStudyR24.Table(BoardRenewalR24.KIND,form.a,form.b);\n        check(n(row.get(0),100)==question.law&&n(row.get(1),10)==form.a&&n(row.get(2),10)==form.b);\n");
        }
        if("BoardActionStudyR24".equals(name)){
            body=revert369(body,"            trial.put(\"tested\",next.policyHash());\n            // All newly proposed joint rules face the same absolute quality bar.\n            // A relative improvement in both blocks can still hide a late collapse.\n            boolean supported=renew(left,right);\n            if(!supported){trial.put(\"state\",\"VETO\");return null;}\n","            trial.put(\"tested\",next.policyHash());\n            boolean supported=best.law==BoardRenewalR24.KIND?renew(left,right):keep(left,right);\n            if(!supported){trial.put(\"state\",\"VETO\");return null;}\n");
            body=revert369(body,"            trial.put(\"samples\",fit.count);\n            var best=decline==null?null:decline.choose();\n            if(best!=null)trial.put(BoardDeclineR24.KEY,decline.receipt());\n            else{\n                if(decline!=null)trial.put(BoardDeclineR24.SCREEN,Arrays.asList(decline.split,\n                        decline.acts[0],decline.hits[0],decline.acts[1],decline.hits[1]));\n                best=change==null?null:change.choose();\n                if(best==null)best=fit.nominate();\n                else trial.put(\"renewal\",Arrays.asList(change.cut,change.winner[0].record(),change.winner[1].record()));\n            }\n            if(best==null){trial.put(\"state\",\"NO_INTERACTION\");return null;}\n","            trial.put(\"samples\",fit.count);\n            var best=change==null?null:change.choose();\n            if(best==null)best=fit.nominate();\n            else trial.put(\"renewal\",Arrays.asList(change.cut,change.winner[0].record(),change.winner[1].record()));\n            if(best==null){trial.put(\"state\",\"NO_INTERACTION\");return null;}\n");
            body=revert369(body,"                fit.add(tape,t,d.draws[t]);\n                if(decline!=null&&g.allowed(t,t<decline.split?decline.split:first))\n                    decline.observe(tape,t,d.draws[t],baseline.act[t]);\n                if(change!=null&&t>start&&d.consecutive(t,1)&&!baseline.skipped[t-1]&&\n","                fit.add(tape,t,d.draws[t]);\n                if(change!=null&&t>start&&d.consecutive(t,1)&&!baseline.skipped[t-1]&&\n");
            body=revert369(body,"            var change=rank?new BoardRenewalR24.Discovery(clock.cut(1,4)):null;\n            var decline=assess?new BoardDeclineR24(clock.cut(1,4)):null;\n            trial.put(\"rankEligible\",rank);\n","            var change=rank?new BoardRenewalR24.Discovery(clock.cut(1,4)):null;\n            trial.put(\"rankEligible\",rank);\n");
            body=revert369(body,"        var reservation=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,\n                (96L<<10)+d.size()*480L+(assess||BoardFilterR24.uses(p)?\n                        BoardFilterR24.BYTES+BoardFilterR24.PER_RECORD*(3L+new BoardQueueR24(d,end).peak(BoardProgramR24.need(p.ast))):0L),\n                ()->Thread.currentThread().isInterrupted());\n        if(!reservation.acquired())throw new MemoryBudgetR31.CapacityWait(reservation.reason);\n","        var reservation=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,\n                (96L<<10)+d.size()*480L,()->Thread.currentThread().isInterrupted());\n        if(!reservation.acquired())throw new MemoryBudgetR31.CapacityWait(reservation.reason);\n");
            body=revert369(body,"        long estimate=base+(Math.max(BoardOpportunityR24.COST,BoardRenewalR24.COST)+4096L)*n;\n        long full=base+(BoardFilterR24.COST+6144L)*n;\n        boolean assess=p.program==null&&g.budget.quoteR24(full,full,false);\n        boolean rank=assess||g.budget.quoteR24(estimate,estimate,false);\n        long units=assess?full:rank?estimate:base+(COST+4096L)*n;\n        if(!g.budget.quoteR24(units,units,false)||!g.budget.reserveComparisonR24(\"I13\",units))return null;\n","        long estimate=base+(Math.max(BoardOpportunityR24.COST,BoardRenewalR24.COST)+4096L)*n;\n        boolean rank=g.budget.quoteR24(estimate,estimate,false);\n        long units=rank?estimate:base+(COST+4096L)*n;\n        if(!g.budget.quoteR24(units,units,false)||!g.budget.reserveComparisonR24(\"I13\",units))return null;\n");
            body=revert369(body,"    private BoardActionStudyR24(){}\n    static final String VERSION=\"R24_FIELD_POLICY_V2\",LEGACY=\"R24_FIELD_POLICY_V1\";\n    static final class Table {\n","    private BoardActionStudyR24(){}\n    static final String VERSION=\"R24_FIELD_POLICY_V1\";\n    static final class Table {\n");
        }
        if("BoardParentsR24".equals(name)){
            body=revert369(body,"                check(Arrays.binarySearch(widths(n),w)>=0);\n                boolean steady=\"I13\".equals(id)&&Boolean.TRUE.equals(m.get(\"I13Steady\"));\n                if(steady){\n                    int a=amount(q.get(2),w),b=amount(q.get(4),w);\n                    int x=amount(q.get(3),a),y=amount(q.get(5),b);\n                    check(x>=24&&y>=24&&(long)x*b==(long)y*a);\n                }\n                text.append(\"I10\".equals(id)?\" · 选位与组合变化\":steady?\" · 信号频率持平，复核命中变化\":\" · 信号密度变化\").append(\"，相邻两段各 \").append(w).append(\" 期\");\n                for(int i=0;i<2;i++){\n","                check(Arrays.binarySearch(widths(n),w)>=0);\n                text.append(\"I10\".equals(id)?\" · 选位与组合变化\":\" · 信号密度变化\").append(\"，相邻两段各 \").append(w).append(\" 期\");\n                for(int i=0;i<2;i++){\n");
            body=revert369(body,"            }\n        }\n        if(selector==null&&levelParent!=null){\n            selector=levelParent;\n            entry.put(\"I13\",levelWindow.note(selector));\n            entry.put(\"I13Steady\",true);\n        }\n","            }\n        }\n");
            body=revert369(body,"                }\n                // A stable density need not mean stable accuracy. Preserve\n                // a fully observed native parent for a TRAIN-only audit\n                // when there is no detectable change in exposure.\n                if(blendable(p)&&w.prior.n>=24&&w.recent.n>=24&&(levelWindow==null||\n                        Math.min(w.prior.n,w.recent.n)>Math.min(levelWindow.prior.n,levelWindow.recent.n))){\n                    levelWindow=w;levelParent=p;\n                }\n                double rate=w.prior.rateChange(w.recent);\n","                }\n                double rate=w.prior.rateChange(w.recent);\n");
            body=revert369(body,"        entry.put(\"from\",start);entry.put(\"to\",end);entry.put(\"units\",units);\n        Path anchor=null,changed=null;\n        Window levelWindow=null;PolicySpecR27 levelParent=null;\n        double location=0.,pressure=0.;\n        for(var member:candidates){\n","        entry.put(\"from\",start);entry.put(\"to\",end);entry.put(\"units\",units);\n        Path anchor=null,changed=null;double location=0.,pressure=0.;\n        for(var member:candidates){\n");
        }
        if("BoardTimingR24".equals(name)){
            body=revert369(body,"    boolean accept(boolean ranked,boolean reference){\n        if(filter!=null)return filter.decide(ranked,reference,learned);\n        if(renewal!=null)return renewal.decide(ranked,reference,learned,predicted);\n","    boolean accept(boolean ranked,boolean reference){\n        if(renewal!=null)return renewal.decide(ranked,reference,learned,predicted);\n");
            body=revert369(body,"        r.baseline=Math.min(1.,mass);\n        if(filter!=null){\n            double priority=filter.issue(this,r,t);\n            retain(r,t);return priority;\n        }\n        if(opportunity!=null||renewal!=null){\n","        r.baseline=Math.min(1.,mass);\n        if(opportunity!=null||renewal!=null){\n");
            body=revert369(body,"        if(!d.legacyIdentityR31&&now<=0)return;\n        if(filter!=null)filter.tick();\n        else if(renewal!=null)renewal.tick();\n        else if(opportunity==null)for(Bank b:bank)b.tick();\n","        if(!d.legacyIdentityR31&&now<=0)return;\n        if(renewal!=null)renewal.tick();\n        else if(opportunity==null)for(Bank b:bank)b.tick();\n");
            body=revert369(body,"        check(then<t&&site>=0&&site<K);\n        if(filter!=null){filter.settle(this,q,t);learned++;return;}\n        if(opportunity!=null||renewal!=null){\n","        check(then<t&&site>=0&&site<K);\n        if(opportunity!=null||renewal!=null){\n");
            body=revert369(body,"        renewal=form.kind==BoardRenewalR24.KIND?new BoardRenewalR24():null;\n        filter=form.kind==BoardFilterR24.KIND?new BoardFilterR24():null;\n        learned=0;pending.clear();Arrays.fill(ownership,1./ownership.length);\n","        renewal=form.kind==BoardRenewalR24.KIND?new BoardRenewalR24():null;\n        learned=0;pending.clear();Arrays.fill(ownership,1./ownership.length);\n");
            body=revert369(body,"    BoardRenewalR24 renewal;\n    BoardFilterR24 filter;\n    int learned,last=-1;\n","    BoardRenewalR24 renewal;\n    int learned,last=-1;\n");
            body=revert369(body,"        BoardRenewalR24.Issued renewal;\n        BoardFilterR24.Issued filter;\n        Record(int issued,long at){t=issued;due=at;}\n","        BoardRenewalR24.Issued renewal;\n        Record(int issued,long at){t=issued;due=at;}\n");
            body=revert369(body,"            kind=code[1];a=code[2];b=code[3];\n            check((kind==BoardFilterR24.KIND||kind==BoardRenewalR24.KIND||kind==BoardOpportunityR24.KIND||kind>=0&&kind<LABELS.length)&&a>=0&&a<b&&b<BoardRowsR24.N);\n        }\n        String label(){\n            String name=kind==BoardFilterR24.KIND?BoardFilterR24.LABEL:\n                    kind==BoardRenewalR24.KIND?BoardRenewalR24.LABEL:\n                    kind==BoardOpportunityR24.KIND?BoardOpportunityR24.LABEL:LABELS[kind];\n","            kind=code[1];a=code[2];b=code[3];\n            check((kind==BoardRenewalR24.KIND||kind==BoardOpportunityR24.KIND||kind>=0&&kind<LABELS.length)&&a>=0&&a<b&&b<BoardRowsR24.N);\n        }\n        String label(){\n            String name=kind==BoardRenewalR24.KIND?BoardRenewalR24.LABEL:\n                    kind==BoardOpportunityR24.KIND?BoardOpportunityR24.LABEL:LABELS[kind];\n");
        }
        if("ReplayEvaluatorR27".equals(name)){
            body=revert369(body,"                throw new IllegalArgumentException(\"BOARD_RULE_PANEL\");\n            checkVersion();\n            return input.board;\n","                throw new IllegalArgumentException(\"BOARD_RULE_PANEL\");\n            return input.board;\n");
            body=revert369(body,"                throw new IllegalArgumentException(\"R24_RULE_MISMATCH\");\n            checkVersion();\n            var s=context.split;\n            uses++;\n            var result=runInputR31(rule,input,context.data,context.labels,tau,s.trainFrom,\n                    train?s.trainTo:s.selectTo,train,s.trainTo,train);\n            checkVersion();\n            return result;\n        }\n","                throw new IllegalArgumentException(\"R24_RULE_MISMATCH\");\n            var s=context.split;\n            uses++;\n            return runInputR31(rule,input,context.data,context.labels,tau,s.trainFrom,\n                    train?s.trainTo:s.selectTo,train,s.trainTo,train);\n        }\n");
            body=revert369(body,"        private int uses;\n        private final long publication;\n        RulePassR24(EvalContextR27 context,PolicySpecR27 parent,double tau,boolean train){\n            // Only the ten-position training path has a single archived\n            // publication for both rule decisions. A single-position model\n            // or an unverified score table is still not a rule input.\n            boolean board=train&&tau==1.&&parent.ast.modelPositions==1023&&BoardProgramR24.root(parent)\n                    &&BoardProgramR24.contract(parent)&&BoardNeuralR24.member(parent.ast);\n            if(context.labels!=context.data.draws||!Double.isFinite(tau)||tau<=0||\n                    parent.ast.modelPositions!=0&&!board||SetIntersectionPolicyR30.exact(parent))\n                throw new IllegalArgumentException(\"R24_RULE_INPUT\");\n            this.context=context;this.parent=parent;this.tau=tau;this.train=train;\n            publication=context.cache.modelSourceVersion();\n            input=context.borrowScoresR24(parent,train?context.split.trainTo:context.split.selectTo);\n            if(board&&(input.board==null||changed())){\n                input.close();\n                throw new ModelSurfaceProviderR30.Blocked(\"BOARD_RULE_PUBLICATION_CHANGED\");\n            }\n        }\n        private boolean changed(){\n            return parent.ast.modelPositions!=0&&publication!=context.cache.modelSourceVersion();\n        }\n        private void checkVersion(){\n            if(changed())throw new ModelSurfaceProviderR30.Blocked(\"BOARD_RULE_PUBLICATION_CHANGED\");\n        }\n","        private int uses;\n        RulePassR24(EvalContextR27 context,PolicySpecR27 parent,double tau,boolean train){\n            if(context.labels!=context.data.draws||!Double.isFinite(tau)||tau<=0||\n                    parent.ast.modelPositions!=0||SetIntersectionPolicyR30.exact(parent))\n                throw new IllegalArgumentException(\"R24_RULE_INPUT\");\n            this.context=context;this.parent=parent;this.tau=tau;this.train=train;\n            input=context.borrowScoresR24(parent,train?context.split.trainTo:context.split.selectTo);\n        }\n");
        }
        if("RuleProgramR24".equals(name)){
            body=revert369(body,"    int setCost(){\n        if(joint!=null&&joint.kind==BoardFilterR24.KIND)return BoardFilterR24.COST;\n        if(joint!=null&&joint.kind==BoardRenewalR24.KIND)return BoardRenewalR24.COST;\n","    int setCost(){\n        if(joint!=null&&joint.kind==BoardRenewalR24.KIND)return BoardRenewalR24.COST;\n");
        }
        return body.getBytes(UTF_8);
    }
    @Test public void jointArchiveGeneration399IsPinned() throws Exception {
        Path root=R27TestSupport.root().toPath().resolve(ROOT+"strategyv2");
        String[][] reviewed={
                {"ActionDriftLedgerR24","991d95376831a932f02eba5873e54a9357d98f4555025d66e1f9a91bfc7d2e2b"},
                {"BirthGateR27","458550a859c2c72f63f2ff1abf13aaa615b7ee256ccbf65822b4a2aec7195584"},
                {"BoardActionNoteR24","aa9eaac0239750c92f8546101b328c7392ad9de5a6d0dae02c97e81139e5efdd"},
                {"BoardActionStudyR24","cdb01aaeba91dd6640ff467d1669c377b7c1e36fad6db7c7177ab88604113237"},
                {"BoardDeclineR24","a314168bc8afe55f2b5f37416d39017fb19bb09a70872efa0111a4ef37216cd6"},
                {"BoardDriftR24","c60b908d231fa922eed15b8d8b9a985692a96c75e36c4935234889d79b233daa"},
                {"BoardFilterR24","543d7a90888c1aa842d45caf12f962fc68363b2169ba0c83d7d24981a206891f"},
                {"BoardParentsR24","298358319001e0cd272e193c00f5724f415004ad07e6adfbe3689820cbbbd7b8"},
                {"BoardTimingR24","5eaf3575569064eaed18a2e924012d8e1b641f9fe685ff703feb10dcfb9b9f3b"},
                {"ReplayEvaluatorR27","b37233f3fc55baecf12ed20f702b994989d1bcacfb35b5f449751d27766f4bde"},
                {"RuleProgramR24","d2292affdfe2305d4db593de7070bfed000323adb727bbe0bd74c2bfab91df20"}
        };
        for(String[] x:reviewed){
            byte[] source=ReviewedDelta35Test.from414("strategyv2/"+x[0],Files.readAllBytes(root.resolve(x[0]+".java")));
            source=before414(x[0],source);
            source=before413(x[0],source);
            source=before412(x[0],source);
            source=before411(x[0],source);
            source=before410(x[0],source);
            source=before409(x[0],source);
            source=before408(x[0],source);
            source=before407(x[0],source);
            source=before406(x[0],source);
            source=before405(x[0],source);
            source=before404(x[0],source);
            source=before403(x[0],source);
            source=before402(x[0],source);
            source=before401(x[0],source);
            source=before400(x[0],source);
            assertEquals(x[0],x[1],StatsR27.sha256(source));
            source[source.length/2]^=1;
            assertNotEquals(x[1],StatsR27.sha256(source));
        }
    }

    private static byte[] before400(String name,byte[] src){
        String body=new String(src,UTF_8);
        if("AtomNetPublicationR31".equals(name)){
            body=revert369(body,"        public void verifyPrepared(SQLiteDatabase ro){requireReady(ro);if(!stateHash.equals(StatsR27.sha256(CheckpointArtifactsR26.resolveSerializedR31(ro,stateRef))))throw new IllegalStateException(\"R31_ATOM_STAGED_STATE_CHECKSUM\");if(model!=null&&!model.weightsHash.equals(StatsR27.sha256(CheckpointArtifactsR26.resolveSerializedR31(ro,modelRef))))throw new IllegalStateException(\"R31_ATOM_STAGED_MODEL_CHECKSUM\");if(datasetRef!=null&&!datasetPayloadHash.equals(StatsR27.sha256(CheckpointArtifactsR26.resolveSerializedR31(ro,datasetRef))))throw new IllegalStateException(\"R31_ATOM_STAGED_DATASET_CHECKSUM\");StringBuilder hashes=new StringBuilder(VERSION);int count=0;try(Cursor c=ro.rawQuery(\"SELECT sample_index,issue,position,features,hit,number_class,payload_hash FROM r31_atomnet_sample_stage WHERE publication_id=? ORDER BY sample_index\",new String[]{id})){while(c.moveToNext()){String actual=sampleHash(new Object[]{datasetHash,c.getInt(0),c.getString(1),c.getInt(2),c.getBlob(3),c.getInt(4),c.getInt(5)});if(count>=samples.size()||c.getInt(0)!=first+count||!samples.get(count).hash.equals(actual)||!actual.equals(c.getString(6)))throw new IllegalStateException(\"R31_ATOM_SAMPLE_STAGING_MISMATCH\");hashes.append('|').append(actual);count++;}}if(count!=samples.size()||!sampleDigest.equals(StatsR27.sha256(hashes.toString())))throw new Dependency(\"SAMPLE_STAGING_INCOMPLETE\");}\n        // A pre-training step publishes one new optimizer checkpoint. It\n        // has no sample rows, model, online label, or input dataset to\n        // stage. Its manifest and parent comparison can therefore share\n        // one writer transaction. All files are still durable and read\n        // back outside the writer; no gradient or epoch is coalesced.\n        boolean trainingOnly(AtomNetSessionR30 state){\n            return state.denseR24()&&state.cachePeriod==state.cacheEndR24()&&state.completeIssue.isEmpty()\n                    &&state.partialIssue.isEmpty()&&state.trainer.onlineSteps==0&&TrainingSamplesR24.preparing(state.phase)\n                    &&!previousStateHash.isEmpty()&&samples.isEmpty()&&model==null&&datasetRef==null;\n        }\n        private int checkManifest(SQLiteDatabase db){\n            try(Cursor manifest=db.rawQuery(\"SELECT state_hash,sample_digest,sample_count,state_ref,model_hash,weights_ref,model_available_at,through_ordinal,materialized_samples,previous_state_hash,dataset_hash,dataset_ref,dataset_payload_hash,owner,operator_version,first_sample,sample_bytes,created_at FROM r31_atomnet_publication WHERE publication_id=?\",new String[]{id})){if(!manifest.moveToFirst()||!stateHash.equals(manifest.getString(0))||!sampleDigest.equals(manifest.getString(1))||samples.size()!=manifest.getInt(2)||!Arrays.equals(stateRef,manifest.getBlob(3))||!Objects.equals(model==null?null:model.modelHash,manifest.getString(4))||!Arrays.equals(modelRef,manifest.getBlob(5))||model!=null&&model.availableAt!=manifest.getLong(6)||through!=manifest.getLong(7)||materialized!=manifest.getLong(8)||!previousStateHash.equals(manifest.getString(9))||!datasetHash.equals(manifest.getString(10))||!Arrays.equals(datasetRef,manifest.getBlob(11))||!Objects.equals(datasetPayloadHash,manifest.getString(12))\n                    ||!AtomNetSessionR30.OWNER.equals(manifest.getString(13))||!VERSION.equals(manifest.getString(14))\n                    ||first!=manifest.getLong(15)||sampleBytes!=manifest.getLong(16)||now!=manifest.getLong(17))return -1;}\n            try(Cursor count=db.rawQuery(\"SELECT count(*) FROM r31_atomnet_sample_stage WHERE publication_id=?\",new String[]{id})){\n                if(!count.moveToFirst()||count.getInt(0)!=samples.size())return -1;\n            }\n            return 0;\n        }\n        public ResearchWriteQueueR27.Batch publicationBatch(ResearchWriteQueueR27.Batch control,AtomNetSessionR30 state){\n            return publicationBatch(control,state,false);\n        }\n        ResearchWriteQueueR27.Batch publicationBatch(ResearchWriteQueueR27.Batch control,AtomNetSessionR30 state,boolean inline){\n            if(closed)throw new IllegalStateException(\"R31_ATOM_PREPARED_CLOSED\");\n            if(inline){\n                if(!trainingOnly(state))throw new IllegalArgumentException(\"R24_ATOM_INLINE_SCOPE\");\n                var staged=stagingBatches();\n                if(staged.size()!=1)throw new IllegalStateException(\"R24_ATOM_INLINE_STAGE\");\n                TrainingSamplesR24.join(control,staged.get(0),id,stateHash,this::checkManifest);\n            }\n            control.guardBefore(db->{\n                requireReady(db);\n                String current=currentStateHash(db);\n                if(!previousStateHash.equals(current)&&!stateHash.equals(current))return -1;\n                return inline?0:checkManifest(db);\n            });\n            if(state.denseR24())AtomInputStoreR24.guard(control,state);\n","        public void verifyPrepared(SQLiteDatabase ro){requireReady(ro);if(!stateHash.equals(StatsR27.sha256(CheckpointArtifactsR26.resolveSerializedR31(ro,stateRef))))throw new IllegalStateException(\"R31_ATOM_STAGED_STATE_CHECKSUM\");if(model!=null&&!model.weightsHash.equals(StatsR27.sha256(CheckpointArtifactsR26.resolveSerializedR31(ro,modelRef))))throw new IllegalStateException(\"R31_ATOM_STAGED_MODEL_CHECKSUM\");if(datasetRef!=null&&!datasetPayloadHash.equals(StatsR27.sha256(CheckpointArtifactsR26.resolveSerializedR31(ro,datasetRef))))throw new IllegalStateException(\"R31_ATOM_STAGED_DATASET_CHECKSUM\");StringBuilder hashes=new StringBuilder(VERSION);int count=0;try(Cursor c=ro.rawQuery(\"SELECT sample_index,issue,position,features,hit,number_class,payload_hash FROM r31_atomnet_sample_stage WHERE publication_id=? ORDER BY sample_index\",new String[]{id})){while(c.moveToNext()){String actual=sampleHash(new Object[]{datasetHash,c.getInt(0),c.getString(1),c.getInt(2),c.getBlob(3),c.getInt(4),c.getInt(5)});if(count>=samples.size()||c.getInt(0)!=first+count||!samples.get(count).hash.equals(actual)||!actual.equals(c.getString(6)))throw new IllegalStateException(\"R31_ATOM_SAMPLE_STAGING_MISMATCH\");hashes.append('|').append(actual);count++;}}if(count!=samples.size()||!sampleDigest.equals(StatsR27.sha256(hashes.toString())))throw new Dependency(\"SAMPLE_STAGING_INCOMPLETE\");}\n        public ResearchWriteQueueR27.Batch publicationBatch(ResearchWriteQueueR27.Batch control,AtomNetSessionR30 state){\n            if(closed)throw new IllegalStateException(\"R31_ATOM_PREPARED_CLOSED\");control.guardBefore(db->{requireReady(db);String current=currentStateHash(db);if(!previousStateHash.equals(current)&&!stateHash.equals(current))return -1;\n                try(Cursor manifest=db.rawQuery(\"SELECT state_hash,sample_digest,sample_count,state_ref,model_hash,weights_ref,model_available_at,through_ordinal,materialized_samples,previous_state_hash,dataset_hash,dataset_ref,dataset_payload_hash FROM r31_atomnet_publication WHERE publication_id=?\",new String[]{id})){if(!manifest.moveToFirst()||!stateHash.equals(manifest.getString(0))||!sampleDigest.equals(manifest.getString(1))||samples.size()!=manifest.getInt(2)||!Arrays.equals(stateRef,manifest.getBlob(3))||!Objects.equals(model==null?null:model.modelHash,manifest.getString(4))||!Arrays.equals(modelRef,manifest.getBlob(5))||model!=null&&model.availableAt!=manifest.getLong(6)||through!=manifest.getLong(7)||materialized!=manifest.getLong(8)||!previousStateHash.equals(manifest.getString(9))||!datasetHash.equals(manifest.getString(10))||!Arrays.equals(datasetRef,manifest.getBlob(11))||!Objects.equals(datasetPayloadHash,manifest.getString(12)))return -1;}\n                try(Cursor count=db.rawQuery(\"SELECT count(*) FROM r31_atomnet_sample_stage WHERE publication_id=?\",new String[]{id})){if(!count.moveToFirst()||count.getInt(0)!=samples.size())return -1;}return 0;});\n            if(state.denseR24())AtomInputStoreR24.guard(control,state);\n");
            body=revert369(body,"    }\n    public static String[][] schemaObjectsR31(){List<String[]> objects=new ArrayList<>(Arrays.asList(new String[][]{{\"table\",FutureModelRegistrationR34.TABLE},{\"trigger\",FutureModelRegistrationR34.TRIGGER},{\"table\",\"r34_atomnet_optimizer_step\"},{\"table\",\"r34_atomnet_unavailable_label\"},{\"table\",\"r33_atomnet_progress_head\"},{\"table\",\"r31_atomnet_publication\"},{\"table\",\"r31_atomnet_sample_stage\"},{\"index\",TrainingSamplesR24.INDEX},{\"index\",\"r31_atomnet_publication_samples\"},{\"index\",\"r32_atomnet_active_material\"},{\"index\",\"r32_atomnet_pending_parent\"},{\"index\",\"r32_atomnet_complete_recovery\"},{\"trigger\",\"r31_atomnet_stage_no_update\"},{\"trigger\",\"r31_atomnet_stage_published_no_delete\"}}));Collections.addAll(objects,AtomNetSampleArchiveR324.schemaObjects());return objects.toArray(new String[0][]);}\n    public static void requireReady(SQLiteDatabase db){DatabaseCoordinator.requireSchemaObjectsR31(db,\"R31_ATOMNET_PUBLICATION\",TABLES,new String[][]{{\"trigger\",FutureModelRegistrationR34.TRIGGER},{\"index\",TrainingSamplesR24.INDEX},{\"index\",\"r31_atomnet_publication_samples\"},{\"index\",\"r32_atomnet_active_material\"},{\"index\",\"r32_atomnet_pending_parent\"},{\"index\",\"r32_atomnet_complete_recovery\"},{\"trigger\",\"r31_atomnet_stage_no_update\"},{\"trigger\",\"r31_atomnet_stage_published_no_delete\"}});AtomNetSampleArchiveR324.requireReady(db);}\n    static void requireConsumerSchemaR342(SQLiteDatabase db) {\n","    }\n    public static String[][] schemaObjectsR31(){List<String[]> objects=new ArrayList<>(Arrays.asList(new String[][]{{\"table\",FutureModelRegistrationR34.TABLE},{\"trigger\",FutureModelRegistrationR34.TRIGGER},{\"table\",\"r34_atomnet_optimizer_step\"},{\"table\",\"r34_atomnet_unavailable_label\"},{\"table\",\"r33_atomnet_progress_head\"},{\"table\",\"r31_atomnet_publication\"},{\"table\",\"r31_atomnet_sample_stage\"},{\"index\",\"r31_atomnet_publication_samples\"},{\"index\",\"r32_atomnet_active_material\"},{\"index\",\"r32_atomnet_pending_parent\"},{\"index\",\"r32_atomnet_complete_recovery\"},{\"trigger\",\"r31_atomnet_stage_no_update\"},{\"trigger\",\"r31_atomnet_stage_published_no_delete\"}}));Collections.addAll(objects,AtomNetSampleArchiveR324.schemaObjects());return objects.toArray(new String[0][]);}\n    public static void requireReady(SQLiteDatabase db){DatabaseCoordinator.requireSchemaObjectsR31(db,\"R31_ATOMNET_PUBLICATION\",TABLES,new String[][]{{\"trigger\",FutureModelRegistrationR34.TRIGGER},{\"index\",\"r31_atomnet_publication_samples\"},{\"index\",\"r32_atomnet_active_material\"},{\"index\",\"r32_atomnet_pending_parent\"},{\"index\",\"r32_atomnet_complete_recovery\"},{\"trigger\",\"r31_atomnet_stage_no_update\"},{\"trigger\",\"r31_atomnet_stage_published_no_delete\"}});AtomNetSampleArchiveR324.requireReady(db);}\n    static void requireConsumerSchemaR342(SQLiteDatabase db) {\n");
            body=revert369(body,"        \"CREATE TABLE IF NOT EXISTS r31_atomnet_sample_stage(publication_id TEXT NOT NULL,sample_index INTEGER NOT NULL,issue TEXT NOT NULL,position INTEGER NOT NULL,features BLOB NOT NULL,hit INTEGER NOT NULL,number_class INTEGER NOT NULL,payload_hash TEXT NOT NULL,PRIMARY KEY(publication_id,sample_index))\",\n        TrainingSamplesR24.DDL,\n        \"CREATE INDEX IF NOT EXISTS r31_atomnet_publication_samples ON r31_atomnet_publication(dataset_hash,status,first_sample)\",\n","        \"CREATE TABLE IF NOT EXISTS r31_atomnet_sample_stage(publication_id TEXT NOT NULL,sample_index INTEGER NOT NULL,issue TEXT NOT NULL,position INTEGER NOT NULL,features BLOB NOT NULL,hit INTEGER NOT NULL,number_class INTEGER NOT NULL,payload_hash TEXT NOT NULL,PRIMARY KEY(publication_id,sample_index))\",\n        \"CREATE INDEX IF NOT EXISTS r31_atomnet_publication_samples ON r31_atomnet_publication(dataset_hash,status,first_sample)\",\n");
            body=revert369(body,"    public static final String VERSION=\"R32_ATOMNET_COMPLETE_PUBLICATION_2\";\n    public static final int REVISION=8,MAX_SAMPLES=120,MAX_STAGE_ROWS=32;\n    public static final long MAX_STAGE_BINDS=65536,MAX_RESERVED_SAMPLE_BYTES=128L<<20;\n","    public static final String VERSION=\"R32_ATOMNET_COMPLETE_PUBLICATION_2\";\n    public static final int REVISION=7,MAX_SAMPLES=120,MAX_STAGE_ROWS=32;\n    public static final long MAX_STAGE_BINDS=65536,MAX_RESERVED_SAMPLE_BYTES=128L<<20;\n");
        }
        if("AtomNetRuntimeR30".equals(name)){
            body=revert369(body,"        try(AtomNetPublicationR31.Prepared publication=AtomNetPublicationR31.prepare(w.store(),w.ro,b,next,System.currentTimeMillis(),expectedCheckpointR31)){\n            boolean inline=publication.trainingOnly(next);\n            if(!inline)stage(w,publication);\n            publication.verifyPrepared(w.ro);\n            ModelReplayStudyR30R1.recordReplayDecision(b,next,replayDecision,publication.stateHash);\n            appendOptimizer(b,next,publication,expectedCheckpointR31,trainingSource,onlineWindow,now);\n            try{RuntimeR27.submit(w,\"ATOMNET_R30_SLICE\",publication.publicationBatch(b,next,inline),false,publication.id);}catch(IllegalStateException changed){if(QualificationInboxR29.precondition(changed))return ResearchPoolR27.Outcome.idle(\"DEPENDENCY(NEURAL_SOURCE_CHANGED_PREPARED_RETRY)\",saved.trainer.onlineSteps,-1);throw changed;}\n            rt.publishAtomStateR31(next,publication.model);\n","        try(AtomNetPublicationR31.Prepared publication=AtomNetPublicationR31.prepare(w.store(),w.ro,b,next,System.currentTimeMillis(),expectedCheckpointR31)){\n            stage(w,publication);publication.verifyPrepared(w.ro);ModelReplayStudyR30R1.recordReplayDecision(b,next,replayDecision,publication.stateHash);\n            appendOptimizer(b,next,publication,expectedCheckpointR31,trainingSource,onlineWindow,now);\n            try{RuntimeR27.submit(w,\"ATOMNET_R30_SLICE\",publication.publicationBatch(b,next),false,publication.id);}catch(IllegalStateException changed){if(QualificationInboxR29.precondition(changed))return ResearchPoolR27.Outcome.idle(\"DEPENDENCY(NEURAL_SOURCE_CHANGED_PREPARED_RETRY)\",saved.trainer.onlineSteps,-1);throw changed;}\n            rt.publishAtomStateR31(next,publication.model);\n");
        }
        return body.getBytes(UTF_8);
    }
    @Test public void jointArchiveGeneration400IsPinned() throws Exception {
        Path root=R27TestSupport.root().toPath().resolve(ROOT+"strategyv2");
        String[][] reviewed={
                {"AtomNetPublicationR31","00447cda3db3dc0fee4710801fe7db07855950142019c12e5a5dc6e643837c4f"},
                {"AtomNetRuntimeR30","59ae00c324b842c9b75a68b61aaf170e5ab79c61804f17ef2f98c30add1a7f0d"},
                {"AtomNetSampleArchiveR324","ef3d1ee81d72ccb441753b904bb54f2ae79dea981c06371cd0492757d28193e4"},
                {"AtomNetStoreR30","2c9f2fb95cc92dd50cf2abb0fc58326e6b25a959ddeb592ef84554828a7ac283"},
                {"TrainingSamplesR24","748e5c4407af45eaf28292cb1e2e9c968065e223abe1748cdfe752eeca9c5530"}
        };
        for(String[] x:reviewed){
            byte[] source=ReviewedDelta35Test.from414("strategyv2/"+x[0],Files.readAllBytes(root.resolve(x[0]+".java")));
            source=before414(x[0],source);
            source=before413(x[0],source);
            source=before412(x[0],source);
            source=before411(x[0],source);
            source=before410(x[0],source);
            source=before409(x[0],source);
            source=before408(x[0],source);
            source=before407(x[0],source);
            source=before406(x[0],source);
            source=before405(x[0],source);
            source=before404(x[0],source);
            source=before403(x[0],source);
            source=before402(x[0],source);
            source=before401(x[0],source);
            assertEquals(x[0],x[1],StatsR27.sha256(source));
            source[source.length/2]^=1;
            assertNotEquals(x[1],StatsR27.sha256(source));
        }
    }

    private static byte[] before401(String name,byte[] src){
        String body=new String(src,UTF_8);
        if("BoardAdaptiveR24".equals(name)){
            body=revert369(body,"    void inputs(Ticket q,double[] x){\n        if(geometry!=null){geometry.inputs(law,q,x);return;}\n        for(int i=0;i<K;i++){\n","    void inputs(Ticket q,double[] x){\n        for(int i=0;i<K;i++){\n");
            body=revert369(body,"    int last=-1;\n    final BoardGeometryR24 geometry;\n    BoardAdaptiveR24(String op){\n        source(op);law=op;\n        geometry=BoardGeometryR24.supports(law)?new BoardGeometryR24():null;\n    }\n\n","    int last=-1;\n    BoardAdaptiveR24(String op){source(op);law=op;}\n\n");
            body=revert369(body,"    static String detail(String law){\n        if(BoardGeometryR24.supports(law))return BoardGeometryR24.describe(law);\n        if(LOCAL.equals(law))return \"把短、中、长和超长期分配差分别投影到位置与路径端点，学习局部反向或同向响应。\";\n","    static String detail(String law){\n        if(LOCAL.equals(law))return \"把短、中、长和超长期分配差分别投影到位置与路径端点，学习局部反向或同向响应。\";\n");
            body=revert369(body,"    static String name(String law){\n        if(BoardGeometryR24.supports(law))return BoardGeometryR24.title(law);\n        if(LOCAL.equals(law))return \"位置与路径的分层校准\";\n","    static String name(String law){\n        if(LOCAL.equals(law))return \"位置与路径的分层校准\";\n");
            body=revert369(body,"            CHOSEN=LONG+CELL,PAYLOAD=CHOSEN+K;\n    static boolean supports(String law){return BoardGeometryR24.supports(law)||LOCAL.equals(law)||ORBIT.equals(law)||GRAPH.equals(law);}\n    static String source(String law){\n        if(BoardGeometryR24.supports(law))return BoardGeometryR24.source(law);\n        if(LOCAL.equals(law))return \"I01\";\n","            CHOSEN=LONG+CELL,PAYLOAD=CHOSEN+K;\n    static boolean supports(String law){return LOCAL.equals(law)||ORBIT.equals(law)||GRAPH.equals(law);}\n    static String source(String law){\n        if(LOCAL.equals(law))return \"I01\";\n");
        }
        if("BoardFieldR24".equals(name)){
            body=revert369(body,"            if(BoardAssignmentR24.covers(n))base+=8L*(end+2);\n            if(BoardGeometryR24.supports(BoardPreferenceR24.base(n)))base+=BoardGeometryR24.HEAP;\n            base+=PermutationCreditR24.arms(n)*PermutationCreditR24.HEAP;\n","            if(BoardAssignmentR24.covers(n))base+=8L*(end+2);\n            base+=PermutationCreditR24.arms(n)*PermutationCreditR24.HEAP;\n");
        }
        if("BoardGrowthR24".equals(name)){
            body=revert369(body,"                int w=other==null?x:other.ast.ints[0];\n                if(parent==null&&(pair!=null||BoardGeometryR24.supports(law)||BoardSequenceR24.supports(law)||BoardAdaptiveR24.ORBIT.equals(law)||BoardProcessR24.supports(law)||BoardAssignmentR24.kind(law))){\n                    // Include a composed path induced from two distinct\n","                int w=other==null?x:other.ast.ints[0];\n                if(parent==null&&(pair!=null||BoardSequenceR24.supports(law)||BoardAdaptiveR24.ORBIT.equals(law)||BoardProcessR24.supports(law)||BoardAssignmentR24.kind(law))){\n                    // Include a composed path induced from two distinct\n");
            body=revert369(body,"        var claim=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,\n                (512L<<10)+40L*n+(BoardGeometryR24.supports(law)?BoardGeometryR24.HEAP:0)+BoardFieldR24.bytes(c.data,end,BoardMotifR24.OP.equals(law),\n                    BoardCohortR24.OP.equals(law),BoardInnovationR24.OP.equals(law)),()->Thread.currentThread().isInterrupted());\n","        var claim=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,\n                (512L<<10)+40L*n+BoardFieldR24.bytes(c.data,end,BoardMotifR24.OP.equals(law),\n                    BoardCohortR24.OP.equals(law),BoardInnovationR24.OP.equals(law)),()->Thread.currentThread().isInterrupted());\n");
        }
        if("BoardProgramR24".equals(name)){
            body=revert369(body,"        if(BoardMotifR24.OP.equals(n.op))return a!=0&&b!=0&&a!=b;\n        if(BoardGeometryR24.supports(n.op)||BoardSequenceR24.supports(n.op)||BoardAdaptiveR24.ORBIT.equals(n.op)||BoardProcessR24.supports(n.op)||BoardOrderR24.OP.equals(n.op)||BoardContrastR24.OP.equals(n.op))return a!=b;\n        if(POOL.equals(n.op))return a!=0&&a!=b;\n","        if(BoardMotifR24.OP.equals(n.op))return a!=0&&b!=0&&a!=b;\n        if(BoardSequenceR24.supports(n.op)||BoardAdaptiveR24.ORBIT.equals(n.op)||BoardProcessR24.supports(n.op)||BoardOrderR24.OP.equals(n.op)||BoardContrastR24.OP.equals(n.op))return a!=b;\n        if(POOL.equals(n.op))return a!=0&&a!=b;\n");
            body=revert369(body,"            BoardAdaptiveR24.LOCAL,BoardAdaptiveR24.ORBIT,BoardAdaptiveR24.GRAPH,\n            BoardProcessR24.PRODUCT,BoardProcessR24.BRANCH,BoardOrderR24.OP,\n            BoardGeometryR24.ODDS,BoardGeometryR24.ORDER,BoardGeometryR24.PASSAGE,\n            BoardGeometryR24.REGRET,BoardGeometryR24.MODE,BoardGeometryR24.COMMON};\n    static String family(String op){\n","            BoardAdaptiveR24.LOCAL,BoardAdaptiveR24.ORBIT,BoardAdaptiveR24.GRAPH,\n            BoardProcessR24.PRODUCT,BoardProcessR24.BRANCH,BoardOrderR24.OP};\n    static String family(String op){\n");
        }
        if("IdeaFamilyR27".equals(name)){
            body=revert369(body,"        PolicySpecR27.Meta m = spec.meta;\n        String idea=this instanceof StructureGeneratorRegistryR30.Generator&&BoardProgramR24.root(spec)\n                ?BoardGeometryR24.describe(BoardPreferenceR24.base(spec.ast)):coreIdea();\n        return spec.withMeta(new PolicySpecR27.Meta(m.idea, m.operator, m.parents, m.generation, m.seed, m.reason + \"；\" + id() + \"：\" + idea));\n    }\n","        PolicySpecR27.Meta m = spec.meta;\n        return spec.withMeta(new PolicySpecR27.Meta(m.idea, m.operator, m.parents, m.generation, m.seed, m.reason + \"；\" + id() + \"：\" + coreIdea()));\n    }\n");
            body=revert369(body,"                ||this instanceof IdeaI08NeuralRepresentationR27||this instanceof IdeaI09SymbolicFormulaR27\n                ||this instanceof IdeaI12LegacyAssetR27||this instanceof StructureGeneratorRegistryR30.Generator))return null;\n        // Register the correct clock at birth only. An existing parent,\n","                ||this instanceof IdeaI08NeuralRepresentationR27||this instanceof IdeaI09SymbolicFormulaR27\n                ||this instanceof IdeaI12LegacyAssetR27))return null;\n        // Register the correct clock at birth only. An existing parent,\n");
        }
        if("PolicyAstR27".equals(name)){
            body=revert369(body,"            case BoardAdaptiveR24.LOCAL:case BoardAdaptiveR24.ORBIT:case BoardAdaptiveR24.GRAPH:\n            case BoardGeometryR24.ODDS:case BoardGeometryR24.ORDER:case BoardGeometryR24.PASSAGE:\n            case BoardGeometryR24.REGRET:case BoardGeometryR24.MODE:case BoardGeometryR24.COMMON:\n            case BoardSequenceR24.LINK:case BoardSequenceR24.PATH:case BoardSequenceR24.SWITCH:\n","            case BoardAdaptiveR24.LOCAL:case BoardAdaptiveR24.ORBIT:case BoardAdaptiveR24.GRAPH:\n            case BoardSequenceR24.LINK:case BoardSequenceR24.PATH:case BoardSequenceR24.SWITCH:\n");
        }
        return body.getBytes(UTF_8);
    }
    @Test public void jointArchiveGeneration401IsPinned() throws Exception {
        Path root=R27TestSupport.root().toPath().resolve(ROOT+"strategyv2");
        String[][] reviewed={
                {"BoardAdaptiveR24","b980c03f7f543203a5e6bbea4f5afb5eac66d661ad1e4240e2feed0e3d1f7245"},
                {"BoardFieldR24","d76890cd08af101d03de509d11720e48063b5850516bd07208b80122cbb084ae"},
                {"BoardGeometryR24","09fc22b2abaf7e714aebf578adc7fef372a69ad6b807288a9c0ed5760f38c6f1"},
                {"BoardGrowthR24","62a98db87f27020e8dc252c055e8abb0e92abe17081f76c6321a63afb1ec2f60"},
                {"BoardProgramR24","99323bb7d2eb280759f2328965697f57834187157327a3e757e2aebedc9db795"},
                {"IdeaFamilyR27","e763d2bd651a0d8698ff4546a5fb6ca7f212b2793f49ad54ad69639f9c295ba4"},
                {"PolicyAstR27","691db1ae63e7ff9112eac66a72e26b260b79d71a4140328f4c5f3421d27f036f"},
                {"StructureGeneratorRegistryR30","d812d0969ff5e6e53e6f9081ab1833630fdb0f313bd91b23f039d8b75923aa70"}
        };
        for(String[] x:reviewed){
            byte[] source=ReviewedDelta35Test.from414("strategyv2/"+x[0],Files.readAllBytes(root.resolve(x[0]+".java")));
            source=before414(x[0],source);
            source=before413(x[0],source);
            source=before412(x[0],source);
            source=before411(x[0],source);
            source=before410(x[0],source);
            source=before409(x[0],source);
            source=before408(x[0],source);
            source=before407(x[0],source);
            source=before406(x[0],source);
            source=before405(x[0],source);
            source=before404(x[0],source);
            source=before403(x[0],source);
            source=before402(x[0],source);
            assertEquals(x[0],x[1],StatsR27.sha256(source));
            source[source.length/2]^=1;
            assertNotEquals(x[1],StatsR27.sha256(source));
        }
    }

    private static byte[] before402(String name,byte[] src){
        String body=new String(src,UTF_8);
        if("BoardAdaptiveR24".equals(name)){
            body=revert369(body,"        last=arrival;\n        fast.update(q,y,arrival);slow.update(q,y,arrival);updates++;\n    }\n","        last=arrival;\n        fast.update(q,y,arrival);slow.update(q,y,arrival);\n    }\n");
            body=revert369(body,"    final double[] odds=new double[K];\n    int last=-1,updates;\n    final BoardGeometryR24 geometry;\n","    final double[] odds=new double[K];\n    int last=-1;\n    final BoardGeometryR24 geometry;\n");
        }
        if("BoardGeometryR24".equals(name)){
            body=revert369(body,"            }else switch(law){\n                case BoardTriplesR24.OP:BoardTriplesR24.shared(this,h);break;\n                case ODDS:rectangles(a,b);break;\n","            }else switch(law){\n                case ODDS:rectangles(a,b);break;\n");
            body=revert369(body,"        switch(op){\n            case BoardTriplesR24.OP:return BoardTriplesR24.IDEA;\n            case ODDS:return \"比较每对位置与每对号码的两种配法，学习相邻时间尺度的配对优势变化。\";\n","        switch(op){\n            case ODDS:return \"比较每对位置与每对号码的两种配法，学习相邻时间尺度的配对优势变化。\";\n");
            body=revert369(body,"        switch(op){\n            case BoardTriplesR24.OP:return BoardTriplesR24.NAME;\n            case ODDS:return \"矩形配对赔率变化\";\n","        switch(op){\n            case ODDS:return \"矩形配对赔率变化\";\n");
            body=revert369(body,"        switch(op){\n            case BoardTriplesR24.OP:return \"I14\";\n            case ODDS:return \"I15\";\n","        switch(op){\n            case ODDS:return \"I15\";\n");
            body=revert369(body,"    static boolean supports(String op){\n        return BoardTriplesR24.OP.equals(op)||ODDS.equals(op)||ORDER.equals(op)||PASSAGE.equals(op)||REGRET.equals(op)||MODE.equals(op)||COMMON.equals(op);\n    }\n","    static boolean supports(String op){\n        return ODDS.equals(op)||ORDER.equals(op)||PASSAGE.equals(op)||REGRET.equals(op)||MODE.equals(op)||COMMON.equals(op);\n    }\n");
            body=revert369(body,"        switch(family){\n            case \"I14\":return BoardTriplesR24.OP;\n            case \"I15\":return ODDS;\n","        switch(family){\n            case \"I15\":return ODDS;\n");
            body=revert369(body,"/**\n * Structural alternatives to the position-bound generators. The two\n * learned transport words give the axes a common address space. The four\n","/**\n * Structural alternatives to the six position-bound generators. The two\n * learned transport words give the axes a common address space. The four\n");
        }
        if("BoardParentsR24".equals(name)){
            body=revert369(body,"    PolicySpecR27 repair,selector,left,right;\n    // Extra or unmatched parent seats. A deferral has no prediction, no\n    // synthetic parent and no monetary outcome. Keep it in the same sealed\n    // discovery record as the fit and select counts, including after resume.\n    static final String WAIT=\"jointParentWaitR24\";\n    static final String[] CODES={\"REPAIR_PARENT\",\"REPAIR_STUDY\",\"PAIR_PARENT\",\"PAIR_STUDY\",\"RULE_PARENT\",\"RULE_STUDY\",\"RULE_USED\"};\n    static final String[] WHY={\"缺少可修复的上代十位公式\",\"修复比较未产生可执行子代\",\n            \"缺少两个不同来源的十位父公式\",\"融合比较未产生可执行子代\",\n            \"缺少可评估出手时机的上代十位公式\",\"时机比较未产生可执行规则\",\"本轮已评估出手时机\"};\n    static boolean parent(BoardGrowthR24 growth,PolicySpecR27 p){\n        return root(p)&&contract(p)&&!PolicyContractR30.controlOnly(p)&&p.meta!=null&&p.meta.generation<growth.generation;\n    }\n    static PolicySpecR27 defer(BoardGrowthR24 growth,String code){\n        var stats=growth.stats;\n        var wait=new LinkedHashMap<String,Object>();\n        if(stats.containsKey(WAIT))wait.putAll(row(stats.get(WAIT)));\n        long count=wait.containsKey(code)?((Number)wait.get(code)).longValue():0L;\n        wait.put(code,Math.addExact(count,1L));\n        stats.put(WAIT,wait);\n        return null;\n    }\n    static PolicySpecR27 ordinary(IdeaFamilyR27.Context ctx,String id,StatsR27.SplitMix rng){\n        var g=ctx.board;\n        if(\"I10\".equals(id)){\n            if(!parent(g,ctx.champion))return defer(g,\"REPAIR_PARENT\");\n            PolicySpecR27 p=g.repair(rng,ctx.champion);\n            return p!=null?p:defer(g,\"REPAIR_STUDY\");\n        }\n        if(\"I11\".equals(id)){\n            List<PolicySpecR27> possible=new ArrayList<>();\n            Set<PolicyAstR27.Node> independent=new HashSet<>();\n            for(var p:ctx.archive)if(parent(g,p)&&blendable(p)&&independent.add(underlying(p.ast)))possible.add(p);\n            if(possible.size()<2)return defer(g,\"PAIR_PARENT\");\n            PolicySpecR27 p=g.join(possible,rng);\n            return p!=null?p:defer(g,\"PAIR_STUDY\");\n        }\n        if(!\"I13\".equals(id))throw new IllegalArgumentException(\"R24_PARENT_SEAT\");\n        if(g.stats.containsKey(BoardTimingR24.KEY))return defer(g,\"RULE_USED\");\n        PolicySpecR27 base=ctx.champion;\n        if(!parent(g,base)||BoardMatchedR24.root(base.ast)){\n            base=null;\n            for(var p:ctx.archive)if(parent(g,p)&&!BoardMatchedR24.root(p.ast)){base=p;break;}\n        }\n        if(base==null)return defer(g,\"RULE_PARENT\");\n        PolicySpecR27 p=BoardActionStudyR24.train(g,base);\n        return p!=null?p:defer(g,\"RULE_STUDY\");\n    }\n    static void explainWait(StringBuilder out,Map<String,Object> note){\n        if(!note.containsKey(WAIT))return;\n        var wait=row(note.get(WAIT));int seen=0;\n        out.append(\"\\n十位研究暂缓 · 未计为新公式\");\n        for(int i=0;i<CODES.length;i++)if(wait.containsKey(CODES[i])){\n            int n=count(wait,CODES[i],Integer.MAX_VALUE);check(n>0);seen++;\n            out.append(\"\\n\").append(WHY[i]).append(\" · \").append(n).append(\" 次\");\n        }\n        check(seen>0&&seen==wait.size());\n    }\n    static int[] widths(int n){\n","    PolicySpecR27 repair,selector,left,right;\n    static int[] widths(int n){\n");
        }
        if("BoardProcessNoteR24".equals(name)){
            body=revert369(body,"                .append(\" 条\").append(lines);\n        BoardParentsR24.explainWait(out,m);\n        BoardOrderAuditR24.describe(out,m,ordered);\n","                .append(\" 条\").append(lines);\n        BoardOrderAuditR24.describe(out,m,ordered);\n");
            body=revert369(body,"            }\n            if(BoardAdaptiveR24.supports(op)){\n                check(fit<=10000L*proposals);\n                lines.append(\"\\n\").append(BoardAdaptiveR24.name(op)).append(\" · 送筛 \").append(n).append(\" · 通过 \").append(kept);\n                // An earlier version reported only screening. Do not\n                // reconstruct its fit count from the end of the interval.\n                if(proposals>0)lines.append(\"\\n已生成 \").append(proposals).append(\" 条 · 训练反馈 \").append(fit).append(\" 期次\");\n                continue;\n            }\n            if(!supports(op)){check(proposals==0&&fit==0);continue;}\n","            }\n            if(!supports(op)){check(proposals==0&&fit==0);continue;}\n");
            body=revert369(body,"        BoardActionPairR24.publish(note,studies);\n        if(stats.containsKey(BoardParentsR24.WAIT))note.put(BoardParentsR24.WAIT,\n                new LinkedHashMap<>(row(stats.get(BoardParentsR24.WAIT))));\n        if(note.isEmpty()&&reached.isEmpty()&&!stats.containsKey(BoardFeedbackR24.KEY))return;\n","        BoardActionPairR24.publish(note,studies);\n        if(note.isEmpty()&&reached.isEmpty()&&!stats.containsKey(BoardFeedbackR24.KEY))return;\n");
            body=revert369(body,"            String op=String.valueOf(m.get(\"domain\"));\n            if((!supports(op)&&!BoardAdaptiveR24.supports(op)&&!BoardAssignmentR24.kind(op))||!m.containsKey(\"assignmentFit\"))continue;\n            int[] a=reached.computeIfAbsent(op,unused->new int[7]);\n","            String op=String.valueOf(m.get(\"domain\"));\n            if((!supports(op)&&!BoardAssignmentR24.kind(op))||!m.containsKey(\"assignmentFit\"))continue;\n            int[] a=reached.computeIfAbsent(op,unused->new int[7]);\n");
            body=revert369(body,"            trial.put(\"jointCells\",model.learned);\n            return;\n        }\n        if(selected.alignment instanceof BoardAdaptiveR24){\n            trial.put(\"assignmentFit\",((BoardAdaptiveR24)selected.alignment).updates);\n            return;\n","            trial.put(\"jointCells\",model.learned);\n            return;\n");
        }
        if("BoardProgramR24".equals(name)){
            body=revert369(body,"            BoardGeometryR24.ODDS,BoardGeometryR24.ORDER,BoardGeometryR24.PASSAGE,\n            BoardGeometryR24.REGRET,BoardGeometryR24.MODE,BoardGeometryR24.COMMON,BoardTriplesR24.OP};\n    static String family(String op){\n","            BoardGeometryR24.ODDS,BoardGeometryR24.ORDER,BoardGeometryR24.PASSAGE,\n            BoardGeometryR24.REGRET,BoardGeometryR24.MODE,BoardGeometryR24.COMMON};\n    static String family(String op){\n");
        }
        if("IdeaFamilyR27".equals(name)){
            body=revert369(body,"        PolicySpecR27.Meta m = spec.meta;\n        String idea=(this instanceof SetIntersectionPolicyR30||this instanceof StructureGeneratorRegistryR30.Generator)&&BoardProgramR24.root(spec)\n                ?BoardGeometryR24.describe(BoardPreferenceR24.base(spec.ast)):coreIdea();\n","        PolicySpecR27.Meta m = spec.meta;\n        String idea=this instanceof StructureGeneratorRegistryR30.Generator&&BoardProgramR24.root(spec)\n                ?BoardGeometryR24.describe(BoardPreferenceR24.base(spec.ast)):coreIdea();\n");
            body=revert369(body,"                ||this instanceof IdeaI08NeuralRepresentationR27||this instanceof IdeaI09SymbolicFormulaR27\n                ||this instanceof IdeaI10FailureRepairR27||this instanceof IdeaI11ComplementaryEnsembleR27\n                ||this instanceof IdeaI12LegacyAssetR27||this instanceof IdeaI13SelectorOnlyR27\n                ||this instanceof SetIntersectionPolicyR30||this instanceof StructureGeneratorRegistryR30.Generator))return null;\n        // Register the correct clock at birth only. An existing parent,\n","                ||this instanceof IdeaI08NeuralRepresentationR27||this instanceof IdeaI09SymbolicFormulaR27\n                ||this instanceof IdeaI12LegacyAssetR27||this instanceof StructureGeneratorRegistryR30.Generator))return null;\n        // Register the correct clock at birth only. An existing parent,\n");
        }
        if("PolicyAstR27".equals(name)){
            body=revert369(body,"            case BoardGeometryR24.REGRET:case BoardGeometryR24.MODE:case BoardGeometryR24.COMMON:\n            case BoardTriplesR24.OP:\n            case BoardSequenceR24.LINK:case BoardSequenceR24.PATH:case BoardSequenceR24.SWITCH:\n","            case BoardGeometryR24.REGRET:case BoardGeometryR24.MODE:case BoardGeometryR24.COMMON:\n            case BoardSequenceR24.LINK:case BoardSequenceR24.PATH:case BoardSequenceR24.SWITCH:\n");
        }
        return body.getBytes(UTF_8);
    }
    @Test public void jointArchiveGeneration402IsPinned() throws Exception {
        Path root=R27TestSupport.root().toPath().resolve(ROOT+"strategyv2");
        String[][] reviewed={
                {"BoardAdaptiveR24","652a6c8c7c540bbce17356b33716ed19903e46f3afd19816179dcdd7615f1b16"},
                {"BoardGeometryR24","a7466dab21b47eb5638eee764d2eed3fee27f4988a9c9534b873ce8e195c67dd"},
                {"BoardParentsR24","7b78a1e516fa4dd72ec700aa3a3df649ab659c9af9017673621d5750ca317a2a"},
                {"BoardProcessNoteR24","584f6534d87d27d17dfeb6f8a8b144ae0e50a48f3b159bd243e574624c71a79f"},
                {"BoardProgramR24","be7be96ebd076f00cdec402d3c7fdd7f59dd0b354868c271ea20054339fede8a"},
                {"BoardTriplesR24","692acce25add4199a36d65f5fded4247b2450519290384add2b1fa873b573185"},
                {"IdeaFamilyR27","1b35a6fd082c1419e143919d241c09b7cc3d9899fd0862337396f25ee356d1b8"},
                {"IdeaI10FailureRepairR27","99b77425333a9f3b0fc00eb62bc28ac636a0b226242bce7d3f1eec5e0a5350ee"},
                {"IdeaI11ComplementaryEnsembleR27","cffa3b6e5199ffa8cc521e9eb791e568b79e5c873d8965af5d93b0b8c6ab9d85"},
                {"IdeaI13SelectorOnlyR27","690b26612b64315c9ae080604a9f7b97b67e9bae6a7df87fe110f168beb20554"},
                {"PolicyAstR27","f9e87a45c3f2ef22b54d872c47b7e15a30e2ca81cd251b85760a83f91dda34b3"},
                {"SetIntersectionPolicyR30","1caff4e644b228bb730997b2ddfbb77035f381215d7ee2046518819db8798520"}
        };
        for(String[] x:reviewed){
            byte[] source=ReviewedDelta35Test.from414("strategyv2/"+x[0],Files.readAllBytes(root.resolve(x[0]+".java")));
            source=before414(x[0],source);
            source=before413(x[0],source);
            source=before412(x[0],source);
            source=before411(x[0],source);
            source=before410(x[0],source);
            source=before409(x[0],source);
            source=before408(x[0],source);
            source=before407(x[0],source);
            source=before406(x[0],source);
            source=before405(x[0],source);
            source=before404(x[0],source);
            source=before403(x[0],source);
            assertEquals(x[0],x[1],StatsR27.sha256(source));
            source[source.length/2]^=1;
            assertNotEquals(x[1],StatsR27.sha256(source));
        }
    }

    private static byte[] before403(String name,byte[] src){
        String body=new String(src,UTF_8);
        if("MatrixPolicyR24".equals(name)){
            body=revert369(body,"        }\n        int h=LagPolicyR24.group(clock.horizon),index=M*r;\n        if(designs==null)require(expr.complete(clock.path,anchor,omit));\n        else designs.expression(clock.path,expr,anchor,false,h,a.rows);\n        int who=h==0?choice:0;\n","        }\n        require(expr.complete(clock.path,anchor,omit));\n        int h=LagPolicyR24.group(clock.horizon),index=M*r;\n        int who=h==0?choice:0;\n");
            body=revert369(body,"        }\n        if(designs==null)require(expr.complete(clock.path,j-1,omit));\n        else designs.expression(clock.path,expr,j-1,true,0,a.rows);\n        require(j>clock.path.start&&clock.d.ordinals[j]-clock.d.ordinals[j-1]==1);\n","        }\n        require(expr.complete(clock.path,j-1,omit));\n        require(j>clock.path.start&&clock.d.ordinals[j]-clock.d.ordinals[j-1]==1);\n");
            body=revert369(body,"    @Override public void release(int i,int t,boolean label){\n        if(designs!=null)designs.release(clock.path,i,t,label);\n        absent.clear(i);\n","    @Override public void release(int i,int t,boolean label){\n        absent.clear(i);\n");
            body=revert369(body,"        a=log==null?new Audit():log;cut=mode;omit=drop;\n        designs=common;\n        expr=new MatrixExpressionR24(n.kids[0]);require(drop>=-1&&drop<expr.root);\n","        a=log==null?new Audit():log;cut=mode;omit=drop;\n        expr=new MatrixExpressionR24(n.kids[0]);require(drop>=-1&&drop<expr.root);\n");
            body=revert369(body,"    final MatrixExpressionR24 expr;\n    final MatrixCommonR24 designs;\n    final MatrixBreakR24 detector;\n","    final MatrixExpressionR24 expr;\n    final MatrixBreakR24 detector;\n");
        }
        return body.getBytes(UTF_8);
    }
    @Test public void jointArchiveGeneration403IsPinned() throws Exception {
        Path root=R27TestSupport.root().toPath().resolve(ROOT+"strategyv2");
        String[][] reviewed={
                {"MatrixCommonR24","d6b9ebca8e637a0e448feaa668dfc5c0d37fd294ababbcc036e19b554ba62b02"},
                {"MatrixDesignR24","a6a7c3cb100e266a12b70185e5f3d8e4834a86a0d2f39fb957c75fde5711870d"},
                {"MatrixPolicyR24","b05d08460e9abdfe3a9eb7b161c2692e786e8434ab075a5e0b84010a931bbe13"}
        };
        for(String[] x:reviewed){
            byte[] source=ReviewedDelta35Test.from414("strategyv2/"+x[0],Files.readAllBytes(root.resolve(x[0]+".java")));
            source=before414(x[0],source);
            source=before413(x[0],source);
            source=before412(x[0],source);
            source=before411(x[0],source);
            source=before410(x[0],source);
            source=before409(x[0],source);
            source=before408(x[0],source);
            source=before407(x[0],source);
            source=before406(x[0],source);
            source=before405(x[0],source);
            source=before404(x[0],source);
            assertEquals(x[0],x[1],StatsR27.sha256(source));
            source[source.length/2]^=1;
            assertNotEquals(x[1],StatsR27.sha256(source));
        }
    }

    private static byte[] before404(String name,byte[] src){
        String body=new String(src,UTF_8);
        if("BoardGrowthR24".equals(name)){
            body=revert369(body,"                list.remove(extra);\n            if(axis!=null&&extra!=null&&!OrderedMovementR24.improves(extra,best)){\n                list.remove(extra);axis.end(BoardAxisStudyR24.LOSS);\n            }\n            best=BoardRaceR24.select(list,best,laws,trial);\n            if(axis!=null){\n                if(axis.ready())axis.end(best==extra?BoardAxisStudyR24.APPLIED:BoardAxisStudyR24.HOLD);\n                trial.put(BoardAxisStudyR24.KEY,BoardAxisReceiptR24.encode(axis,law));\n            }\n            if(best==null){trial.put(\"state\",\"NOT_ENOUGH_CONNECTED_EDGES\");return null;}\n","                list.remove(extra);\n            best=BoardRaceR24.select(list,best,laws,trial);\n            if(best==null){trial.put(\"state\",\"NOT_ENOUGH_CONNECTED_EDGES\");return null;}\n");
            body=revert369(body,"            }\n            // Let geometry-specific evidence challenge the ordinary\n            // arms on their original clock. Adding a path can never\n            // shorten the history available to the reference.\n            BoardAxisStudyR24.Plan axis=null;\n            if(parent==null&&extra==null&&pair==null&&cohortCue==0&&BoardGeometryR24.supports(law)){\n                axis=BoardAxisStudyR24.discover(this,law,start,fit,depth,a,b,trial);\n                if(axis!=null&&axis.ready()){\n                    int prior=list.size();\n                    submit(list,law,axis.row,axis.column,null,null);\n                    if(list.size()==prior)axis.end(BoardAxisStudyR24.DUP);\n                    else{\n                        long value=2L*work*n;\n                        if(!budget.quoteR24(value,value,false)||!budget.reserveComparisonR24(family,value)){\n                            list.remove(prior);axis.end(BoardAxisStudyR24.WAIT);\n                        }else{\n                            trial.put(\"axisReplayUnits\",value);\n                            extra=list.get(prior);axis.attempt=extra.n.toString();\n                        }\n                    }\n                }\n            }\n            for(var q:list)BoardRaceR24.measure(this,q,fit,freeze,late,end,depth);\n","            }\n            for(var q:list)BoardRaceR24.measure(this,q,fit,freeze,late,end,depth);\n");
        }
        if("BoardProcessNoteR24".equals(name)){
            body=revert369(body,"        OrderedMovementR24.append(out,m);\n        BoardAxisReceiptR24.append(out,m);\n        BoardTurnR24.append(out,m,gen,source);\n","        OrderedMovementR24.append(out,m);\n        BoardTurnR24.append(out,m,gen,source);\n");
            body=revert369(body,"        OrderedMovementR24.publish(note,studies);\n        BoardAxisReceiptR24.publish(note,studies);\n        BoardActionPairR24.publish(note,studies);\n","        OrderedMovementR24.publish(note,studies);\n        BoardActionPairR24.publish(note,studies);\n");
        }
        return body.getBytes(UTF_8);
    }
    @Test public void jointArchiveGeneration404IsPinned() throws Exception {
        Path root=R27TestSupport.root().toPath().resolve(ROOT+"strategyv2");
        String[][] reviewed={
                {"BoardAxisReceiptR24","e3f18b804efddbb4bc65ba11fd71464725cdd8e21e62f222a6af7306a9cd6ec6"},
                {"BoardAxisStudyR24","cfd26b1e75602a909ee057f23a5ea4e10fe35f50f329ad6c00f0798d92b9a4e6"},
                {"BoardGrowthR24","3a10cfa001a29ac77998a2679ae79f1f39a410c6d9137528a5a533f65bdd5c83"},
                {"BoardProcessNoteR24","260f13e4d4fead401da3290e3ab7e961d3b9df9174bf700cd5b1cf596b659d06"}
        };
        for(String[] x:reviewed){
            byte[] source=ReviewedDelta35Test.from414("strategyv2/"+x[0],Files.readAllBytes(root.resolve(x[0]+".java")));
            source=before414(x[0],source);
            source=before413(x[0],source);
            source=before412(x[0],source);
            source=before411(x[0],source);
            source=before410(x[0],source);
            source=before409(x[0],source);
            source=before408(x[0],source);
            source=before407(x[0],source);
            source=before406(x[0],source);
            source=before405(x[0],source);
            assertEquals(x[0],x[1],StatsR27.sha256(source));
            source[source.length/2]^=1;
            assertNotEquals(x[1],StatsR27.sha256(source));
        }
    }

    private static byte[] before405(String name,byte[] src){
        String body=new String(src,UTF_8);
        if("BoardFieldR24".equals(name)){
            body=revert369(body,"            long base=storage(end,peak,BoardMotifR24.member(n),BoardCohortR24.member(n),BoardInnovationR24.member(n));\n            if(BoardEpochR24.member(n))base+=BoardEpochR24.EXTRA+BoardEpochR24.TICKET*(peak+3L);\n            if(BoardAssignmentR24.covers(n))base+=8L*(end+2);\n","            long base=storage(end,peak,BoardMotifR24.member(n),BoardCohortR24.member(n),BoardInnovationR24.member(n));\n            if(BoardAssignmentR24.covers(n))base+=8L*(end+2);\n");
            body=revert369(body,"            if(capture){\n                double[] shown=epoch!=null?epoch.durations:alignment instanceof BoardInnovationR24?((BoardInnovationR24)alignment).share:\n                        alignment instanceof BoardCohortR24?((BoardCohortR24)alignment).weight:\n","            if(capture){\n                double[] shown=alignment instanceof BoardInnovationR24?((BoardInnovationR24)alignment).share:\n                        alignment instanceof BoardCohortR24?((BoardCohortR24)alignment).weight:\n");
            body=revert369(body,"            }else{\n                if(epoch!=null)epoch.seal(q);\n                q.due=d.legacyIdentityR31?t:d.knownAtR31[t];wait.add(q);\n","            }else{\n                q.due=d.legacyIdentityR31?t:d.knownAtR31[t];wait.add(q);\n");
            body=revert369(body,"                }\n                double risk=epoch!=null?epoch.uncertainty(i,mask,m):local?BoardAdaptiveR24.disagreement(q,i,mask):StrictMath.sqrt(dispersion);\n                if(ordered){\n","                }\n                double risk=local?BoardAdaptiveR24.disagreement(q,i,mask):StrictMath.sqrt(dispersion);\n                if(ordered){\n");
            body=revert369(body,"            boolean ordered=alignment instanceof BoardAssignmentR24;\n            boolean calibrated=local||ordered||epoch!=null;\n            double slope=calibrated?1.:0.;\n","            boolean ordered=alignment instanceof BoardAssignmentR24;\n            boolean calibrated=local||ordered;\n            double slope=calibrated?1.:0.;\n");
            body=revert369(body,"                    BoardSequenceR24.supports(law)?new BoardSequenceR24(law):BoardAlignmentR24.create(underlying(node));\n            epoch=alignment instanceof BoardSequenceR24?((BoardSequenceR24)alignment).epoch:null;\n            match=BoardMatchedR24.root(node)?new BoardMatchedR24(SiteContrastR24.root(node),PermutationCreditR24.root(node)):null;\n","                    BoardSequenceR24.supports(law)?new BoardSequenceR24(law):BoardAlignmentR24.create(underlying(node));\n            match=BoardMatchedR24.root(node)?new BoardMatchedR24(SiteContrastR24.root(node),PermutationCreditR24.root(node)):null;\n");
            body=revert369(body,"        BoardAlignmentR24 alignment;\n        BoardEpochR24 epoch;\n        BoardPreferenceR24 preference;\n","        BoardAlignmentR24 alignment;\n        BoardPreferenceR24 preference;\n");
        }
        if("BoardGrowthR24".equals(name)){
            body=revert369(body,"            String law=BoardPreferenceR24.base(parent.ast);\n            long units=(BoardEpochR24.OP.equals(law)?BoardEpochR24.COST:BoardInnovationR24.OP.equals(law)?BoardInnovationR24.COST:BoardAdaptiveR24.supports(law)||BoardAssignmentR24.kind(law)||BoardProcessR24.supports(law)?32768L:structured(law)?24576L:7168L)*n;\n            units+=(BoardSignalR24.member(parent.ast)?BoardSignalR24.WORK:512L)*n;\n","            String law=BoardPreferenceR24.base(parent.ast);\n            long units=(BoardInnovationR24.OP.equals(law)?BoardInnovationR24.COST:BoardAdaptiveR24.supports(law)||BoardAssignmentR24.kind(law)||BoardProcessR24.supports(law)?32768L:structured(law)?24576L:7168L)*n;\n            units+=(BoardSignalR24.member(parent.ast)?BoardSignalR24.WORK:512L)*n;\n");
            body=revert369(body,"        // including the immutable equal-weight rival in the same pass.\n        long cost=(3L*BoardEpochR24.units(origin)+(BoardSignalR24.member(origin)?2L*BoardSignalR24.WORK:0)+\n                (BoardMatchedR24.member(origin)?32768L:0)+PermutationCreditR24.arms(origin)*PermutationCreditR24.WORK)*n;\n","        // including the immutable equal-weight rival in the same pass.\n        long cost=(3L*(BoardInnovationR24.member(origin)?BoardInnovationR24.COST:BoardFieldR24.WORK)+(BoardSignalR24.member(origin)?2L*BoardSignalR24.WORK:0)+\n                (BoardMatchedR24.member(origin)?32768L:0)+PermutationCreditR24.arms(origin)*PermutationCreditR24.WORK)*n;\n");
            body=revert369(body,"            // grant keeps the original, already measured assignment law.\n            long readoutCost=(BoardEpochR24.OP.equals(best.n.op)?BoardEpochR24.COST:BoardInnovationR24.OP.equals(best.n.op)?BoardInnovationR24.COST:BoardAdaptiveR24.supports(best.n.op)||BoardAssignmentR24.kind(best.n.op)||BoardProcessR24.supports(best.n.op)?32768L:structured(best.n.op)?24576L:7168L)*n;\n            if(fromField)trial.put(\"observationPathWon\",best.n.ints[0]==grow(0,a));\n","            // grant keeps the original, already measured assignment law.\n            long readoutCost=(BoardInnovationR24.OP.equals(best.n.op)?BoardInnovationR24.COST:BoardAdaptiveR24.supports(best.n.op)||BoardAssignmentR24.kind(best.n.op)||BoardProcessR24.supports(best.n.op)?32768L:structured(best.n.op)?24576L:7168L)*n;\n            if(fromField)trial.put(\"observationPathWon\",best.n.ints[0]==grow(0,a));\n");
            body=revert369(body,"        var claim=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,\n                (BoardEpochR24.OP.equals(law)?BoardEpochR24.reserve(c.data,end):0L)+\n                (512L<<10)+40L*n+(BoardGeometryR24.supports(law)?BoardGeometryR24.HEAP:0)+BoardFieldR24.bytes(c.data,end,BoardMotifR24.OP.equals(law),\n","        var claim=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,\n                (512L<<10)+40L*n+(BoardGeometryR24.supports(law)?BoardGeometryR24.HEAP:0)+BoardFieldR24.bytes(c.data,end,BoardMotifR24.OP.equals(law),\n");
            body=revert369(body,"                        parent.policyHash().equals(other.policyHash())))return null;\n        long work=BoardEpochR24.OP.equals(law)?BoardEpochR24.COST:BoardInnovationR24.OP.equals(law)?BoardInnovationR24.COST:BoardFieldR24.WORK;\n        long units=2L*(law==null?5L:3L)*work*n;\n","                        parent.policyHash().equals(other.policyHash())))return null;\n        long work=BoardInnovationR24.OP.equals(law)?BoardInnovationR24.COST:BoardFieldR24.WORK;\n        long units=2L*(law==null?5L:3L)*work*n;\n");
        }
        if("BoardProcessNoteR24".equals(name)){
            body=revert369(body,"        BoardAxisReceiptR24.append(out,m);\n        EpochFitNoteR24.append(out,m,segments,measurements);\n        BoardTurnR24.append(out,m,gen,source);\n","        BoardAxisReceiptR24.append(out,m);\n        BoardTurnR24.append(out,m,gen,source);\n");
            body=revert369(body,"                if(proposals>0)lines.append(\"\\n形成本轮提案 \").append(proposals).append(\" 条 · 累计拟合 \").append(fit).append(\" 期次\");\n                continue;\n            }\n            if(BoardEpochR24.OP.equals(op)){\n                check(fit<=10000L*proposals&&expanded==0&&partitions==0);\n                segments=proposals;measurements=fit;\n                lines.append(\"\\n\").append(BoardEpochR24.NAME).append(\" · 送筛 \").append(n).append(\" · 通过 \").append(kept);\n                continue;\n","                if(proposals>0)lines.append(\"\\n形成本轮提案 \").append(proposals).append(\" 条 · 累计拟合 \").append(fit).append(\" 期次\");\n                continue;\n");
            body=revert369(body,"        var methods=row(m.get(\"outcomes\"));\n        int screened=0,survived=0,ordered=0,segments=0,measurements=0;\n        StringBuilder lines=new StringBuilder();\n","        var methods=row(m.get(\"outcomes\"));\n        int screened=0,survived=0,ordered=0;\n        StringBuilder lines=new StringBuilder();\n");
            body=revert369(body,"        BoardRaceR24.publish(note,studies);\n        EpochFitNoteR24.publish(note,studies);\n        BoardTransferR24.publish(note,studies);\n","        BoardRaceR24.publish(note,studies);\n        BoardTransferR24.publish(note,studies);\n");
            body=revert369(body,"            String op=String.valueOf(m.get(\"domain\"));\n            if((!BoardEpochR24.OP.equals(op)&&!supports(op)&&!BoardAdaptiveR24.supports(op)&&!BoardAssignmentR24.kind(op))||!m.containsKey(\"assignmentFit\"))continue;\n            int[] a=reached.computeIfAbsent(op,unused->new int[7]);\n","            String op=String.valueOf(m.get(\"domain\"));\n            if((!supports(op)&&!BoardAdaptiveR24.supports(op)&&!BoardAssignmentR24.kind(op))||!m.containsKey(\"assignmentFit\"))continue;\n            int[] a=reached.computeIfAbsent(op,unused->new int[7]);\n");
            body=revert369(body,"    static void measured(Map<String,Object> trial,BoardFieldR24.Stream selected){\n        if(selected.epoch!=null){\n            trial.put(\"assignmentFit\",selected.epoch.filter.received);\n            trial.put(EpochFitNoteR24.KEY,EpochFitNoteR24.report(selected.epoch));\n            return;\n        }\n        if(selected.alignment instanceof BoardAssignmentR24){\n","    static void measured(Map<String,Object> trial,BoardFieldR24.Stream selected){\n        if(selected.alignment instanceof BoardAssignmentR24){\n");
        }
        if("BoardProgramR24".equals(name)){
            body=revert369(body,"            BoardGeometryR24.ODDS,BoardGeometryR24.ORDER,BoardGeometryR24.PASSAGE,\n            BoardGeometryR24.REGRET,BoardGeometryR24.MODE,BoardGeometryR24.COMMON,BoardTriplesR24.OP,\n            BoardEpochR24.OP};\n    static String family(String op){\n","            BoardGeometryR24.ODDS,BoardGeometryR24.ORDER,BoardGeometryR24.PASSAGE,\n            BoardGeometryR24.REGRET,BoardGeometryR24.MODE,BoardGeometryR24.COMMON,BoardTriplesR24.OP};\n    static String family(String op){\n");
        }
        if("BoardSequenceR24".equals(name)){
            body=revert369(body,"        for(int i=0;i<K;i++)y[q.row[i]]=q.column[label[i]-1];\n        if(epoch!=null)epoch.reveal(q,label);\n        if(regime!=null&&q.hidden!=null&&q.masks[0]!=0)regime.reveal(q,label);\n","        for(int i=0;i<K;i++)y[q.row[i]]=q.column[label[i]-1];\n        if(regime!=null&&q.hidden!=null&&q.masks[0]!=0)regime.reveal(q,label);\n");
            body=revert369(body,"    @Override void score(Ticket q,double[] p){\n        if(epoch!=null)epoch.predict(this,q,p);\n        else if(regime!=null){\n            if(q.hidden==null)q.hidden=new double[Regime.PAYLOAD];\n","    @Override void score(Ticket q,double[] p){\n        if(regime!=null){\n            if(q.hidden==null)q.hidden=new double[Regime.PAYLOAD];\n");
            body=revert369(body,"        regime=SWITCH.equals(law)?new Regime():null;\n        epoch=BoardEpochR24.OP.equals(law)?new BoardEpochR24():null;\n    }\n","        regime=SWITCH.equals(law)?new Regime():null;\n    }\n");
            body=revert369(body,"    final Regime regime;\n    final BoardEpochR24 epoch;\n    final double[] next=new double[CELL];\n","    final Regime regime;\n    final double[] next=new double[CELL];\n");
            body=revert369(body,"    static String explanation(String law){\n        if(BoardEpochR24.OP.equals(law))return BoardEpochR24.DETAIL;\n        if(LINK.equals(law))return \"把先前十位的迁移边联立，学习它们与下一期全部 100 种分配的对应关系。\";\n","    static String explanation(String law){\n        if(LINK.equals(law))return \"把先前十位的迁移边联立，学习它们与下一期全部 100 种分配的对应关系。\";\n");
            body=revert369(body,"    static String label(String law){\n        if(BoardEpochR24.OP.equals(law))return BoardEpochR24.NAME;\n        return LINK.equals(law)?\"跨期映射\":PATH.equals(law)?\"排列片段检索\":\"结构状态切换\";\n","    static String label(String law){\n        return LINK.equals(law)?\"跨期映射\":PATH.equals(law)?\"排列片段检索\":\"结构状态切换\";\n");
            body=revert369(body,"        if(PATH.equals(law))return \"I07\";\n        if(SWITCH.equals(law)||BoardEpochR24.OP.equals(law))return \"I06\";\n        throw new IllegalArgumentException(\"SEQUENCE_LAW\");\n","        if(PATH.equals(law))return \"I07\";\n        if(SWITCH.equals(law))return \"I06\";\n        throw new IllegalArgumentException(\"SEQUENCE_LAW\");\n");
            body=revert369(body,"    static boolean supports(String law){\n        return LINK.equals(law)||PATH.equals(law)||SWITCH.equals(law)||BoardEpochR24.OP.equals(law);\n    }\n","    static boolean supports(String law){\n        return LINK.equals(law)||PATH.equals(law)||SWITCH.equals(law);\n    }\n");
        }
        if("CreationBudgetR31".equals(name)){
            body=revert369(body,"                if(BoardProgramR24.kind(node.op))size+=(BoardBlendR24.blend(node)?3L:1L)*\n                        BoardEpochR24.units(node);\n                size+=SiteContrastR24.arms(node)*SiteContrastR24.WORK;\n","                if(BoardProgramR24.kind(node.op))size+=(BoardBlendR24.blend(node)?3L:1L)*\n                        (BoardInnovationR24.member(node)?BoardInnovationR24.COST:BoardFieldR24.WORK);\n                size+=SiteContrastR24.arms(node)*SiteContrastR24.WORK;\n");
        }
        if("IdeaI06RegimeSwitchR27".equals(name)){
            body=revert369(body,"    public PolicySpecR27 generate(StatsR27.SplitMix r, IdeaFamilyR27.Context ctx) {\n        if(ctx!=null&&ctx.board!=null)return ctx.board.induce(r,BoardEpochR24.OP);\n        int tp = IdeaFamilyR27.Grow.pos(r);\n","    public PolicySpecR27 generate(StatsR27.SplitMix r, IdeaFamilyR27.Context ctx) {\n        if(ctx!=null&&ctx.board!=null)return ctx.board.induce(r,BoardSequenceR24.SWITCH);\n        int tp = IdeaFamilyR27.Grow.pos(r);\n");
        }
        if("PolicyAstR27".equals(name)){
            body=revert369(body,"            case BoardTriplesR24.OP:\n            case BoardSequenceR24.LINK:case BoardSequenceR24.PATH:case BoardSequenceR24.SWITCH:case BoardEpochR24.OP:\n            case BoardBlendR24.OP:\n","            case BoardTriplesR24.OP:\n            case BoardSequenceR24.LINK:case BoardSequenceR24.PATH:case BoardSequenceR24.SWITCH:\n            case BoardBlendR24.OP:\n");
        }
        if("PolicySpecR27".equals(name)){
            body=revert369(body,"        // formulas must continue to resolve to their original hashes.\n        return BoardProgramR24.root(this)&&BoardProgramR24.valid(ast)&&(BoardEpochR24.member(ast)||BoardAdaptiveR24.member(ast)||BoardProcessR24.member(ast)||BoardRoutingR24.member(ast)||BoardAssignmentR24.covers(ast));\n    }\n","        // formulas must continue to resolve to their original hashes.\n        return BoardProgramR24.root(this)&&BoardProgramR24.valid(ast)&&(BoardAdaptiveR24.member(ast)||BoardProcessR24.member(ast)||BoardRoutingR24.member(ast)||BoardAssignmentR24.covers(ast));\n    }\n");
            body=revert369(body,"            if(PermutationCreditR24.arms(ast)>0)m.put(PermutationCreditR24.KEY,PermutationCreditR24.ABI);\n            if(BoardEpochR24.member(ast))m.put(\"jointEpochs\",BoardEpochR24.ABI);\n            if(BoardNeuralR24.member(ast))m.put(\"jointAtomNet\",BoardNeuralR24.ABI);\n","            if(PermutationCreditR24.arms(ast)>0)m.put(PermutationCreditR24.KEY,PermutationCreditR24.ABI);\n            if(BoardNeuralR24.member(ast))m.put(\"jointAtomNet\",BoardNeuralR24.ABI);\n");
        }
        return body.getBytes(UTF_8);
    }
    @Test public void jointArchiveGeneration405IsPinned() throws Exception {
        Path root=R27TestSupport.root().toPath().resolve(ROOT+"strategyv2");
        String[][] reviewed={
                {"BoardEpochR24","5b23240ee8bc21fe6d1d645e0ab420b37b628f8a1e73b66858b2236f738b5e4c"},
                {"BoardFieldR24","36a8e40d6e7e74c4f53a69c011f316494cb66888440f3265ffe37f8adeb5242d"},
                {"BoardGrowthR24","27abf84103f18c0dca215fe720838e77b61f482e1814f57301931b8438f87c3b"},
                {"BoardProcessNoteR24","a5527e43768ac5218f1d72708995212c5042cbb2c9bb870edfb8676658d33f9b"},
                {"BoardProgramR24","e09205a7ef52d6e7481a67dd51137ca937bfb59db2d56f002c4d8469e7409dcc"},
                {"BoardSequenceR24","3619e4ff7165a9e758a58fc38a98e8588791813ad0023a85caef5bee7bb77ff8"},
                {"CreationBudgetR31","1620c3dc020bd81c02791c4036175d3672c5893b4b3d7c0a990104535ae7a0f2"},
                {"EpochFilterR24","35e6b0a835aa5d0cf568e6ca3df8be788d59aa34606bd9123dc853622e9c1a9d"},
                {"EpochFitNoteR24","ebda9909815bb3d983a8070de3b1bb10e75a9578c9097e143ee81445b69b9eca"},
                {"IdeaI06RegimeSwitchR27","9637a87fcd3f12f45b3e1fa8ea9f5e3f1b9fb9230a588ed1eddd851c4da1a3ce"},
                {"PolicyAstR27","4a1c16ceb2a0d64dd835290ca2e57962da190e2b0f379e2de5a4e116d02989b8"},
                {"PolicySpecR27","8279541b800340520e370d19a7e6b583f5d4caa809f87e32f7ae418da67759a6"}
        };
        for(String[] x:reviewed){
            byte[] source=ReviewedDelta35Test.from414("strategyv2/"+x[0],Files.readAllBytes(root.resolve(x[0]+".java")));
            source=before414(x[0],source);
            source=before413(x[0],source);
            source=before412(x[0],source);
            source=before411(x[0],source);
            source=before410(x[0],source);
            source=before409(x[0],source);
            source=before408(x[0],source);
            source=before407(x[0],source);
            source=before406(x[0],source);
            assertEquals(x[0],x[1],StatsR27.sha256(source));
            source[source.length/2]^=1;
            assertNotEquals(x[1],StatsR27.sha256(source));
        }
    }

    private static byte[] before406(String name,byte[] src){
        String body=new String(src,UTF_8);
        if("BoardEpochR24".equals(name)){
            body=revert369(body,"        filter.reveal(q.issued,likelihood);\n        if(choice!=null)choice.reveal(q,y);\n        // Log the mixture actually issued, even on a delayed result.\n","        filter.reveal(q.issued,likelihood);\n        // Log the mixture actually issued, even on a delayed result.\n");
            body=revert369(body,"        filter.register(q.issued);\n        if(choice!=null)choice.seal(q);\n        for(int h=0;h<N;h++)total[h]+=q.hidden[OFFSET+h];\n","        filter.register(q.issued);\n        for(int h=0;h<N;h++)total[h]+=q.hidden[OFFSET+h];\n");
            body=revert369(body,"        }\n        if(choice!=null)choice.propose(q,fields,weights,p);\n    }\n","        }\n    }\n");
            body=revert369(body,"    double evidence;\n    final BoardChoiceR24 choice;\n    BoardEpochR24(){this(false);}\n    BoardEpochR24(boolean paired){\n        choice=paired?new BoardChoiceR24():null;\n        Arrays.fill(fields,OFFSET,fields.length,1./K);\n    }\n    void predict(BoardSequenceR24 model,Ticket q,double[] p){\n","    double evidence;\n    BoardEpochR24(){Arrays.fill(fields,OFFSET,fields.length,1./K);}\n    void predict(BoardSequenceR24 model,Ticket q,double[] p){\n");
            body=revert369(body,"    static final int PAIRS=K*(K-1)/2,FLAT=N-1,OFFSET=FLAT*CELL;\n    static final long EXTRA=56L<<10,TICKET=14L<<10,COST=65536L;\n    static boolean kind(String law){return OP.equals(law)||BoardChoiceR24.OP.equals(law);}\n    static boolean member(PolicyAstR27.Node n){\n        if(BoardBlendR24.blend(n))return member(BoardBlendR24.arm(n,0))||member(BoardBlendR24.arm(n,1));\n        return kind(BoardPreferenceR24.base(n));\n    }\n    static long units(PolicyAstR27.Node n){\n        if(BoardChoiceR24.member(n))return BoardChoiceR24.COST;\n        long cost=BoardInnovationR24.member(n)?BoardInnovationR24.COST:WORK;\n","    static final int PAIRS=K*(K-1)/2,FLAT=N-1,OFFSET=FLAT*CELL;\n    static final long EXTRA=48L<<10,TICKET=10L<<10,COST=65536L;\n    static boolean member(PolicyAstR27.Node n){\n        if(BoardBlendR24.blend(n))return member(BoardBlendR24.arm(n,0))||member(BoardBlendR24.arm(n,1));\n        return OP.equals(BoardPreferenceR24.base(n));\n    }\n    static long units(PolicyAstR27.Node n){\n        long cost=BoardInnovationR24.member(n)?BoardInnovationR24.COST:WORK;\n");
        }
        if("BoardFieldR24".equals(name)){
            body=revert369(body,"        double[] hidden;\n        BoardChoiceR24.Receipt choice;\n        BoardPreferenceR24.Receipt duel;\n","        double[] hidden;\n        BoardPreferenceR24.Receipt duel;\n");
        }
        if("BoardGrowthR24".equals(name)){
            body=revert369(body,"            String law=BoardPreferenceR24.base(parent.ast);\n            long units=(BoardChoiceR24.OP.equals(law)?BoardChoiceR24.COST:BoardEpochR24.OP.equals(law)?BoardEpochR24.COST:BoardInnovationR24.OP.equals(law)?BoardInnovationR24.COST:BoardAdaptiveR24.supports(law)||BoardAssignmentR24.kind(law)||BoardProcessR24.supports(law)?32768L:structured(law)?24576L:7168L)*n;\n            units+=(BoardSignalR24.member(parent.ast)?BoardSignalR24.WORK:512L)*n;\n","            String law=BoardPreferenceR24.base(parent.ast);\n            long units=(BoardEpochR24.OP.equals(law)?BoardEpochR24.COST:BoardInnovationR24.OP.equals(law)?BoardInnovationR24.COST:BoardAdaptiveR24.supports(law)||BoardAssignmentR24.kind(law)||BoardProcessR24.supports(law)?32768L:structured(law)?24576L:7168L)*n;\n            units+=(BoardSignalR24.member(parent.ast)?BoardSignalR24.WORK:512L)*n;\n");
            body=revert369(body,"            // grant keeps the original, already measured assignment law.\n            long readoutCost=(BoardChoiceR24.OP.equals(best.n.op)?BoardChoiceR24.COST:BoardEpochR24.OP.equals(best.n.op)?BoardEpochR24.COST:BoardInnovationR24.OP.equals(best.n.op)?BoardInnovationR24.COST:BoardAdaptiveR24.supports(best.n.op)||BoardAssignmentR24.kind(best.n.op)||BoardProcessR24.supports(best.n.op)?32768L:structured(best.n.op)?24576L:7168L)*n;\n            if(fromField)trial.put(\"observationPathWon\",best.n.ints[0]==grow(0,a));\n","            // grant keeps the original, already measured assignment law.\n            long readoutCost=(BoardEpochR24.OP.equals(best.n.op)?BoardEpochR24.COST:BoardInnovationR24.OP.equals(best.n.op)?BoardInnovationR24.COST:BoardAdaptiveR24.supports(best.n.op)||BoardAssignmentR24.kind(best.n.op)||BoardProcessR24.supports(best.n.op)?32768L:structured(best.n.op)?24576L:7168L)*n;\n            if(fromField)trial.put(\"observationPathWon\",best.n.ints[0]==grow(0,a));\n");
            body=revert369(body,"        var claim=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,\n                (BoardEpochR24.kind(law)?BoardEpochR24.reserve(c.data,end):0L)+\n                (512L<<10)+40L*n+(BoardGeometryR24.supports(law)?BoardGeometryR24.HEAP:0)+BoardFieldR24.bytes(c.data,end,BoardMotifR24.OP.equals(law),\n","        var claim=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,\n                (BoardEpochR24.OP.equals(law)?BoardEpochR24.reserve(c.data,end):0L)+\n                (512L<<10)+40L*n+(BoardGeometryR24.supports(law)?BoardGeometryR24.HEAP:0)+BoardFieldR24.bytes(c.data,end,BoardMotifR24.OP.equals(law),\n");
            body=revert369(body,"                        parent.policyHash().equals(other.policyHash())))return null;\n        long work=BoardChoiceR24.OP.equals(law)?BoardChoiceR24.COST:BoardEpochR24.OP.equals(law)?BoardEpochR24.COST:BoardInnovationR24.OP.equals(law)?BoardInnovationR24.COST:BoardFieldR24.WORK;\n        long units=2L*(law==null?5L:3L)*work*n;\n","                        parent.policyHash().equals(other.policyHash())))return null;\n        long work=BoardEpochR24.OP.equals(law)?BoardEpochR24.COST:BoardInnovationR24.OP.equals(law)?BoardInnovationR24.COST:BoardFieldR24.WORK;\n        long units=2L*(law==null?5L:3L)*work*n;\n");
        }
        if("BoardProcessNoteR24".equals(name)){
            body=revert369(body,"        EpochFitNoteR24.append(out,m,segments,measurements);\n        EpochFitNoteR24.compare(out,m,choices,paired);\n        BoardTurnR24.append(out,m,gen,source);\n","        EpochFitNoteR24.append(out,m,segments,measurements);\n        BoardTurnR24.append(out,m,gen,source);\n");
            body=revert369(body,"            }\n            if(BoardEpochR24.kind(op)){\n                check(fit<=10000L*proposals&&expanded==0&&partitions==0);\n                segments+=proposals;measurements+=fit;\n                if(BoardChoiceR24.OP.equals(op)){choices=proposals;paired=fit;}\n                lines.append(\"\\n\").append(BoardSequenceR24.label(op)).append(\" · 送筛 \").append(n).append(\" · 通过 \").append(kept);\n                continue;\n","            }\n            if(BoardEpochR24.OP.equals(op)){\n                check(fit<=10000L*proposals&&expanded==0&&partitions==0);\n                segments=proposals;measurements=fit;\n                lines.append(\"\\n\").append(BoardEpochR24.NAME).append(\" · 送筛 \").append(n).append(\" · 通过 \").append(kept);\n                continue;\n");
            body=revert369(body,"        var methods=row(m.get(\"outcomes\"));\n        int screened=0,survived=0,ordered=0,segments=0,measurements=0,choices=0,paired=0;\n        StringBuilder lines=new StringBuilder();\n","        var methods=row(m.get(\"outcomes\"));\n        int screened=0,survived=0,ordered=0,segments=0,measurements=0;\n        StringBuilder lines=new StringBuilder();\n");
            body=revert369(body,"            String op=String.valueOf(m.get(\"domain\"));\n            if((!BoardEpochR24.kind(op)&&!supports(op)&&!BoardAdaptiveR24.supports(op)&&!BoardAssignmentR24.kind(op))||!m.containsKey(\"assignmentFit\"))continue;\n            int[] a=reached.computeIfAbsent(op,unused->new int[7]);\n","            String op=String.valueOf(m.get(\"domain\"));\n            if((!BoardEpochR24.OP.equals(op)&&!supports(op)&&!BoardAdaptiveR24.supports(op)&&!BoardAssignmentR24.kind(op))||!m.containsKey(\"assignmentFit\"))continue;\n            int[] a=reached.computeIfAbsent(op,unused->new int[7]);\n");
            body=revert369(body,"            trial.put(EpochFitNoteR24.KEY,EpochFitNoteR24.report(selected.epoch));\n            if(selected.epoch.choice!=null)trial.put(EpochFitNoteR24.PAIRS,EpochFitNoteR24.record(selected.epoch));\n            return;\n","            trial.put(EpochFitNoteR24.KEY,EpochFitNoteR24.report(selected.epoch));\n            return;\n");
        }
        if("BoardProgramR24".equals(name)){
            body=revert369(body,"            BoardGeometryR24.REGRET,BoardGeometryR24.MODE,BoardGeometryR24.COMMON,BoardTriplesR24.OP,\n            BoardEpochR24.OP,BoardChoiceR24.OP};\n    static String family(String op){\n","            BoardGeometryR24.REGRET,BoardGeometryR24.MODE,BoardGeometryR24.COMMON,BoardTriplesR24.OP,\n            BoardEpochR24.OP};\n    static String family(String op){\n");
        }
        if("BoardSequenceR24".equals(name)){
            body=revert369(body,"        regime=SWITCH.equals(law)?new Regime():null;\n        epoch=BoardEpochR24.kind(law)?new BoardEpochR24(BoardChoiceR24.OP.equals(law)):null;\n    }\n","        regime=SWITCH.equals(law)?new Regime():null;\n        epoch=BoardEpochR24.OP.equals(law)?new BoardEpochR24():null;\n    }\n");
            body=revert369(body,"    static String explanation(String law){\n        if(BoardChoiceR24.OP.equals(law))return BoardChoiceR24.DETAIL;\n        if(BoardEpochR24.OP.equals(law))return BoardEpochR24.DETAIL;\n","    static String explanation(String law){\n        if(BoardEpochR24.OP.equals(law))return BoardEpochR24.DETAIL;\n");
            body=revert369(body,"    static String label(String law){\n        if(BoardChoiceR24.OP.equals(law))return BoardChoiceR24.NAME;\n        if(BoardEpochR24.OP.equals(law))return BoardEpochR24.NAME;\n","    static String label(String law){\n        if(BoardEpochR24.OP.equals(law))return BoardEpochR24.NAME;\n");
            body=revert369(body,"        if(PATH.equals(law))return \"I07\";\n        if(SWITCH.equals(law)||BoardEpochR24.kind(law))return \"I06\";\n        throw new IllegalArgumentException(\"SEQUENCE_LAW\");\n","        if(PATH.equals(law))return \"I07\";\n        if(SWITCH.equals(law)||BoardEpochR24.OP.equals(law))return \"I06\";\n        throw new IllegalArgumentException(\"SEQUENCE_LAW\");\n");
            body=revert369(body,"    static boolean supports(String law){\n        return LINK.equals(law)||PATH.equals(law)||SWITCH.equals(law)||BoardEpochR24.kind(law);\n    }\n","    static boolean supports(String law){\n        return LINK.equals(law)||PATH.equals(law)||SWITCH.equals(law)||BoardEpochR24.OP.equals(law);\n    }\n");
        }
        if("EpochFitNoteR24".equals(name)){
            body=revert369(body,"    }\n    static void compare(StringBuilder out,Map<String,Object> m,int proposals,int fit){\n        if(!m.containsKey(PAIRS)){check(fit==0&&proposals==0);return;}\n        var records=list(m.get(PAIRS),proposals);check(proposals>0&&records.size()==proposals);\n        int n=0,total=0,win=0,loss=0;\n        var applied=new double[EpochFilterR24.N];var changed=new int[BoardChoiceR24.REF];\n        var good=changed.clone();var bad=changed.clone();\n        for(Object obj:records){\n            var z=list(obj,7);check(z.size()==7&&BoardChoiceR24.ABI.equals(z.get(0)));\n            int rows=val(z,1,10000),moved=val(z,2,10*rows),won=val(z,3,moved),lost=val(z,4,moved-won);\n            n+=rows;total+=moved;win+=won;loss+=lost;\n            add(z.get(5),rows,applied);\n            var bySource=list(z.get(6),changed.length);check(bySource.size()==changed.length);\n            for(int j=0;j<changed.length;j++){\n                var item=list(bySource.get(j),3);check(item.size()==3);\n                int d=val(item,0,rows*10),a=val(item,1,d),b=val(item,2,d-a);\n                changed[j]+=d;good[j]+=a;bad[j]+=b;\n            }\n        }\n        check(n==fit);\n        out.append(\"\\n三号码对照 · \").append(n).append(\" 期 · 十位逐位比较\");\n        if(n==0)return;\n        out.append(\"\\n重新组合 \").append(total).append(\" 个位置 · 多中 \").append(win)\n            .append(\" · 少中 \").append(loss).append(\" · 持平 \").append(total-win-loss);\n        out.append(\"\\n以下是各来源单独对照原组合的净变化和实际分配权重\");\n        String[] names={\"10 期\",\"100 期\",\"1,000 期\",\"4,096 期\",\"跨期迁移\",\"片段检索\"};\n        for(int j=0;j<changed.length;j++){\n            out.append(\"\\n\").append(names[j]).append(\" · 改组 \").append(changed[j]).append(\" · 净中 \");\n            if(good[j]>bad[j])out.append(\"+\");\n            out.append(good[j]-bad[j]).append(\" · \").append(percent(applied[j],n));\n        }\n        out.append(\"\\n保留原分配 \").append(percent(applied[BoardChoiceR24.REF],n));\n        out.append(\"\\n仅作训练对照，十个位置不计十次出手，各来源不可相加。\");\n    }\n}\n","    }\n}\n");
            body=revert369(body,"        if(!records.isEmpty())note.put(KEY,records);\n        if(!paired.isEmpty())note.put(PAIRS,paired);\n    }\n","        if(!records.isEmpty())note.put(KEY,records);\n    }\n");
            body=revert369(body,"            check(val(m,1,10000)==count(trial,\"assignmentFit\",10000));\n            if(BoardChoiceR24.OP.equals(trial.get(\"domain\"))){\n                var keys=list(trial.get(PAIRS),7);\n                check(val(keys,1,10000)==val(m,1,10000));\n                paired.add(keys);\n            }else check(!trial.containsKey(PAIRS));\n            records.add(m);\n","            check(val(m,1,10000)==count(trial,\"assignmentFit\",10000));\n            records.add(m);\n");
            body=revert369(body,"            if(!trial.containsKey(KEY)||!\"PROPOSED\".equals(trial.get(\"state\"))||trial.get(\"policy\")==null)continue;\n            check(\"H_TRAIN\".equals(trial.get(\"scope\"))&&BoardEpochR24.kind(String.valueOf(trial.get(\"domain\")))&&\n                    \"I06\".equals(trial.get(\"family\"))&&count(trial,\"positions\",1023)==1023&&\n","            if(!trial.containsKey(KEY)||!\"PROPOSED\".equals(trial.get(\"state\"))||trial.get(\"policy\")==null)continue;\n            check(\"H_TRAIN\".equals(trial.get(\"scope\"))&&OP.equals(trial.get(\"domain\"))&&\n                    \"I06\".equals(trial.get(\"family\"))&&count(trial,\"positions\",1023)==1023&&\n");
            body=revert369(body,"    }\n    static final String PAIRS=\"jointK3FitR24\";\n    static List<Object> record(BoardEpochR24 model){\n        var q=model.choice;\n        if(!q.ledger.pending.isEmpty()||q.ledger.received!=model.forecasts||\n                q.ledger.reordered!=model.filter.reordered)throw new IllegalStateException(\"R24_K3_OPEN_FIT\");\n        var entries=new ArrayList<Object>();\n        for(int h=0;h<BoardChoiceR24.REF;h++)entries.add(Arrays.asList(q.changes[h],q.won[h],q.lost[h]));\n        return Arrays.asList(BoardChoiceR24.ABI,model.forecasts,q.moved,q.better,q.worse,values(q.applied),entries);\n    }\n    static void publish(Map<String,Object> note,Object studies){\n        if(!(studies instanceof List))return;\n        var records=new ArrayList<Object>();var paired=new ArrayList<Object>();\n        for(Object item:(List<?>)studies){\n","    }\n    static void publish(Map<String,Object> note,Object studies){\n        if(!(studies instanceof List))return;\n        var records=new ArrayList<Object>();\n        for(Object item:(List<?>)studies){\n");
        }
        if("IdeaI06RegimeSwitchR27".equals(name)){
            body=revert369(body,"    public PolicySpecR27 generate(StatsR27.SplitMix r, IdeaFamilyR27.Context ctx) {\n        if(ctx!=null&&ctx.board!=null)return ctx.board.induce(r,BoardChoiceR24.OP);\n        int tp = IdeaFamilyR27.Grow.pos(r);\n","    public PolicySpecR27 generate(StatsR27.SplitMix r, IdeaFamilyR27.Context ctx) {\n        if(ctx!=null&&ctx.board!=null)return ctx.board.induce(r,BoardEpochR24.OP);\n        int tp = IdeaFamilyR27.Grow.pos(r);\n");
        }
        if("PolicyAstR27".equals(name)){
            body=revert369(body,"            case BoardTriplesR24.OP:\n            case BoardSequenceR24.LINK:case BoardSequenceR24.PATH:case BoardSequenceR24.SWITCH:case BoardEpochR24.OP:case BoardChoiceR24.OP:\n            case BoardBlendR24.OP:\n","            case BoardTriplesR24.OP:\n            case BoardSequenceR24.LINK:case BoardSequenceR24.PATH:case BoardSequenceR24.SWITCH:case BoardEpochR24.OP:\n            case BoardBlendR24.OP:\n");
        }
        if("PolicySpecR27".equals(name)){
            body=revert369(body,"            if(BoardEpochR24.member(ast))m.put(\"jointEpochs\",BoardEpochR24.ABI);\n            if(BoardChoiceR24.member(ast))m.put(\"jointK3Comparison\",BoardChoiceR24.ABI);\n            if(BoardNeuralR24.member(ast))m.put(\"jointAtomNet\",BoardNeuralR24.ABI);\n","            if(BoardEpochR24.member(ast))m.put(\"jointEpochs\",BoardEpochR24.ABI);\n            if(BoardNeuralR24.member(ast))m.put(\"jointAtomNet\",BoardNeuralR24.ABI);\n");
        }
        return body.getBytes(UTF_8);
    }
    @Test public void jointArchiveGeneration406IsPinned() throws Exception {
        Path root=R27TestSupport.root().toPath().resolve(ROOT+"strategyv2");
        String[][] reviewed={
                {"BoardChoiceR24","f713ab31bac7e970e67861c3a541d09d8212d6a1c0372eead4c3bbf07509178f"},
                {"BoardEpochR24","87c74d4d7b6097992e5a814da8fc5efea8cbcfd5b28941be577de1da3d7fcf9a"},
                {"BoardFieldR24","2e45ccbaea22ab6d85fb1b45bae4c7ee59d3fb0a1c2c13b72ebe570b08c71925"},
                {"BoardGrowthR24","f64429f4c408762e2a8df3560f704da567dc40a08ac89e070e36ff3c2a23b338"},
                {"BoardProcessNoteR24","ceda05a1e41eca47e0f21d1a272b16aaa28a3d6e4628d4dd6e39472a58cdaf57"},
                {"BoardProgramR24","1a1c3f7dc2a238fbd55a6a33e5cdadc850fa9116a45ab071a83e416d6a5d9e4e"},
                {"BoardSequenceR24","3659a7e6cfe4abfc51e50749b8314992757c4c3cd1f5616d8276c81140ced096"},
                {"EpochFitNoteR24","8266004d05a3fdc78fa7f42fc238b474b068ced7fe0975b1abd7b4afd0c71a1c"},
                {"IdeaI06RegimeSwitchR27","fafcae4d149a3a7feb22c7a54a7f4c4176b984185cedfbe6e73fb4d14d54e5ca"},
                {"PolicyAstR27","dceb381772a0811bfe73f2f5f7ff899de8b2822227f0e4203568148ddf3c77d8"},
                {"PolicySpecR27","253e82c60d6daccd6a04b80eeea36874863381a932c59892aaacfbf3dda36eb3"}
        };
        for(String[] x:reviewed){
            byte[] source=ReviewedDelta35Test.from414("strategyv2/"+x[0],Files.readAllBytes(root.resolve(x[0]+".java")));
            source=before414(x[0],source);
            source=before413(x[0],source);
            source=before412(x[0],source);
            source=before411(x[0],source);
            source=before410(x[0],source);
            source=before409(x[0],source);
            source=before408(x[0],source);
            source=before407(x[0],source);
            assertEquals(x[0],x[1],StatsR27.sha256(source));
            source[source.length/2]^=1;
            assertNotEquals(x[1],StatsR27.sha256(source));
        }
    }

    private static byte[] before407(String name,byte[] src){
        String body=new String(src,UTF_8);
        if("BoardFieldR24".equals(name)){
            body=revert369(body,"                        alignment instanceof BoardProcessR24?((BoardProcessR24)alignment).shares(alpha):alpha;\n                tape.last=new Frame(t,d.ordinals[t],physical,receipts,p,rank,q.masks,shown,version,BoardReferenceR24.capture(q),\n                        BoardChoiceProofR24.capture(q,epoch));\n            }\n","                        alignment instanceof BoardProcessR24?((BoardProcessR24)alignment).shares(alpha):alpha;\n                tape.last=new Frame(t,d.ordinals[t],physical,receipts,p,rank,q.masks,shown,version,BoardReferenceR24.capture(q));\n            }\n");
            body=revert369(body,"              BoardReferenceR24 prior){\n            this(t,o,chosen,count,p,rank,k,a,session,prior,null);\n        }\n        Frame(int t,long o,int chosen,int count,double[] p,double[] rank,int[] k,double[] a,long session,\n              BoardReferenceR24 prior,BoardChoiceProofR24 proof){\n            reference=prior;comparison=proof;\n            index=t;ordinal=o;selected=chosen;settled=count;modelVersion=session;\n","              BoardReferenceR24 prior){\n            reference=prior;\n            index=t;ordinal=o;selected=chosen;settled=count;modelVersion=session;\n");
            body=revert369(body,"        final BoardReferenceR24 reference;\n        final BoardChoiceProofR24 comparison;\n        Frame(int t,long o,int chosen,int count,double[] p,double[] rank,int[] k,double[] a){\n","        final BoardReferenceR24 reference;\n        Frame(int t,long o,int chosen,int count,double[] p,double[] rank,int[] k,double[] a){\n");
        }
        if("BoardOriginalR24".equals(name)){
            body=revert369(body,"                if(!page.accepts(item)){page.valid.remove(f.issue);continue;}\n                if(receipts!=null)receipts.add(new BoardReceiptR24(frame,item,BoardReferenceR24.read(q,frame.selected),\n                        owner.choice?BoardChoiceProofR24.read(q,frame):null));\n                if(page.last==null){page.last=frame;page.latest=f.issue;}\n","                if(!page.accepts(item)){page.valid.remove(f.issue);continue;}\n                if(receipts!=null)receipts.add(new BoardReceiptR24(frame,item,BoardReferenceR24.read(q,frame.selected)));\n                if(page.last==null){page.last=frame;page.latest=f.issue;}\n");
            body=revert369(body,"        for(RankedResultR24.Observation x:rows)wanted.put(x.issue,x);\n        String sql=BoardChoiceProofR24.join(db,BoardReferenceR24.withReference(db,SELECT),receipts!=null&&owner.choice);\n        try(Cursor q=db.rawQuery(sql+\"AND f.target_ordinal<? ORDER BY f.target_ordinal DESC LIMIT ?\",\n                new String[]{id,String.valueOf(before),String.valueOf(rows.size())},cancel)){\n","        for(RankedResultR24.Observation x:rows)wanted.put(x.issue,x);\n        try(Cursor q=db.rawQuery(BoardReferenceR24.withReference(db,SELECT)+\"AND f.target_ordinal<? ORDER BY f.target_ordinal DESC LIMIT ?\",\n                new String[]{id,String.valueOf(before),String.valueOf(rows.size())},cancel)){\n");
            body=revert369(body,"        if(f.reference!=null)f.reference.append(q,id,t,proof,site);\n        if(f.comparison!=null)f.comparison.append(q,f,id,t,proof);\n    }\n","        if(f.reference!=null)f.reference.append(q,id,t,proof,site);\n    }\n");
        }
        if("BoardReceiptR24".equals(name)){
            body=revert369(body,"    public int opened(int row){return permutation==null?0:permutation[row];}\n    public boolean paired(){return contrast!=null;}\n    public String pairedSets(boolean reveal){\n        if(contrast==null)return \"本期没有可核实的改组前原件。\";\n        return contrast.selected(position-1,reveal&&settled?actual:0,selected[position-1]);\n    }\n    public String pairedDetail(boolean reveal){\n        return contrast==null?\"\":contrast.detail(position-1,selected,reveal&&settled?permutation:null);\n    }\n    public String prior(){\n","    public int opened(int row){return permutation==null?0:permutation[row];}\n    public String prior(){\n");
            body=revert369(body,"    }\n    public String weights(){return weights(false);}\n    public String weights(boolean renewal){\n        var text=new StringBuilder(renewal?\"分段半衰期权重\":\"当期学习权重\");\n        for(int h=0;h<scale.length;h++){\n","    }\n    public String weights(){\n        var text=new StringBuilder(\"当期学习权重\");\n        for(int h=0;h<scale.length;h++){\n");
            body=revert369(body,"    BoardReceiptR24(BoardFieldR24.Frame board,RankedResultR24.Observation fact,BoardReferenceR24 earlier){\n        this(board,fact,earlier,board.comparison);\n    }\n    BoardReceiptR24(BoardFieldR24.Frame board,RankedResultR24.Observation fact,BoardReferenceR24 earlier,\n                    BoardChoiceProofR24 frozen){\n        contrast=frozen;\n        reference=earlier!=null&&earlier.valid(board.selected)?earlier:null;\n","    BoardReceiptR24(BoardFieldR24.Frame board,RankedResultR24.Observation fact,BoardReferenceR24 earlier){\n        reference=earlier!=null&&earlier.valid(board.selected)?earlier:null;\n");
            body=revert369(body,"    private final BoardReferenceR24 reference;\n    private final BoardChoiceProofR24 contrast;\n    BoardReceiptR24(BoardFieldR24.Frame board,RankedResultR24.Observation fact){\n","    private final BoardReferenceR24 reference;\n    BoardReceiptR24(BoardFieldR24.Frame board,RankedResultR24.Observation fact){\n");
        }
        if("BoardReferenceR24".equals(name)){
            body=revert369(body,"    static BoardReferenceR24 read(Cursor c,int chosen){\n        if((c.getColumnCount()!=26&&c.getColumnCount()!=28)||!RankedResultR24.exact(c,21,24)||c.isNull(25))return null;\n        for(int k=21;k<=24;k++)if(c.getLong(k)!=c.getInt(k))return null;\n","    static BoardReferenceR24 read(Cursor c,int chosen){\n        if(c.getColumnCount()!=26||!RankedResultR24.exact(c,21,24)||c.isNull(25))return null;\n        for(int k=21;k<=24;k++)if(c.getLong(k)!=c.getInt(k))return null;\n");
        }
        if("FormulaDescriptionR24".equals(name)){
            body=revert369(body,"        board=BoardProgramR24.root(p);\n        choice=board&&!BoardBlendR24.blend(p.ast)&&BoardChoiceR24.member(p.ast);\n        renewal=board&&!BoardBlendR24.blend(p.ast)&&BoardEpochR24.member(p.ast);\n        contextLength=board?BoardProgramR24.need(p.ast):0;\n","        board=BoardProgramR24.root(p);\n        contextLength=board?BoardProgramR24.need(p.ast):0;\n");
            body=revert369(body,"    }\n    public final boolean board,choice,renewal;\n    public String site(){return board?\"十位联选\":\"第 \"+position+\" 位\";}\n","    }\n    public final boolean board;\n    public String site(){return board?\"十位联选\":\"第 \"+position+\" 位\";}\n");
        }
        if("SchemaR27".equals(name)){
            body=revert369(body,"        FreezeReturnR24.immutable(BoardReferenceR24.TABLE,\"DELETE\"),\n        BoardChoiceProofR24.CREATE,BoardChoiceProofR24.GUARD,\n        FreezeReturnR24.immutable(BoardChoiceProofR24.TABLE,\"INSERT\"),\n        FreezeReturnR24.immutable(BoardChoiceProofR24.TABLE,\"UPDATE\"),\n        FreezeReturnR24.immutable(BoardChoiceProofR24.TABLE,\"DELETE\"),\n        FreezeReturnR24.CREATE_STAMP,FreezeReturnR24.CREATE_RESULT,\n","        FreezeReturnR24.immutable(BoardReferenceR24.TABLE,\"DELETE\"),\n        FreezeReturnR24.CREATE_STAMP,FreezeReturnR24.CREATE_RESULT,\n");
        }
        return body.getBytes(UTF_8);
    }
    @Test public void jointArchiveGeneration407IsPinned() throws Exception {
        Path root=R27TestSupport.root().toPath().resolve(ROOT+"strategyv2");
        String[][] reviewed={
                {"BoardChoiceProofR24","cdcecebbc97eb16af771899194aba38c79396e9f8ac6527f8502184b61cb52ba"},
                {"BoardFieldR24","449ab5e981f3f09c491653dabf38a29fc681fa61244bc4ebf2526ebbf3e70a9f"},
                {"BoardOriginalR24","1ceea77cbd18923a43c595bece0f30893f6b273fca1a410db0236aead65298e3"},
                {"BoardReceiptR24","5cfba484fe68c57805749df10460bfd54a98e14ed5340d1589dbbfc0b2745d90"},
                {"BoardReferenceR24","818d394ee6098ae679718a8e63e51d30d199daf70c583fd5c70559d08258b045"},
                {"FormulaDescriptionR24","5648b5e35f73c2842928a0b2ee806b8bcb12689632749df74df817c5b2e29dc8"},
                {"SchemaR27","256c68d2874e50e7a7f773b28a632c454a9e4fc1b5eb3d6559b397d45a03b108"}
        };
        for(String[] x:reviewed){
            byte[] source=ReviewedDelta35Test.from414("strategyv2/"+x[0],Files.readAllBytes(root.resolve(x[0]+".java")));
            source=before414(x[0],source);
            source=before413(x[0],source);
            source=before412(x[0],source);
            source=before411(x[0],source);
            source=before410(x[0],source);
            source=before409(x[0],source);
            source=before408(x[0],source);
            assertEquals(x[0],x[1],StatsR27.sha256(source));
            source[source.length/2]^=1;
            assertNotEquals(x[1],StatsR27.sha256(source));
        }
    }

    private static byte[] before408(String name,byte[] src){
        String body=new String(src,UTF_8);
        if("BoardAxisReceiptR24".equals(name)){
            body=revert369(body,"            else{\n                long price=BoardFieldR24.WORK;\n                if(BoardJourneyR24.direct(PolicyAstR27.parse(p.attempt)))price+=BoardJourneyR24.COST;\n                check(ResearchSignalR24.number(m.get(\"axisReplayUnits\"))==2L*price*(end-start));\n                var race=row(m.get(BoardRaceR24.KEY));\n","            else{\n                check(ResearchSignalR24.number(m.get(\"axisReplayUnits\"))==2L*BoardFieldR24.WORK*(end-start));\n                var race=row(m.get(BoardRaceR24.KEY));\n");
            body=revert369(body,"        if(stage<7)check(p.attempt.isEmpty());\n        else check(PolicyAstR27.leaf(law,p.row,p.column).toString().equals(p.attempt)||\n                PolicyAstR27.leaf(law,BoardJourneyR24.TAG|p.row,p.column).toString().equals(p.attempt));\n        return p;\n","        if(stage<7)check(p.attempt.isEmpty());\n        else check(PolicyAstR27.leaf(law,p.row,p.column).toString().equals(p.attempt));\n        return p;\n");
        }
        if("BoardBlendR24".equals(name)){
            body=revert369(body,"    static int replaceAxis(int inherited,int source,int alternative){\n        int x=substitute(BoardJourneyR24.raw(inherited),BoardJourneyR24.raw(source),BoardJourneyR24.raw(alternative));\n        return x>=0&&inherited>=BoardJourneyR24.TAG?BoardJourneyR24.TAG|x:x;\n    }\n    private static int substitute(int inherited,int source,int alternative){\n        if(source==alternative)return -1;\n","    static int replaceAxis(int inherited,int source,int alternative){\n        if(source==alternative)return -1;\n");
        }
        if("BoardFieldR24".equals(name)){
            body=revert369(body,"            long base=storage(end,peak,BoardMotifR24.member(n),BoardCohortR24.member(n),BoardInnovationR24.member(n));\n            if(BoardJourneyR24.direct(n))base+=BoardJourneyR24.bytes(peak);\n            if(BoardEpochR24.member(n))base+=BoardEpochR24.EXTRA+BoardEpochR24.TICKET*(peak+3L);\n","            long base=storage(end,peak,BoardMotifR24.member(n),BoardCohortR24.member(n),BoardInnovationR24.member(n));\n            if(BoardEpochR24.member(n))base+=BoardEpochR24.EXTRA+BoardEpochR24.TICKET*(peak+3L);\n");
            body=revert369(body,"                return null;\n            }\n            if(BoardJourneyR24.direct(node)){\n                if(journey==null)journey=new BoardJourneyR24();\n                journey.history.advance(d,t);\n            }\n","                return null;\n            }\n");
            body=revert369(body,"                bank[h].distribution(q,relation,pool,h*CELL);\n                if(journey!=null)journey.bank[h].apply(q.travel,h,q.predictions);\n                for(int k=0;k<CELL;k++)p[k]+=alpha[h]*q.predictions[h*CELL+k];\n","                bank[h].distribution(q,relation,pool,h*CELL);\n                for(int k=0;k<CELL;k++)p[k]+=alpha[h]*q.predictions[h*CELL+k];\n");
            body=revert369(body,"            }\n            if(journey!=null)journey.prepare(q,d);\n            Arrays.fill(p,0.);\n","            }\n            Arrays.fill(p,0.);\n");
            body=revert369(body,"            }\n            if(journey!=null)journey.reveal(q,y,t);\n            if(match!=null)match.settle(q,y,t);\n","            }\n            if(match!=null)match.settle(q,y,t);\n");
            body=revert369(body,"        void reset(){\n            receipts=prior=0;journey=null;\n            if(BoardBlendR24.blend(node)){\n","        void reset(){\n            receipts=prior=0;\n            if(BoardBlendR24.blend(node)){\n");
            body=revert369(body,"        BoardEpochR24 epoch;\n        BoardJourneyR24 journey;\n        BoardPreferenceR24 preference;\n","        BoardEpochR24 epoch;\n        BoardPreferenceR24 preference;\n");
            body=revert369(body,"    static final class Ticket {\n        BoardJourneyR24.Stamp travel;\n        int issued;\n","    static final class Ticket {\n        int issued;\n");
        }
        if("BoardGrowthR24".equals(name)){
            body=revert369(body,"            long units=(BoardChoiceR24.OP.equals(law)?BoardChoiceR24.COST:BoardEpochR24.OP.equals(law)?BoardEpochR24.COST:BoardInnovationR24.OP.equals(law)?BoardInnovationR24.COST:BoardAdaptiveR24.supports(law)||BoardAssignmentR24.kind(law)||BoardProcessR24.supports(law)?32768L:structured(law)?24576L:7168L)*n;\n            units+=BoardJourneyR24.arms(parent.ast)*BoardJourneyR24.COST*n;\n            units+=(BoardSignalR24.member(parent.ast)?BoardSignalR24.WORK:512L)*n;\n","            long units=(BoardChoiceR24.OP.equals(law)?BoardChoiceR24.COST:BoardEpochR24.OP.equals(law)?BoardEpochR24.COST:BoardInnovationR24.OP.equals(law)?BoardInnovationR24.COST:BoardAdaptiveR24.supports(law)||BoardAssignmentR24.kind(law)||BoardProcessR24.supports(law)?32768L:structured(law)?24576L:7168L)*n;\n            units+=(BoardSignalR24.member(parent.ast)?BoardSignalR24.WORK:512L)*n;\n");
            body=revert369(body,"        // including the immutable equal-weight rival in the same pass.\n        long cost=(3L*(BoardEpochR24.units(origin)+BoardJourneyR24.arms(origin)*BoardJourneyR24.COST)+(BoardSignalR24.member(origin)?2L*BoardSignalR24.WORK:0)+\n                (BoardMatchedR24.member(origin)?32768L:0)+PermutationCreditR24.arms(origin)*PermutationCreditR24.WORK)*n;\n","        // including the immutable equal-weight rival in the same pass.\n        long cost=(3L*BoardEpochR24.units(origin)+(BoardSignalR24.member(origin)?2L*BoardSignalR24.WORK:0)+\n                (BoardMatchedR24.member(origin)?32768L:0)+PermutationCreditR24.arms(origin)*PermutationCreditR24.WORK)*n;\n");
            body=revert369(body,"            // grant keeps the original, already measured assignment law.\n            long readoutCost=BoardJourneyR24.COST*n+(BoardChoiceR24.OP.equals(best.n.op)?BoardChoiceR24.COST:BoardEpochR24.OP.equals(best.n.op)?BoardEpochR24.COST:BoardInnovationR24.OP.equals(best.n.op)?BoardInnovationR24.COST:BoardAdaptiveR24.supports(best.n.op)||BoardAssignmentR24.kind(best.n.op)||BoardProcessR24.supports(best.n.op)?32768L:structured(best.n.op)?24576L:7168L)*n;\n            if(fromField)trial.put(\"observationPathWon\",BoardJourneyR24.raw(best.n.ints[0])==grow(0,a));\n            Node program=best.n;\n","            // grant keeps the original, already measured assignment law.\n            long readoutCost=(BoardChoiceR24.OP.equals(best.n.op)?BoardChoiceR24.COST:BoardEpochR24.OP.equals(best.n.op)?BoardEpochR24.COST:BoardInnovationR24.OP.equals(best.n.op)?BoardInnovationR24.COST:BoardAdaptiveR24.supports(best.n.op)||BoardAssignmentR24.kind(best.n.op)||BoardProcessR24.supports(best.n.op)?32768L:structured(best.n.op)?24576L:7168L)*n;\n            if(fromField)trial.put(\"observationPathWon\",best.n.ints[0]==grow(0,a));\n            Node program=best.n;\n");
            body=revert369(body,"                    else{\n                        long comparison=2L*work*n;\n                        if(!budget.quoteR24(comparison,comparison,false)||!budget.reserveComparisonR24(family,comparison)){\n","                    else{\n                        long comparison=2L*BoardInnovationR24.COST*n;\n                        if(!budget.quoteR24(comparison,comparison,false)||!budget.reserveComparisonR24(family,comparison)){\n");
            body=revert369(body,"            }else{\n                int j=BoardJourneyR24.raw(other.ast.ints[0]),k=other.ast.ints[1];\n                submit(list,POOL,x,k,parent,other);\n","            }else{\n                int j=other.ast.ints[0],k=other.ast.ints[1];\n                submit(list,POOL,x,k,parent,other);\n");
            body=revert369(body,"                int v=other==null?y:other.ast.ints[1];\n                int w=other==null?x:BoardJourneyR24.raw(other.ast.ints[0]);\n                if(parent==null&&(pair!=null||BoardGeometryR24.supports(law)||BoardSequenceR24.supports(law)||BoardAdaptiveR24.ORBIT.equals(law)||BoardProcessR24.supports(law)||BoardAssignmentR24.kind(law))){\n","                int v=other==null?y:other.ast.ints[1];\n                int w=other==null?x:other.ast.ints[0];\n                if(parent==null&&(pair!=null||BoardGeometryR24.supports(law)||BoardSequenceR24.supports(law)||BoardAdaptiveR24.ORBIT.equals(law)||BoardProcessR24.supports(law)||BoardAssignmentR24.kind(law))){\n");
            body=revert369(body,"            int u=extend(0,a);\n            int x=parent==null?0:BoardJourneyR24.raw(parent.ast.ints[0]),y=parent==null?0:parent.ast.ints[1];\n            if(expert&&BoardBlendR24.blend(parent.ast)){\n                x=BoardJourneyR24.raw(BoardBlendR24.arm(parent.ast,0).ints[0]);\n                y=BoardBlendR24.arm(parent.ast,1).ints[1];\n","            int u=extend(0,a);\n            int x=parent==null?0:parent.ast.ints[0],y=parent==null?0:parent.ast.ints[1];\n            if(expert&&BoardBlendR24.blend(parent.ast)){\n                x=BoardBlendR24.arm(parent.ast,0).ints[0];\n                y=BoardBlendR24.arm(parent.ast,1).ints[1];\n");
            body=revert369(body,"        var claim=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,\n                BoardJourneyR24.bytes(new BoardQueueR24(c.data,end).peak(1))+\n                (BoardEpochR24.kind(law)?BoardEpochR24.reserve(c.data,end):0L)+\n","        var claim=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,\n                (BoardEpochR24.kind(law)?BoardEpochR24.reserve(c.data,end):0L)+\n");
            body=revert369(body,"                        parent.policyHash().equals(other.policyHash())))return null;\n        long work=BoardJourneyR24.COST+(BoardChoiceR24.OP.equals(law)?BoardChoiceR24.COST:BoardEpochR24.OP.equals(law)?BoardEpochR24.COST:BoardInnovationR24.OP.equals(law)?BoardInnovationR24.COST:BoardFieldR24.WORK);\n        long units=2L*(law==null?5L:3L)*work*n;\n","                        parent.policyHash().equals(other.policyHash())))return null;\n        long work=BoardChoiceR24.OP.equals(law)?BoardChoiceR24.COST:BoardEpochR24.OP.equals(law)?BoardEpochR24.COST:BoardInnovationR24.OP.equals(law)?BoardInnovationR24.COST:BoardFieldR24.WORK;\n        long units=2L*(law==null?5L:3L)*work*n;\n");
            body=revert369(body,"        if(q<0)q=extend(w,-edge);\n        return q<0?extend(w>=BoardJourneyR24.TAG?BoardJourneyR24.TAG:0,edge):q;\n    }\n    private void submit(List<Proposal> list,String law,int a,int b,PolicySpecR27 parent,PolicySpecR27 other){\n        if(a<0||b<0)return;\n        Node n=leaf(law,BoardJourneyR24.TAG|a,b);\n        if(!valid(n)||used.contains(n.toString())||parent!=null&&n.equals(underlying(parent.ast))\n","        if(q<0)q=extend(w,-edge);\n        return q<0?extend(0,edge):q;\n    }\n    private void submit(List<Proposal> list,String law,int a,int b,PolicySpecR27 parent,PolicySpecR27 other){\n        Node n=leaf(law,a,b);\n        if(!valid(n)||used.contains(n.toString())||parent!=null&&n.equals(underlying(parent.ast))\n");
        }
        if("BoardProcessNoteR24".equals(name)){
            body=revert369(body,"        BoardAxisReceiptR24.append(out,m);\n        JourneyReportR24.append(out,m);\n        EpochFitNoteR24.append(out,m,segments,measurements);\n","        BoardAxisReceiptR24.append(out,m);\n        EpochFitNoteR24.append(out,m,segments,measurements);\n");
            body=revert369(body,"        BoardRaceR24.publish(note,studies);\n        JourneyReportR24.publish(note,studies);\n        EpochFitNoteR24.publish(note,studies);\n","        BoardRaceR24.publish(note,studies);\n        EpochFitNoteR24.publish(note,studies);\n");
            body=revert369(body,"    static void measured(Map<String,Object> trial,BoardFieldR24.Stream selected){\n        if(selected.journey!=null)trial.put(BoardJourneyR24.KEY,JourneyReportR24.record(selected));\n        if(selected.epoch!=null){\n","    static void measured(Map<String,Object> trial,BoardFieldR24.Stream selected){\n        if(selected.epoch!=null){\n");
        }
        if("BoardProgramR24".equals(name)){
            body=revert369(body,"    static void map(ReplayDatasetR27 d,int t,int word,int[] out,int[] scratch){\n        word=BoardJourneyR24.raw(word);\n        for(int i=0;i<K;i++)out[i]=i;\n","    static void map(ReplayDatasetR27 d,int t,int word,int[] out,int[] scratch){\n        for(int i=0;i<K;i++)out[i]=i;\n");
            body=revert369(body,"                EXCHANGE.equals(n.op)?\"置换对比网络\":COMPATIBLE.equals(n.op)?\"双边分配协同\":\"双路径联合匹配\";\n        return  \"十位联选 · \"+law+(BoardJourneyR24.direct(n)?\" · 整盘迁移 · \":\" · \")+shape(n.ints[0],true)+\" / \"+shape(n.ints[1],true);\n    }\n","                EXCHANGE.equals(n.op)?\"置换对比网络\":COMPATIBLE.equals(n.op)?\"双边分配协同\":\"双路径联合匹配\";\n        return \"十位联选 · \"+law+\" · \"+shape(n.ints[0],true)+\" / \"+shape(n.ints[1],true);\n    }\n");
            body=revert369(body,"        String a=shape(n.ints[0],false),b=shape(n.ints[1],false);\n        return (BoardJourneyR24.direct(n)?\"TEN_TRAJECTORY_\":\"TEN_\")+n.op.toUpperCase(Locale.ROOT)+\"(\"+a+\",\"+b+\n                (broad?\"\":BoardJourneyR24.raw(n.ints[0])==n.ints[1]?\",COUPLED\":\",SEPARATE\")+\")\";\n    }\n","        String a=shape(n.ints[0],false),b=shape(n.ints[1],false);\n        return \"TEN_\"+n.op.toUpperCase(Locale.ROOT)+\"(\"+a+\",\"+b+\n                (broad?\"\":n.ints[0]==n.ints[1]?\",COUPLED\":\",SEPARATE\")+\")\";\n    }\n");
            body=revert369(body,"    static String shape(int w,boolean text){\n        w=BoardJourneyR24.raw(w);\n        if(w==0)return text?\"原坐标\":\"I\";\n","    static String shape(int w,boolean text){\n        if(w==0)return text?\"原坐标\":\"I\";\n");
            body=revert369(body,"        if(BoardBlendR24.blend(n))return Math.max(need(BoardBlendR24.arm(n,0)),need(BoardBlendR24.arm(n,1)));\n        return Math.max(BoardJourneyR24.direct(n)?3:1,Math.max(depth(n.ints[0]),depth(n.ints[1])));\n    }\n","        if(BoardBlendR24.blend(n))return Math.max(need(BoardBlendR24.arm(n,0)),need(BoardBlendR24.arm(n,1)));\n        return Math.max(depth(n.ints[0]),depth(n.ints[1]));\n    }\n");
            body=revert369(body,"    static int symbols(int w){\n        w=BoardJourneyR24.raw(w);\n        int n=0;for(;w>0;w>>>=6)n++;return n;\n","    static int symbols(int w){\n        int n=0;for(;w>0;w>>>=6)n++;return n;\n");
            body=revert369(body,"    static int depth(int w){\n        w=BoardJourneyR24.raw(w);\n        int n=1;\n","    static int depth(int w){\n        int n=1;\n");
            body=revert369(body,"        if(n.ints.length!=2)return false;\n        int a=BoardJourneyR24.raw(n.ints[0]),b=n.ints[1];\n        if(!word(a)||!word(b))return false;\n","        if(n.ints.length!=2)return false;\n        int a=n.ints[0],b=n.ints[1];\n        if(!word(a)||!word(b))return false;\n");
            body=revert369(body,"    static int extend(int word,int symbol){\n        if(word>=BoardJourneyR24.TAG){\n            int x=extend(BoardJourneyR24.raw(word),symbol);\n            return x<0?x:BoardJourneyR24.TAG|x;\n        }\n        if(!word(word)||symbol==0||Math.abs((long)symbol)>MAX_LAG)return -1;\n","    static int extend(int word,int symbol){\n        if(!word(word)||symbol==0||Math.abs((long)symbol)>MAX_LAG)return -1;\n");
        }
        if("BoardTransferR24".equals(name)){
            body=revert369(body,"                var p=PolicyAstR27.parse(z.program);\n                check(valid(p)&&BoardInnovationR24.OP.equals(p.op)&&BoardJourneyR24.raw(p.ints[0])==lag&&p.ints[1]!=0);\n            }\n","                var p=PolicyAstR27.parse(z.program);\n                check(valid(p)&&BoardInnovationR24.OP.equals(p.op)&&p.ints[0]==lag&&p.ints[1]!=0);\n            }\n");
        }
        if("CreationBudgetR31".equals(name)){
            body=revert369(body,"                if(BoardProgramR24.kind(node.op))size+=(BoardBlendR24.blend(node)?3L:1L)*\n                        (BoardEpochR24.units(node)+BoardJourneyR24.arms(node)*BoardJourneyR24.COST);\n                size+=SiteContrastR24.arms(node)*SiteContrastR24.WORK;\n","                if(BoardProgramR24.kind(node.op))size+=(BoardBlendR24.blend(node)?3L:1L)*\n                        BoardEpochR24.units(node);\n                size+=SiteContrastR24.arms(node)*SiteContrastR24.WORK;\n");
        }
        if("FormulaDescriptionR24".equals(name)){
            body=revert369(body,"        board=BoardProgramR24.root(p);\n        journey=board&&BoardJourneyR24.arms(p.ast)>0;\n        choice=board&&!BoardBlendR24.blend(p.ast)&&BoardChoiceR24.member(p.ast);\n","        board=BoardProgramR24.root(p);\n        choice=board&&!BoardBlendR24.blend(p.ast)&&BoardChoiceR24.member(p.ast);\n");
            body=revert369(body,"    }\n    public final boolean board,choice,renewal,journey;\n    public String site(){return board?\"十位联选\":\"第 \"+position+\" 位\";}\n","    }\n    public final boolean board,choice,renewal;\n    public String site(){return board?\"十位联选\":\"第 \"+position+\" 位\";}\n");
            body=revert369(body,"        if(!board)return \"\";\n        if(journey)return \"至少连续 \"+contextLength+\" 期可见。每三期跟踪十个号码在各位置的两次完整移动。\\n10、100、1,000、4,096 期滑动窗口分别比较去向、先后次序、同步移动和后续迁移。缺期不跨接，按已开奖样本学习。\";\n        return \"输入需连续 \"+contextLength+\" 期 · 映射间隔只用于定位历史排列。\"\n","        if(!board)return \"\";\n        return \"输入需连续 \"+contextLength+\" 期 · 映射间隔只用于定位历史排列。\"\n");
        }
        if("OrderedMovementR24".equals(name)){
            body=revert369(body,"                var q=PolicyAstR27.leaf(law,code,0);\n                check(valid(q)&&(q.toString().equals(program)||\n                        PolicyAstR27.leaf(law,BoardJourneyR24.TAG|code,0).toString().equals(program)));\n            }else check((BUDGET.equals(state)||DEPTH.equals(state)||DUPLICATE.equals(state))&&program.isEmpty());\n","                var q=PolicyAstR27.leaf(law,code,0);\n                check(valid(q)&&q.toString().equals(program));\n            }else check((BUDGET.equals(state)||DEPTH.equals(state)||DUPLICATE.equals(state))&&program.isEmpty());\n");
        }
        if("PolicySpecR27".equals(name)){
            body=revert369(body,"        // formulas must continue to resolve to their original hashes.\n        return BoardProgramR24.root(this)&&BoardProgramR24.valid(ast)&&(BoardEpochR24.member(ast)||BoardAdaptiveR24.member(ast)||BoardProcessR24.member(ast)||BoardRoutingR24.member(ast)||BoardAssignmentR24.covers(ast)||BoardJourneyR24.arms(ast)>0);\n    }\n","        // formulas must continue to resolve to their original hashes.\n        return BoardProgramR24.root(this)&&BoardProgramR24.valid(ast)&&(BoardEpochR24.member(ast)||BoardAdaptiveR24.member(ast)||BoardProcessR24.member(ast)||BoardRoutingR24.member(ast)||BoardAssignmentR24.covers(ast));\n    }\n");
            body=revert369(body,"            m.put(\"requiredSuffix\",(long)BoardProgramR24.need(ast));\n            if(BoardJourneyR24.arms(ast)>0){\n                m.put(BoardJourneyR24.KEY,BoardJourneyR24.ABI);\n                m.put(\"movementWindows\",java.util.Arrays.asList(10L,100L,1000L,4096L));\n            }\n            m.put(\"positions\",1023L);\n","            m.put(\"requiredSuffix\",(long)BoardProgramR24.need(ast));\n            m.put(\"positions\",1023L);\n");
        }
        return body.getBytes(UTF_8);
    }
    @Test public void jointArchiveGeneration408IsPinned() throws Exception {
        Path root=R27TestSupport.root().toPath().resolve(ROOT+"strategyv2");
        String[][] reviewed={
                {"BoardAxisReceiptR24","8ef89cf01717bc2c2ed8ee9c818a989e9623cb29a77409153e041ea1bcea1119"},
                {"BoardBlendR24","81a06aa2b34b530b9a31b6d179d0bfb34912c6cced8509dc220569d7c36de29b"},
                {"BoardFieldR24","a88ed0e34e68396d4dac1020f28cd549c40d2d7e14854baa00b8a2a1cb5c9885"},
                {"BoardGrowthR24","37cb18aebf143b5ca2abb4f924e0ede07dc66fa962ff8beb869a8ada59788551"},
                {"BoardJourneyR24","2ff178aa064c33a466db6241efe24f65a0cfd0a5055e9961d2d06f622abe1f92"},
                {"BoardProcessNoteR24","7c3eb06a4b26b5af2c87ed9588c4b2a4781cd9ad9941b101832f4c97906ed8d6"},
                {"BoardProgramR24","bc48673ae33a45015d44d9e0f89c1fb411c2d769e88ed2100e980c80d6394196"},
                {"BoardTransferR24","e95115a6b0e431709fad814db92a2df9f9daa7e6c812473316b5e0f32d821aa4"},
                {"CreationBudgetR31","232e434cb9e4f79336a9a7267b8e47fbe50c3e9df059c878ccebff9a945741b0"},
                {"FormulaDescriptionR24","da40945f3efe01fdebd03b0e93de92cf8e9bced0e5f5bdd4d44cfd09c72d1500"},
                {"JourneyReportR24","64a95aea0eb53c806cf8a5a1fc74c8f873c26f6026aa04f7500513790bef80a0"},
                {"OrderedMovementR24","381ebfcc60c15614d22a12456ec6532c14c86ad618ce5a05b9bbb50f97911377"},
                {"PolicySpecR27","b13327112abc8a810e55fc4b036e03a48107c89dcbabd558b813a9ebf168ae6a"}
        };
        for(String[] x:reviewed){
            byte[] source=ReviewedDelta35Test.from414("strategyv2/"+x[0],Files.readAllBytes(root.resolve(x[0]+".java")));
            source=before414(x[0],source);
            source=before413(x[0],source);
            source=before412(x[0],source);
            source=before411(x[0],source);
            source=before410(x[0],source);
            source=before409(x[0],source);
            assertEquals(x[0],x[1],StatsR27.sha256(source));
            source[source.length/2]^=1;
            assertNotEquals(x[1],StatsR27.sha256(source));
        }
    }

    private static byte[] before409(String name,byte[] src){
        String body=new String(src,UTF_8);
        if("BoardAxisReceiptR24".equals(name)){
            body=revert369(body,"                long price=BoardFieldR24.WORK;\n                price+=BoardScalePathR24.cost(PolicyAstR27.parse(p.attempt));\n                check(ResearchSignalR24.number(m.get(\"axisReplayUnits\"))==2L*price*(end-start));\n","                long price=BoardFieldR24.WORK;\n                if(BoardJourneyR24.direct(PolicyAstR27.parse(p.attempt)))price+=BoardJourneyR24.COST;\n                check(ResearchSignalR24.number(m.get(\"axisReplayUnits\"))==2L*price*(end-start));\n");
            body=revert369(body,"        else check(PolicyAstR27.leaf(law,p.row,p.column).toString().equals(p.attempt)||\n                PolicyAstR27.leaf(law,BoardJourneyR24.TAG|p.row,p.column).toString().equals(p.attempt)||\n                PolicyAstR27.leaf(law,BoardJourneyR24.TAG|p.row,BoardJourneyR24.TAG|p.column).toString().equals(p.attempt));\n        return p;\n","        else check(PolicyAstR27.leaf(law,p.row,p.column).toString().equals(p.attempt)||\n                PolicyAstR27.leaf(law,BoardJourneyR24.TAG|p.row,p.column).toString().equals(p.attempt));\n        return p;\n");
        }
        if("BoardFieldR24".equals(name)){
            body=revert369(body,"            if(BoardJourneyR24.direct(n))base+=BoardJourneyR24.bytes(peak);\n            if(BoardScalePathR24.active(n))base+=BoardScalePathR24.extra(peak);\n            if(BoardEpochR24.member(n))base+=BoardEpochR24.EXTRA+BoardEpochR24.TICKET*(peak+3L);\n","            if(BoardJourneyR24.direct(n))base+=BoardJourneyR24.bytes(peak);\n            if(BoardEpochR24.member(n))base+=BoardEpochR24.EXTRA+BoardEpochR24.TICKET*(peak+3L);\n");
            body=revert369(body,"            if(BoardJourneyR24.direct(node)){\n                if(journey==null)journey=new BoardJourneyR24(BoardScalePathR24.active(node));\n                journey.history.advance(d,t);\n","            if(BoardJourneyR24.direct(node)){\n                if(journey==null)journey=new BoardJourneyR24();\n                journey.history.advance(d,t);\n");
        }
        if("BoardGrowthR24".equals(name)){
            body=revert369(body,"            long units=(BoardChoiceR24.OP.equals(law)?BoardChoiceR24.COST:BoardEpochR24.OP.equals(law)?BoardEpochR24.COST:BoardInnovationR24.OP.equals(law)?BoardInnovationR24.COST:BoardAdaptiveR24.supports(law)||BoardAssignmentR24.kind(law)||BoardProcessR24.supports(law)?32768L:structured(law)?24576L:7168L)*n;\n            units+=BoardScalePathR24.cost(parent.ast)*n;\n            units+=(BoardSignalR24.member(parent.ast)?BoardSignalR24.WORK:512L)*n;\n","            long units=(BoardChoiceR24.OP.equals(law)?BoardChoiceR24.COST:BoardEpochR24.OP.equals(law)?BoardEpochR24.COST:BoardInnovationR24.OP.equals(law)?BoardInnovationR24.COST:BoardAdaptiveR24.supports(law)||BoardAssignmentR24.kind(law)||BoardProcessR24.supports(law)?32768L:structured(law)?24576L:7168L)*n;\n            units+=BoardJourneyR24.arms(parent.ast)*BoardJourneyR24.COST*n;\n            units+=(BoardSignalR24.member(parent.ast)?BoardSignalR24.WORK:512L)*n;\n");
            body=revert369(body,"        // including the immutable equal-weight rival in the same pass.\n        long cost=(3L*(BoardEpochR24.units(origin)+BoardScalePathR24.cost(origin))+(BoardSignalR24.member(origin)?2L*BoardSignalR24.WORK:0)+\n                (BoardMatchedR24.member(origin)?32768L:0)+PermutationCreditR24.arms(origin)*PermutationCreditR24.WORK)*n;\n","        // including the immutable equal-weight rival in the same pass.\n        long cost=(3L*(BoardEpochR24.units(origin)+BoardJourneyR24.arms(origin)*BoardJourneyR24.COST)+(BoardSignalR24.member(origin)?2L*BoardSignalR24.WORK:0)+\n                (BoardMatchedR24.member(origin)?32768L:0)+PermutationCreditR24.arms(origin)*PermutationCreditR24.WORK)*n;\n");
            body=revert369(body,"            // grant keeps the original, already measured assignment law.\n            long readoutCost=BoardScalePathR24.cost(best.n)*n+(BoardChoiceR24.OP.equals(best.n.op)?BoardChoiceR24.COST:BoardEpochR24.OP.equals(best.n.op)?BoardEpochR24.COST:BoardInnovationR24.OP.equals(best.n.op)?BoardInnovationR24.COST:BoardAdaptiveR24.supports(best.n.op)||BoardAssignmentR24.kind(best.n.op)||BoardProcessR24.supports(best.n.op)?32768L:structured(best.n.op)?24576L:7168L)*n;\n            if(fromField)trial.put(\"observationPathWon\",BoardJourneyR24.raw(best.n.ints[0])==grow(0,a));\n","            // grant keeps the original, already measured assignment law.\n            long readoutCost=BoardJourneyR24.COST*n+(BoardChoiceR24.OP.equals(best.n.op)?BoardChoiceR24.COST:BoardEpochR24.OP.equals(best.n.op)?BoardEpochR24.COST:BoardInnovationR24.OP.equals(best.n.op)?BoardInnovationR24.COST:BoardAdaptiveR24.supports(best.n.op)||BoardAssignmentR24.kind(best.n.op)||BoardProcessR24.supports(best.n.op)?32768L:structured(best.n.op)?24576L:7168L)*n;\n            if(fromField)trial.put(\"observationPathWon\",BoardJourneyR24.raw(best.n.ints[0])==grow(0,a));\n");
            body=revert369(body,"                if(best==null||fresh&&!oldFresh||fresh==oldFresh&&value>best.score())best=q;\n            }\n            // One genuine paid, same-axis reference for the first native\n            // proposal. Further seats and structural descendants may\n            // explore the calendar model independently. No inherited hits.\n            if(incumbent&&best!=null){\n                Proposal before=best;\n                best=BoardScaleTrialR24.challenge(this,trial,family,before,start,fit,freeze,late,end,depth,work);\n                if(best!=before){\n                    int index=list.indexOf(before);\n                    list.set(index,best);\n                    report.set(index,Arrays.asList(best.n.toString(),best.train,best.count[0],\n                            best.count[1],best.gain[0],best.gain[1]));\n                }\n            }\n","                if(best==null||fresh&&!oldFresh||fresh==oldFresh&&value>best.score())best=q;\n            }\n");
            body=revert369(body,"                    int prior=list.size();\n                    submit(list,incumbent,law,axis.row,axis.column,null,null);\n                    if(list.size()==prior)axis.end(BoardAxisStudyR24.DUP);\n","                    int prior=list.size();\n                    submit(list,law,axis.row,axis.column,null,null);\n                    if(list.size()==prior)axis.end(BoardAxisStudyR24.DUP);\n");
            body=revert369(body,"                        int prior=list.size();\n                        submit(list,incumbent,law,composition.proposed,0,null,null);\n                        if(list.size()==prior)outcome=OrderedMovementR24.DUPLICATE;\n","                        int prior=list.size();\n                        submit(list,law,composition.proposed,0,null,null);\n                        if(list.size()==prior)outcome=OrderedMovementR24.DUPLICATE;\n");
            body=revert369(body,"                    int prior=list.size();\n                    submit(list,incumbent,law,grow(0,transfer.lag),grow(0,b),null,null);\n                    if(list.size()==prior)transfer.state=\"DUPLICATE\";\n","                    int prior=list.size();\n                    submit(list,law,grow(0,transfer.lag),grow(0,b),null,null);\n                    if(list.size()==prior)transfer.state=\"DUPLICATE\";\n");
            body=revert369(body,"                if(parent==null){\n                    submit(list,incumbent,TRANSPORT,0,0,null,null);\n                    submit(list,incumbent,TRANSPORT,0,u,null,null);\n                }\n                submit(list,incumbent,RELATION,grow(x,a),y,parent,null);\n                submit(list,incumbent,TRANSPORT,x,grow(grow(y,b),a),parent,null);\n                submit(list,incumbent,POOL,grow(x,a),grow(y,b),parent,null);\n            }else{\n                int j=BoardJourneyR24.raw(other.ast.ints[0]),k=BoardJourneyR24.raw(other.ast.ints[1]);\n                submit(list,incumbent,POOL,x,k,parent,other);\n                submit(list,incumbent,POOL,grow(x,a),k,parent,other);\n                submit(list,incumbent,RELATION,j,y,parent,other);\n                submit(list,incumbent,RELATION,grow(j,b),y,parent,other);\n                submit(list,incumbent,TRANSPORT,x,grow(k,b),parent,other);\n            }\n","                if(parent==null){\n                    submit(list,TRANSPORT,0,0,null,null);\n                    submit(list,TRANSPORT,0,u,null,null);\n                }\n                submit(list,RELATION,grow(x,a),y,parent,null);\n                submit(list,TRANSPORT,x,grow(grow(y,b),a),parent,null);\n                submit(list,POOL,grow(x,a),grow(y,b),parent,null);\n            }else{\n                int j=BoardJourneyR24.raw(other.ast.ints[0]),k=other.ast.ints[1];\n                submit(list,POOL,x,k,parent,other);\n                submit(list,POOL,grow(x,a),k,parent,other);\n                submit(list,RELATION,j,y,parent,other);\n                submit(list,RELATION,grow(j,b),y,parent,other);\n                submit(list,TRANSPORT,x,grow(k,b),parent,other);\n            }\n");
            body=revert369(body,"                    // extension forms a legal motif. Offer a paired extension.\n                    if(expert)submit(list,incumbent,law,grow(x,a),grow(y,b),parent,null);\n                    submit(list,incumbent,law,grow(x,a),v,parent,other);\n                    submit(list,incumbent,law,w,grow(y,b),parent,other);\n                }\n","                    // extension forms a legal motif. Offer a paired extension.\n                    if(expert)submit(list,law,grow(x,a),grow(y,b),parent,null);\n                    submit(list,law,grow(x,a),v,parent,other);\n                    submit(list,law,w,grow(y,b),parent,other);\n                }\n");
            body=revert369(body,"                    // both directed compositions with the two original arms.\n                    submit(list,incumbent,law,grow(u,b),grow(0,b),null,null);\n                    submit(list,incumbent,law,grow(0,a),grow(grow(0,b),a),null,null);\n                }else{\n","                    // both directed compositions with the two original arms.\n                    submit(list,law,grow(u,b),grow(0,b),null,null);\n                    submit(list,law,grow(0,a),grow(grow(0,b),a),null,null);\n                }else{\n");
            body=revert369(body,"                    // lags in addition to the one-sided transfer candidates.\n                    submit(list,incumbent,law,grow(0,a),grow(0,b),null,null);\n                }else if(parent==null)submit(list,incumbent,law,0,0,null,null);\n                if(parent==null&&BoardMotifR24.OP.equals(law)){\n","                    // lags in addition to the one-sided transfer candidates.\n                    submit(list,law,grow(0,a),grow(0,b),null,null);\n                }else if(parent==null)submit(list,law,0,0,null,null);\n                if(parent==null&&BoardMotifR24.OP.equals(law)){\n");
            body=revert369(body,"            if(law!=null){\n                int v=other==null?y:BoardJourneyR24.raw(other.ast.ints[1]);\n                int w=other==null?x:BoardJourneyR24.raw(other.ast.ints[0]);\n","            if(law!=null){\n                int v=other==null?y:other.ast.ints[1];\n                int w=other==null?x:BoardJourneyR24.raw(other.ast.ints[0]);\n");
            body=revert369(body,"            int u=extend(0,a);\n            int x=parent==null?0:BoardJourneyR24.raw(parent.ast.ints[0]),y=parent==null?0:BoardJourneyR24.raw(parent.ast.ints[1]);\n            if(expert&&BoardBlendR24.blend(parent.ast)){\n                x=BoardJourneyR24.raw(BoardBlendR24.arm(parent.ast,0).ints[0]);\n                y=BoardJourneyR24.raw(BoardBlendR24.arm(parent.ast,1).ints[1]);\n            }\n","            int u=extend(0,a);\n            int x=parent==null?0:BoardJourneyR24.raw(parent.ast.ints[0]),y=parent==null?0:parent.ast.ints[1];\n            if(expert&&BoardBlendR24.blend(parent.ast)){\n                x=BoardJourneyR24.raw(BoardBlendR24.arm(parent.ast,0).ints[0]);\n                y=BoardBlendR24.arm(parent.ast,1).ints[1];\n            }\n");
            body=revert369(body,"            trial.put(\"state\",\"RESERVED\");\n            trial.put(\"trajectoryStart\",incumbent?\"CONTIGUOUS\":\"ORDINAL\");\n            var links=relationships(start,fit);\n","            trial.put(\"state\",\"RESERVED\");\n            var links=relationships(start,fit);\n");
            body=revert369(body,"            int fit=cuts.fit,freeze=cuts.freeze,late=cuts.late;\n            var trial=new LinkedHashMap<String,Object>();\n","            int fit=cuts.fit,freeze=cuts.freeze,late=cuts.late;\n            int slot=0;\n            for(var prior:trials)if(family.equals(prior.get(\"family\")))slot++;\n            var trial=new LinkedHashMap<String,Object>();\n");
            body=revert369(body,"        // plus both receipts per candidate per scheduled draw.\n        int predictionPeak=new BoardQueueR24(c.data,end).peak(1);\n        var claim=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,\n                BoardJourneyR24.bytes(predictionPeak)+BoardScalePathR24.extra(predictionPeak)+\n                (BoardEpochR24.kind(law)?BoardEpochR24.reserve(c.data,end):0L)+\n","        // plus both receipts per candidate per scheduled draw.\n        var claim=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,\n                BoardJourneyR24.bytes(new BoardQueueR24(c.data,end).peak(1))+\n                (BoardEpochR24.kind(law)?BoardEpochR24.reserve(c.data,end):0L)+\n");
            body=revert369(body,"                        parent.policyHash().equals(other.policyHash())))return null;\n        int slot=0;\n        for(var prior:trials)if(family.equals(prior.get(\"family\")))slot++;\n        // Rank the original axes with the original learner. Letting the\n        // challenger select the coordinate pair before the duel could\n        // change the eventual policy even after a failed challenge.\n        boolean incumbent=slot==0&&parent==null&&other==null&&!expert;\n        long work=(incumbent?BoardJourneyR24.COST:BoardScalePathR24.COST)+(BoardChoiceR24.OP.equals(law)?BoardChoiceR24.COST:BoardEpochR24.OP.equals(law)?BoardEpochR24.COST:BoardInnovationR24.OP.equals(law)?BoardInnovationR24.COST:BoardFieldR24.WORK);\n        long units=2L*(law==null?5L:3L)*work*n;\n","                        parent.policyHash().equals(other.policyHash())))return null;\n        long work=BoardJourneyR24.COST+(BoardChoiceR24.OP.equals(law)?BoardChoiceR24.COST:BoardEpochR24.OP.equals(law)?BoardEpochR24.COST:BoardInnovationR24.OP.equals(law)?BoardInnovationR24.COST:BoardFieldR24.WORK);\n        long units=2L*(law==null?5L:3L)*work*n;\n");
            body=revert369(body,"    }\n    private void submit(List<Proposal> list,boolean incumbent,String law,int a,int b,PolicySpecR27 parent,PolicySpecR27 other){\n        if(a<0||b<0)return;\n        Node n=leaf(law,BoardJourneyR24.TAG|a,incumbent?BoardJourneyR24.raw(b):BoardJourneyR24.TAG|b);\n        if(!valid(n)||used.contains(n.toString())||parent!=null&&n.equals(underlying(parent.ast))\n","    }\n    private void submit(List<Proposal> list,String law,int a,int b,PolicySpecR27 parent,PolicySpecR27 other){\n        if(a<0||b<0)return;\n        Node n=leaf(law,BoardJourneyR24.TAG|a,b);\n        if(!valid(n)||used.contains(n.toString())||parent!=null&&n.equals(underlying(parent.ast))\n");
        }
        if("BoardJourneyR24".equals(name)){
            body=revert369(body,"        if(history.last!=t||t<3||visible(d,t,3)<3)throw new IllegalStateException(\"R24_MOVEMENT_NODATA\");\n        if(q.travel==null)q.travel=new Stamp(path!=null);\n        q.travel.issued=t;\n        query=movement(d.draws[t-2],d.draws[t-1]);\n        for(int h=0;h<H;h++){\n            int offset=h*CELL*bank[h].dim;\n            history.windows[h].features(query,d.draws[t-1],q.travel.basis,offset,bank[h].dim);\n            if(path!=null&&h>0)path.features(history.windows[h],history.windows[h-1],\n                    d.draws[t-1],q.travel.basis,offset);\n        }\n        forecastCount++;\n","        if(history.last!=t||t<3||visible(d,t,3)<3)throw new IllegalStateException(\"R24_MOVEMENT_NODATA\");\n        if(q.travel==null)q.travel=new Stamp();\n        q.travel.issued=t;\n        query=movement(d.draws[t-2],d.draws[t-1]);\n        for(int h=0;h<H;h++)\n            history.windows[h].features(query,d.draws[t-1],q.travel.basis,h*CELL*F);\n        forecastCount++;\n");
            body=revert369(body,"    int forecastCount;\n    BoardJourneyR24(){this(false);}\n    BoardJourneyR24(boolean cross){\n        history=new History(cross);path=cross?new BoardScalePathR24():null;\n        for(int i=0;i<H;i++)bank[i]=new Projection(WIDTH[i],cross);\n    }\n    void prepare(BoardFieldR24.Ticket q,ReplayDatasetR27 d){\n","    int forecastCount;\n    BoardJourneyR24(){for(int i=0;i<H;i++)bank[i]=new Projection(WIDTH[i]);}\n    void prepare(BoardFieldR24.Ticket q,ReplayDatasetR27 d){\n");
            body=revert369(body,"    }\n    final History history;\n    final BoardScalePathR24 path;\n    final Projection[] bank=new Projection[H];\n","    }\n    final History history=new History();\n    final Projection[] bank=new Projection[H];\n");
            body=revert369(body,"                double used=issued[k]-s.nativeP[k];\n                if(credit!=null){\n                    dot+=s.proposal[k]*delta;\n                    energy+=s.proposal[k]*s.proposal[k];\n                    usedEnergy+=used*used;\n                }\n                improvement+=w*used*delta;\n                magnitude+=w*used*used;\n                for(int i=0;i<dim;i++){\n                    double a=w*s.basis[k*dim+i];\n                    rhs[i]+=a*delta;\n                    for(int j=0;j<=i;j++)normal[i*dim+j]+=a*s.basis[k*dim+j];\n                }\n            }\n            if(credit!=null)credit.settle(dot,energy,usedEnergy,w);\n            weight+=w;updates++;\n","                double used=issued[k]-s.nativeP[k];\n                improvement+=w*used*delta;\n                magnitude+=w*used*used;\n                for(int i=0;i<F;i++){\n                    double a=w*s.basis[k*F+i];\n                    rhs[i]+=a*delta;\n                    for(int j=0;j<=i;j++)normal[i*F+j]+=a*s.basis[k*F+j];\n                }\n            }\n            weight+=w;updates++;\n");
            body=revert369(body,"            double w=t==s.issued+1?1.:StrictMath.pow(retain,t-1-s.issued);\n            double dot=0.,energy=0.,usedEnergy=0.;\n            for(int k=h*CELL;k<(h+1)*CELL;k++){\n","            double w=t==s.issued+1?1.:StrictMath.pow(retain,t-1-s.issued);\n            for(int k=h*CELL;k<(h+1)*CELL;k++){\n");
            body=revert369(body,"            }\n            if(credit==null){\n                for(int k=0;k<CELL;k++)p[off+k]+=scale*correction[k];\n            }else{\n                double use=credit.fraction();\n                for(int k=0;k<CELL;k++){\n                    double dx=scale*correction[k];\n                    s.proposal[off+k]=dx;p[off+k]+=use*dx;\n                }\n            }\n        }\n","            }\n            for(int k=0;k<CELL;k++)p[off+k]+=scale*correction[k];\n        }\n");
            body=revert369(body,"        void apply(Stamp s,int h,double[] p){\n            int off=h*CELL,first=dim*off;\n            System.arraycopy(p,off,s.nativeP,off,CELL);\n            for(int j=0;j<dim;j++){\n                double norm=1.;\n                for(int k=first+j;k<first+dim*CELL;k+=dim)norm+=s.basis[k]*s.basis[k];\n                double w=1./StrictMath.sqrt(norm);\n                for(int k=first+j;k<first+dim*CELL;k+=dim)s.basis[k]*=w;\n            }\n            age(s.issued);\n            if(updates==0){\n                if(credit!=null)Arrays.fill(s.proposal,off,off+CELL,0.);\n                return;\n            }\n            fit();\n            // One scale for all 100 cells. No clipping a row in isolation.\n            double scale=credit==null?share():1.;\n            for(int k=0;k<CELL;k++){\n                double z=0.;\n                for(int j=0;j<dim;j++)z+=s.basis[first+k*dim+j]*beta[j];\n                correction[k]=z;\n","        void apply(Stamp s,int h,double[] p){\n            int off=h*CELL,first=F*off;\n            System.arraycopy(p,off,s.nativeP,off,CELL);\n            for(int j=0;j<F;j++){\n                double norm=1.;\n                for(int k=first+j;k<first+F*CELL;k+=F)norm+=s.basis[k]*s.basis[k];\n                double w=1./StrictMath.sqrt(norm);\n                for(int k=first+j;k<first+F*CELL;k+=F)s.basis[k]*=w;\n            }\n            age(s.issued);\n            if(updates==0)return;\n            fit();\n            // One scale for all 100 cells. No clipping a row in isolation.\n            double scale=share();\n            for(int k=0;k<CELL;k++){\n                double z=0.;\n                for(int j=0;j<F;j++)z+=s.basis[first+k*F+j]*beta[j];\n                correction[k]=z;\n");
            body=revert369(body,"        void fit(){\n            for(int i=0;i<dim;i++){\n                for(int j=0;j<=i;j++){\n                    double v=normal[i*dim+j]+(i==j?K-1:0.);\n                    for(int k=0;k<j;k++)v-=lower[i*dim+k]*lower[j*dim+k];\n                    lower[i*dim+j]=i==j?StrictMath.sqrt(v):v/lower[j*dim+j];\n                }\n                double z=rhs[i];\n                for(int j=0;j<i;j++)z-=lower[i*dim+j]*beta[j];\n                beta[i]=z/lower[i*dim+i];\n            }\n            for(int i=dim-1;i>=0;i--){\n                double z=beta[i];\n                for(int j=i+1;j<dim;j++)z-=lower[j*dim+i]*beta[j];\n                beta[i]=z/lower[i*dim+i];\n            }\n","        void fit(){\n            for(int i=0;i<F;i++){\n                for(int j=0;j<=i;j++){\n                    double v=normal[i*F+j]+(i==j?K-1:0.);\n                    for(int k=0;k<j;k++)v-=lower[i*F+k]*lower[j*F+k];\n                    lower[i*F+j]=i==j?StrictMath.sqrt(v):v/lower[j*F+j];\n                }\n                double z=rhs[i];\n                for(int j=0;j<i;j++)z-=lower[i*F+j]*beta[j];\n                beta[i]=z/lower[i*F+i];\n            }\n            for(int i=F-1;i>=0;i--){\n                double z=beta[i];\n                for(int j=i+1;j<F;j++)z-=lower[j*F+i]*beta[j];\n                beta[i]=z/lower[i*F+i];\n            }\n");
            body=revert369(body,"                double decay=t==last+1?retain:StrictMath.pow(retain,t-last);\n                for(int j=0;j<dim*dim;j++)normal[j]*=decay;\n                for(int j=0;j<dim;j++)rhs[j]*=decay;\n                improvement*=decay;magnitude*=decay;weight*=decay;\n                if(credit!=null)credit.age(decay);\n            }\n","                double decay=t==last+1?retain:StrictMath.pow(retain,t-last);\n                for(int j=0;j<F*F;j++)normal[j]*=decay;\n                for(int j=0;j<F;j++)rhs[j]*=decay;\n                improvement*=decay;magnitude*=decay;weight*=decay;\n            }\n");
            body=revert369(body,"        int issued;\n        final double[] basis,nativeP=new double[H*CELL],proposal;\n        Stamp(){this(false);}\n        Stamp(boolean path){\n            basis=new double[path?H*CELL*BoardScalePathR24.DIM:LENGTH];\n            proposal=path?new double[H*CELL]:null;\n        }\n    }\n    static final class Projection {\n        final double[] normal,rhs,lower,beta,correction=new double[CELL];\n        final BoardScalePathR24.Credit credit;\n        final double retain;\n        final int dim;\n        int last=-1,updates;\n        double improvement,magnitude,weight;\n        Projection(int width){this(width,false);}\n        Projection(int width,boolean calendar){\n            retain=StrictMath.pow(.5,1./width);\n            credit=calendar?new BoardScalePathR24.Credit():null;\n            dim=calendar?BoardScalePathR24.DIM:F;\n            normal=new double[dim*dim];rhs=new double[dim];\n            lower=new double[dim*dim];beta=new double[dim];\n        }\n        void age(int t){\n","        int issued;\n        final double[] basis=new double[LENGTH],nativeP=new double[H*CELL];\n    }\n    static final class Projection {\n        final double[] normal=new double[F*F],rhs=new double[F];\n        final double[] lower=new double[F*F],beta=new double[F],correction=new double[CELL];\n        final double retain;\n        int last=-1,updates;\n        double improvement,magnitude,weight;\n        Projection(int width){retain=StrictMath.pow(.5,1./width);}\n        void age(int t){\n");
            body=revert369(body,"                for(int h=0;h<H;h++){\n                    if(calendar&&!d.consecutive(t,1))throw new IllegalStateException(\"R24_PATH_RESET_REQUIRED\");\n                    int expired=t-1-WIDTH[h];if(!calendar&&expired<0)continue;\n                    int idx=calendar?(slot(d,t)-1-WIDTH[h])&(MAX-1):expired%MAX;\n                    if(first[idx]!=0)windows[h].add(first[idx],second[idx],-1);\n                }\n                if(t>0)first[slot(d,t-1)]=0;\n                while(!waiting.isEmpty()&&waiting.peek().due<=cutoff){\n","                for(int h=0;h<H;h++){\n                    int expired=t-1-WIDTH[h];if(expired<0)continue;\n                    int idx=expired%MAX;\n                    if(first[idx]!=0)windows[h].add(first[idx],second[idx],-1);\n                }\n                if(t>0)first[(t-1)%MAX]=0;\n                while(!waiting.isEmpty()&&waiting.peek().due<=cutoff){\n");
            body=revert369(body,"                int from=Math.max(0,t-MAX-2);begin=t;\n                // A stream reset still discards predictive fits. Only fully\n                // observed triples within the actual issue horizon may\n                // be recovered from before the gap, never a bridge over it.\n                if(calendar){\n                    begin=from;\n                    while(begin+2<t&&elapsed(d,begin+2,t)>MAX)begin++;\n                }else while(begin>from&&d.consecutive(begin,1))begin--;\n                for(int i=begin+2;i<t;i++){\n","                int from=Math.max(0,t-MAX-2);begin=t;\n                while(begin>from&&d.consecutive(begin,1))begin--;\n                for(int i=begin+2;i<t;i++){\n");
            body=revert369(body,"        private void schedule(ReplayDatasetR27 d,int end,int t){\n            if(end<begin+2||!d.consecutive(end,2)||elapsed(d,end,t)>MAX)return;\n            long due=0;\n","        private void schedule(ReplayDatasetR27 d,int end,int t){\n            if(end<begin+2||!d.consecutive(end,2))return;\n            long due=0;\n");
            body=revert369(body,"            long a=movement(d.draws[end-2],d.draws[end-1]),b=movement(d.draws[end-1],d.draws[end]);\n            int i=slot(d,end);\n            if(first[i]!=0)throw new IllegalStateException(\"R24_MOVEMENT_TWICE\");\n","            long a=movement(d.draws[end-2],d.draws[end-1]),b=movement(d.draws[end-1],d.draws[end]);\n            int i=end%MAX;\n            if(first[i]!=0)throw new IllegalStateException(\"R24_MOVEMENT_TWICE\");\n");
            body=revert369(body,"        long cutoff=-1;\n        final boolean calendar;\n        History(){this(false);}\n        History(boolean useOrdinal){calendar=useOrdinal;for(int i=0;i<H;i++)windows[i]=new Window();}\n        int elapsed(ReplayDatasetR27 d,int end,int t){\n            if(!calendar)return t-end;\n            long delta=d.ordinals[t]-d.ordinals[end];\n            return delta<1||delta>MAX?MAX+1:(int)delta;\n        }\n        int slot(ReplayDatasetR27 d,int t){return calendar?(int)(d.ordinals[t]&(MAX-1)):t%MAX;}\n        void enter(ReplayDatasetR27 d,int end,int t){\n            int age=elapsed(d,end,t);\n            if(age<1||age>MAX||end<begin+2)return;\n","        long cutoff=-1;\n        History(){for(int i=0;i<H;i++)windows[i]=new Window();}\n        void enter(ReplayDatasetR27 d,int end,int t){\n            int age=t-end;\n            if(age<1||age>MAX||end<begin+2)return;\n");
            body=revert369(body,"                // Symbol now at source i arrives at target site j.\n                int out=offset+stride*(j*K+latest[i]-1);\n                x[out]=(flow[k]-.1*count)*inv;\n","                // Symbol now at source i arrives at target site j.\n                int out=offset+F*(j*K+latest[i]-1);\n                x[out]=(flow[k]-.1*count)*inv;\n");
            body=revert369(body,"        void features(long query,int[] latest,double[] x,int offset){\n            features(query,latest,x,offset,F);\n        }\n        void features(long query,int[] latest,double[] x,int offset,int stride){\n            if(stride>F||count==0)Arrays.fill(x,offset,offset+stride*CELL,0.);\n            if(count==0)return;\n            Arrays.fill(here,0);Arrays.fill(there,0);\n","        void features(long query,int[] latest,double[] x,int offset){\n            if(count==0){Arrays.fill(x,offset,offset+F*CELL,0.);return;}\n            Arrays.fill(here,0);Arrays.fill(there,0);\n");
        }
        if("BoardProcessNoteR24".equals(name)){
            body=revert369(body,"        JourneyReportR24.append(out,m);\n        BoardScaleTrialR24.append(out,m);\n        BoardAtomPriorR24.append(out,m,source,gen);\n        EpochFitNoteR24.append(out,m,segments,measurements);\n","        JourneyReportR24.append(out,m);\n        EpochFitNoteR24.append(out,m,segments,measurements);\n");
            body=revert369(body,"        note.put(\"outcomes\",byLaw);\n        BoardAtomPriorR24.publish(note,studies);\n        order.publish(note);\n","        note.put(\"outcomes\",byLaw);\n        order.publish(note);\n");
            body=revert369(body,"        JourneyReportR24.publish(note,studies);\n        BoardScaleTrialR24.publish(note,studies);\n        EpochFitNoteR24.publish(note,studies);\n","        JourneyReportR24.publish(note,studies);\n        EpochFitNoteR24.publish(note,studies);\n");
        }
        if("BoardProgramR24".equals(name)){
            body=revert369(body,"                EXCHANGE.equals(n.op)?\"置换对比网络\":COMPATIBLE.equals(n.op)?\"双边分配协同\":\"双路径联合匹配\";\n        return \"十位联选 · \"+law+(BoardScalePathR24.active(n)?\" · 跨窗路径 · \":BoardJourneyR24.direct(n)?\" · 整盘迁移 · \":\" · \")+shape(n.ints[0],true)+\" / \"+shape(n.ints[1],true);\n    }\n","                EXCHANGE.equals(n.op)?\"置换对比网络\":COMPATIBLE.equals(n.op)?\"双边分配协同\":\"双路径联合匹配\";\n        return  \"十位联选 · \"+law+(BoardJourneyR24.direct(n)?\" · 整盘迁移 · \":\" · \")+shape(n.ints[0],true)+\" / \"+shape(n.ints[1],true);\n    }\n");
            body=revert369(body,"        String a=shape(n.ints[0],false),b=shape(n.ints[1],false);\n        return (BoardScalePathR24.active(n)?\"TEN_CALENDAR_\":BoardJourneyR24.direct(n)?\"TEN_TRAJECTORY_\":\"TEN_\")+n.op.toUpperCase(Locale.ROOT)+\"(\"+a+\",\"+b+\n                (broad?\"\":BoardJourneyR24.raw(n.ints[0])==BoardJourneyR24.raw(n.ints[1])?\",COUPLED\":\",SEPARATE\")+\")\";\n    }\n","        String a=shape(n.ints[0],false),b=shape(n.ints[1],false);\n        return (BoardJourneyR24.direct(n)?\"TEN_TRAJECTORY_\":\"TEN_\")+n.op.toUpperCase(Locale.ROOT)+\"(\"+a+\",\"+b+\n                (broad?\"\":BoardJourneyR24.raw(n.ints[0])==n.ints[1]?\",COUPLED\":\",SEPARATE\")+\")\";\n    }\n");
            body=revert369(body,"        if(n.ints.length!=2)return false;\n        // The second marker is defined only together with the first.\n        // It selects calendar windows and the paired correction learner.\n        if(n.ints[1]>=BoardJourneyR24.TAG&&!BoardJourneyR24.direct(n))return false;\n        int a=BoardJourneyR24.raw(n.ints[0]),b=BoardJourneyR24.raw(n.ints[1]);\n        if(!word(a)||!word(b))return false;\n","        if(n.ints.length!=2)return false;\n        int a=BoardJourneyR24.raw(n.ints[0]),b=n.ints[1];\n        if(!word(a)||!word(b))return false;\n");
        }
        if("BoardTransferR24".equals(name)){
            body=revert369(body,"                var p=PolicyAstR27.parse(z.program);\n                check(valid(p)&&BoardInnovationR24.OP.equals(p.op)&&BoardJourneyR24.raw(p.ints[0])==lag&&BoardJourneyR24.raw(p.ints[1])!=0);\n            }\n","                var p=PolicyAstR27.parse(z.program);\n                check(valid(p)&&BoardInnovationR24.OP.equals(p.op)&&BoardJourneyR24.raw(p.ints[0])==lag&&p.ints[1]!=0);\n            }\n");
        }
        if("CreationBudgetR31".equals(name)){
            body=revert369(body,"                if(BoardProgramR24.kind(node.op))size+=(BoardBlendR24.blend(node)?3L:1L)*\n                        (BoardEpochR24.units(node)+BoardScalePathR24.cost(node));\n                size+=SiteContrastR24.arms(node)*SiteContrastR24.WORK;\n","                if(BoardProgramR24.kind(node.op))size+=(BoardBlendR24.blend(node)?3L:1L)*\n                        (BoardEpochR24.units(node)+BoardJourneyR24.arms(node)*BoardJourneyR24.COST);\n                size+=SiteContrastR24.arms(node)*SiteContrastR24.WORK;\n");
        }
        if("FormulaDescriptionR24".equals(name)){
            body=revert369(body,"        journey=board&&BoardJourneyR24.arms(p.ast)>0;\n        scalePath=board&&BoardScalePathR24.armsWithPath(p.ast)>0;\n        choice=board&&!BoardBlendR24.blend(p.ast)&&BoardChoiceR24.member(p.ast);\n","        journey=board&&BoardJourneyR24.arms(p.ast)>0;\n        choice=board&&!BoardBlendR24.blend(p.ast)&&BoardChoiceR24.member(p.ast);\n");
            body=revert369(body,"    }\n    public final boolean board,choice,renewal,journey,scalePath;\n    public String site(){return board?\"十位联选\":\"第 \"+position+\" 位\";}\n","    }\n    public final boolean board,choice,renewal,journey;\n    public String site(){return board?\"十位联选\":\"第 \"+position+\" 位\";}\n");
            body=revert369(body,"        if(!board)return \"\";\n        if(scalePath)return \"至少连续 \"+contextLength+\" 期可见。按实际期号回看 10、100、1,000 和 4,096 期，缺口两侧各自连续的三期都可用。\"\n                +\"\\n通过全部十个中间位置，对比近期和前段的整盘迁移。开奖后同时评估原始与修正预测，只有过去的改善超过误差波动才采用修正。\";\n        if(journey)return \"至少连续 \"+contextLength+\" 期可见。每三期跟踪十个号码在各位置的两次完整移动。\\n10、100、1,000、4,096 期滑动窗口分别比较去向、先后次序、同步移动和后续迁移。缺期不跨接，按已开奖样本学习。\";\n","        if(!board)return \"\";\n        if(journey)return \"至少连续 \"+contextLength+\" 期可见。每三期跟踪十个号码在各位置的两次完整移动。\\n10、100、1,000、4,096 期滑动窗口分别比较去向、先后次序、同步移动和后续迁移。缺期不跨接，按已开奖样本学习。\";\n");
        }
        if("IdeaI09SymbolicFormulaR27".equals(name)){
            body=revert369(body,"        if(ctx!=null&&ctx.board!=null){\n            return BoardAtomPriorR24.propose(r,ctx);\n        }\n","        if(ctx!=null&&ctx.board!=null){\n            String law=(ctx.generation&1)==0?BoardProcessR24.PRODUCT:BoardAdaptiveR24.GRAPH;\n            return ctx.board.create(r,null,null,law);\n        }\n");
        }
        if("JourneyReportR24".equals(name)){
            body=revert369(body,"            if(s.scale[h]>0.)out.append(\" · 误差改善 \").append(String.format(Locale.ROOT,\"%+.6f\",s.gain[h]/s.scale[h]));\n            if(s.pathRows>0&&!note.containsKey(BoardScaleTrialR24.KEY)){\n                out.append(\"\\n跨窗对照 · 已用 \").append(s.used[h]).append(\" / 可比较 \").append(s.proposed[h]);\n                if(s.exposure[h]>0.)out.append(\" · 若全用 \").append(String.format(Locale.ROOT,\"%+.6f\",s.alternatives[h]/s.exposure[h]));\n            }\n        }\n        out.append(\"\\n每组三期，重叠窗口不能相加。跨窗计算先分近期和较早两段，遇缺期不拼接。开奖后比较两份事前预测，按原始与修正后整盘平方误差之差加权，正值代表误差降低。仅计训练，不计胜率。\");\n    }\n","            if(s.scale[h]>0.)out.append(\" · 误差改善 \").append(String.format(Locale.ROOT,\"%+.6f\",s.gain[h]/s.scale[h]));\n        }\n        out.append(\"\\n每组三期。各窗口有重叠。开奖后比较两份事前预测，按原始与修正后整盘平方误差之差加权，正值代表误差降低。仅计训练，不计胜率。\");\n    }\n");
            body=revert369(body,"    }\n    static void compared(StringBuilder out,Summary s){\n        check(s.rows>0&&s.rows==s.pathRows);\n        out.append(\"\\n跨窗对照 · 已用修正次数 / 可比较次数\");\n        for(int h=0;h<H;h++){\n            out.append(\"\\n近 \").append(WIDTH[h]).append(\" 期 · 有效迁移 \").append(s.lo[h]);\n            if(s.lo[h]!=s.hi[h])out.append(\" 至 \").append(s.hi[h]);\n            out.append(\" 组 · \").append(s.used[h]).append(\" / \").append(s.proposed[h]);\n            if(s.exposure[h]>0.)out.append(String.format(Locale.ROOT,\"\\n误差改善 %+.6f · 若全用 %+.6f\",\n                    s.gain[h]/s.exposure[h],s.alternatives[h]/s.exposure[h]));\n        }\n    }\n    static void append(StringBuilder out,Map<String,Object> note){\n","    }\n    static void append(StringBuilder out,Map<String,Object> note){\n");
            body=revert369(body,"                scale[h]+=weight;gain[h]+=delta;\n                if(path){\n                    int full=val(a,4,paid),taken=val(a,5,full);\n                    double paired=EpochFitNoteR24.exact(a.get(6));\n                    check(Math.abs(paired)<=20.*weight+1e-8);\n                    if(full==0)check(paired==0.);\n                    if(taken==0)check(delta==0.);\n                    proposed[h]+=full;used[h]+=taken;\n                    alternatives[h]+=paired;exposure[h]+=weight;\n                }\n            }\n","                scale[h]+=weight;gain[h]+=delta;\n            }\n");
            body=revert369(body,"            for(int h=0;h<H;h++){\n                var a=list(slots.get(h),path?7:4);\n                check(a.size()==(path?7:4)&&val(a,0,MAX)==WIDTH[h]);\n                int seen=val(a,1,Math.min(WIDTH[h],Math.max(0,cut-2)));\n","            for(int h=0;h<H;h++){\n                var a=list(slots.get(h),4);\n                check(a.size()==4&&val(a,0,MAX)==WIDTH[h]);\n                int seen=val(a,1,Math.min(WIDTH[h],Math.max(0,cut-2)));\n");
            body=revert369(body,"        void add(List<?> v){\n            check(v.size()==6&&v.get(1) instanceof String);\n            var n=PolicyAstR27.parse((String)v.get(1));\n            check(BoardProgramR24.valid(n)&&direct(n)&&n.toString().equals(v.get(1)));\n            boolean path=BoardScalePathR24.active(n);\n            check((path?BoardScalePathR24.VERSION:ABI).equals(v.get(0)));\n            if(path)pathRows++;\n            int cut=val(v,2,Integer.MAX_VALUE-1),predicted=val(v,3,cut+1),paid=val(v,4,predicted);\n            var slots=list(v.get(5),H);\n","        void add(List<?> v){\n            check(v.size()==6&&ABI.equals(v.get(0))&&v.get(1) instanceof String);\n            var n=PolicyAstR27.parse((String)v.get(1));\n            check(BoardProgramR24.valid(n)&&direct(n)&&n.toString().equals(v.get(1)));\n            int cut=val(v,2,Integer.MAX_VALUE),predicted=val(v,3,cut+1),paid=val(v,4,predicted);\n            var slots=list(v.get(5),H);\n");
            body=revert369(body,"            if(p.updates!=j.bank[0].updates)throw new IllegalStateException(\"R24_PARTIAL_MOTION\");\n            var x=new ArrayList<Object>(Arrays.asList(WIDTH[h],j.history.windows[h].count,\n                    p.weight,2.*p.improvement-p.magnitude));\n            var a=p.credit;\n            if(a!=null){\n                x.add(a.proposed);x.add(a.applied);x.add(2.*a.product-a.energy);\n            }\n            slots.add(x);\n        }\n        return Arrays.asList(j.path==null?ABI:BoardScalePathR24.VERSION,stream.node.toString(),j.history.last,j.forecastCount,j.bank[0].updates,slots);\n    }\n    static final class Summary {\n        int rows,feedback,pathRows;\n        final int[] proposed=new int[H],used=new int[H];\n        final double[] alternatives=new double[H],exposure=new double[H];\n        final int[] lo=new int[H],hi=new int[H];\n","            if(p.updates!=j.bank[0].updates)throw new IllegalStateException(\"R24_PARTIAL_MOTION\");\n            slots.add(Arrays.asList(WIDTH[h],j.history.windows[h].count,\n                    p.weight,2.*p.improvement-p.magnitude));\n        }\n        return Arrays.asList(ABI,stream.node.toString(),j.history.last,j.forecastCount,j.bank[0].updates,slots);\n    }\n    static final class Summary {\n        int rows,feedback;\n        final int[] lo=new int[H],hi=new int[H];\n");
        }
        if("OrderedMovementR24".equals(name)){
            body=revert369(body,"                check(valid(q)&&(q.toString().equals(program)||\n                        PolicyAstR27.leaf(law,BoardJourneyR24.TAG|code,0).toString().equals(program)||\n                        PolicyAstR27.leaf(law,BoardJourneyR24.TAG|code,BoardJourneyR24.TAG).toString().equals(program)));\n            }else check((BUDGET.equals(state)||DEPTH.equals(state)||DUPLICATE.equals(state))&&program.isEmpty());\n","                check(valid(q)&&(q.toString().equals(program)||\n                        PolicyAstR27.leaf(law,BoardJourneyR24.TAG|code,0).toString().equals(program)));\n            }else check((BUDGET.equals(state)||DEPTH.equals(state)||DUPLICATE.equals(state))&&program.isEmpty());\n");
        }
        if("PolicySpecR27".equals(name)){
            body=revert369(body,"                m.put(BoardJourneyR24.KEY,BoardJourneyR24.ABI);\n                if(BoardScalePathR24.armsWithPath(ast)>0)m.put(\"ordinalPath\",BoardScalePathR24.VERSION);\n                m.put(\"movementWindows\",java.util.Arrays.asList(10L,100L,1000L,4096L));\n","                m.put(BoardJourneyR24.KEY,BoardJourneyR24.ABI);\n                m.put(\"movementWindows\",java.util.Arrays.asList(10L,100L,1000L,4096L));\n");
        }
        return body.getBytes(UTF_8);
    }
    @Test public void jointArchiveGeneration409IsPinned() throws Exception {
        Path root=R27TestSupport.root().toPath().resolve(ROOT+"strategyv2");
        String[][] reviewed={
                {"BoardAtomPriorR24","1a8b51a27bc2f341395237207a3fb566cc90d08feca858795daa54e91a4346f4"},
                {"BoardAxisReceiptR24","22cc834fc97e9401c8b16245cd179c70f851d74e373048f9d723ced2474a7cb0"},
                {"BoardFieldR24","c0a05cabb59d49737f049bd50fdb4e997a5186b4b94b3e2653084e00d51adc42"},
                {"BoardGrowthR24","85df0a2ff890fc6abf00838752002fc53167f7d58d561d4c03b465244ccd9d25"},
                {"BoardJourneyR24","d1e6233bb12789136e5bbbc70ed180338025ebab0a134478c59846026cf14997"},
                {"BoardProcessNoteR24","bd9d181f4f192dfc58747732fcec0367b6a661132d68a85962a1fd9f2b0b59f5"},
                {"BoardProgramR24","6117c69ae9d55cceea1fdfd1b6d8c52c4d47e992beb9061446435566c4615a76"},
                {"BoardScalePathR24","a162d9f93dedec78aa07676f394c155640c81d6b288b426308d3387caccddc62"},
                {"BoardScaleTrialR24","286544fc250c2b458fe59d9a977ef7cba83a0b0430c276d191376075e81942d6"},
                {"BoardTransferR24","d864e8e5acdd97224db51b66524930a618ee6a9d0996bcf5fa5a0109a8a7a0d1"},
                {"CreationBudgetR31","648ee99cfd527ea493067859c2f412f4ddf4520d2d8ec2b8a6e3f82ef733690b"},
                {"FormulaDescriptionR24","5ffd3e278fff05722ca91d2630b2dd985921577ebaf274acfe86b2672d922228"},
                {"IdeaI09SymbolicFormulaR27","7b279dea0194ffe0d559640a3c2f2e61c9e1dde41b9326a8551c3ec3f86ae50e"},
                {"JourneyReportR24","916a0008d56334d68e57e1f77d57677592c1baf94ba9c40b98facdfcadd4251c"},
                {"OrderedMovementR24","464108ad75661d51eed8ea52ecf8287a0a0aa62d4d70da41910e8d7d89b92f37"},
                {"PolicySpecR27","f6091f77bd4a755730a62026d565bb3a7cdd59e99a81841d54f758ecd56da400"}
        };
        for(String[] x:reviewed){
            byte[] source=ReviewedDelta35Test.from414("strategyv2/"+x[0],Files.readAllBytes(root.resolve(x[0]+".java")));
            source=before414(x[0],source);
            source=before413(x[0],source);
            source=before412(x[0],source);
            source=before411(x[0],source);
            source=before410(x[0],source);
            assertEquals(x[0],x[1],StatsR27.sha256(source));
            source[source.length/2]^=1;
            assertNotEquals(x[1],StatsR27.sha256(source));
        }
    }

    private static byte[] before410(String name,byte[] src){
        String body=new String(src,UTF_8);
        if("BoardEpochR24".equals(name)){
            body=revert369(body,"        if(BoardChoiceR24.member(n))return BoardChoiceR24.COST;\n        if(BoardMotionTreeR24.member(n))return BoardMotionTreeR24.COST;\n        long cost=BoardInnovationR24.member(n)?BoardInnovationR24.COST:WORK;\n","        if(BoardChoiceR24.member(n))return BoardChoiceR24.COST;\n        long cost=BoardInnovationR24.member(n)?BoardInnovationR24.COST:WORK;\n");
        }
        if("BoardFieldR24".equals(name)){
            body=revert369(body,"    }\n    static long storage(int end,int peak,boolean motif,boolean cohort,boolean innovation){\n        return (304L<<10)+21L*(end+2)+24576L*(peak+3)\n","    }\n    private static long storage(int end,int peak,boolean motif,boolean cohort,boolean innovation){\n        return (304L<<10)+21L*(end+2)+24576L*(peak+3)\n");
            body=revert369(body,"            if(BoardScalePathR24.active(n))base+=BoardScalePathR24.extra(peak);\n            if(BoardMotionTreeR24.member(n))base+=BoardMotionTreeR24.reserve(end,peak);\n            if(BoardEpochR24.member(n))base+=BoardEpochR24.EXTRA+BoardEpochR24.TICKET*(peak+3L);\n","            if(BoardScalePathR24.active(n))base+=BoardScalePathR24.extra(peak);\n            if(BoardEpochR24.member(n))base+=BoardEpochR24.EXTRA+BoardEpochR24.TICKET*(peak+3L);\n");
            body=revert369(body,"            }\n            if(BoardMotionTreeR24.member(n)){\n                if(pending==null)pending=new BoardQueueR24(source,end,true);\n                peak=pending.peak(need(n));\n            }\n            long base=storage(end,peak,BoardMotifR24.member(n),BoardCohortR24.member(n),BoardInnovationR24.member(n));\n","            }\n            long base=storage(end,peak,BoardMotifR24.member(n),BoardCohortR24.member(n),BoardInnovationR24.member(n));\n");
            body=revert369(body,"        private final BoardQueueR24 queue;\n        private final ReplayDatasetR27 source;\n        private BoardQueueR24 pending;\n        WindowCost(ReplayDatasetR27 d,int n){source=d;end=n;queue=new BoardQueueR24(d,n);}\n        long bytes(PolicyAstR27.Node n){\n","        private final BoardQueueR24 queue;\n        WindowCost(ReplayDatasetR27 d,int n){end=n;queue=new BoardQueueR24(d,n);}\n        long bytes(PolicyAstR27.Node n){\n");
            body=revert369(body,"                        alignment instanceof BoardProcessR24?((BoardProcessR24)alignment).shares(alpha):alpha;\n                tape.last=new Frame(t,d.ordinals[t],physical,receipts+(motion==null?0:motion.carried),p,rank,q.masks,shown,version,BoardReferenceR24.capture(q),\n                        BoardChoiceProofR24.capture(q,epoch),BoardTreeProofR24.capture(q,this));\n            }\n","                        alignment instanceof BoardProcessR24?((BoardProcessR24)alignment).shares(alpha):alpha;\n                tape.last=new Frame(t,d.ordinals[t],physical,receipts,p,rank,q.masks,shown,version,BoardReferenceR24.capture(q),\n                        BoardChoiceProofR24.capture(q,epoch));\n            }\n");
            body=revert369(body,"                if(q.issued>=t)throw new IllegalStateException(\"R24_BOARD_EARLY\");\n                if(motion!=null&&q.issued<motion.segment){\n                    int before=motion.settled;\n                    motion.pending(q,labels,t);\n                    consumed+=motion.settled-before;\n                }else{learn(q,labels[q.issued],t);consumed++;}\n                reusable.addLast(q);\n            }\n","                if(q.issued>=t)throw new IllegalStateException(\"R24_BOARD_EARLY\");\n                learn(q,labels[q.issued],t);\n                reusable.addLast(q);consumed++;\n            }\n");
            body=revert369(body,"            if(BoardJourneyR24.direct(node)){\n                boolean cross=BoardScalePathR24.active(node);\n                if(movement!=null)movement.verify(d,t,cross);\n                if(journey==null)journey=new BoardJourneyR24(cross,movement);\n                if(movement==null)journey.history.advance(d,t);\n                else if(journey.history!=movement.history)throw new IllegalStateException(\"R24_SHARED_RESET\");\n            }\n","            if(BoardJourneyR24.direct(node)){\n                if(journey==null)journey=new BoardJourneyR24(BoardScalePathR24.active(node));\n                journey.history.advance(d,t);\n            }\n");
            body=revert369(body,"            long cutoff=d.causal.before(t);\n            if(BoardQueueR24.reset(d,t,lastCutoff,cutoff)){\n                boolean carry=motion!=null&&BoardMotionTreeR24.bridge(d,t,lastCutoff,cutoff);\n                if(carry)motion.resume(d,t);\n                reset(carry);\n            }\n            lastCutoff=cutoff;\n","            long cutoff=d.causal.before(t);\n            if(BoardQueueR24.reset(d,t,lastCutoff,cutoff))reset();\n            lastCutoff=cutoff;\n");
            body=revert369(body,"                double m=q.mass[i]=mass(p,i*K,mask),dispersion=0.,reliability=0.,consensus=m;\n                if(alignment!=null||motion!=null&&q.tree!=null&&q.tree.issued==q.issued&&q.tree.mix>0.){\n                    consensus=0.;\n","                double m=q.mass[i]=mass(p,i*K,mask),dispersion=0.,reliability=0.,consensus=m;\n                if(alignment!=null){\n                    consensus=0.;\n");
            body=revert369(body,"            }\n            if(motion!=null)motion.forecast(q,d,journey,p,alpha);\n            for(int i=0;i<K;i++){\n","            }\n            for(int i=0;i<K;i++){\n");
            body=revert369(body,"            if(journey!=null)journey.reveal(q,y,t);\n            if(motion!=null)motion.reveal(q,y,t);\n            if(match!=null)match.settle(q,y,t);\n","            if(journey!=null)journey.reveal(q,y,t);\n            if(match!=null)match.settle(q,y,t);\n");
            body=revert369(body,"            Arrays.fill(q.masks,0);q.energy=0.;\n            if(q.tree!=null)q.tree.issued=-1;\n            // This ticket has left the pending queue or never entered it.\n","            Arrays.fill(q.masks,0);q.energy=0.;\n            // This ticket has left the pending queue or never entered it.\n");
            body=revert369(body,"            }\n            if(!carry){reusable.addAll(wait);wait.clear();}\n        }\n","            }\n            reusable.addAll(wait);wait.clear();\n        }\n");
            body=revert369(body,"            String law=BoardPreferenceR24.base(node);\n            if(!carry)motion=BoardMotionTreeR24.OP.equals(law)?new BoardMotionTreeR24():null;\n            alignment=BoardInnovationR24.OP.equals(law)?new BoardInnovationR24():\n","            String law=BoardPreferenceR24.base(node);\n            alignment=BoardInnovationR24.OP.equals(law)?new BoardInnovationR24():\n");
            body=revert369(body,"        }\n        void reset(){reset(false);}\n        private void reset(boolean carry){\n            receipts=prior=0;journey=null;\n","        }\n        void reset(){\n            receipts=prior=0;journey=null;\n");
            body=revert369(body,"        BoardJourneyR24 journey;\n        BoardMotionTreeR24 motion;\n        BoardJourneyR24.Shared movement;\n        BoardPreferenceR24 preference;\n","        BoardJourneyR24 journey;\n        BoardPreferenceR24 preference;\n");
            body=revert369(body,"        BoardJourneyR24.Stamp travel;\n        BoardMotionTreeR24.Stamp tree;\n        int issued;\n","        BoardJourneyR24.Stamp travel;\n        int issued;\n");
            body=revert369(body,"              BoardReferenceR24 prior,BoardChoiceProofR24 proof){\n            this(t,o,chosen,count,p,rank,k,a,session,prior,proof,null);\n        }\n        Frame(int t,long o,int chosen,int count,double[] p,double[] rank,int[] k,double[] a,long session,\n              BoardReferenceR24 prior,BoardChoiceProofR24 proof,BoardTreeProofR24 study){\n            reference=prior;comparison=proof;tree=study;\n            index=t;ordinal=o;selected=chosen;settled=count;modelVersion=session;\n","              BoardReferenceR24 prior,BoardChoiceProofR24 proof){\n            reference=prior;comparison=proof;\n            index=t;ordinal=o;selected=chosen;settled=count;modelVersion=session;\n");
            body=revert369(body,"        final BoardChoiceProofR24 comparison;\n        final BoardTreeProofR24 tree;\n        Frame(int t,long o,int chosen,int count,double[] p,double[] rank,int[] k,double[] a){\n","        final BoardChoiceProofR24 comparison;\n        Frame(int t,long o,int chosen,int count,double[] p,double[] rank,int[] k,double[] a){\n");
        }
        if("BoardGrowthR24".equals(name)){
            body=revert369(body,"            String law=BoardPreferenceR24.base(parent.ast);\n            long units=(BoardMotionTreeR24.OP.equals(law)?BoardMotionTreeR24.COST:BoardChoiceR24.OP.equals(law)?BoardChoiceR24.COST:BoardEpochR24.OP.equals(law)?BoardEpochR24.COST:BoardInnovationR24.OP.equals(law)?BoardInnovationR24.COST:BoardAdaptiveR24.supports(law)||BoardAssignmentR24.kind(law)||BoardProcessR24.supports(law)?32768L:structured(law)?24576L:7168L)*n;\n            units+=BoardScalePathR24.cost(parent.ast)*n;\n","            String law=BoardPreferenceR24.base(parent.ast);\n            long units=(BoardChoiceR24.OP.equals(law)?BoardChoiceR24.COST:BoardEpochR24.OP.equals(law)?BoardEpochR24.COST:BoardInnovationR24.OP.equals(law)?BoardInnovationR24.COST:BoardAdaptiveR24.supports(law)||BoardAssignmentR24.kind(law)||BoardProcessR24.supports(law)?32768L:structured(law)?24576L:7168L)*n;\n            units+=BoardScalePathR24.cost(parent.ast)*n;\n");
            body=revert369(body,"            // grant keeps the original, already measured assignment law.\n            long readoutCost=BoardScalePathR24.cost(best.n)*n+(BoardMotionTreeR24.OP.equals(best.n.op)?BoardMotionTreeR24.COST:BoardChoiceR24.OP.equals(best.n.op)?BoardChoiceR24.COST:BoardEpochR24.OP.equals(best.n.op)?BoardEpochR24.COST:BoardInnovationR24.OP.equals(best.n.op)?BoardInnovationR24.COST:BoardAdaptiveR24.supports(best.n.op)||BoardAssignmentR24.kind(best.n.op)||BoardProcessR24.supports(best.n.op)?32768L:structured(best.n.op)?24576L:7168L)*n;\n            if(fromField)trial.put(\"observationPathWon\",BoardJourneyR24.raw(best.n.ints[0])==grow(0,a));\n","            // grant keeps the original, already measured assignment law.\n            long readoutCost=BoardScalePathR24.cost(best.n)*n+(BoardChoiceR24.OP.equals(best.n.op)?BoardChoiceR24.COST:BoardEpochR24.OP.equals(best.n.op)?BoardEpochR24.COST:BoardInnovationR24.OP.equals(best.n.op)?BoardInnovationR24.COST:BoardAdaptiveR24.supports(best.n.op)||BoardAssignmentR24.kind(best.n.op)||BoardProcessR24.supports(best.n.op)?32768L:structured(best.n.op)?24576L:7168L)*n;\n            if(fromField)trial.put(\"observationPathWon\",BoardJourneyR24.raw(best.n.ints[0])==grow(0,a));\n");
            body=revert369(body,"            if(best==null){trial.put(\"state\",\"NOT_ENOUGH_CONNECTED_EDGES\");return null;}\n            if(BoardMotionTreeR24.OP.equals(law)&&!BoardTreeNoteR24.applied(best.training)){\n                // A question which never changed a pre-draw distribution\n                // remains a training study. It earns no new policy identity.\n                trial.putAll(best.training);trial.put(\"state\",\"NO_CONDITIONAL_EFFECT\");\n                return null;\n            }\n            if(composition!=null){\n","            if(best==null){trial.put(\"state\",\"NOT_ENOUGH_CONNECTED_EDGES\");return null;}\n            if(composition!=null){\n");
            body=revert369(body,"            }\n            BoardRaceR24.train(this,list,fit,freeze,late,end,depth,streamBytes);\n            trial.put(\"paths\",Arrays.asList(a,b));\n","            }\n            for(var q:list)BoardRaceR24.measure(this,q,fit,freeze,late,end,depth);\n            trial.put(\"paths\",Arrays.asList(a,b));\n");
            body=revert369(body,"                int w=other==null?x:BoardJourneyR24.raw(other.ast.ints[0]);\n                if(conditionalAxes){\n                    // A common transform of both axes is not a new question.\n                    // Compare the two learned, one-sided transforms against\n                    // a two-sided transport on the same three funded seats.\n                    submit(list,incumbent,law,grow(0,a),grow(0,b==a?-b:b),null,null);\n                }else if(parent==null&&(pair!=null||BoardGeometryR24.supports(law)||BoardSequenceR24.supports(law)||BoardAdaptiveR24.ORBIT.equals(law)||BoardProcessR24.supports(law)||BoardAssignmentR24.kind(law))){\n                    // Include a composed path induced from two distinct\n","                int w=other==null?x:BoardJourneyR24.raw(other.ast.ints[0]);\n                if(parent==null&&(pair!=null||BoardGeometryR24.supports(law)||BoardSequenceR24.supports(law)||BoardAdaptiveR24.ORBIT.equals(law)||BoardProcessR24.supports(law)||BoardAssignmentR24.kind(law))){\n                    // Include a composed path induced from two distinct\n");
            body=revert369(body,"            int a=links.get(first),b=links.get((first+1)%links.size());\n            if(conditionalAxes){\n                var measured=new BoardMotionAxesR24(this,start,fit,a,b);\n                trial.put(BoardMotionAxesR24.KEY,measured.evidence());\n                a=measured.row;b=measured.column;\n            }\n            if(cohortCue!=0){\n","            int a=links.get(first),b=links.get((first+1)%links.size());\n            if(cohortCue!=0){\n");
            body=revert369(body,"        // plus both receipts per candidate per scheduled draw.\n        int predictionPeak=new BoardQueueR24(c.data,end,BoardMotionTreeR24.OP.equals(law)).peak(1);\n        long streamBytes=(conditionalAxes?BoardMotionAxesR24.HEAP:0L)+BoardJourneyR24.bytes(predictionPeak)+BoardScalePathR24.extra(predictionPeak)+\n                (BoardMotionTreeR24.OP.equals(law)?BoardMotionTreeR24.reserve(end,predictionPeak):0L)+\n                (BoardEpochR24.kind(law)?BoardEpochR24.reserve(c.data,end):0L)+\n                (512L<<10)+40L*n+(BoardGeometryR24.supports(law)?BoardGeometryR24.HEAP:0)+BoardFieldR24.storage(end,predictionPeak,BoardMotifR24.OP.equals(law),\n                    BoardCohortR24.OP.equals(law),BoardInnovationR24.OP.equals(law));\n        var claim=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,\n                streamBytes,()->Thread.currentThread().isInterrupted());\n        if(!claim.acquired())throw new MemoryBudgetR31.CapacityWait(claim.reason);\n","        // plus both receipts per candidate per scheduled draw.\n        int predictionPeak=new BoardQueueR24(c.data,end).peak(1);\n        var claim=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,\n                BoardJourneyR24.bytes(predictionPeak)+BoardScalePathR24.extra(predictionPeak)+\n                (BoardEpochR24.kind(law)?BoardEpochR24.reserve(c.data,end):0L)+\n                (512L<<10)+40L*n+(BoardGeometryR24.supports(law)?BoardGeometryR24.HEAP:0)+BoardFieldR24.bytes(c.data,end,BoardMotifR24.OP.equals(law),\n                    BoardCohortR24.OP.equals(law),BoardInnovationR24.OP.equals(law)),()->Thread.currentThread().isInterrupted());\n        if(!claim.acquired())throw new MemoryBudgetR31.CapacityWait(claim.reason);\n");
            body=revert369(body,"        boolean incumbent=slot==0&&parent==null&&other==null&&!expert;\n        long work=(incumbent?BoardJourneyR24.COST:BoardScalePathR24.COST)+(BoardMotionTreeR24.OP.equals(law)?BoardMotionTreeR24.COST:BoardChoiceR24.OP.equals(law)?BoardChoiceR24.COST:BoardEpochR24.OP.equals(law)?BoardEpochR24.COST:BoardInnovationR24.OP.equals(law)?BoardInnovationR24.COST:BoardFieldR24.WORK);\n        boolean conditionalAxes=parent==null&&BoardMotionTreeR24.OP.equals(law);\n        long units=(2L*(law==null?5L:3L)*work+(conditionalAxes?BoardMotionAxesR24.WORK:0L))*n;\n        if(!budget.quoteR24(units,units,false))return null;\n","        boolean incumbent=slot==0&&parent==null&&other==null&&!expert;\n        long work=(incumbent?BoardJourneyR24.COST:BoardScalePathR24.COST)+(BoardChoiceR24.OP.equals(law)?BoardChoiceR24.COST:BoardEpochR24.OP.equals(law)?BoardEpochR24.COST:BoardInnovationR24.OP.equals(law)?BoardInnovationR24.COST:BoardFieldR24.WORK);\n        long units=2L*(law==null?5L:3L)*work*n;\n        if(!budget.quoteR24(units,units,false))return null;\n");
        }
        if("BoardJourneyR24".equals(name)){
            body=revert369(body,"                    d.draws[t-1],q.travel.basis,offset);\n            if(shared!=null)Projection.normalize(q.travel.basis,offset,bank[h].dim);\n        }\n        if(shared!=null){\n            System.arraycopy(q.travel.basis,0,shared.design,0,shared.design.length);\n            shared.query=query;shared.ready=true;shared.computed++;\n        }\n","                    d.draws[t-1],q.travel.basis,offset);\n        }\n");
            body=revert369(body,"        q.travel.issued=t;\n        q.travel.normalized=shared!=null;\n        if(shared!=null){\n            shared.verify(d,t,path!=null);\n            if(shared.history!=history)throw new IllegalStateException(\"R24_SHARED_RESET\");\n            if(shared.ready){\n                query=shared.query;\n                System.arraycopy(shared.design,0,q.travel.basis,0,shared.design.length);\n                forecastCount++;shared.reused++;\n                return;\n            }\n        }\n        query=movement(d.draws[t-2],d.draws[t-1]);\n","        q.travel.issued=t;\n        query=movement(d.draws[t-2],d.draws[t-1]);\n");
            body=revert369(body,"    BoardJourneyR24(){this(false);}\n    BoardJourneyR24(boolean cross){this(cross,null);}\n    BoardJourneyR24(boolean cross,Shared input){\n        shared=input;\n        history=input==null?new History(cross):input.history;\n        if(history==null||history.calendar!=cross)throw new IllegalArgumentException(\"R24_SHARED_CALENDAR\");\n        path=cross?new BoardScalePathR24():null;\n        for(int i=0;i<H;i++)bank[i]=new Projection(WIDTH[i],cross);\n","    BoardJourneyR24(){this(false);}\n    BoardJourneyR24(boolean cross){\n        history=new History(cross);path=cross?new BoardScalePathR24():null;\n        for(int i=0;i<H;i++)bank[i]=new Projection(WIDTH[i],cross);\n");
            body=revert369(body,"    }\n    /**\n     * One chronological pass of TRAIN contestants with the same input\n     * calendar. Keep only the CURRENT design. Pending receipts own copies,\n     * so neither advancing the calendar nor a different program's fit can\n     * change a forecast after it has been issued.\n     */\n    static final class Shared {\n        final ReplayDatasetR27 dataset;\n        final boolean calendar;\n        final double[] design;\n        private long cutoff;\n        private int next;\n        History history;\n        private boolean ready;\n        private long query;\n        int computed,reused;\n        Shared(ReplayDatasetR27 d,int from,boolean cross){\n            dataset=d;calendar=cross;next=from;\n            cutoff=from>0?d.causal.before(from-1):-1;\n            design=new double[H*CELL*(cross?BoardScalePathR24.DIM:F)];\n        }\n        void advance(int t){\n            if(t!=next)throw new IllegalStateException(\"R24_SHARED_ORDER\");\n            long current=dataset.causal.before(t);\n            if(BoardQueueR24.reset(dataset,t,cutoff,current))history=null;\n            cutoff=current;ready=false;next++;\n            if(!dataset.legacyIdentityR31&&current<=0)return;\n            if(history==null)history=new History(calendar);\n            history.advance(dataset,t);\n        }\n        void verify(ReplayDatasetR27 d,int t,boolean cross){\n            if(d!=dataset||calendar!=cross||t+1!=next||history==null||history.last!=t\n                    ||history.cutoff!=d.causal.before(t))throw new IllegalStateException(\"R24_SHARED_INPUT\");\n        }\n    }\n\n    final History history;\n    private final Shared shared;\n    final BoardScalePathR24 path;\n","    }\n    final History history;\n    final BoardScalePathR24 path;\n");
            body=revert369(body,"            System.arraycopy(p,off,s.nativeP,off,CELL);\n            if(!s.normalized)normalize(s.basis,first,dim);\n            age(s.issued);\n","            System.arraycopy(p,off,s.nativeP,off,CELL);\n            for(int j=0;j<dim;j++){\n                double norm=1.;\n                for(int k=first+j;k<first+dim*CELL;k+=dim)norm+=s.basis[k]*s.basis[k];\n                double w=1./StrictMath.sqrt(norm);\n                for(int k=first+j;k<first+dim*CELL;k+=dim)s.basis[k]*=w;\n            }\n            age(s.issued);\n");
            body=revert369(body,"        double share(){return Math.max(0.,Math.min(1.,(1.+improvement)/(1.+magnitude)));}\n        static void normalize(double[] x,int first,int dim){\n            for(int j=0;j<dim;j++){\n                double norm=1.;\n                for(int k=first+j;k<first+dim*CELL;k+=dim)norm+=x[k]*x[k];\n                double w=1./StrictMath.sqrt(norm);\n                for(int k=first+j;k<first+dim*CELL;k+=dim)x[k]*=w;\n            }\n        }\n        void apply(Stamp s,int h,double[] p){\n","        double share(){return Math.max(0.,Math.min(1.,(1.+improvement)/(1.+magnitude)));}\n        void apply(Stamp s,int h,double[] p){\n");
            body=revert369(body,"        int issued;\n        boolean normalized;\n        final double[] basis,nativeP=new double[H*CELL],proposal;\n","        int issued;\n        final double[] basis,nativeP=new double[H*CELL],proposal;\n");
        }
        if("BoardOriginalR24".equals(name)){
            body=revert369(body,"                if(receipts!=null)receipts.add(new BoardReceiptR24(frame,item,BoardReferenceR24.read(q,frame.selected),\n                        owner.choice?BoardChoiceProofR24.read(q,frame):null,\n                        owner.motion?BoardTreeProofR24.read(q,frame):null,owner.motion));\n                if(page.last==null){page.last=frame;page.latest=f.issue;}\n","                if(receipts!=null)receipts.add(new BoardReceiptR24(frame,item,BoardReferenceR24.read(q,frame.selected),\n                        owner.choice?BoardChoiceProofR24.read(q,frame):null));\n                if(page.last==null){page.last=frame;page.latest=f.issue;}\n");
            body=revert369(body,"        for(RankedResultR24.Observation x:rows)wanted.put(x.issue,x);\n        String base=BoardReferenceR24.withReference(db,SELECT);\n        String sql=owner.motion?BoardTreeProofR24.join(db,base,receipts!=null):\n                BoardChoiceProofR24.join(db,base,receipts!=null&&owner.choice);\n        try(Cursor q=db.rawQuery(sql+\"AND f.target_ordinal<? ORDER BY f.target_ordinal DESC LIMIT ?\",\n","        for(RankedResultR24.Observation x:rows)wanted.put(x.issue,x);\n        String sql=BoardChoiceProofR24.join(db,BoardReferenceR24.withReference(db,SELECT),receipts!=null&&owner.choice);\n        try(Cursor q=db.rawQuery(sql+\"AND f.target_ordinal<? ORDER BY f.target_ordinal DESC LIMIT ?\",\n");
            body=revert369(body,"        if(f.comparison!=null)f.comparison.append(q,f,id,t,proof);\n        if(f.tree!=null)f.tree.append(q,f,id,t,proof);\n    }\n","        if(f.comparison!=null)f.comparison.append(q,f,id,t,proof);\n    }\n");
        }
        if("BoardPreferenceR24".equals(name)){
            body=revert369(body,"    static int index(String op){\n        if(BoardMotionTreeR24.OP.equals(op))return BoardMotionTreeR24.CODE;\n        if(BoardInnovationR24.OP.equals(op))return BoardInnovationR24.CODE;\n","    static int index(String op){\n        if(BoardInnovationR24.OP.equals(op))return BoardInnovationR24.CODE;\n");
            body=revert369(body,"    static boolean registered(int law){\n        return law>=0&&(law<OPS.length||law==BoardNeuralR24.CODE||law==BoardContrastR24.CODE||law==BoardMotifR24.CODE||law==BoardCohortR24.CODE||law==BoardInnovationR24.CODE||law==BoardMotionTreeR24.CODE);\n    }\n    static String provider(int law){\n        if(law==BoardMotionTreeR24.CODE)return BoardMotionTreeR24.OP;\n        if(law==BoardInnovationR24.CODE)return BoardInnovationR24.OP;\n","    static boolean registered(int law){\n        return law>=0&&(law<OPS.length||law==BoardNeuralR24.CODE||law==BoardContrastR24.CODE||law==BoardMotifR24.CODE||law==BoardCohortR24.CODE||law==BoardInnovationR24.CODE);\n    }\n    static String provider(int law){\n        if(law==BoardInnovationR24.CODE)return BoardInnovationR24.OP;\n");
        }
        if("BoardProcessNoteR24".equals(name)){
            body=revert369(body,"        BoardScaleTrialR24.append(out,m);\n        BoardTreeNoteR24.append(out,m);\n        BoardAtomPriorR24.append(out,m,source,gen);\n","        BoardScaleTrialR24.append(out,m);\n        BoardAtomPriorR24.append(out,m,source,gen);\n");
            body=revert369(body,"                if(proposals>0)lines.append(\"\\n形成本轮提案 \").append(proposals).append(\" 条 · 累计拟合 \").append(fit).append(\" 期次\");\n                continue;\n            }\n            if(BoardMotionTreeR24.OP.equals(op)){\n                check(fit<=10000L*proposals&&expanded==0&&partitions==0);\n                lines.append(\"\\n整盘迁移条件树 · 送筛 \").append(n).append(\" · 通过 \").append(kept);\n                continue;\n","                if(proposals>0)lines.append(\"\\n形成本轮提案 \").append(proposals).append(\" 条 · 累计拟合 \").append(fit).append(\" 期次\");\n                continue;\n");
            body=revert369(body,"        StringBuilder lines=new StringBuilder();\n        check(methods.size()<=BoardProgramR24.OPS.length+7);\n        for(var entry:methods.entrySet()){\n            String op=entry.getKey();\n            check(BoardMotionTreeR24.OP.equals(op)||BoardInnovationR24.OP.equals(op)||BoardBlendR24.OP.equals(op)||BoardNeuralR24.OP.equals(op)||BoardContrastR24.OP.equals(op)||BoardCohortR24.OP.equals(op)||BoardMotifR24.OP.equals(op)||Arrays.asList(BoardProgramR24.OPS).contains(op));\n            var a=list(entry.getValue(),7);check(a.size()==7);\n","        StringBuilder lines=new StringBuilder();\n        check(methods.size()<=BoardProgramR24.OPS.length+6);\n        for(var entry:methods.entrySet()){\n            String op=entry.getKey();\n            check(BoardInnovationR24.OP.equals(op)||BoardBlendR24.OP.equals(op)||BoardNeuralR24.OP.equals(op)||BoardContrastR24.OP.equals(op)||BoardCohortR24.OP.equals(op)||BoardMotifR24.OP.equals(op)||Arrays.asList(BoardProgramR24.OPS).contains(op));\n            var a=list(entry.getValue(),7);check(a.size()==7);\n");
            body=revert369(body,"        BoardScaleTrialR24.publish(note,studies);\n        BoardTreeNoteR24.publish(note,studies);\n        EpochFitNoteR24.publish(note,studies);\n","        BoardScaleTrialR24.publish(note,studies);\n        EpochFitNoteR24.publish(note,studies);\n");
            body=revert369(body,"            String op=String.valueOf(m.get(\"domain\"));\n            if((!BoardMotionTreeR24.OP.equals(op)&&!BoardEpochR24.kind(op)&&!supports(op)&&!BoardAdaptiveR24.supports(op)&&!BoardAssignmentR24.kind(op))||!m.containsKey(\"assignmentFit\"))continue;\n            int[] a=reached.computeIfAbsent(op,unused->new int[7]);\n","            String op=String.valueOf(m.get(\"domain\"));\n            if((!BoardEpochR24.kind(op)&&!supports(op)&&!BoardAdaptiveR24.supports(op)&&!BoardAssignmentR24.kind(op))||!m.containsKey(\"assignmentFit\"))continue;\n            int[] a=reached.computeIfAbsent(op,unused->new int[7]);\n");
            body=revert369(body,"        if(selected.journey!=null)trial.put(BoardJourneyR24.KEY,JourneyReportR24.record(selected));\n        if(selected.motion!=null){\n            trial.put(\"assignmentFit\",selected.motion.settled);\n            BoardTreeNoteR24.measured(trial,selected);return;\n        }\n        if(selected.epoch!=null){\n","        if(selected.journey!=null)trial.put(BoardJourneyR24.KEY,JourneyReportR24.record(selected));\n        if(selected.epoch!=null){\n");
        }
        if("BoardProgramR24".equals(name)){
            body=revert369(body,"            return explain(underlying(n))+\" · 配对选位 \"+BoardPreferenceR24.formula(n.ints[2]);\n        String law=BoardMotionTreeR24.OP.equals(n.op)?BoardMotionTreeR24.NAME:\n                BoardInnovationR24.OP.equals(n.op)?\"双向误差矩阵学习\":\n                BoardCohortR24.OP.equals(n.op)?\"二元与三元组联合迁移\":\n","            return explain(underlying(n))+\" · 配对选位 \"+BoardPreferenceR24.formula(n.ints[2]);\n        String law=BoardInnovationR24.OP.equals(n.op)?\"双向误差矩阵学习\":\n                BoardCohortR24.OP.equals(n.op)?\"二元与三元组联合迁移\":\n");
            body=revert369(body,"        if(!word(a)||!word(b))return false;\n        if(BoardMotionTreeR24.OP.equals(n.op))return a!=b&&BoardJourneyR24.direct(n);\n        if(BoardCohortR24.OP.equals(n.op)||BoardInnovationR24.OP.equals(n.op))return a!=b;\n","        if(!word(a)||!word(b))return false;\n        if(BoardCohortR24.OP.equals(n.op)||BoardInnovationR24.OP.equals(n.op))return a!=b;\n");
            body=revert369(body,"    }\n    static boolean structured(String op){return BoardMotionTreeR24.OP.equals(op)||EXCHANGE.equals(op)||COMPATIBLE.equals(op)||BoardSequenceR24.supports(op)||BoardAdaptiveR24.supports(op)||BoardProcessR24.supports(op)||BoardAssignmentR24.kind(op);}\n    static final int MAX_LAG=31;\n","    }\n    static boolean structured(String op){return EXCHANGE.equals(op)||COMPATIBLE.equals(op)||BoardSequenceR24.supports(op)||BoardAdaptiveR24.supports(op)||BoardProcessR24.supports(op)||BoardAssignmentR24.kind(op);}\n    static final int MAX_LAG=31;\n");
            body=revert369(body,"        if(BoardNeuralR24.OP.equals(op)||BoardContrastR24.OP.equals(op))return \"I08\";\n        if(BoardMotionTreeR24.OP.equals(op))return \"I07\";\n        if(BoardProcessR24.supports(op))return BoardProcessR24.source(op);\n","        if(BoardNeuralR24.OP.equals(op)||BoardContrastR24.OP.equals(op))return \"I08\";\n        if(BoardProcessR24.supports(op))return BoardProcessR24.source(op);\n");
        }
        if("BoardQueueR24".equals(name)){
            body=revert369(body,"            long cutoff=d.causal.before(t);\n            if(reset(d,t,prior,cutoff)&&!(motion&&BoardMotionTreeR24.bridge(d,t,prior,cutoff))){\n                if(delayed!=null)delayed.clear();\n","            long cutoff=d.causal.before(t);\n            if(reset(d,t,prior,cutoff)){\n                if(delayed!=null)delayed.clear();\n");
            body=revert369(body,"    }\n    BoardQueueR24(ReplayDatasetR27 d,int end){this(d,end,false);}\n    BoardQueueR24(ReplayDatasetR27 d,int end,boolean motion){\n        if(end<0||end>d.size())throw new IllegalArgumentException(\"BOARD_QUEUE_END\");\n","    }\n    BoardQueueR24(ReplayDatasetR27 d,int end){\n        if(end<0||end>d.size())throw new IllegalArgumentException(\"BOARD_QUEUE_END\");\n");
        }
        if("BoardRaceR24".equals(name)){
            body=revert369(body,"        }\n        void finish(boolean feedback){\n            if(!feedback&&(trained<0||stream.consumed!=trained||!stream.wait.isEmpty()))\n                throw new IllegalStateException(\"FIELD_RACE_REFIT\");\n            if(!stream.current())throw new ModelSurfaceProviderR30.Blocked(\"FIELD_RACE_INPUT_CHANGED\");\n            if(feedback)proposal.lane=lane;else proposal.fixed=lane;\n        }\n    }\n","        }\n        if(!feedback&&(trained<0||stream.consumed!=trained||!stream.wait.isEmpty()))\n            throw new IllegalStateException(\"FIELD_RACE_REFIT\");\n        if(!stream.current())throw new ModelSurfaceProviderR30.Blocked(\"FIELD_RACE_INPUT_CHANGED\");\n        return lane;\n    }\n");
            body=revert369(body,"            // A valid pre-draw score may advance the ordinal ring even if its label arrives too late.\n            if(t<freeze||visible(d,t,depth)<depth||!g.allowed(t,t<cut?cut:end))return;\n            int part=t<cut?0:1;\n","            // A valid pre-draw score may advance the ordinal ring even if its label arrives too late.\n            if(t<freeze||visible(d,t,depth)<depth||!g.allowed(t,t<cut?cut:end))continue;\n            int part=t<cut?0:1;\n");
            body=revert369(body,"            }\n            if(ticket==null)return;\n            int chosen=stream.chosen;\n","            }\n            if(ticket==null)continue;\n            int chosen=stream.chosen;\n");
            body=revert369(body,"    }\n    private static void validate(BoardGrowthR24 g,Proposal proposal,int start,int freeze,int end,int depth){\n        if(start<g.c.split.trainFrom||start>=freeze||end!=g.c.split.trainTo||end!=ReplayEvaluatorR27.allowedRowsR24(end)\n                ||depth<need(proposal.n)||depth>MAX_LAG+1||proposal.fixed!=null)\n            throw new IllegalArgumentException(\"FIELD_RACE_TRAIN\");\n    }\n    static void measure(BoardGrowthR24 g,Proposal proposal,int start,int freeze,int cut,int end,int depth){\n        validate(g,proposal,start,freeze,end,depth);\n        var one=Collections.singletonList(proposal);\n        run(g,one,start,freeze,cut,end,depth,false);\n        if(Double.isFinite(proposal.score()))run(g,one,start,freeze,cut,end,depth,true);\n    }\n\n    // Only simultaneous TRAIN programs with identical physical input clocks.\n    // The first stream has already been reserved by the proposal owner.\n    // Use one independent stream at a time if a larger group does not fit.\n    static void train(BoardGrowthR24 g,List<Proposal> entries,int start,int freeze,int cut,int end,int depth,long bytes){\n        if(entries.isEmpty()||bytes<=0)throw new IllegalArgumentException(\"FIELD_RACE_BATCH\");\n        boolean path=BoardScalePathR24.active(entries.get(0).n),together=entries.size()>1;\n        for(var q:entries){\n            validate(g,q,start,freeze,end,depth);\n            if(!BoardJourneyR24.direct(q.n)||BoardScalePathR24.active(q.n)!=path||q.n.modelPositions!=0)together=false;\n        }\n        if(together){\n            long extra=Math.addExact(32L<<10,Math.multiplyExact(entries.size()-1L,bytes));\n            var request=g.c.cache.memoryBudgetR31().tryAcquire(BoardGrowthR24.KEY,MemoryBudgetR31.Kind.RESEARCH,\n                    extra,()->Thread.currentThread().isInterrupted());\n            if(request.acquired()){\n                try(var ignored=request.lease){\n                    run(g,entries,start,freeze,cut,end,depth,false);\n                    var live=new ArrayList<Proposal>();\n                    for(var q:entries)if(Double.isFinite(q.score()))live.add(q);\n                    if(!live.isEmpty())run(g,live,start,freeze,cut,end,depth,true);\n                    return;\n                }\n            }\n            if(request.reason==MemoryBudgetR31.WaitReason.CANCELLED)\n                throw new MemoryBudgetR31.CapacityWait(request.reason);\n        }\n        for(var q:entries)measure(g,q,start,freeze,cut,end,depth);\n    }\n    private static void run(BoardGrowthR24 g,List<Proposal> entries,int start,int freeze,int cut,int end,int depth,boolean feedback){\n        var joint=entries.size()==1?null:new BoardJourneyR24.Shared(g.c.data,start,BoardScalePathR24.active(entries.get(0).n));\n        var all=new Run[entries.size()];\n        for(int i=0;i<all.length;i++)all[i]=new Run(g,entries.get(i),start,freeze,cut,end,joint);\n        for(int t=start;t<end;t++){\n            if((t&3)==0)CooperativeContinuationR26.poll();\n            if(joint!=null)joint.advance(t);\n            for(var one:all)one.observe(g,t,freeze,cut,end,depth,feedback);\n        }\n        for(var one:all)one.finish(feedback);\n    }\n    private static final class Run {\n        final Proposal proposal;\n        final Lane lane;\n        final PolicySpecR27 spec;\n        final BoardFieldR24.Stream stream;\n        final ReplayEvaluatorR27.SelectorStateR31 selector;\n        final double[] row=new double[K];\n        final int[] order=new int[K],k3=new int[3];\n        int trained=-1;\n        Run(BoardGrowthR24 g,Proposal q,int start,int freeze,int cut,int end,BoardJourneyR24.Shared shared){\n            var d=g.c.data;\n            proposal=q;lane=new Lane(freeze,cut,end);\n            spec=policy(q.n,null);\n            stream=new BoardFieldR24.Stream(q.n,d,g.c.cache);\n            selector=new ReplayEvaluatorR27.SelectorStateR31(spec);\n            if(selector.calendar==null)throw new IllegalStateException(\"FIELD_RACE_CALENDAR\");\n            stream.movement=shared;\n            stream.next=start;stream.lastCutoff=start==0?-1:d.causal.before(start-1);\n        }\n        void observe(BoardGrowthR24 g,int t,int freeze,int cut,int end,int depth,boolean feedback){\n            var c=g.c;\n            var d=c.data;\n            selector.beginRow(d,t);\n","    }\n    static void measure(BoardGrowthR24 g,Proposal proposal,int start,int freeze,int cut,int end,int depth){\n        var c=g.c;\n        var d=c.data;\n        if(start<c.split.trainFrom||start>=freeze||end!=c.split.trainTo||end!=ReplayEvaluatorR27.allowedRowsR24(end)\n                ||depth<need(proposal.n)||depth>MAX_LAG+1||proposal.fixed!=null)\n            throw new IllegalArgumentException(\"FIELD_RACE_TRAIN\");\n        proposal.fixed=run(g,proposal,start,freeze,cut,end,depth,false);\n        // Avoid a second fit when the unchanged whole-field support\n        // requirements already veto a path.\n        if(Double.isFinite(proposal.score()))proposal.lane=run(g,proposal,start,freeze,cut,end,depth,true);\n    }\n    private static Lane run(BoardGrowthR24 g,Proposal proposal,int start,int freeze,int cut,int end,int depth,boolean feedback){\n        var c=g.c;\n        var d=c.data;\n        var lane=new Lane(freeze,cut,end);\n        var spec=policy(proposal.n,null);\n        var stream=new BoardFieldR24.Stream(proposal.n,d,c.cache);\n        var selector=new ReplayEvaluatorR27.SelectorStateR31(spec);\n        if(selector.calendar==null)throw new IllegalStateException(\"FIELD_RACE_CALENDAR\");\n        var row=new double[K];var order=new int[K];var k3=new int[3];\n        // The preceding discovery segment supplied the path. Initialize\n        // a fresh learner at the start of the fitting segment.\n        stream.next=start;stream.lastCutoff=start==0?-1:d.causal.before(start-1);\n        int trained=-1;\n        for(int t=start;t<end;t++){\n            if((t&3)==0)CooperativeContinuationR26.poll();\n            selector.beginRow(d,t);\n");
        }
        if("BoardReceiptR24".equals(name)){
            body=revert369(body,"                String.format(Locale.ROOT,\"\\n三号概率和 %.2f%%    选位评分 %+.4f\",\n                        100.*BoardFieldR24.mass(values,row*10,selected[row]),score[row])+\n                (motion==null?\"\":motion.row(row,selected[row]));\n    }\n","                String.format(Locale.ROOT,\"\\n三号概率和 %.2f%%    选位评分 %+.4f\",\n                        100.*BoardFieldR24.mass(values,row*10,selected[row]),score[row]);\n    }\n");
            body=revert369(body,"                reference.kind==BoardReferenceR24.ORDER?\"校正前\":\"配对前\";\n        return note+\"\\n\"+role+\"    \"+(reference.prior==position?\"保留第 \"+position+\" 位\":\n                \"第 \"+reference.prior+\" 位 → 第 \"+position+\" 位\")+\n","                reference.kind==BoardReferenceR24.ORDER?\"校正前\":\"配对前\";\n        return \"\\n\"+role+\"    \"+(reference.prior==position?\"保留第 \"+position+\" 位\":\n                \"第 \"+reference.prior+\" 位 → 第 \"+position+\" 位\")+\n");
            body=revert369(body,"    public String prior(){\n        String note=motion!=null?\"\\n\"+motion.headline(position,selected):\n                treeExpected?\"\\n本期缺少可核实的条件树记录。\":\"\";\n        if(reference==null)return note;\n        String role=reference.kind==BoardReferenceR24.SIGNAL?\"同日比较\":\n","    public String prior(){\n        if(reference==null)return \"\";\n        String role=reference.kind==BoardReferenceR24.SIGNAL?\"同日比较\":\n");
            body=revert369(body,"        }\n        if(motion!=null)text.append(\"\\n\\n\").append(motion.path());\n        return text.toString();\n","        }\n        return text.toString();\n");
            body=revert369(body,"                    BoardChoiceProofR24 frozen){\n        this(board,fact,earlier,frozen,board.tree,board.tree!=null);\n    }\n    BoardReceiptR24(BoardFieldR24.Frame board,RankedResultR24.Observation fact,BoardReferenceR24 earlier,\n                    BoardChoiceProofR24 frozen,BoardTreeProofR24 tree,boolean expected){\n        contrast=frozen;motion=tree;treeExpected=expected;\n        reference=earlier!=null&&earlier.valid(board.selected)?earlier:null;\n","                    BoardChoiceProofR24 frozen){\n        contrast=frozen;\n        reference=earlier!=null&&earlier.valid(board.selected)?earlier:null;\n");
            body=revert369(body,"    private final BoardChoiceProofR24 contrast;\n    private final BoardTreeProofR24 motion;\n    private final boolean treeExpected;\n    BoardReceiptR24(BoardFieldR24.Frame board,RankedResultR24.Observation fact){\n","    private final BoardChoiceProofR24 contrast;\n    BoardReceiptR24(BoardFieldR24.Frame board,RankedResultR24.Observation fact){\n");
        }
        if("EvolutionLoopR27".equals(name)){
            body=revert369(body,"                            \"I06\".equals(id)?BoardProcessR24.BRANCH:\n                            \"I07\".equals(id)?BoardMotionTreeR24.OP:\n                            \"I09\".equals(id)?(ordinary==2&&(generation&1)==1?BoardProcessR24.PRODUCT:BoardAdaptiveR24.GRAPH):\n","                            \"I06\".equals(id)?BoardProcessR24.BRANCH:\n                            \"I09\".equals(id)?(ordinary==2&&(generation&1)==1?BoardProcessR24.PRODUCT:BoardAdaptiveR24.GRAPH):\n");
        }
        if("FormulaDescriptionR24".equals(name)){
            body=revert369(body,"                BoardProcessR24.detail(BoardPreferenceR24.base(root))+\n                (BoardMotionTreeR24.member(root)?BoardMotionTreeR24.DETAIL:\"\")+\n                BoardSequenceR24.explanation(BoardPreferenceR24.base(root))+\n","                BoardProcessR24.detail(BoardPreferenceR24.base(root))+\n                BoardSequenceR24.explanation(BoardPreferenceR24.base(root))+\n");
            body=revert369(body,"        scalePath=board&&BoardScalePathR24.armsWithPath(p.ast)>0;\n        motion=board&&!BoardBlendR24.blend(p.ast)&&BoardMotionTreeR24.member(p.ast);\n        choice=board&&!BoardBlendR24.blend(p.ast)&&BoardChoiceR24.member(p.ast);\n","        scalePath=board&&BoardScalePathR24.armsWithPath(p.ast)>0;\n        choice=board&&!BoardBlendR24.blend(p.ast)&&BoardChoiceR24.member(p.ast);\n");
            body=revert369(body,"    }\n    public final boolean board,choice,renewal,journey,scalePath,motion;\n    public String site(){return board?\"十位联选\":\"第 \"+position+\" 位\";}\n","    }\n    public final boolean board,choice,renewal,journey,scalePath;\n    public String site(){return board?\"十位联选\":\"第 \"+position+\" 位\";}\n");
        }
        if("PolicyAstR27".equals(name)){
            body=revert369(body,"            case BoardTriplesR24.OP:\n            case BoardMotionTreeR24.OP:case BoardSequenceR24.LINK:case BoardSequenceR24.PATH:case BoardSequenceR24.SWITCH:case BoardEpochR24.OP:case BoardChoiceR24.OP:\n            case BoardBlendR24.OP:\n","            case BoardTriplesR24.OP:\n            case BoardSequenceR24.LINK:case BoardSequenceR24.PATH:case BoardSequenceR24.SWITCH:case BoardEpochR24.OP:case BoardChoiceR24.OP:\n            case BoardBlendR24.OP:\n");
            body=revert369(body,"        LEAVES.put(BoardInnovationR24.OP,new Object[]{2,Type.PROB});\n        LEAVES.put(BoardMotionTreeR24.OP,new Object[]{2,Type.PROB});\n        LEAVES.put(BoardCohortR24.OP,new Object[]{2,Type.PROB});\n","        LEAVES.put(BoardInnovationR24.OP,new Object[]{2,Type.PROB});\n        LEAVES.put(BoardCohortR24.OP,new Object[]{2,Type.PROB});\n");
        }
        if("PolicySpecR27".equals(name)){
            body=revert369(body,"            if(BoardEpochR24.member(ast))m.put(\"jointEpochs\",BoardEpochR24.ABI);\n            if(BoardMotionTreeR24.member(ast))m.put(\"jointMotionTree\",BoardMotionTreeR24.ABI);\n            if(BoardChoiceR24.member(ast))m.put(\"jointK3Comparison\",BoardChoiceR24.ABI);\n","            if(BoardEpochR24.member(ast))m.put(\"jointEpochs\",BoardEpochR24.ABI);\n            if(BoardChoiceR24.member(ast))m.put(\"jointK3Comparison\",BoardChoiceR24.ABI);\n");
        }
        if("SchemaR27".equals(name)){
            body=revert369(body,"        FreezeReturnR24.immutable(BoardReferenceR24.TABLE,\"DELETE\"),\n        BoardTreeProofR24.CREATE,BoardTreeProofR24.GUARD,\n        FreezeReturnR24.immutable(BoardTreeProofR24.TABLE,\"INSERT\"),\n        FreezeReturnR24.immutable(BoardTreeProofR24.TABLE,\"UPDATE\"),\n        FreezeReturnR24.immutable(BoardTreeProofR24.TABLE,\"DELETE\"),\n        BoardChoiceProofR24.CREATE,BoardChoiceProofR24.GUARD,\n","        FreezeReturnR24.immutable(BoardReferenceR24.TABLE,\"DELETE\"),\n        BoardChoiceProofR24.CREATE,BoardChoiceProofR24.GUARD,\n");
        }
        if("WinEnvelopeR24".equals(name)){
            body=revert369(body,"        int prior=count(WIDTH,WIDTH),recent=count(0,WIDTH);\n        var path=new RollingBandR24(tape(),acts,hits);\n        return reason+String.format(Locale.ROOT,\"\\n相邻两段各 %d 次    %.2f%% → %.2f%%    %+.2f 个百分点\",\n                WIDTH,100.*prior/WIDTH,100.*recent/WIDTH,100.*(recent-prior)/WIDTH)+\"\\n\"+path.describe();\n    }\n","        int prior=count(WIDTH,WIDTH),recent=count(0,WIDTH);\n        return reason+String.format(Locale.ROOT,\"\\n相邻两段各 %d 次    %.2f%% → %.2f%%    %+.2f 个百分点\",\n                WIDTH,100.*prior/WIDTH,100.*recent/WIDTH,100.*(recent-prior)/WIDTH);\n    }\n");
        }
        return body.getBytes(UTF_8);
    }
    @Test public void jointArchiveGeneration410IsPinned() throws Exception {
        Path root=R27TestSupport.root().toPath().resolve(ROOT+"strategyv2");
        String[][] reviewed={
                {"BoardEpochR24","784b912600b87b0bd210504a95903944d922aeeef6e5452647bd124922f37ddc"},
                {"BoardFieldR24","03d0fc6869469f6b58b4e780e957d6d43e3d87b92282bc9c35923ee96874c3c7"},
                {"BoardGrowthR24","2d0cb07cf62663b6cfe1a258596f51f77997fb7e7299ad9620d074c637baa5cb"},
                {"BoardJourneyR24","0491f101357e63c57746fd8c79d839b752f370ab5c115cf60356a1916698647a"},
                {"BoardMotionAxesR24","af27e68031cc5fecc6ba954a2b24d8ec78e2d831d483af8e2f771ae17f07b00a"},
                {"BoardMotionTreeR24","67ea5d63c697535e88b302bf0ee3df8546bcc5faf5af05c54a37fc72bba1c26c"},
                {"BoardOriginalR24","a9694cc0ac25c9d52b30dc9c859517782f130de190fb29b39b2723436a616932"},
                {"BoardPreferenceR24","7df6cb90e159e89fe779a7559c81fb70134181f7ae7ba9d6771a2e75a9de5101"},
                {"BoardProcessNoteR24","cbc1f3fba2de9704409f0a77291e8b0c82547ae6ebd88fcfb202951b0a58692c"},
                {"BoardProgramR24","9e4c6d7483108cdb84fb2f033ae9dbca4b0ca9ec3564ff9d8c3a9fc3fabbcc66"},
                {"BoardQueueR24","90bd77f5d931a685ca540136dfcfaab71b1c4edd8a9f1cfe92e8fc583bf90996"},
                {"BoardRaceR24","f4900bd9451738bc657ce19de2f9813a6503c46f81e3c592f1fb16de35f1fc1c"},
                {"BoardReceiptR24","abfb89f62fcc52a13f1b598d5bca59d796270988128f07e78b07949f048af1d1"},
                {"BoardTreeNoteR24","5bd67ea02744c6fd7d30cd936b81f2961355b85efd49f783ad404d3046cdf662"},
                {"BoardTreeProofR24","42345bde25a8c2733b477c8c299572bdfb7b25bfb229a6c70ff580692a5f2247"},
                {"EvolutionLoopR27","472c97e5ec1c08f378bbcc4c5af964d50917e80c0bf6559d579b0d51c9c6ad15"},
                {"FormulaDescriptionR24","6e40b2aa600a4d4939474be3d5421b4338edc736ad7a909759add87a045248eb"},
                {"MatrixBreakR24","649225252b6e93a668636f2d90406b13117a4bdbcfbfa26dd1b0d227ddaa9486"},
                {"PolicyAstR27","c6c279ff6c28103d47d452868e6d7d68dc862fca79e20656898421553a39aa60"},
                {"PolicySpecR27","79020275eba7196b343ff23b610828be576955f4888dc1eacbf100673d0bf3e3"},
                {"RemapPolicyR24","23566aa61e1813b6f47450c62d37b5c03abca1f7eeb3a291853f4fb4bc45c63b"},
                {"RemapStudyR24","096029a8f28f2da2ed2dbb36e55112ff59745642a685c1bcc5991f2c79287465"},
                {"RollingBandR24","7501834e5281ecece59101113949247e9d3d79e7072c0880971e41e6789da8db"},
                {"SchemaR27","4916f47abf4093e6d8ddad8c779690377ebb476f163c9acac25e8e4d923a5a67"},
                {"StableSelectionR24","b2260cb96e1dc41e1b0448946ab1863c9949a872f462a1db588bf6e964c13360"},
                {"WinEnvelopeR24","c0d9e757a536cdc387902852dee717bd9dc7cd31cbda0d823cb45b691157c531"}
        };
        for(String[] x:reviewed){
            byte[] source=ReviewedDelta35Test.from414("strategyv2/"+x[0],Files.readAllBytes(root.resolve(x[0]+".java")));
            source=before414(x[0],source);
            source=before413(x[0],source);
            source=before412(x[0],source);
            source=before411(x[0],source);
            assertEquals(x[0],x[1],StatsR27.sha256(source));
            source[source.length/2]^=1;
            assertNotEquals(x[1],StatsR27.sha256(source));
        }
    }

    private static byte[] before411(String name,byte[] src){
        String body=new String(src,UTF_8);
        if("BoardEpochR24".equals(name)){
            body=revert369(body,"    static long units(PolicyAstR27.Node n){\n        if(BoardInteractionR24.member(n))return BoardMotionTreeR24.work(BoardInteractionR24.OP);\n        if(BoardChoiceR24.member(n))return BoardChoiceR24.COST;\n","    static long units(PolicyAstR27.Node n){\n        if(BoardChoiceR24.member(n))return BoardChoiceR24.COST;\n");
        }
        if("BoardFieldR24".equals(name)){
            body=revert369(body,"            if(BoardScalePathR24.active(n))base+=BoardScalePathR24.extra(peak);\n            if(BoardMotionTreeR24.member(n))base+=BoardMotionTreeR24.reserve(end,peak,BoardInteractionR24.member(n));\n            if(BoardEpochR24.member(n))base+=BoardEpochR24.EXTRA+BoardEpochR24.TICKET*(peak+3L);\n","            if(BoardScalePathR24.active(n))base+=BoardScalePathR24.extra(peak);\n            if(BoardMotionTreeR24.member(n))base+=BoardMotionTreeR24.reserve(end,peak);\n            if(BoardEpochR24.member(n))base+=BoardEpochR24.EXTRA+BoardEpochR24.TICKET*(peak+3L);\n");
            body=revert369(body,"            String law=BoardPreferenceR24.base(node);\n            if(!carry)motion=BoardMotionTreeR24.kind(law)?new BoardMotionTreeR24(BoardInteractionR24.OP.equals(law)):null;\n            alignment=BoardInnovationR24.OP.equals(law)?new BoardInnovationR24():\n","            String law=BoardPreferenceR24.base(node);\n            if(!carry)motion=BoardMotionTreeR24.OP.equals(law)?new BoardMotionTreeR24():null;\n            alignment=BoardInnovationR24.OP.equals(law)?new BoardInnovationR24():\n");
        }
        if("BoardGrowthR24".equals(name)){
            body=revert369(body,"            String law=BoardPreferenceR24.base(parent.ast);\n            long units=(BoardMotionTreeR24.kind(law)?BoardMotionTreeR24.work(law):BoardChoiceR24.OP.equals(law)?BoardChoiceR24.COST:BoardEpochR24.OP.equals(law)?BoardEpochR24.COST:BoardInnovationR24.OP.equals(law)?BoardInnovationR24.COST:BoardAdaptiveR24.supports(law)||BoardAssignmentR24.kind(law)||BoardProcessR24.supports(law)?32768L:structured(law)?24576L:7168L)*n;\n            units+=BoardScalePathR24.cost(parent.ast)*n;\n","            String law=BoardPreferenceR24.base(parent.ast);\n            long units=(BoardMotionTreeR24.OP.equals(law)?BoardMotionTreeR24.COST:BoardChoiceR24.OP.equals(law)?BoardChoiceR24.COST:BoardEpochR24.OP.equals(law)?BoardEpochR24.COST:BoardInnovationR24.OP.equals(law)?BoardInnovationR24.COST:BoardAdaptiveR24.supports(law)||BoardAssignmentR24.kind(law)||BoardProcessR24.supports(law)?32768L:structured(law)?24576L:7168L)*n;\n            units+=BoardScalePathR24.cost(parent.ast)*n;\n");
            body=revert369(body,"            // grant keeps the original, already measured assignment law.\n            long readoutCost=BoardScalePathR24.cost(best.n)*n+(BoardMotionTreeR24.kind(best.n.op)?BoardMotionTreeR24.work(best.n.op):BoardChoiceR24.OP.equals(best.n.op)?BoardChoiceR24.COST:BoardEpochR24.OP.equals(best.n.op)?BoardEpochR24.COST:BoardInnovationR24.OP.equals(best.n.op)?BoardInnovationR24.COST:BoardAdaptiveR24.supports(best.n.op)||BoardAssignmentR24.kind(best.n.op)||BoardProcessR24.supports(best.n.op)?32768L:structured(best.n.op)?24576L:7168L)*n;\n            if(fromField)trial.put(\"observationPathWon\",BoardJourneyR24.raw(best.n.ints[0])==grow(0,a));\n","            // grant keeps the original, already measured assignment law.\n            long readoutCost=BoardScalePathR24.cost(best.n)*n+(BoardMotionTreeR24.OP.equals(best.n.op)?BoardMotionTreeR24.COST:BoardChoiceR24.OP.equals(best.n.op)?BoardChoiceR24.COST:BoardEpochR24.OP.equals(best.n.op)?BoardEpochR24.COST:BoardInnovationR24.OP.equals(best.n.op)?BoardInnovationR24.COST:BoardAdaptiveR24.supports(best.n.op)||BoardAssignmentR24.kind(best.n.op)||BoardProcessR24.supports(best.n.op)?32768L:structured(best.n.op)?24576L:7168L)*n;\n            if(fromField)trial.put(\"observationPathWon\",BoardJourneyR24.raw(best.n.ints[0])==grow(0,a));\n");
            body=revert369(body,"            if(best==null){trial.put(\"state\",\"NOT_ENOUGH_CONNECTED_EDGES\");return null;}\n            if(BoardMotionTreeR24.kind(law)&&!BoardTreeNoteR24.applied(best.training)){\n                // A question which never changed a pre-draw distribution\n","            if(best==null){trial.put(\"state\",\"NOT_ENOUGH_CONNECTED_EDGES\");return null;}\n            if(BoardMotionTreeR24.OP.equals(law)&&!BoardTreeNoteR24.applied(best.training)){\n                // A question which never changed a pre-draw distribution\n");
            body=revert369(body,"            if(conditionalAxes){\n                var measured=new BoardMotionAxesR24(this,start,fit,a,b,pairedAxes);\n                trial.put(BoardMotionAxesR24.KEY,measured.evidence());\n","            if(conditionalAxes){\n                var measured=new BoardMotionAxesR24(this,start,fit,a,b);\n                trial.put(BoardMotionAxesR24.KEY,measured.evidence());\n");
            body=revert369(body,"        // plus both receipts per candidate per scheduled draw.\n        int predictionPeak=new BoardQueueR24(c.data,end,BoardMotionTreeR24.kind(law)).peak(1);\n        long streamBytes=(conditionalAxes?BoardMotionAxesR24.HEAP:0L)+(pairedAxes?BoardPairAxesR24.HEAP:0L)+BoardJourneyR24.bytes(predictionPeak)+BoardScalePathR24.extra(predictionPeak)+\n                (BoardMotionTreeR24.kind(law)?BoardMotionTreeR24.reserve(end,predictionPeak,BoardInteractionR24.OP.equals(law)):0L)+\n                (BoardEpochR24.kind(law)?BoardEpochR24.reserve(c.data,end):0L)+\n","        // plus both receipts per candidate per scheduled draw.\n        int predictionPeak=new BoardQueueR24(c.data,end,BoardMotionTreeR24.OP.equals(law)).peak(1);\n        long streamBytes=(conditionalAxes?BoardMotionAxesR24.HEAP:0L)+BoardJourneyR24.bytes(predictionPeak)+BoardScalePathR24.extra(predictionPeak)+\n                (BoardMotionTreeR24.OP.equals(law)?BoardMotionTreeR24.reserve(end,predictionPeak):0L)+\n                (BoardEpochR24.kind(law)?BoardEpochR24.reserve(c.data,end):0L)+\n");
            body=revert369(body,"        boolean incumbent=slot==0&&parent==null&&other==null&&!expert;\n        long work=(incumbent?BoardJourneyR24.COST:BoardScalePathR24.COST)+(BoardMotionTreeR24.kind(law)?BoardMotionTreeR24.work(law):BoardChoiceR24.OP.equals(law)?BoardChoiceR24.COST:BoardEpochR24.OP.equals(law)?BoardEpochR24.COST:BoardInnovationR24.OP.equals(law)?BoardInnovationR24.COST:BoardFieldR24.WORK);\n        boolean conditionalAxes=parent==null&&BoardMotionTreeR24.kind(law);\n        boolean pairedAxes=conditionalAxes&&BoardInteractionR24.OP.equals(law);\n        long units=(2L*(law==null?5L:3L)*work+(conditionalAxes?BoardMotionAxesR24.WORK:0L)+(pairedAxes?BoardPairAxesR24.WORK:0L))*n;\n        if(!budget.quoteR24(units,units,false))return null;\n","        boolean incumbent=slot==0&&parent==null&&other==null&&!expert;\n        long work=(incumbent?BoardJourneyR24.COST:BoardScalePathR24.COST)+(BoardMotionTreeR24.OP.equals(law)?BoardMotionTreeR24.COST:BoardChoiceR24.OP.equals(law)?BoardChoiceR24.COST:BoardEpochR24.OP.equals(law)?BoardEpochR24.COST:BoardInnovationR24.OP.equals(law)?BoardInnovationR24.COST:BoardFieldR24.WORK);\n        boolean conditionalAxes=parent==null&&BoardMotionTreeR24.OP.equals(law);\n        long units=(2L*(law==null?5L:3L)*work+(conditionalAxes?BoardMotionAxesR24.WORK:0L))*n;\n        if(!budget.quoteR24(units,units,false))return null;\n");
        }
        if("BoardMotionAxesR24".equals(name)){
            body=revert369(body,"        }\n        if(paired){earlier.pairs.prepare(earlier);later.pairs.prepare(later);}\n        row=a;column=b;\n","        }\n        row=a;column=b;\n");
            body=revert369(body,"    BoardMotionAxesR24(BoardGrowthR24 g,int start,int fit,int a,int b){\n        this(g,start,fit,a,b,false);\n    }\n    BoardMotionAxesR24(BoardGrowthR24 g,int start,int fit,int a,int b,boolean paired){\n        earlier=new Segment(paired);later=new Segment(paired);\n        if(start<g.c.split.trainFrom||fit>g.c.split.trainTo||fit<=start||ReplayEvaluatorR27.allowedRowsR24(fit)!=fit)\n","    BoardMotionAxesR24(BoardGrowthR24 g,int start,int fit,int a,int b){\n        if(start<g.c.split.trainFrom||fit>g.c.split.trainTo||fit<=start||ReplayEvaluatorR27.allowedRowsR24(fit)!=fit)\n");
            body=revert369(body,"    }\n    final Segment earlier,later;\n    int row,column;\n","    }\n    final Segment earlier=new Segment(),later=new Segment();\n    int row,column;\n");
            body=revert369(body,"        double agreement(Segment other,int arm){\n            if(pairs!=null)return BoardPairAxesR24.agreement(this,other,arm);\n            if(n<K||other.n<K)return Double.NEGATIVE_INFINITY;\n","        double agreement(Segment other,int arm){\n            if(n<K||other.n<K)return Double.NEGATIVE_INFINITY;\n");
            body=revert369(body,"        private void point(int arm,int i,int j){\n            if(pairs!=null)pairs.point(arm,i*K+j);\n            int x=arm*(CUES+1)*CELL+i*K+j;\n","        private void point(int arm,int i,int j){\n            int x=arm*(CUES+1)*CELL+i*K+j;\n");
            body=revert369(body,"            for(int j=0;j<CUES;j++){sum[j]+=cue[j];square[j]+=(long)cue[j]*cue[j];}\n            if(pairs!=null)pairs.add(cue);\n            for(int i=0;i<K;i++)location[i]=recent[y[i]-1];\n","            for(int j=0;j<CUES;j++){sum[j]+=cue[j];square[j]+=(long)cue[j]*cue[j];}\n            for(int i=0;i<K;i++)location[i]=recent[y[i]-1];\n");
            body=revert369(body,"        final int[] location=new int[K],recent=new int[K],earlier=new int[K];\n        final BoardPairAxesR24 pairs;\n        Segment(){this(false);}\n        Segment(boolean paired){pairs=paired?new BoardPairAxesR24():null;}\n        int n;\n","        final int[] location=new int[K],recent=new int[K],earlier=new int[K];\n        int n;\n");
        }
        if("BoardMotionTreeR24".equals(name)){
            body=revert369(body,"                n.activate(nodes.size());\n                nodes.add(new Node(depth,paired));nodes.add(new Node(depth,paired));\n                passed++;maximumDepth=Math.max(depth,maximumDepth);\n","                n.activate(nodes.size());\n                nodes.add(new Node(depth));nodes.add(new Node(depth));\n                passed++;maximumDepth=Math.max(depth,maximumDepth);\n");
            body=revert369(body,"            if(n.serial!=s.trial||s.side<0)return;\n            n.challenger.verify(s.side,s.x,outcome);\n            if(n.challenger.settled<2*BLOCK)return;\n","            if(n.serial!=s.trial||s.side<0)return;\n            n.challenger.score(s.side,outcome);\n            if(n.challenger.settled<2*BLOCK)return;\n");
            body=revert369(body,"        s.epoch=leaf.epoch;\n        if(leaf.challenger!=null){\n            var ch=leaf.challenger;\n            s.side=BoardInteractionR24.branch(s.x,ch.index,ch.cut,ch.other);\n            if(s.side>=0)s.trial=leaf.serial;\n        }\n","        s.epoch=leaf.epoch;\n        if(leaf.challenger!=null&&Double.isFinite(s.x[leaf.challenger.index])){\n            s.trial=leaf.serial;\n            s.side=s.x[leaf.challenger.index]<=leaf.challenger.cut?0:1;\n        }\n");
            body=revert369(body,"            var n=nodes.get(id);\n            int direction=BoardInteractionR24.branch(x,n.feature,n.cut,n.secondCut);\n            if(direction<0)return -1;\n            id=n.first+direction;\n        }\n","            var n=nodes.get(id);\n            if(!Double.isFinite(x[n.feature]))return -1;\n            id=n.first+(x[n.feature]<=n.cut?0:1);\n        }\n");
            body=revert369(body,"    double realized;\n    final boolean paired;\n    BoardMotionTreeR24(){this(false);}\n    BoardMotionTreeR24(boolean paired){this.paired=paired;nodes.add(new Node(0,paired));}\n    int route(double[] x){\n","    double realized;\n    BoardMotionTreeR24(){nodes.add(new Node(0));}\n    int route(double[] x){\n");
            body=revert369(body,"            cut=challenger.cut;feature=challenger.index;\n            secondCut=challenger.other;\n            lowerGain=challenger.lower();\n            memory=null;fit=null;challenger=null;epoch++;\n","            cut=challenger.cut;feature=challenger.index;\n            lowerGain=Math.min(challenger.advantage[0],challenger.advantage[1]);\n            memory=null;fit=null;challenger=null;epoch++;\n");
            body=revert369(body,"        void restart(){\n            epoch++;fit=new Discovery(paired);challenger=null;\n        }\n","        void restart(){\n            epoch++;fit=new Discovery();challenger=null;\n        }\n");
            body=revert369(body,"        final int depth;\n        final boolean paired;\n        int first=-1,feature=-1,epoch,serial,lastFit=-1;\n        double cut,secondCut,lowerGain;\n        Discovery fit;\n        Proposal challenger;\n        Memory[] memory;\n        Node(int depth,boolean paired){\n            this.depth=depth;this.paired=paired;fit=new Discovery(paired);\n            if(depth>0){\n","        final int depth;\n        int first=-1,feature=-1,epoch,serial,lastFit=-1;\n        double cut,lowerGain;\n        Discovery fit=new Discovery();\n        Proposal challenger;\n        Memory[] memory;\n        Node(int depth){\n            this.depth=depth;\n            if(depth>0){\n");
            body=revert369(body,"            if(samples!=WARM+GROW)throw new IllegalStateException(\"R24_TREE_FIT\");\n            if(paired!=null)return paired.propose(threshold);\n            int chosen=-1;\n","            if(samples!=WARM+GROW)throw new IllegalStateException(\"R24_TREE_FIT\");\n            int chosen=-1;\n");
            body=revert369(body,"        void observe(double[] x,int[] y){\n            if(paired!=null){\n                paired.observe(samples-WARM,threshold,x,y);samples++;\n                return;\n            }\n            for(int i=0;i<K;i++)total[i*K+y[i]]++;\n","        void observe(double[] x,int[] y){\n            for(int i=0;i<K;i++)total[i*K+y[i]]++;\n");
            body=revert369(body,"        int samples;\n        final BoardInteractionR24.Fit paired;\n        Discovery(boolean interaction){paired=interaction?new BoardInteractionR24.Fit():null;}\n        void warm(double[] x){\n","        int samples;\n        void warm(double[] x){\n");
            body=revert369(body,"            uncertainty[block]+=Math.max(norm/(K-1),gain*gain);\n        }\n","            uncertainty[block]+=Math.max(norm/(K-1),gain*gain);\n            settled++;\n        }\n");
            body=revert369(body,"            if(branch==0)minority[block]++;\n            compare(outcome,branch==0?left:right,both,advantage,uncertainty,block);\n            settled++;\n        }\n        static void compare(int[] outcome,double[] selected,double[] both,double[] advantage,double[] uncertainty,int block){\n            double gain=0.,norm=0.;\n","            if(branch==0)minority[block]++;\n            var selected=branch==0?left:right;\n            double gain=0.,norm=0.;\n");
            body=revert369(body,"        }\n        Proposal(int feature,double first,double second){index=feature;cut=first;other=second;}\n        double lower(){return Math.min(advantage[0],advantage[1]);}\n        void verify(int branch,double[] x,int[] outcome){\n            int block=settled/BLOCK;\n","        }\n        void score(int branch,int[] outcome){\n            int block=settled/BLOCK;\n");
            body=revert369(body,"        Proposal(int feature,double threshold,int count,int size,int[] totals,int[] side){\n            this(feature,threshold,0.);\n            for(int k=0;k<CELL;k++){\n","        Proposal(int feature,double threshold,int count,int size,int[] totals,int[] side){\n            index=feature;cut=threshold;\n            for(int k=0;k<CELL;k++){\n");
            body=revert369(body,"    static int address(Ticket q,int i,int j){return q.row[i]*K+q.column[j];}\n    static class Proposal {\n        final int index;\n        final double cut,other;\n        final double[] both=new double[CELL],left=new double[CELL],right=new double[CELL];\n","    static int address(Ticket q,int i,int j){return q.row[i]*K+q.column[j];}\n    static final class Proposal {\n        final int index;\n        final double cut;\n        final double[] both=new double[CELL],left=new double[CELL],right=new double[CELL];\n");
            body=revert369(body,"    static final double[] RETAIN=BoardSequenceR24.RETENTION;\n    static boolean kind(String op){return OP.equals(op)||BoardInteractionR24.OP.equals(op);}\n    static String title(String op){return BoardInteractionR24.OP.equals(op)?BoardInteractionR24.NAME:NAME;}\n    static long work(String op){return COST+(BoardInteractionR24.OP.equals(op)?BoardInteractionR24.EXTRA:0);}\n    static boolean scalar(PolicyAstR27.Node n){\n        if(BoardBlendR24.blend(n))return scalar(BoardBlendR24.arm(n,0))||scalar(BoardBlendR24.arm(n,1));\n        return OP.equals(BoardPreferenceR24.base(n));\n    }\n    static boolean member(PolicyAstR27.Node n){\n        if(BoardBlendR24.blend(n))return member(BoardBlendR24.arm(n,0))||member(BoardBlendR24.arm(n,1));\n        return kind(BoardPreferenceR24.base(n));\n    }\n    static long reserve(int end,int peak){return reserve(end,peak,false);}\n    static long reserve(int end,int peak,boolean paired){\n        // An accepted split consumes at least MIN distinct disclosed tickets.\n        // Internal nodes release the trial and fit tables.\n        return (48L<<10)+(1L+end/MIN)*(28L<<10)+(peak+3L)*(6L<<10)\n                +(paired?(16L<<10)+(1L+end/MIN)*(8L<<10):0L);\n    }\n    static String cue(int feature){\n        if(feature>=FEATURES&&feature<BoardInteractionR24.LIMIT)\n            return cue(BoardInteractionR24.first(feature))+\" × \"+cue(BoardInteractionR24.second(feature));\n        if(feature<0||feature>=FEATURES)throw new IllegalArgumentException(\"R24_TREE_CUE\");\n","    static final double[] RETAIN=BoardSequenceR24.RETENTION;\n    static boolean member(PolicyAstR27.Node n){\n        if(BoardBlendR24.blend(n))return member(BoardBlendR24.arm(n,0))||member(BoardBlendR24.arm(n,1));\n        return OP.equals(BoardPreferenceR24.base(n));\n    }\n    static long reserve(int end,int peak){\n        // An accepted split consumes at least MIN distinct disclosed tickets.\n        // Internal nodes release the trial and fit tables.\n        return (48L<<10)+(1L+end/MIN)*(28L<<10)+(peak+3L)*(6L<<10);\n    }\n    static String cue(int feature){\n        if(feature<0||feature>=FEATURES)throw new IllegalArgumentException(\"R24_TREE_CUE\");\n");
        }
        if("BoardPreferenceR24".equals(name)){
            body=revert369(body,"        if(BoardMotionTreeR24.OP.equals(op))return BoardMotionTreeR24.CODE;\n        if(BoardInteractionR24.OP.equals(op))return BoardInteractionR24.CODE;\n        if(BoardInnovationR24.OP.equals(op))return BoardInnovationR24.CODE;\n","        if(BoardMotionTreeR24.OP.equals(op))return BoardMotionTreeR24.CODE;\n        if(BoardInnovationR24.OP.equals(op))return BoardInnovationR24.CODE;\n");
            body=revert369(body,"        if(law==BoardMotionTreeR24.CODE)return BoardMotionTreeR24.OP;\n        if(law==BoardInteractionR24.CODE)return BoardInteractionR24.OP;\n        if(law==BoardInnovationR24.CODE)return BoardInnovationR24.OP;\n","        if(law==BoardMotionTreeR24.CODE)return BoardMotionTreeR24.OP;\n        if(law==BoardInnovationR24.CODE)return BoardInnovationR24.OP;\n");
            body=revert369(body,"    static boolean registered(int law){\n        return law>=0&&(law<OPS.length||law==BoardNeuralR24.CODE||law==BoardContrastR24.CODE||law==BoardMotifR24.CODE||law==BoardCohortR24.CODE||law==BoardInnovationR24.CODE||law==BoardMotionTreeR24.CODE||law==BoardInteractionR24.CODE);\n    }\n","    static boolean registered(int law){\n        return law>=0&&(law<OPS.length||law==BoardNeuralR24.CODE||law==BoardContrastR24.CODE||law==BoardMotifR24.CODE||law==BoardCohortR24.CODE||law==BoardInnovationR24.CODE||law==BoardMotionTreeR24.CODE);\n    }\n");
        }
        if("BoardProcessNoteR24".equals(name)){
            body=revert369(body,"            }\n            if(BoardMotionTreeR24.kind(op)){\n                check(fit<=10000L*proposals&&expanded==0&&partitions==0);\n                lines.append(\"\\n\").append(BoardMotionTreeR24.title(op)).append(\" · 送筛 \").append(n).append(\" · 通过 \").append(kept);\n                continue;\n","            }\n            if(BoardMotionTreeR24.OP.equals(op)){\n                check(fit<=10000L*proposals&&expanded==0&&partitions==0);\n                lines.append(\"\\n整盘迁移条件树 · 送筛 \").append(n).append(\" · 通过 \").append(kept);\n                continue;\n");
            body=revert369(body,"            String op=entry.getKey();\n            check(BoardMotionTreeR24.kind(op)||BoardInnovationR24.OP.equals(op)||BoardBlendR24.OP.equals(op)||BoardNeuralR24.OP.equals(op)||BoardContrastR24.OP.equals(op)||BoardCohortR24.OP.equals(op)||BoardMotifR24.OP.equals(op)||Arrays.asList(BoardProgramR24.OPS).contains(op));\n            var a=list(entry.getValue(),7);check(a.size()==7);\n","            String op=entry.getKey();\n            check(BoardMotionTreeR24.OP.equals(op)||BoardInnovationR24.OP.equals(op)||BoardBlendR24.OP.equals(op)||BoardNeuralR24.OP.equals(op)||BoardContrastR24.OP.equals(op)||BoardCohortR24.OP.equals(op)||BoardMotifR24.OP.equals(op)||Arrays.asList(BoardProgramR24.OPS).contains(op));\n            var a=list(entry.getValue(),7);check(a.size()==7);\n");
            body=revert369(body,"            String op=String.valueOf(m.get(\"domain\"));\n            if((!BoardMotionTreeR24.kind(op)&&!BoardEpochR24.kind(op)&&!supports(op)&&!BoardAdaptiveR24.supports(op)&&!BoardAssignmentR24.kind(op))||!m.containsKey(\"assignmentFit\"))continue;\n            int[] a=reached.computeIfAbsent(op,unused->new int[7]);\n","            String op=String.valueOf(m.get(\"domain\"));\n            if((!BoardMotionTreeR24.OP.equals(op)&&!BoardEpochR24.kind(op)&&!supports(op)&&!BoardAdaptiveR24.supports(op)&&!BoardAssignmentR24.kind(op))||!m.containsKey(\"assignmentFit\"))continue;\n            int[] a=reached.computeIfAbsent(op,unused->new int[7]);\n");
        }
        if("BoardProgramR24".equals(name)){
            body=revert369(body,"            return explain(underlying(n))+\" · 配对选位 \"+BoardPreferenceR24.formula(n.ints[2]);\n        String law=BoardMotionTreeR24.kind(n.op)?BoardMotionTreeR24.title(n.op):\n                BoardInnovationR24.OP.equals(n.op)?\"双向误差矩阵学习\":\n","            return explain(underlying(n))+\" · 配对选位 \"+BoardPreferenceR24.formula(n.ints[2]);\n        String law=BoardMotionTreeR24.OP.equals(n.op)?BoardMotionTreeR24.NAME:\n                BoardInnovationR24.OP.equals(n.op)?\"双向误差矩阵学习\":\n");
            body=revert369(body,"        if(!word(a)||!word(b))return false;\n        if(BoardMotionTreeR24.kind(n.op))return a!=b&&BoardJourneyR24.direct(n);\n        if(BoardCohortR24.OP.equals(n.op)||BoardInnovationR24.OP.equals(n.op))return a!=b;\n","        if(!word(a)||!word(b))return false;\n        if(BoardMotionTreeR24.OP.equals(n.op))return a!=b&&BoardJourneyR24.direct(n);\n        if(BoardCohortR24.OP.equals(n.op)||BoardInnovationR24.OP.equals(n.op))return a!=b;\n");
            body=revert369(body,"    }\n    static boolean structured(String op){return BoardMotionTreeR24.kind(op)||EXCHANGE.equals(op)||COMPATIBLE.equals(op)||BoardSequenceR24.supports(op)||BoardAdaptiveR24.supports(op)||BoardProcessR24.supports(op)||BoardAssignmentR24.kind(op);}\n    static final int MAX_LAG=31;\n","    }\n    static boolean structured(String op){return BoardMotionTreeR24.OP.equals(op)||EXCHANGE.equals(op)||COMPATIBLE.equals(op)||BoardSequenceR24.supports(op)||BoardAdaptiveR24.supports(op)||BoardProcessR24.supports(op)||BoardAssignmentR24.kind(op);}\n    static final int MAX_LAG=31;\n");
            body=revert369(body,"        if(BoardNeuralR24.OP.equals(op)||BoardContrastR24.OP.equals(op))return \"I08\";\n        if(BoardMotionTreeR24.kind(op))return \"I07\";\n        if(BoardProcessR24.supports(op))return BoardProcessR24.source(op);\n","        if(BoardNeuralR24.OP.equals(op)||BoardContrastR24.OP.equals(op))return \"I08\";\n        if(BoardMotionTreeR24.OP.equals(op))return \"I07\";\n        if(BoardProcessR24.supports(op))return BoardProcessR24.source(op);\n");
        }
        if("BoardTreeNoteR24".equals(name)){
            body=revert369(body,"        }\n        out.append(\"\\n\").append(name).append(\" · 训练研究 \").append(entries.size()).append(\" 条 · 形成候选 \").append(used)\n                .append(\"\\n新条件 \").append(proposed).append(\" 个 · 完成双段对照 \").append(judged)\n","        }\n        out.append(\"\\n整盘迁移条件树 · 训练研究 \").append(entries.size()).append(\" 条 · 形成候选 \").append(used)\n                .append(\"\\n新条件 \").append(proposed).append(\" 个 · 完成双段对照 \").append(judged)\n");
            body=revert369(body,"        var entries=(List<?>)note.get(KEY);check(!entries.isEmpty()&&entries.size()<=100000);\n        var single=new ArrayList<Record>();\n        var paired=new ArrayList<Record>();\n        for(Object item:entries){\n            Record r=new Record(item);\n            (r.paired?paired:single).add(r);\n        }\n        if(!single.isEmpty())section(out,single,NAME);\n        if(!paired.isEmpty())section(out,paired,BoardInteractionR24.NAME);\n    }\n    private static void section(StringBuilder out,List<Record> entries,String name){\n        long proposed=0,judged=0,won=0,applied=0,acted=0,settled=0,changed=0,used=0,gain=0,gaps=0,skipped=0,carried=0,late=0;\n        int depth=0,feature=-1;\n        for(Record r:entries){\n            proposed+=r.nominated;judged+=r.judged;won+=r.passed;\n","        var entries=(List<?>)note.get(KEY);check(!entries.isEmpty()&&entries.size()<=100000);\n        long proposed=0,judged=0,won=0,applied=0,acted=0,settled=0,changed=0,used=0,gain=0,gaps=0,skipped=0,carried=0,late=0;\n        int depth=0,feature=-1;\n        for(var item:entries){\n            var r=new Record(item);\n            proposed+=r.nominated;judged+=r.judged;won+=r.passed;\n");
            body=revert369(body,"            var r=new Record(q.get(KEY));\n            check(r.domain.equals(q.get(\"domain\"))&&\"H_TRAIN\".equals(q.get(\"scope\"))&&\n                    Boolean.FALSE.equals(q.get(\"formal\"))&&Boolean.FALSE.equals(q.get(\"independent\"))&&\n","            var r=new Record(q.get(KEY));\n            check(OP.equals(q.get(\"domain\"))&&\"H_TRAIN\".equals(q.get(\"scope\"))&&\n                    Boolean.FALSE.equals(q.get(\"formal\"))&&Boolean.FALSE.equals(q.get(\"independent\"))&&\n");
            body=revert369(body,"                check((parent==0||level[parent]>0)&&val(r,2,depth)==level[parent]&&level[first]==0);\n                int id=val(r,3,bound-1);check(!paired||id>=FEATURES);\n                for(int k=4;k<width;k++){\n                    check(r.get(k) instanceof String);\n                    double v=Double.parseDouble((String)r.get(k));\n                    check(Double.isFinite(v)&&Double.toHexString(v).equals(r.get(k))&&(k!=5||v>0.));\n                }\n","                check((parent==0||level[parent]>0)&&val(r,2,depth)==level[parent]&&level[first]==0);\n                val(r,3,FEATURES-1);\n                for(int k=4;k<=5;k++){\n                    check(r.get(k) instanceof String);\n                    double v=Double.parseDouble((String)r.get(k));\n                    check(Double.isFinite(v)&&Double.toHexString(v).equals(r.get(k))&&(k==4||v>0.));\n                }\n");
            body=revert369(body,"            for(Object rule:rules){\n                int width=paired?7:6;\n                var r=list(rule,width);check(r.size()==width);\n                int parent=val(r,0,branch.length-1),first=val(r,1,branch.length-2);\n","            for(Object rule:rules){\n                var r=list(rule,6);check(r.size()==6);\n                int parent=val(r,0,branch.length-1),first=val(r,1,branch.length-2);\n");
            body=revert369(body,"            gain=ResearchSignalR24.number(a.get(13));\n            int bound=paired?BoardInteractionR24.LIMIT:FEATURES;\n            feature=val(a,14,bound)-1;\n            check(!paired||feature==-1||feature>=FEATURES);\n            check((feature>=0)==(nominated>0)&&gain>=-2000000L*graded&&gain<=2000000L*graded);\n","            gain=ResearchSignalR24.number(a.get(13));\n            feature=val(a,14,FEATURES)-1;\n            check((feature>=0)==(nominated>0)&&gain>=-2000000L*graded&&gain<=2000000L*graded);\n");
            body=revert369(body,"            a=list(x,20);\n            check(a.size()==20&&a.get(1) instanceof String);\n            paired=BoardInteractionR24.ABI.equals(a.get(0));\n            check(paired||ABI.equals(a.get(0)));\n            domain=paired?BoardInteractionR24.OP:OP;\n            var p=PolicyAstR27.parse((String)a.get(1));\n            check(BoardProgramR24.valid(p)&&domain.equals(p.op));\n            issued=val(a,2,10000);settled=val(a,3,issued);\n","            a=list(x,20);\n            check(a.size()==20&&ABI.equals(a.get(0))&&a.get(1) instanceof String);\n            var p=PolicyAstR27.parse((String)a.get(1));\n            check(BoardProgramR24.valid(p)&&OP.equals(p.op));\n            issued=val(a,2,10000);settled=val(a,3,issued);\n");
            body=revert369(body,"        final List<?> a;\n        final boolean paired;\n        final String domain;\n        final int issued,settled,nominated,judged,passed,depth,applied,graded,changed,feature,gaps,skipped,carried,late;\n","        final List<?> a;\n        final int issued,settled,nominated,judged,passed,depth,applied,graded,changed,feature,gaps,skipped,carried,late;\n");
            body=revert369(body,"            if(n.first<0)continue;\n            var split=new ArrayList<Object>(Arrays.asList(i,n.first,n.depth,n.feature,Double.toHexString(n.cut),\n                    Double.toHexString(n.lowerGain)));\n            if(a.paired)split.add(Double.toHexString(n.secondCut));\n            rules.add(split);\n        }\n        note.put(KEY,Arrays.asList(a.paired?BoardInteractionR24.ABI:ABI,s.node.toString(),a.issued,a.settled,a.nominated,a.judged,a.passed,\n                a.maximumDepth,a.forecasts,a.applied,a.graded,a.changed,a.stale,Math.round(a.realized*1.e6),\n","            if(n.first<0)continue;\n            rules.add(Arrays.asList(i,n.first,n.depth,n.feature,Double.toHexString(n.cut),\n                    Double.toHexString(n.lowerGain)));\n        }\n        note.put(KEY,Arrays.asList(ABI,s.node.toString(),a.issued,a.settled,a.nominated,a.judged,a.passed,\n                a.maximumDepth,a.forecasts,a.applied,a.graded,a.changed,a.stale,Math.round(a.realized*1.e6),\n");
        }
        if("BoardTreeProofR24".equals(name)){
            body=revert369(body,"        StringBuilder text=new StringBuilder();\n        if(depth>0&&feature>=FEATURES)\n            text.append(String.format(Locale.ROOT,\"第 %d 层 · %s\\n两项相对分界值 %+.4f、%+.4f · %s\\n\",\n                    depth,cue(feature),threshold,observed,side==0?\"在同一侧\":\"分列两侧\"));\n        else if(depth>0)text.append(String.format(Locale.ROOT,\"第 %d 层 · %s  %.3f %s %.3f\\n\",depth,cue(feature),\n                observed,side==0?\"≤\":\">\",threshold));\n","        StringBuilder text=new StringBuilder();\n        if(depth>0)text.append(String.format(Locale.ROOT,\"第 %d 层 · %s  %.3f %s %.3f\\n\",depth,cue(feature),\n                observed,side==0?\"≤\":\">\",threshold));\n");
            body=revert369(body,"    private static String hash(String binding,byte[] packed){\n        String abi=ByteBuffer.wrap(packed).getInt(6*Integer.BYTES)>=FEATURES?BoardInteractionR24.ABI:ABI;\n        return FreezeReturnR24.hash(\"R24_TREE_EXPLAIN_1\",abi,binding,StatsR27.sha256(packed));\n    }\n","    private static String hash(String binding,byte[] packed){\n        return FreezeReturnR24.hash(\"R24_TREE_EXPLAIN_1\",ABI,binding,StatsR27.sha256(packed));\n    }\n");
            body=revert369(body,"            if(feature!=-1||side!=-1||cut!=0.||value!=0.)return null;\n        }else{\n            if(feature<0||feature>=BoardInteractionR24.LIMIT||side!=((node-1)&1))return null;\n            if(feature>=FEATURES){\n                int i=BoardInteractionR24.first(feature),j=BoardInteractionR24.second(feature);\n                if(side!=BoardInteractionR24.group(BoardInteractionR24.quadrant(cut,value))\n                        ||i>=8&&sizes[(i-8)/4]==0||j>=8&&sizes[(j-8)/4]==0)return null;\n            }else if(side!=(value<=cut?0:1)||feature>=8&&sizes[(feature-8)/4]==0)return null;\n        }\n        double total=0.;\n","            if(feature!=-1||side!=-1||cut!=0.||value!=0.)return null;\n        }else if(feature<0||feature>=FEATURES||side!=(value<=cut?0:1)||\n                side!=((node-1)&1)||feature>=8&&sizes[(feature-8)/4]==0)return null;\n        double total=0.;\n");
            body=revert369(body,"        }\n        // The legacy receipt has two doubles. Scalar rules preserve their\n        // byte layout. Pair rules bind both signed margins at issuance.\n        int feature=test==null?-1:test.feature;\n        double left=0.,right=0.;\n        if(feature>=FEATURES){\n            left=v.x[BoardInteractionR24.first(feature)]-test.cut;\n            right=v.x[BoardInteractionR24.second(feature)]-test.secondCut;\n        }else if(test!=null){left=test.cut;right=v.x[feature];}\n        return new BoardTreeProofR24(a.issued,a.settled,a.judged,a.passed,leaf,a.nodes.get(leaf).depth,\n                feature,side,support,left,right,\n                weights,prior,add);\n","        }\n        return new BoardTreeProofR24(a.issued,a.settled,a.judged,a.passed,leaf,a.nodes.get(leaf).depth,\n                test==null?-1:test.feature,side,support,test==null?0.:test.cut,test==null?0.:v.x[test.feature],\n                weights,prior,add);\n");
            body=revert369(body,"            var p=a.nodes.get(leaf);\n            side=BoardInteractionR24.branch(v.x,p.feature,p.cut,p.secondCut);\n            if(side<0)return null;\n            leaf=p.first+side;\n","            var p=a.nodes.get(leaf);\n            side=v.x[p.feature]<=p.cut?0:1;\n            leaf=p.first+side;\n");
        }
        if("EvolutionLoopR27".equals(name)){
            body=revert369(body,"            birthBoundaryR24(\"R24_BIRTH_FILL\");\n            birthProgressR24(\"补充候选\",births);\n            IdeaFamilyR27 filler = FAMILIES[1 + rng.nextInt(familyCount)]; births.add(researchContext==null?filler.propose(rng,ic):researchContext.proposeFamilyR31(filler,rng,ic)); creation.record(filler.id(), \"attempts\", 1); }\n        birthBoundaryR24(\"R24_BIRTH_BIND\");\n        birthProgressR24(\"整理待校验草稿\",births);\n        ic.couplings.bind(births);ic.board.bind(births);\n","            birthBoundaryR24(\"R24_BIRTH_FILL\");\n            IdeaFamilyR27 filler = FAMILIES[1 + rng.nextInt(familyCount)]; births.add(researchContext==null?filler.propose(rng,ic):researchContext.proposeFamilyR31(filler,rng,ic)); creation.record(filler.id(), \"attempts\", 1); }\n        birthBoundaryR24(\"R24_BIRTH_BIND\");\n        ic.couplings.bind(births);ic.board.bind(births);\n");
            body=revert369(body,"            birthBoundaryR24(\"R24_BIRTH_EXPERT\");\n            birthProgressR24(\"专家提案\",births);\n            String e = researchContext==null?ExpertProposalsR27.EXPERTS[rng.nextInt(16)][0]:researchContext.expertR335(rng);\n","            birthBoundaryR24(\"R24_BIRTH_EXPERT\");\n            String e = researchContext==null?ExpertProposalsR27.EXPERTS[rng.nextInt(16)][0]:researchContext.expertR335(rng);\n");
            body=revert369(body,"            birthBoundaryR24(\"R24_BIRTH_FUSION\");\n            birthProgressR24(\"融合\",births);\n            var pool=archive.members();\n","            birthBoundaryR24(\"R24_BIRTH_FUSION\");\n            var pool=archive.members();\n");
            body=revert369(body,"                birthBoundaryR24(\"R24_BIRTH_CROSS\");\n                birthProgressR24(\"交叉重组\",births);\n                int first=ProposalDiversityR24.draw(diversity,rng,population.size(),1,-1);\n","                birthBoundaryR24(\"R24_BIRTH_CROSS\");\n                int first=ProposalDiversityR24.draw(diversity,rng,population.size(),1,-1);\n");
            body=revert369(body,"                birthBoundaryR24(\"R24_BIRTH_MUTATION\");\n                birthProgressR24(\"变异\",births);\n                Member p = population.get(ProposalDiversityR24.draw(diversity,rng,population.size(),0,-1));\n","                birthBoundaryR24(\"R24_BIRTH_MUTATION\");\n                Member p = population.get(ProposalDiversityR24.draw(diversity,rng,population.size(),0,-1));\n");
            body=revert369(body,"        birthBoundaryR24(\"R24_BIRTH_PERMUTATION\");\n        birthProgressR24(\"比较整盘排列\",births);\n        List<PolicySpecR27> additional = permutation.reserve(ctx,generation,rest,lawPeers);\n","        birthBoundaryR24(\"R24_BIRTH_PERMUTATION\");\n        List<PolicySpecR27> additional = permutation.reserve(ctx,generation,rest,lawPeers);\n");
            body=revert369(body,"        birthBoundaryR24(\"R24_BIRTH_INDUCTION\");\n        birthProgressR24(\"推导组合规则\",births);\n        List<PolicySpecR27> learned=induction.reserve(ctx,generation,rest,gateMaxDepth,creation,cfg.creationPressure);\n        births.addAll(learned);rest-=learned.size();\n        // Independent, discretionary study. Never substitute a pointwise\n        // leaf on rejection, or spend a native or commissioned family seat.\n        if(rest>0&&neutral.getOrDefault(\"I07\",0)>=2&&ctx.split.trainSize()>=300){\n            birthBoundaryR24(\"R24_BIRTH_FACTOR_CONTRAST\");\n            birthProgressR24(\"检验整盘因素交互\",births);\n            var contrast=ic.board.create(rng,null,null,BoardInteractionR24.OP);\n            if(contrast!=null){births.add(contrast);rest--;}\n        }\n        Set<String> lawPeers = new HashSet<>(recordedBirthCandidates);\n","        birthBoundaryR24(\"R24_BIRTH_INDUCTION\");\n        List<PolicySpecR27> learned=induction.reserve(ctx,generation,rest,gateMaxDepth,creation,cfg.creationPressure);\n        births.addAll(learned);rest-=learned.size();\n        Set<String> lawPeers = new HashSet<>(recordedBirthCandidates);\n");
            body=revert369(body,"        birthBoundaryR24(\"R24_BIRTH_ALLOCATION\");\n        birthProgressR24(\"分配研究任务\",births);\n        int familyBirths = births.size();\n","        birthBoundaryR24(\"R24_BIRTH_ALLOCATION\");\n        int familyBirths = births.size();\n");
            body=revert369(body,"                birthBoundaryR24(\"R24_BIRTH_GENERATOR\");\n                if(progressR24!=null)birthProgressR24(FAMILIES[f].id()+\"　\"+FAMILIES[f].nameZh()+\"　\"+(i+1)+\"/\"+n,births);\n                if(i>=ordinary)births.add(plans.children.get(i-ordinary));\n","                birthBoundaryR24(\"R24_BIRTH_GENERATOR\");\n                if(i>=ordinary)births.add(plans.children.get(i-ordinary));\n");
            body=revert369(body,"        birthBoundaryR24(\"R24_BIRTH_PREPARATION\");\n        birthProgressR24(\"分析原子关联\",births);\n        plans.prepare(ic,rng.state);\n","        birthBoundaryR24(\"R24_BIRTH_PREPARATION\");\n        plans.prepare(ic,rng.state);\n");
            body=revert369(body,"    // replays the last proposal nor advances the durable generation cursor.\n    transient CreationProgressR24.Session progressR24;\n    private void birthProgressR24(String step,List<PolicySpecR27> drafts){\n        if(progressR24!=null)progressR24.record(step,drafts,System.nanoTime());\n    }\n    private static void birthBoundaryR24(String phase){\n","    // replays the last proposal nor advances the durable generation cursor.\n    private static void birthBoundaryR24(String phase){\n");
            body=revert369(body,"    private List<Pending> pending = new ArrayList<>();\n\n    CandidateBatchR24 committedCandidatesR24(EvolutionPublicationStoreR31.CursorState cursor){\n        if(!cursor.exists||generation!=cursor.generation||step!=cursor.step||rng.state!=cursor.rng\n                ||(step!=3&&step!=4)||!cursor.dataset.equals(ctx.data.datasetHash))return null;\n        return new CandidateBatchR24(cursor.dataset,generation,step,cursor.updatedAt,pending);\n    }\n    ResearchContextR30R1 researchContext;\n","    private List<Pending> pending = new ArrayList<>();\n    ResearchContextR30R1 researchContext;\n");
        }
        if("FormulaDescriptionR24".equals(name)){
            body=revert369(body,"                BoardProcessR24.detail(BoardPreferenceR24.base(root))+\n                (BoardMotionTreeR24.scalar(root)?BoardMotionTreeR24.DETAIL:\"\")+\n                (BoardInteractionR24.member(root)?BoardInteractionR24.DETAIL:\"\")+\n                BoardSequenceR24.explanation(BoardPreferenceR24.base(root))+\n","                BoardProcessR24.detail(BoardPreferenceR24.base(root))+\n                (BoardMotionTreeR24.member(root)?BoardMotionTreeR24.DETAIL:\"\")+\n                BoardSequenceR24.explanation(BoardPreferenceR24.base(root))+\n");
        }
        if("PolicyAstR27".equals(name)){
            body=revert369(body,"            case BoardTriplesR24.OP:\n            case BoardInteractionR24.OP:case BoardMotionTreeR24.OP:case BoardSequenceR24.LINK:case BoardSequenceR24.PATH:case BoardSequenceR24.SWITCH:case BoardEpochR24.OP:case BoardChoiceR24.OP:\n            case BoardBlendR24.OP:\n","            case BoardTriplesR24.OP:\n            case BoardMotionTreeR24.OP:case BoardSequenceR24.LINK:case BoardSequenceR24.PATH:case BoardSequenceR24.SWITCH:case BoardEpochR24.OP:case BoardChoiceR24.OP:\n            case BoardBlendR24.OP:\n");
            body=revert369(body,"        LEAVES.put(BoardMotionTreeR24.OP,new Object[]{2,Type.PROB});\n        LEAVES.put(BoardInteractionR24.OP,new Object[]{2,Type.PROB});\n        LEAVES.put(BoardCohortR24.OP,new Object[]{2,Type.PROB});\n","        LEAVES.put(BoardMotionTreeR24.OP,new Object[]{2,Type.PROB});\n        LEAVES.put(BoardCohortR24.OP,new Object[]{2,Type.PROB});\n");
        }
        if("PolicySpecR27".equals(name)){
            body=revert369(body,"            if(BoardEpochR24.member(ast))m.put(\"jointEpochs\",BoardEpochR24.ABI);\n            if(BoardMotionTreeR24.scalar(ast))m.put(\"jointMotionTree\",BoardMotionTreeR24.ABI);\n        if(BoardInteractionR24.member(ast))m.put(\"jointInteractionTree\",BoardInteractionR24.ABI);\n            if(BoardChoiceR24.member(ast))m.put(\"jointK3Comparison\",BoardChoiceR24.ABI);\n","            if(BoardEpochR24.member(ast))m.put(\"jointEpochs\",BoardEpochR24.ABI);\n            if(BoardMotionTreeR24.member(ast))m.put(\"jointMotionTree\",BoardMotionTreeR24.ABI);\n            if(BoardChoiceR24.member(ast))m.put(\"jointK3Comparison\",BoardChoiceR24.ABI);\n");
        }
        if("RuntimeR27".equals(name)){
            body=revert369(body,"                throw new DatasetPublicationIntegrityR31(\"EVOLUTION_CONSUMER_READBACK_MISMATCH\");\n            batchR24=loop.committedCandidatesR24(consumed);\n            if(preservedLegacy!=null&&preservedLegacy.equals(recoveredLegacyCursor))recoveredLegacyCursor=null;\n","                throw new DatasetPublicationIntegrityR31(\"EVOLUTION_CONSUMER_READBACK_MISMATCH\");\n            if(preservedLegacy!=null&&preservedLegacy.equals(recoveredLegacyCursor))recoveredLegacyCursor=null;\n");
            body=revert369(body,"            b.guardBefore(db->{ResearchInputPinR30R1.require(db,selectedData.datasetHash,inputRevision);return 0;});\n            if(corrected!=null)corrected.archive(b);\n            else if(ResearchInputPinR30R1.invalid(w.ro,committed.context().data.datasetHash)){\n                String old=committed.snapshot(),saved=StatsR27.sha256(\"INVALID_INPUT_CURSOR|\"+old);\n","            b.guardBefore(db->{ResearchInputPinR30R1.require(db,selectedData.datasetHash,inputRevision);return 0;});\n            if(ResearchInputPinR30R1.invalid(w.ro,committed.context().data.datasetHash)){\n                String old=committed.snapshot(),saved=StatsR27.sha256(\"INVALID_INPUT_CURSOR|\"+old);\n");
            body=revert369(body,"                return ResearchPoolR27.Outcome.progress(calculations.prepared(),expectedEvolutionCursor.generation*10+stepBefore);\n            }finally{\n                if(loop.progressR24!=null){loop.progressR24.close();loop.progressR24=null;}\n                loop.evaluations=null;loop.catalogR24=null;\n            }\n            ResearchWriteQueueR27.Batch b = sink.batch;\n","                return ResearchPoolR27.Outcome.progress(calculations.prepared(),expectedEvolutionCursor.generation*10+stepBefore);\n            }finally{loop.evaluations=null;loop.catalogR24=null;}\n            ResearchWriteQueueR27.Batch b = sink.batch;\n");
            body=revert369(body,"            loop.evaluations=calculations;\n            if(stepBefore==2 && expectedEvolutionCursor.exists && expectedEvolutionCursor.step==2 &&\n                    expectedEvolutionCursor.generation==genBefore && selectedData.datasetHash.equals(expectedEvolutionCursor.dataset)){\n                loop.progressR24=progressR24.start(selectedData.datasetHash,genBefore,\n                        expectedEvolutionCursor.updatedAt,loop.context().split.trainSize(),System.nanoTime());\n            }\n            try{loop.step();if(calculations!=null)calculations.reservePublicationTime();}\n","            loop.evaluations=calculations;\n            try{loop.step();if(calculations!=null)calculations.reservePublicationTime();}\n");
            body=revert369(body,"            CooperativeContinuationR26.poll();\n            TypedDeliveryR24 invalidatedTransfers=corrected==null?null:corrected.transfers;\n            if(ResearchInputPinR30R1.invalid(w.ro,loop.context().data.datasetHash)){\n                if(corrected!=null)throw new ResearchStoreR30R1.StaleResearch();\n                if(pendingCache==null||ResearchInputPinR30R1.invalid(w.ro,pendingCache.data.datasetHash))return ResearchPoolR27.Outcome.idle(\"DEPENDENCY(CORRECTED_REPLAY_DATASET)\",0,-1);\n","            CooperativeContinuationR26.poll();\n            TypedDeliveryR24 invalidatedTransfers=null;\n            if(ResearchInputPinR30R1.invalid(w.ro,loop.context().data.datasetHash)){\n                if(pendingCache==null||ResearchInputPinR30R1.invalid(w.ro,pendingCache.data.datasetHash))return ResearchPoolR27.Outcome.idle(\"DEPENDENCY(CORRECTED_REPLAY_DATASET)\",0,-1);\n");
            body=revert369(body,"            // writer, seat allocation and observer identities as step nine.\n            if(corrected==null&&(restoredObserverBoundaryR31&&committed.step==1&&committed.generation>0&&expectedEvolutionCursor.exists\n                    &&expectedEvolutionCursor.snapshot.startsWith(EvolutionPublicationStoreR31.SNAPSHOT_PREFIX)\n","            // writer, seat allocation and observer identities as step nine.\n            if((restoredObserverBoundaryR31&&committed.step==1&&committed.generation>0&&expectedEvolutionCursor.exists\n                    &&expectedEvolutionCursor.snapshot.startsWith(EvolutionPublicationStoreR31.SNAPSHOT_PREFIX)\n");
            body=revert369(body,"                    ConfirmReadStoreR30.restore(w.ro, committed.ledger());\n                    if(corrected==null&&sourceState==ResearchInputPinR30R1.LoadState.READY)\n                        batchR24=committed.committedCandidatesR24(expectedEvolutionCursor);\n                    CooperativeContinuationR26.poll();\n","                    ConfirmReadStoreR30.restore(w.ro, committed.ledger());\n                    CooperativeContinuationR26.poll();\n");
            body=revert369(body,"            final boolean restoredObserverBoundaryR31=committed==null;\n            final CorrectedInputR24 corrected=coldCorrection?\n                    CorrectedInputR24.retire(w.ro,expectedEvolutionCursor,evoCache):null;\n            if (committed == null) {\n                if(corrected!=null)committed=corrected.boundary;\n                else{\n                    recoverCommittedEvolutionInputR335(w.ro, expectedEvolutionCursor);\n                    committed = restoreOrCreate(w);\n                }\n                try{\n","            final boolean restoredObserverBoundaryR31=committed==null;\n            if (committed == null) {\n                recoverCommittedEvolutionInputR335(w.ro, expectedEvolutionCursor);\n                committed = restoreOrCreate(w);\n                try{\n");
            body=revert369(body,"            }\n            if(!coldCorrection&&expectedEvolutionCursor.exists&&expectedEvolutionCursor.step==3){\n                FormulaCatalogR24.Page page=FormulaCatalogR24.prepareImport(w.ro);\n","            }\n            if(expectedEvolutionCursor.exists&&expectedEvolutionCursor.step==3){\n                FormulaCatalogR24.Page page=FormulaCatalogR24.prepareImport(w.ro);\n");
            body=revert369(body,"                    sourceState==null?\"WAIT_FIRST_PUBLICATION\":sourceState.name());\n            final boolean coldCorrection=evo==null&&CorrectedInputR24.eligible(expectedEvolutionCursor,sourceState)\n                    &&!expectedEvolutionCursor.dataset.equals(evoCache.data.datasetHash);\n            if(!coldCorrection&&sourceState!=null&&sourceState!=ResearchInputPinR30R1.LoadState.READY) {\n                boolean auditedInvalidation=sourceState==ResearchInputPinR30R1.LoadState.SOURCE_INVALIDATED\n","                    sourceState==null?\"WAIT_FIRST_PUBLICATION\":sourceState.name());\n            if(sourceState!=null&&sourceState!=ResearchInputPinR30R1.LoadState.READY) {\n                boolean auditedInvalidation=sourceState==ResearchInputPinR30R1.LoadState.SOURCE_INVALIDATED\n");
            body=revert369(body,"                    return waitingForExactPinR344(recoverHash,loaded.state.name());\n                if(currentCursor&&!CorrectedInputR24.eligible(original,loaded.state)\n                        &&(loaded.state!=ResearchInputPinR30R1.LoadState.SOURCE_INVALIDATED||original.step!=1L)) {\n                    com.ethk3.novaonepro.DatabaseCoordinator.replayDatasetUnavailableR341(admissionHead);\n","                    return waitingForExactPinR344(recoverHash,loaded.state.name());\n                if(currentCursor&&(loaded.state!=ResearchInputPinR30R1.LoadState.SOURCE_INVALIDATED||original.step!=1L)) {\n                    com.ethk3.novaonepro.DatabaseCoordinator.replayDatasetUnavailableR341(admissionHead);\n");
            body=revert369(body,"    public static RuntimeR27 active() { return active; }\n    private final CreationProgressR24 progressR24=new CreationProgressR24();\n    private volatile CandidateBatchR24 batchR24;\n    public CandidateBatchR24 savedCandidatesR24(String dataset,int generation,int phase,long updated){\n        CandidateBatchR24 v=batchR24;\n        return !stoppedR341&&active==this&&v!=null&&v.matches(dataset,generation,phase,updated)?v:null;\n    }\n\n    /** Phase-two telemetry is transient. Read only for the same committed cursor. */\n    public String creationProgressR24(String dataset,int generation,long updated){\n        if(stoppedR341||active!=this)return \"\";\n        return progressR24.describe(dataset,generation,updated,System.nanoTime());\n    }\n\n","    public static RuntimeR27 active() { return active; }\n\n");
        }
        return body.getBytes(UTF_8);
    }
    @Test public void jointArchiveGeneration411IsPinned() throws Exception {
        Path root=R27TestSupport.root().toPath().resolve(ROOT+"strategyv2");
        String[][] reviewed={
                {"BoardEpochR24","2f85a1566672b734eaf35ec49cf7a7c257e263f8a2a16b18b79e0a51197fc195"},
                {"BoardFieldR24","bf98e05b4633059844b83767c34678a3d25cf03cca594e3d53094791427c610a"},
                {"BoardGrowthR24","ae63fbb356780a4adcc04e8a8bc099ee78d94b409430c0b674c2a2b3c5eab080"},
                {"BoardInteractionR24","b1bdc78b33e3171906b045bf1559df581568e98be829d2cc3861fca51c4cafa7"},
                {"BoardMotionAxesR24","58c4e419af1e1b6e8f131ba74d387726c3addbf4fbd1469d05ceb81aa8128d67"},
                {"BoardMotionTreeR24","5807e53b7b791733e92402e73100e02471701e56a71c06b4474bf59b80d9a718"},
                {"BoardPairAxesR24","bfe2bfdd1303038112d4bcd5ff649beedda032b7ff0ce7e254cc12123ed8b1a5"},
                {"BoardPreferenceR24","7a7e0778a8bb02371d2abea856ecd83c7999ce142cd1dbf8d984edc6d011329e"},
                {"BoardProcessNoteR24","ca2d62e42c911eb3418de9be656158f45e5e761942fd2d81fabea0a5e0e256f8"},
                {"BoardProgramR24","3a697dc83aa046d4c0571f8173866f2814ce3f61cccb9db8b150fa8dd7812ca6"},
                {"BoardTreeNoteR24","428d8d6efd876d6f3d9b2e70fe335ab813dcef48169f86f1d8881b7ae019f3c2"},
                {"BoardTreeProofR24","edd6cc67297b5282c2b5bc9966037887dd3c2ac7967e247b07d614ab9c07ae89"},
                {"CandidateBatchR24","db35ea096a00cb5a05e7e5e7f5990f2be757f48cb261aa9e54c8e9feb138970d"},
                {"CorrectedInputR24","c38e831bcd6e2b41b5a3e99bbe6f9ab66a4f2e14299eb6e6266bcabd4864046d"},
                {"CreationProgressR24","e6f41381f7699bdd8b47cece7d1982a9ff6c033170ce273f6586899221ffc322"},
                {"EvolutionLoopR27","5d6b19d1f65deb079505d00e474afbdf494875762d7ba9fca8083d2137007de0"},
                {"FormulaDescriptionR24","810ec86f22fd305456c695ce367ee644be9fccb90eedba2c65312fbe83cf8c89"},
                {"PolicyAstR27","b077e363e21ff8f8d2c66801372548d9fc9424f54b87b0d123fd0b08d010439b"},
                {"PolicySpecR27","9a4c092d6d87ae5114d3137e680153e18102dd235ed72c5988909d3bf3b1ac11"},
                {"RetentionMigrationR34","2699f0387cc4797dd43c2fdc33f4bff1445fe9a5a94edb962947cc79a35bf322"},
                {"RuntimeCoordinatorR26","4c78d095189fb1625126709855b839ce3653324c8a38395cb54eeee6ce0fbc55"},
                {"RuntimeR27","934a0f3d2938b291bb0bb6578e5403d419572da3be14d8e77f4970342b60f55b"},
                {"SourceWitnessR24","475d2be90f0e06d42408ae2b3ad0b49e19d5326d35d04d87c6ef0eafda0dd7ee"},
                {"StartupAdmissionR24","92277b8c3c8a14758c98212ac8400bfa4df865b61a2739ec416b471eaefb2391"}
        };
        for(String[] x:reviewed){
            byte[] source=ReviewedDelta35Test.from414("strategyv2/"+x[0],Files.readAllBytes(root.resolve(x[0]+".java")));
            source=before414(x[0],source);
            source=before413(x[0],source);
            source=before412(x[0],source);
            assertEquals(x[0],x[1],StatsR27.sha256(source));
            source[source.length/2]^=1;
            assertNotEquals(x[1],StatsR27.sha256(source));
        }
    }

    private static byte[] before412(String name,byte[] src){
        String body=new String(src,UTF_8);
        if("CandidateBatchR24".equals(name)){
            body=revert369(body,"    public final int slots,candidates,joint,born,bornJoint,families,empty;\n    public final String distribution;\n    CandidateBatchR24(String key,long gen,long phase,long clock,List<EvolutionLoopR27.Pending> pending){\n        this(count(pending),key,gen,phase,clock);\n    }\n    private static Count count(List<EvolutionLoopR27.Pending> pending){\n        Count count=new Count();\n        for(var p:pending)count.add(p.spec,p.state);\n        return count;\n    }\n    // Both the live owner and the detached, read-only presentation use\n    // identical slot, family and birth definitions.\n    static final class Count {\n        final Map<String,Integer> sources=new TreeMap<>();\n        int slots,candidates,joint,passed,passedJoint;\n        void add(PolicySpecR27 spec,String state){\n            slots++;\n            if(spec==null)return;\n            candidates++;\n            boolean board=BoardProgramR24.root(spec);\n            if(board)joint++;\n            if(\"BORN\".equals(state)){passed++;if(board)passedJoint++;}\n            String idea=EvolutionLoopR27.familyR31(spec);\n            if(idea.matches(\"I[0-9]{2}\"))sources.put(idea,sources.getOrDefault(idea,0)+1);\n        }\n    }\n    CandidateBatchR24(Count count,String key,long gen,long phase,long clock){\n        dataset=key;generation=gen;step=phase;updated=clock;\n        slots=count.slots;candidates=count.candidates;joint=count.joint;\n        born=phase==4?count.passed:0;bornJoint=phase==4?count.passedJoint:0;\n        empty=slots-candidates;families=count.sources.size();\n        Map<String,Integer> sources=count.sources;\n        StringBuilder text=new StringBuilder();\n        for(var e:sources.entrySet()){\n            if(text.length()>0)text.append(\"  \");\n","    public final int slots,candidates,joint,born,bornJoint,families,empty;\n    public final String distribution;\n    CandidateBatchR24(String key,long gen,long phase,long clock,List<EvolutionLoopR27.Pending> pending){\n        dataset=key;generation=gen;step=phase;updated=clock;\n        slots=pending.size();\n        int n=0,b=0,kept=0,all=0;\n        Map<String,Integer> sources=new TreeMap<>();\n        for(var p:pending){\n            if(p.spec==null)continue;\n            n++;\n            boolean board=BoardProgramR24.root(p.spec);\n            if(board)b++;\n            if(phase==4&&\"BORN\".equals(p.state)){kept++;if(board)all++;}\n            String idea=EvolutionLoopR27.familyR31(p.spec);\n            if(idea.matches(\"I[0-9]{2}\"))sources.put(idea,sources.getOrDefault(idea,0)+1);\n        }\n        candidates=n;joint=b;born=kept;bornJoint=all;empty=slots-n;families=sources.size();\n        StringBuilder text=new StringBuilder();\n        for(var e:sources.entrySet()){\n            if(text.length()>0)text.append(\"  \");\n");
        }
        if("CorrectedInputR24".equals(name)){
            body=revert369(body,"    }\n    void archive(ResearchWriteQueueR27.Batch b){\n        b.guardBefore(db->{requireRetired(db);return 0;});\n        // Compute once outside the writer. A retired inline cursor can span many pages.\n        String id=StatsR27.sha256(\"INVALID_INPUT_CURSOR|\"+original),digest=StatsR27.sha256(original);\n        b.add(\"INSERT OR IGNORE INTO r30r1_analysis_run VALUES(?,?,?,?,?,?,?,?,?,?,?,?)\",\n                id,dataset,StatsR27.sha256(\"RECOVERY_CURSOR\"),\"SELECT\",BuildConfig.SOURCE_COMMIT_R26,0,first,last,\n                digest,\"INVALID_INPUT_CURSOR_PRESERVED\",original,System.currentTimeMillis());\n        b.guardAfter(db->{\n            try(Cursor row=db.rawQuery(\"SELECT 1 FROM r30r1_analysis_run WHERE run_id=? AND dataset_hash=? \"+\n                    \"AND status='INVALID_INPUT_CURSOR_PRESERVED' AND contract_hash=?\",new String[]{id,dataset,digest})){\n                if(!row.moveToFirst())throw new IllegalStateException(\"R24_REVOKED_INPUT_NOT_PRESERVED\");\n            }\n            return 0;\n","    }\n    void archive(ResearchWriteQueueR27.Batch b){\n        b.guardBefore(db->{requireRetired(db);return 0;});\n        String id=StatsR27.sha256(\"INVALID_INPUT_CURSOR|\"+original);\n        b.add(\"INSERT OR IGNORE INTO r30r1_analysis_run VALUES(?,?,?,?,?,?,?,?,?,?,?,?)\",\n                id,dataset,StatsR27.sha256(\"RECOVERY_CURSOR\"),\"SELECT\",BuildConfig.SOURCE_COMMIT_R26,0,first,last,\n                StatsR27.sha256(original),\"INVALID_INPUT_CURSOR_PRESERVED\",original,System.currentTimeMillis());\n        b.guardAfter(db->{\n            try(Cursor row=db.rawQuery(\"SELECT 1 FROM r30r1_analysis_run WHERE run_id=? AND dataset_hash=? \"+\n                    \"AND status='INVALID_INPUT_CURSOR_PRESERVED' AND contract_hash=?\",new String[]{id,dataset,StatsR27.sha256(original)})){\n                if(!row.moveToFirst())throw new IllegalStateException(\"R24_REVOKED_INPUT_NOT_PRESERVED\");\n            }\n            return 0;\n");
        }
        if("OperatorGoldenR27".equals(name)){
            body=revert369(body,"                PolicyAstR27.leaf(BoardProgramR24.TRANSPORT,0,0),\n                PolicyAstR27.leaf(BoardSequenceR24.PATH,1,3),true);\n        if(BoardPreferenceR24.OP.equals(kind))return PolicyAstR27.leaf(kind,1,3,BoardPreferenceR24.code(0,1,5,3));\n        // Both learned split operators require two distinct, calendar-aware\n        // paths. Keep the established, untagged probes of every earlier law.\n        if(BoardMotionTreeR24.kind(kind))return PolicyAstR27.leaf(kind,\n                BoardJourneyR24.TAG|1,BoardJourneyR24.TAG|3);\n        if(BoardProgramR24.kind(kind))return PolicyAstR27.leaf(kind,1,3);\n        if(MatrixProgramR24.kind(kind))return MatrixProgramR24.sample(kind);\n        // Use a legal source distinct from the fingerprint target (3).\n","                PolicyAstR27.leaf(BoardProgramR24.TRANSPORT,0,0),\n                PolicyAstR27.leaf(BoardSequenceR24.PATH,1,3),true);\n        if(BoardPreferenceR24.OP.equals(kind))return PolicyAstR27.leaf(kind,1,3,BoardPreferenceR24.code(0,1,5,3));\n        if(BoardProgramR24.kind(kind))return PolicyAstR27.leaf(kind,1,3);\n        if(MatrixProgramR24.kind(kind))return MatrixProgramR24.sample(kind);\n        // Use a legal source distinct from the fingerprint target (3).\n");
        }
        if("RuntimeR27".equals(name)){
            body=revert369(body,"        final ReplayDatasetR27 prepared;\n        try (InputStream in = store.contextForR26().getAssets().open(SemanticAbiR27.GOLDEN_ASSET)) { prepared = SemanticAbiR27.readGolden(in, true); }\n        FeatureCacheR27 cache = new FeatureCacheR27(prepared, 64);\n        boolean adopted=false;\n        try{\n            Map<String,String> abi = OperatorGoldenR27.fingerprints(cache);\n            String hash = SemanticAbiR27.operatorSetHash(abi);\n            store.setState(\"r27_operator_abi\", hash);\n            synchronized(this) { goldenCache=cache;operatorAbi=abi;operatorAbiHash=hash;golden=prepared;adopted=true; }\n            // Fingerprints above were computed in instance isolation. Only the resulting real operator\n            // identity may authorize sharing with other dataset caches.\n            for(FeatureCacheR27 existing:new FeatureCacheR27[]{cache,evoCache,pendingCache,liveCache})\n                if(existing!=null)existing.bindSharedFeaturesR31(hash);\n        }finally{\n            if(!adopted)cache.close();\n        }\n    }\n\n    // ------------------------------------------------------------------ r27-atoms (R27-043/044) and r27-atomnet (R27-033/034/036)\n","        final ReplayDatasetR27 prepared;\n        try (InputStream in = store.contextForR26().getAssets().open(SemanticAbiR27.GOLDEN_ASSET)) { prepared = SemanticAbiR27.readGolden(in, true); }\n        FeatureCacheR27 cache = new FeatureCacheR27(prepared, 64);\n        Map<String,String> abi = OperatorGoldenR27.fingerprints(cache);\n        String hash = SemanticAbiR27.operatorSetHash(abi);\n        store.setState(\"r27_operator_abi\", hash);\n        synchronized(this) { goldenCache=cache;operatorAbi=abi;operatorAbiHash=hash;golden=prepared; }\n        // Fingerprints above were computed in instance isolation. Only the resulting real operator\n        // identity may authorize sharing with other dataset caches.\n        for(FeatureCacheR27 existing:new FeatureCacheR27[]{cache,evoCache,pendingCache,liveCache})\n            if(existing!=null)existing.bindSharedFeaturesR31(hash);\n    }\n\n    // ------------------------------------------------------------------ r27-atoms (R27-043/044) and r27-atomnet (R27-033/034/036)\n");
        }
        if("StudyRecoveryR24".equals(name)){
            body=revert369(body,"        db.execSQL(\"UPDATE r26_task SET status='QUARANTINED',wait_kind='QUARANTINED',wait_detail=? \"+\n                        \"WHERE task_id=? AND lane='R27' AND status='NEEDS_FIX' AND owner=? AND fence=? \"+\n                        \"AND wait_kind='NEEDS_FIX' AND lease_until=0 AND blocked_reason=?\",\n                new Object[]{ABI.equals(task)?ABI_DETAIL:DETAIL,task,owner,fence,\"FAULT:FAULT:\"+fingerprint});\n        try(Cursor c=db.rawQuery(\"SELECT changes()\",null)){\n            if(!c.moveToFirst()||c.getInt(0)>1)throw new IllegalStateException(\"R24_UPGRADE_TASK_CONFLICT\");\n            return c.getInt(0);\n","        db.execSQL(\"UPDATE r26_task SET status='QUARANTINED',wait_kind='QUARANTINED',wait_detail=? \"+\n                        \"WHERE task_id=? AND lane='R27' AND status='NEEDS_FIX' AND owner=? AND fence=? \"+\n                        \"AND wait_kind='NEEDS_FIX' AND lease_until=0 AND blocked_reason=?\",\n                new Object[]{DETAIL,task,owner,fence,\"FAULT:FAULT:\"+fingerprint});\n        try(Cursor c=db.rawQuery(\"SELECT changes()\",null)){\n            if(!c.moveToFirst()||c.getInt(0)>1)throw new IllegalStateException(\"R24_UPGRADE_TASK_CONFLICT\");\n            return c.getInt(0);\n");
            body=revert369(body,"    }\n    static int register(SQLiteDatabase db,long installed,long now){\n        if(installed<=0||installed>now)return 0;\n        return admit(db,STUDY,installed)+admit(db,EVOLUTION,installed)+admit(db,ABI,installed);\n    }\n    private static int admit(SQLiteDatabase db,String task,long installed){\n        final String owner,fingerprint;final long fence;\n","    }\n    static int register(SQLiteDatabase db,long installed,long now){\n        if(installed<=0||installed>now)return 0;\n        return admit(db,STUDY,installed)+admit(db,EVOLUTION,installed);\n    }\n    private static int admit(SQLiteDatabase db,String task,long installed){\n        final String owner,fingerprint;final long fence;\n");
            body=revert369(body,"        return \"  at com.ethk3.novaonepro.strategyv2.\"+name+\".\"+method+\"(\"+name+\".java:\"+line+\")\\n\";\n    }\n    static boolean legacy(String task,String type,String message,String stack,String fingerprint){\n        if(ABI.equals(task))return calendar(type,message,stack,fingerprint);\n        if(!TYPE.equals(type)||stack==null||!(\"length=10; index=-1\".equals(message)||\n                \"Index -1 out of bounds for length 10\".equals(message)))return false;\n        String path;\n","        return \"  at com.ethk3.novaonepro.strategyv2.\"+name+\".\"+method+\"(\"+name+\".java:\"+line+\")\\n\";\n    }\n    static boolean legacy(String task,String type,String message,String stack,String fingerprint){\n        if(!TYPE.equals(type)||stack==null||!(\"length=10; index=-1\".equals(message)||\n                \"Index -1 out of bounds for length 10\".equals(message)))return false;\n        String path;\n");
            body=revert369(body,"/**\n * A terminal failure is not eligible for the normal half-open circuit.\n * Two legacy call sites treated position 0 (whole board) as a one-based\n * site. Two builds also used an unmarked calendar witness for the\n * operator census. Re-admit only these exact failures to quarantine\n * after a package upgrade. No lease, grant, cursor or result is created.\n */\nfinal class StudyRecoveryR24 {\n    private StudyRecoveryR24(){}\n    static final String STUDY=\"r27-study-r1\",EVOLUTION=\"r27-evolution\";\n    static final String DETAIL=\"R24_MOVING_SITE_FIX_AWAIT_FENCED_REVIEW\";\n    static final String ABI=\"r27-abi\",ABI_DETAIL=\"R24_CALENDAR_GOLDEN_AWAIT_FENCED_REVIEW\";\n    // Both affected binaries used these exact operator witness locations.\n    // Do not reopen arbitrary range errors or ordinary birth rejections.\n    private static boolean calendar(String type,String message,String stack,String fingerprint){\n        if(!\"java.lang.IllegalArgumentException\".equals(type)||stack==null)return false;\n        boolean ordinary=\"R27_GOLDEN_SAMPLE:field_motion_tree:RANGE:BOARD_WORD\".equals(message);\n        if(!ordinary&&!\"R27_GOLDEN_SAMPLE:field_interaction_tree:RANGE:BOARD_WORD\".equals(message))return false;\n        String prefix=type+\": \"+message+\"\\n\"+top(\"OperatorGoldenR27\",\"verifySampleRanges\",143)\n                +top(\"OperatorGoldenR27\",\"hash\",148)+top(\"OperatorGoldenR27\",\"fingerprints\",19);\n        if(!stack.startsWith(prefix+top(\"RuntimeR27\",\"ensureGolden\",1315))\n                &&!(ordinary&&stack.startsWith(prefix+top(\"RuntimeR27\",\"ensureGolden\",1282))))return false;\n        var original=RuntimeFaultEvidenceR31.capture(new IllegalArgumentException(message),\"TASK\");\n        return \"FAULT\".equals(original.category)&&original.fingerprint.equals(fingerprint);\n    }\n    private static final String TYPE=\"java.lang.ArrayIndexOutOfBoundsException\";\n    static long updated(Context context){\n        try{\n","/**\n * A terminal failure is not eligible for the normal half-open circuit.\n * Two legacy call sites treated position 0 (whole board) as a one-based\n * site. Re-admit only these exact old failures to the SAME quarantine\n * after a package upgrade. No lease, grant, cursor or result is created.\n */\nfinal class StudyRecoveryR24 {\n    private StudyRecoveryR24(){}\n    static final String STUDY=\"r27-study-r1\",EVOLUTION=\"r27-evolution\";\n    static final String DETAIL=\"R24_MOVING_SITE_FIX_AWAIT_FENCED_REVIEW\";\n    private static final String TYPE=\"java.lang.ArrayIndexOutOfBoundsException\";\n    static long updated(Context context){\n        try{\n");
        }
        if("TrainingReadR24".equals(name)){
            body=revert369(body,"            }\n        }\n        private static String lineage(PolicySpecR27 spec){\n            return lineage(spec,new FormulaMechanismR24(spec));\n        }\n        static String lineage(PolicySpecR27 spec,FormulaMechanismR24 family){\n            var b=new StringBuilder(family.substantive?\n                    \"思路族 \"+family.idea.substring(0,10)+\" · 策略族 \"+family.strategy.substring(0,10):\n                    \"基础特征或对照 · 不计为独立思路族\");\n","            }\n        }\n        private static String lineage(PolicySpecR27 spec){\n            var family=new FormulaMechanismR24(spec);\n            var b=new StringBuilder(family.substantive?\n                    \"思路族 \"+family.idea.substring(0,10)+\" · 策略族 \"+family.strategy.substring(0,10):\n                    \"基础特征或对照 · 不计为独立思路族\");\n");
            body=revert369(body,"        private final String actionsInOrder;\n        public final BoardTimelineR24 sites;\n        public String actionsInOrder(){return actionsInOrder;}\n        static String rule(PolicySpecR27 spec){\n            if(spec.program!=null)return spec.program.describe();\n            switch(spec.rule){\n                case ALWAYS:return \"有有效预测时按固定规则参与评估\";\n","        private final String actionsInOrder;\n        public final BoardTimelineR24 sites;\n        public String actionsInOrder(){return actionsInOrder;}\n        private static String rule(PolicySpecR27 spec){\n            if(spec.program!=null)return spec.program.describe();\n            switch(spec.rule){\n                case ALWAYS:return \"有有效预测时按固定规则参与评估\";\n");
        }
        return body.getBytes(UTF_8);
    }
    @Test public void jointArchiveGeneration412IsPinned() throws Exception {
        Path root=R27TestSupport.root().toPath().resolve(ROOT+"strategyv2");
        String[][] reviewed={
                {"CandidateBatchR24","ab647e47604867f6f16231cc4ee0fabe7ac45041490fa8038e8101ba42da2c5a"},
                {"CorrectedInputR24","f25844df7aa11ad98081f7b777fcb8c5226c2885a4b4998ca7f8b5538ab64c0d"},
                {"DraftReadR24","73cc8439ac196ac250785b688a8de2785704788d37b8b7d49c962fa86c125a44"},
                {"OperatorGoldenR27","5f58df5844f38e3a88c54d461cb7d854ef720d8a034b272c282a814829a7e410"},
                {"RuntimeR27","c903dba7dc30df7ff3a4b1292b7a2061da5d38d6d353fcb7a0545c3813b61235"},
                {"StudyRecoveryR24","e9120fb2433f7ec702d65d1b042f4953b6c837d2d3b44ab9b4b5f1909dda9d0a"},
                {"TrainingReadR24","3bc7404293128b13353a23cedac25c6fddf03998075f099a8b740ca4454f2431"}
        };
        for(String[] x:reviewed){
            byte[] source=ReviewedDelta35Test.from414("strategyv2/"+x[0],Files.readAllBytes(root.resolve(x[0]+".java")));
            source=before414(x[0],source);
            source=before413(x[0],source);
            assertEquals(x[0],x[1],StatsR27.sha256(source));
            source[source.length/2]^=1;
            assertNotEquals(x[1],StatsR27.sha256(source));
        }
    }

    private static byte[] before413(String name,byte[] src){
        String body=new String(src,UTF_8);
        if("AtomWorldR27".equals(name)){
            body=revert369(body,"\n    // ------------------------------------------------------------------ AtomNet + FTRL\n    static ResearchPoolR27.Outcome atomNetStep(RuntimeR27 rt, ResearchPoolR27.Worker w) throws Exception {\n        return TrainPagesR24.run(rt,w);\n    }\n\n    /** Original ABI implementation retained for rollback and legacy evidence. */\n","\n    // ------------------------------------------------------------------ AtomNet + FTRL\n    static ResearchPoolR27.Outcome atomNetStep(RuntimeR27 rt, ResearchPoolR27.Worker w) throws Exception {\n        return AtomNetRuntimeR30.step(rt,w);\n    }\n\n    /** Original ABI implementation retained for rollback and legacy evidence. */\n");
        }
        if("BoardEpochR24".equals(name)){
            body=revert369(body,"        if(BoardInteractionR24.member(n))return BoardMotionTreeR24.work(BoardInteractionR24.OP);\n        if(BoardChoiceR24.member(n))return BoardChoiceR24.COST;\n        if(BoardMotionTreeR24.member(n))return BoardMotionTreeR24.COST;\n        long cost=BoardSpectrumR24.member(n)?BoardSpectrumR24.COST:BoardInnovationR24.member(n)?BoardInnovationR24.COST:WORK;\n        return member(n)?Math.max(COST,cost):cost;\n    }\n    static long reserve(ReplayDatasetR27 d,int end){\n","        if(BoardInteractionR24.member(n))return BoardMotionTreeR24.work(BoardInteractionR24.OP);\n        if(BoardChoiceR24.member(n))return BoardChoiceR24.COST;\n        if(BoardMotionTreeR24.member(n))return BoardMotionTreeR24.COST;\n        long cost=BoardInnovationR24.member(n)?BoardInnovationR24.COST:WORK;\n        return member(n)?Math.max(COST,cost):cost;\n    }\n    static long reserve(ReplayDatasetR27 d,int end){\n");
        }
        if("BoardFieldR24".equals(name)){
            body=revert369(body,"            long base=storage(end,peak,BoardMotifR24.member(n),BoardCohortR24.member(n),BoardInnovationR24.member(n));\n            if(BoardJourneyR24.direct(n))base+=BoardJourneyR24.bytes(peak);\n            if(BoardScalePathR24.active(n))base+=BoardScalePathR24.extra(peak);\n            if(BoardSpectrumR24.member(n))base+=BoardSpectrumR24.reserve(peak);\n            if(BoardMotionTreeR24.member(n))base+=BoardMotionTreeR24.reserve(end,peak,BoardInteractionR24.member(n));\n            if(BoardEpochR24.member(n))base+=BoardEpochR24.EXTRA+BoardEpochR24.TICKET*(peak+3L);\n            if(BoardAssignmentR24.covers(n))base+=8L*(end+2);\n","            long base=storage(end,peak,BoardMotifR24.member(n),BoardCohortR24.member(n),BoardInnovationR24.member(n));\n            if(BoardJourneyR24.direct(n))base+=BoardJourneyR24.bytes(peak);\n            if(BoardScalePathR24.active(n))base+=BoardScalePathR24.extra(peak);\n            if(BoardMotionTreeR24.member(n))base+=BoardMotionTreeR24.reserve(end,peak,BoardInteractionR24.member(n));\n            if(BoardEpochR24.member(n))base+=BoardEpochR24.EXTRA+BoardEpochR24.TICKET*(peak+3L);\n            if(BoardAssignmentR24.covers(n))base+=8L*(end+2);\n");
            body=revert369(body,"                p[k]=1./K+slope*delta;\n            }\n            if(motion!=null)motion.forecast(q,d,journey,p,alpha);\n            if(spectrum!=null)spectrum.forecast(q,d.draws[q.issued-1],p);\n            for(int i=0;i<K;i++){\n                int mask=q.masks[i]=top(p,i*K);\n                double m=q.mass[i]=mass(p,i*K,mask),dispersion=0.,reliability=0.,consensus=m;\n                if(alignment!=null||spectrum!=null&&q.spectrum.mix>0.||motion!=null&&q.tree!=null&&q.tree.issued==q.issued&&q.tree.mix>0.){\n                    consensus=0.;\n                    for(int h=0;h<bank.length;h++)\n                        consensus+=alpha[h]*(.3+slope*(mass(q.predictions,h*CELL+i*K,mask)-.3));\n","                p[k]=1./K+slope*delta;\n            }\n            if(motion!=null)motion.forecast(q,d,journey,p,alpha);\n            for(int i=0;i<K;i++){\n                int mask=q.masks[i]=top(p,i*K);\n                double m=q.mass[i]=mass(p,i*K,mask),dispersion=0.,reliability=0.,consensus=m;\n                if(alignment!=null||motion!=null&&q.tree!=null&&q.tree.issued==q.issued&&q.tree.mix>0.){\n                    consensus=0.;\n                    for(int h=0;h<bank.length;h++)\n                        consensus+=alpha[h]*(.3+slope*(mass(q.predictions,h*CELL+i*K,mask)-.3));\n");
            body=revert369(body,"            }\n            if(journey!=null)journey.reveal(q,y,t);\n            if(motion!=null)motion.reveal(q,y,t);\n            if(spectrum!=null)spectrum.reveal(q,y,t);\n            if(match!=null)match.settle(q,y,t);\n            if(preference!=null)preference.settle(q,y,t);\n            if(alignment instanceof BoardProcessR24)((BoardProcessR24)alignment).reveal(q,y,t);\n","            }\n            if(journey!=null)journey.reveal(q,y,t);\n            if(motion!=null)motion.reveal(q,y,t);\n            if(match!=null)match.settle(q,y,t);\n            if(preference!=null)preference.settle(q,y,t);\n            if(alignment instanceof BoardProcessR24)((BoardProcessR24)alignment).reveal(q,y,t);\n");
            body=revert369(body,"                ((BoardAdaptiveR24)alignment).context(q,d.draws[t-1]);\n            Arrays.fill(q.masks,0);q.energy=0.;\n            if(q.tree!=null)q.tree.issued=-1;\n            if(q.spectrum!=null)q.spectrum.issued=-1;\n            // This ticket has left the pending queue or never entered it.\n            if(q.signal!=null)q.signal.time=-1;\n        }\n","                ((BoardAdaptiveR24)alignment).context(q,d.draws[t-1]);\n            Arrays.fill(q.masks,0);q.energy=0.;\n            if(q.tree!=null)q.tree.issued=-1;\n            // This ticket has left the pending queue or never entered it.\n            if(q.signal!=null)q.signal.time=-1;\n        }\n");
            body=revert369(body,"                else fusion.reset();\n            }\n            String law=BoardPreferenceR24.base(node);\n            if(BoardSpectrumR24.kind(law))spectrum=spectrum==null?new BoardSpectrumR24(law):\n                    new BoardSpectrumR24(law,spectrum.counts);\n            if(!carry)motion=BoardMotionTreeR24.kind(law)?new BoardMotionTreeR24(BoardInteractionR24.OP.equals(law)):null;\n            alignment=BoardInnovationR24.OP.equals(law)?new BoardInnovationR24():\n                    BoardCohortR24.OP.equals(law)?new BoardCohortR24():\n","                else fusion.reset();\n            }\n            String law=BoardPreferenceR24.base(node);\n            if(!carry)motion=BoardMotionTreeR24.kind(law)?new BoardMotionTreeR24(BoardInteractionR24.OP.equals(law)):null;\n            alignment=BoardInnovationR24.OP.equals(law)?new BoardInnovationR24():\n                    BoardCohortR24.OP.equals(law)?new BoardCohortR24():\n");
            body=revert369(body,"        BoardEpochR24 epoch;\n        BoardJourneyR24 journey;\n        BoardMotionTreeR24 motion;\n        BoardSpectrumR24 spectrum;\n        BoardJourneyR24.Shared movement;\n        BoardPreferenceR24 preference;\n        BoardMatchedR24 match;\n","        BoardEpochR24 epoch;\n        BoardJourneyR24 journey;\n        BoardMotionTreeR24 motion;\n        BoardJourneyR24.Shared movement;\n        BoardPreferenceR24 preference;\n        BoardMatchedR24 match;\n");
            body=revert369(body,"    static final class Ticket {\n        BoardJourneyR24.Stamp travel;\n        BoardMotionTreeR24.Stamp tree;\n        BoardSpectrumWindowsR24.Stamp spectrum;\n        int issued;\n        long due;\n        final int[] row=new int[K],column=new int[K],context=new int[K],masks=new int[K];\n","    static final class Ticket {\n        BoardJourneyR24.Stamp travel;\n        BoardMotionTreeR24.Stamp tree;\n        int issued;\n        long due;\n        final int[] row=new int[K],column=new int[K],context=new int[K],masks=new int[K];\n");
        }
        if("BoardGrowthR24".equals(name)){
            body=revert369(body,"        if(BoardBlendR24.blend(parent.ast))return combine(rng,parent,null);\n        if(diagnosed.add(id)){\n            String law=BoardPreferenceR24.base(parent.ast);\n            long units=(BoardSpectrumR24.kind(law)?BoardSpectrumR24.COST:BoardMotionTreeR24.kind(law)?BoardMotionTreeR24.work(law):BoardChoiceR24.OP.equals(law)?BoardChoiceR24.COST:BoardEpochR24.OP.equals(law)?BoardEpochR24.COST:BoardInnovationR24.OP.equals(law)?BoardInnovationR24.COST:BoardAdaptiveR24.supports(law)||BoardAssignmentR24.kind(law)||BoardProcessR24.supports(law)?32768L:structured(law)?24576L:7168L)*n;\n            units+=BoardScalePathR24.cost(parent.ast)*n;\n            units+=(BoardSignalR24.member(parent.ast)?BoardSignalR24.WORK:512L)*n;\n            boolean matched=BoardMatchedR24.supported(parent);\n","        if(BoardBlendR24.blend(parent.ast))return combine(rng,parent,null);\n        if(diagnosed.add(id)){\n            String law=BoardPreferenceR24.base(parent.ast);\n            long units=(BoardMotionTreeR24.kind(law)?BoardMotionTreeR24.work(law):BoardChoiceR24.OP.equals(law)?BoardChoiceR24.COST:BoardEpochR24.OP.equals(law)?BoardEpochR24.COST:BoardInnovationR24.OP.equals(law)?BoardInnovationR24.COST:BoardAdaptiveR24.supports(law)||BoardAssignmentR24.kind(law)||BoardProcessR24.supports(law)?32768L:structured(law)?24576L:7168L)*n;\n            units+=BoardScalePathR24.cost(parent.ast)*n;\n            units+=(BoardSignalR24.member(parent.ast)?BoardSignalR24.WORK:512L)*n;\n            boolean matched=BoardMatchedR24.supported(parent);\n");
            body=revert369(body,"            String kind=parent==null?\"GENERATE\":other==null?CHANGE:JOIN;\n            // Pay for one new TRAIN-only contrast path separately. A denied\n            // grant keeps the original, already measured assignment law.\n            long readoutCost=BoardScalePathR24.cost(best.n)*n+(BoardSpectrumR24.kind(best.n.op)?BoardSpectrumR24.COST:BoardMotionTreeR24.kind(best.n.op)?BoardMotionTreeR24.work(best.n.op):BoardChoiceR24.OP.equals(best.n.op)?BoardChoiceR24.COST:BoardEpochR24.OP.equals(best.n.op)?BoardEpochR24.COST:BoardInnovationR24.OP.equals(best.n.op)?BoardInnovationR24.COST:BoardAdaptiveR24.supports(best.n.op)||BoardAssignmentR24.kind(best.n.op)||BoardProcessR24.supports(best.n.op)?32768L:structured(best.n.op)?24576L:7168L)*n;\n            if(fromField)trial.put(\"observationPathWon\",BoardJourneyR24.raw(best.n.ints[0])==grow(0,a));\n            Node program=best.n;\n            if(budget.quoteR24(readoutCost,readoutCost,false)&&budget.reserveComparisonR24(family,readoutCost)){\n","            String kind=parent==null?\"GENERATE\":other==null?CHANGE:JOIN;\n            // Pay for one new TRAIN-only contrast path separately. A denied\n            // grant keeps the original, already measured assignment law.\n            long readoutCost=BoardScalePathR24.cost(best.n)*n+(BoardMotionTreeR24.kind(best.n.op)?BoardMotionTreeR24.work(best.n.op):BoardChoiceR24.OP.equals(best.n.op)?BoardChoiceR24.COST:BoardEpochR24.OP.equals(best.n.op)?BoardEpochR24.COST:BoardInnovationR24.OP.equals(best.n.op)?BoardInnovationR24.COST:BoardAdaptiveR24.supports(best.n.op)||BoardAssignmentR24.kind(best.n.op)||BoardProcessR24.supports(best.n.op)?32768L:structured(best.n.op)?24576L:7168L)*n;\n            if(fromField)trial.put(\"observationPathWon\",BoardJourneyR24.raw(best.n.ints[0])==grow(0,a));\n            Node program=best.n;\n            if(budget.quoteR24(readoutCost,readoutCost,false)&&budget.reserveComparisonR24(family,readoutCost)){\n");
            body=revert369(body,"                trial.put(BoardAxisStudyR24.KEY,BoardAxisReceiptR24.encode(axis,law));\n            }\n            if(best==null){trial.put(\"state\",\"NOT_ENOUGH_CONNECTED_EDGES\");return null;}\n            if(spectrum&&!BoardSpectrumTrialR24.compare(this,trial,family,best,start,fit,freeze,late,end,depth))return null;\n            if(BoardMotionTreeR24.kind(law)&&!BoardTreeNoteR24.applied(best.training)){\n                // A question which never changed a pre-draw distribution\n                // remains a training study. It earns no new policy identity.\n","                trial.put(BoardAxisStudyR24.KEY,BoardAxisReceiptR24.encode(axis,law));\n            }\n            if(best==null){trial.put(\"state\",\"NOT_ENOUGH_CONNECTED_EDGES\");return null;}\n            if(BoardMotionTreeR24.kind(law)&&!BoardTreeNoteR24.applied(best.training)){\n                // A question which never changed a pre-draw distribution\n                // remains a training study. It earns no new policy identity.\n");
            body=revert369(body,"            if(law!=null){\n                int v=other==null?y:BoardJourneyR24.raw(other.ast.ints[1]);\n                int w=other==null?x:BoardJourneyR24.raw(other.ast.ints[0]);\n                if(conditionalAxes||discoverSpectrum){\n                    // A common transform of both axes is not a new question.\n                    // Compare the two learned, one-sided transforms against\n                    // a two-sided transport on the same three funded seats.\n","            if(law!=null){\n                int v=other==null?y:BoardJourneyR24.raw(other.ast.ints[1]);\n                int w=other==null?x:BoardJourneyR24.raw(other.ast.ints[0]);\n                if(conditionalAxes){\n                    // A common transform of both axes is not a new question.\n                    // Compare the two learned, one-sided transforms against\n                    // a two-sided transport on the same three funded seats.\n");
            body=revert369(body,"            if(conditionalAxes){\n                var measured=new BoardMotionAxesR24(this,start,fit,a,b,pairedAxes);\n                trial.put(BoardMotionAxesR24.KEY,measured.evidence());\n                a=measured.row;b=measured.column;\n            }\n            if(discoverSpectrum){\n                var measured=new BoardSpectrumAxesR24(this,law,start,fit,a,b);\n                trial.put(BoardSpectrumAxesR24.KEY,measured.report());\n                a=measured.row;b=measured.column;\n            }\n            if(cohortCue!=0){\n","            if(conditionalAxes){\n                var measured=new BoardMotionAxesR24(this,start,fit,a,b,pairedAxes);\n                trial.put(BoardMotionAxesR24.KEY,measured.evidence());\n                a=measured.row;b=measured.column;\n            }\n            if(cohortCue!=0){\n");
            body=revert369(body,"        // challenger select the coordinate pair before the duel could\n        // change the eventual policy even after a failed challenge.\n        boolean incumbent=slot==0&&parent==null&&other==null&&!expert;\n        long work=(incumbent?BoardJourneyR24.COST:BoardScalePathR24.COST)+(BoardSpectrumR24.kind(law)?BoardSpectrumR24.COST:BoardMotionTreeR24.kind(law)?BoardMotionTreeR24.work(law):BoardChoiceR24.OP.equals(law)?BoardChoiceR24.COST:BoardEpochR24.OP.equals(law)?BoardEpochR24.COST:BoardInnovationR24.OP.equals(law)?BoardInnovationR24.COST:BoardFieldR24.WORK);\n        boolean spectrum=BoardSpectrumR24.kind(law),discoverSpectrum=parent==null&&spectrum;\n        boolean conditionalAxes=parent==null&&BoardMotionTreeR24.kind(law);\n        boolean pairedAxes=conditionalAxes&&BoardInteractionR24.OP.equals(law);\n        long units=(2L*(law==null?5L:3L)*work+(conditionalAxes?BoardMotionAxesR24.WORK:0L)+(pairedAxes?BoardPairAxesR24.WORK:0L)\n                +(discoverSpectrum?BoardSpectrumAxesR24.WORK:0L))*n;\n        if(!budget.quoteR24(units,units,false))return null;\n        // Run the arms sequentially. Reserve one full delayed stream\n        // plus both receipts per candidate per scheduled draw.\n        int predictionPeak=new BoardQueueR24(c.data,end,BoardMotionTreeR24.kind(law)).peak(1);\n        long streamBytes=(conditionalAxes?BoardMotionAxesR24.HEAP:0L)+(pairedAxes?BoardPairAxesR24.HEAP:0L)+BoardJourneyR24.bytes(predictionPeak)+BoardScalePathR24.extra(predictionPeak)+\n                (BoardMotionTreeR24.kind(law)?BoardMotionTreeR24.reserve(end,predictionPeak,BoardInteractionR24.OP.equals(law)):0L)+\n                (spectrum?BoardSpectrumR24.reserve(predictionPeak):0L)+(discoverSpectrum?BoardSpectrumAxesR24.HEAP:0L)+\n                (BoardEpochR24.kind(law)?BoardEpochR24.reserve(c.data,end):0L)+\n                (512L<<10)+40L*n+(BoardGeometryR24.supports(law)?BoardGeometryR24.HEAP:0)+BoardFieldR24.storage(end,predictionPeak,BoardMotifR24.OP.equals(law),\n                    BoardCohortR24.OP.equals(law),BoardInnovationR24.OP.equals(law));\n","        // challenger select the coordinate pair before the duel could\n        // change the eventual policy even after a failed challenge.\n        boolean incumbent=slot==0&&parent==null&&other==null&&!expert;\n        long work=(incumbent?BoardJourneyR24.COST:BoardScalePathR24.COST)+(BoardMotionTreeR24.kind(law)?BoardMotionTreeR24.work(law):BoardChoiceR24.OP.equals(law)?BoardChoiceR24.COST:BoardEpochR24.OP.equals(law)?BoardEpochR24.COST:BoardInnovationR24.OP.equals(law)?BoardInnovationR24.COST:BoardFieldR24.WORK);\n        boolean conditionalAxes=parent==null&&BoardMotionTreeR24.kind(law);\n        boolean pairedAxes=conditionalAxes&&BoardInteractionR24.OP.equals(law);\n        long units=(2L*(law==null?5L:3L)*work+(conditionalAxes?BoardMotionAxesR24.WORK:0L)+(pairedAxes?BoardPairAxesR24.WORK:0L))*n;\n        if(!budget.quoteR24(units,units,false))return null;\n        // Run the arms sequentially. Reserve one full delayed stream\n        // plus both receipts per candidate per scheduled draw.\n        int predictionPeak=new BoardQueueR24(c.data,end,BoardMotionTreeR24.kind(law)).peak(1);\n        long streamBytes=(conditionalAxes?BoardMotionAxesR24.HEAP:0L)+(pairedAxes?BoardPairAxesR24.HEAP:0L)+BoardJourneyR24.bytes(predictionPeak)+BoardScalePathR24.extra(predictionPeak)+\n                (BoardMotionTreeR24.kind(law)?BoardMotionTreeR24.reserve(end,predictionPeak,BoardInteractionR24.OP.equals(law)):0L)+\n                (BoardEpochR24.kind(law)?BoardEpochR24.reserve(c.data,end):0L)+\n                (512L<<10)+40L*n+(BoardGeometryR24.supports(law)?BoardGeometryR24.HEAP:0)+BoardFieldR24.storage(end,predictionPeak,BoardMotifR24.OP.equals(law),\n                    BoardCohortR24.OP.equals(law),BoardInnovationR24.OP.equals(law));\n");
        }
        if("BoardPreferenceR24".equals(name)){
            body=revert369(body,"    }\n    static int index(String op){\n        if(BoardMotionTreeR24.OP.equals(op))return BoardMotionTreeR24.CODE;\n        if(BoardSpectrumR24.CYCLE.equals(op))return BoardSpectrumR24.CYCLE_CODE;\n        if(BoardSpectrumR24.ORDER.equals(op))return BoardSpectrumR24.ORDER_CODE;\n        if(BoardInteractionR24.OP.equals(op))return BoardInteractionR24.CODE;\n        if(BoardInnovationR24.OP.equals(op))return BoardInnovationR24.CODE;\n        if(BoardCohortR24.OP.equals(op))return BoardCohortR24.CODE;\n","    }\n    static int index(String op){\n        if(BoardMotionTreeR24.OP.equals(op))return BoardMotionTreeR24.CODE;\n        if(BoardInteractionR24.OP.equals(op))return BoardInteractionR24.CODE;\n        if(BoardInnovationR24.OP.equals(op))return BoardInnovationR24.CODE;\n        if(BoardCohortR24.OP.equals(op))return BoardCohortR24.CODE;\n");
            body=revert369(body,"    // Bits above 12 extend the immutable law table. Legacy codes retain\n    // their exact values, even in blend parents and replay documents.\n    static boolean registered(int law){\n        return law>=0&&(law<OPS.length||law==BoardNeuralR24.CODE||law==BoardContrastR24.CODE||law==BoardMotifR24.CODE||law==BoardCohortR24.CODE||law==BoardInnovationR24.CODE||law==BoardMotionTreeR24.CODE||law==BoardInteractionR24.CODE\n                ||law==BoardSpectrumR24.CYCLE_CODE||law==BoardSpectrumR24.ORDER_CODE);\n    }\n    static String provider(int law){\n        if(law==BoardMotionTreeR24.CODE)return BoardMotionTreeR24.OP;\n        if(law==BoardSpectrumR24.CYCLE_CODE)return BoardSpectrumR24.CYCLE;\n        if(law==BoardSpectrumR24.ORDER_CODE)return BoardSpectrumR24.ORDER;\n        if(law==BoardInteractionR24.CODE)return BoardInteractionR24.OP;\n        if(law==BoardInnovationR24.CODE)return BoardInnovationR24.OP;\n        if(law==BoardCohortR24.CODE)return BoardCohortR24.OP;\n","    // Bits above 12 extend the immutable law table. Legacy codes retain\n    // their exact values, even in blend parents and replay documents.\n    static boolean registered(int law){\n        return law>=0&&(law<OPS.length||law==BoardNeuralR24.CODE||law==BoardContrastR24.CODE||law==BoardMotifR24.CODE||law==BoardCohortR24.CODE||law==BoardInnovationR24.CODE||law==BoardMotionTreeR24.CODE||law==BoardInteractionR24.CODE);\n    }\n    static String provider(int law){\n        if(law==BoardMotionTreeR24.CODE)return BoardMotionTreeR24.OP;\n        if(law==BoardInteractionR24.CODE)return BoardInteractionR24.OP;\n        if(law==BoardInnovationR24.CODE)return BoardInnovationR24.OP;\n        if(law==BoardCohortR24.CODE)return BoardCohortR24.OP;\n");
        }
        if("BoardProcessNoteR24".equals(name)){
            body=revert369(body,"        JourneyReportR24.append(out,m);\n        BoardScaleTrialR24.append(out,m);\n        BoardTreeNoteR24.append(out,m);\n        BoardSpectrumTrialR24.append(out,m);\n        BoardAtomPriorR24.append(out,m,source,gen);\n        EpochFitNoteR24.append(out,m,segments,measurements);\n        EpochFitNoteR24.compare(out,m,choices,paired);\n","        JourneyReportR24.append(out,m);\n        BoardScaleTrialR24.append(out,m);\n        BoardTreeNoteR24.append(out,m);\n        BoardAtomPriorR24.append(out,m,source,gen);\n        EpochFitNoteR24.append(out,m,segments,measurements);\n        EpochFitNoteR24.compare(out,m,choices,paired);\n");
            body=revert369(body,"                        BoardContrastR24.OP.equals(op)?\"\\n四尺度竞争网络 · 送筛 \":\n                        BoardNeuralR24.OP.equals(op)?\"\\nAtomNet 十位联选 · 送筛 \":\"\\n行列联合分配 · 送筛 \").append(n).append(\" · 通过 \").append(kept);\n                if(proposals>0)lines.append(\"\\n形成本轮提案 \").append(proposals).append(\" 条 · 累计拟合 \").append(fit).append(\" 期次\");\n                continue;\n            }\n            if(BoardSpectrumR24.kind(op)){\n                check(fit<=10000L*proposals&&expanded==0&&partitions==0);\n                lines.append(\"\\n\").append(BoardSpectrumR24.title(op)).append(\" · 送筛 \").append(n).append(\" · 通过 \").append(kept);\n                continue;\n            }\n            if(BoardMotionTreeR24.kind(op)){\n","                        BoardContrastR24.OP.equals(op)?\"\\n四尺度竞争网络 · 送筛 \":\n                        BoardNeuralR24.OP.equals(op)?\"\\nAtomNet 十位联选 · 送筛 \":\"\\n行列联合分配 · 送筛 \").append(n).append(\" · 通过 \").append(kept);\n                if(proposals>0)lines.append(\"\\n形成本轮提案 \").append(proposals).append(\" 条 · 累计拟合 \").append(fit).append(\" 期次\");\n                continue;\n            }\n            if(BoardMotionTreeR24.kind(op)){\n");
            body=revert369(body,"        var methods=row(m.get(\"outcomes\"));\n        int screened=0,survived=0,ordered=0,segments=0,measurements=0,choices=0,paired=0;\n        StringBuilder lines=new StringBuilder();\n        check(methods.size()<=BoardProgramR24.OPS.length+10);\n        for(var entry:methods.entrySet()){\n            String op=entry.getKey();\n            check(BoardSpectrumR24.kind(op)||BoardMotionTreeR24.kind(op)||BoardInnovationR24.OP.equals(op)||BoardBlendR24.OP.equals(op)||BoardNeuralR24.OP.equals(op)||BoardContrastR24.OP.equals(op)||BoardCohortR24.OP.equals(op)||BoardMotifR24.OP.equals(op)||Arrays.asList(BoardProgramR24.OPS).contains(op));\n            var a=list(entry.getValue(),7);check(a.size()==7);\n            int n=val(a,0,100000),kept=val(a,1,n),proposals=val(a,2,100000);\n            screened+=n;survived+=kept;\n","        var methods=row(m.get(\"outcomes\"));\n        int screened=0,survived=0,ordered=0,segments=0,measurements=0,choices=0,paired=0;\n        StringBuilder lines=new StringBuilder();\n        check(methods.size()<=BoardProgramR24.OPS.length+7);\n        for(var entry:methods.entrySet()){\n            String op=entry.getKey();\n            check(BoardMotionTreeR24.kind(op)||BoardInnovationR24.OP.equals(op)||BoardBlendR24.OP.equals(op)||BoardNeuralR24.OP.equals(op)||BoardContrastR24.OP.equals(op)||BoardCohortR24.OP.equals(op)||BoardMotifR24.OP.equals(op)||Arrays.asList(BoardProgramR24.OPS).contains(op));\n            var a=list(entry.getValue(),7);check(a.size()==7);\n            int n=val(a,0,100000),kept=val(a,1,n),proposals=val(a,2,100000);\n            screened+=n;survived+=kept;\n");
            body=revert369(body,"        JourneyReportR24.publish(note,studies);\n        BoardScaleTrialR24.publish(note,studies);\n        BoardTreeNoteR24.publish(note,studies);\n        BoardSpectrumTrialR24.publish(note,studies);\n        EpochFitNoteR24.publish(note,studies);\n        BoardTransferR24.publish(note,studies);\n        OrderedMovementR24.publish(note,studies);\n","        JourneyReportR24.publish(note,studies);\n        BoardScaleTrialR24.publish(note,studies);\n        BoardTreeNoteR24.publish(note,studies);\n        EpochFitNoteR24.publish(note,studies);\n        BoardTransferR24.publish(note,studies);\n        OrderedMovementR24.publish(note,studies);\n");
            body=revert369(body,"            Map<String,Object> m=row(o);\n            if(!\"PROPOSED\".equals(m.get(\"state\"))||m.get(\"policy\")==null||!\"H_TRAIN\".equals(m.get(\"scope\")))continue;\n            String op=String.valueOf(m.get(\"domain\"));\n            if((!BoardSpectrumR24.kind(op)&&!BoardMotionTreeR24.kind(op)&&!BoardEpochR24.kind(op)&&!supports(op)&&!BoardAdaptiveR24.supports(op)&&!BoardAssignmentR24.kind(op))||!m.containsKey(\"assignmentFit\"))continue;\n            int[] a=reached.computeIfAbsent(op,unused->new int[7]);\n            a[2]++;a[3]+=value(m,\"assignmentFit\");a[4]+=value(m,\"expanded\");\n            a[5]+=value(m,\"replaced\");a[6]+=value(m,\"separated\");\n","            Map<String,Object> m=row(o);\n            if(!\"PROPOSED\".equals(m.get(\"state\"))||m.get(\"policy\")==null||!\"H_TRAIN\".equals(m.get(\"scope\")))continue;\n            String op=String.valueOf(m.get(\"domain\"));\n            if((!BoardMotionTreeR24.kind(op)&&!BoardEpochR24.kind(op)&&!supports(op)&&!BoardAdaptiveR24.supports(op)&&!BoardAssignmentR24.kind(op))||!m.containsKey(\"assignmentFit\"))continue;\n            int[] a=reached.computeIfAbsent(op,unused->new int[7]);\n            a[2]++;a[3]+=value(m,\"assignmentFit\");a[4]+=value(m,\"expanded\");\n            a[5]+=value(m,\"replaced\");a[6]+=value(m,\"separated\");\n");
            body=revert369(body,"    static final String KEY=\"jointMethods372\",ABI=\"R24_JOINT_PROCESS_RECEIPT_1\";\n    static void measured(Map<String,Object> trial,BoardFieldR24.Stream selected){\n        if(selected.journey!=null)trial.put(BoardJourneyR24.KEY,JourneyReportR24.record(selected));\n        if(selected.spectrum!=null){\n            BoardSpectrumTrialR24.record(trial,selected.spectrum.counts);return;\n        }\n        if(selected.motion!=null){\n            trial.put(\"assignmentFit\",selected.motion.settled);\n            BoardTreeNoteR24.measured(trial,selected);return;\n","    static final String KEY=\"jointMethods372\",ABI=\"R24_JOINT_PROCESS_RECEIPT_1\";\n    static void measured(Map<String,Object> trial,BoardFieldR24.Stream selected){\n        if(selected.journey!=null)trial.put(BoardJourneyR24.KEY,JourneyReportR24.record(selected));\n        if(selected.motion!=null){\n            trial.put(\"assignmentFit\",selected.motion.settled);\n            BoardTreeNoteR24.measured(trial,selected);return;\n");
        }
        if("BoardProgramR24".equals(name)){
            body=revert369(body,"        if(BoardBlendR24.blend(n))return BoardBlendR24.describe(n);\n        if(BoardPreferenceR24.OP.equals(n.op))\n            return explain(underlying(n))+\" · 配对选位 \"+BoardPreferenceR24.formula(n.ints[2]);\n        String law=BoardSpectrumR24.kind(n.op)?BoardSpectrumR24.title(n.op):\n                BoardMotionTreeR24.kind(n.op)?BoardMotionTreeR24.title(n.op):\n                BoardInnovationR24.OP.equals(n.op)?\"双向误差矩阵学习\":\n                BoardCohortR24.OP.equals(n.op)?\"二元与三元组联合迁移\":\n                BoardMotifR24.OP.equals(n.op)?\"双路径交汇与分层校正\":\n","        if(BoardBlendR24.blend(n))return BoardBlendR24.describe(n);\n        if(BoardPreferenceR24.OP.equals(n.op))\n            return explain(underlying(n))+\" · 配对选位 \"+BoardPreferenceR24.formula(n.ints[2]);\n        String law=BoardMotionTreeR24.kind(n.op)?BoardMotionTreeR24.title(n.op):\n                BoardInnovationR24.OP.equals(n.op)?\"双向误差矩阵学习\":\n                BoardCohortR24.OP.equals(n.op)?\"二元与三元组联合迁移\":\n                BoardMotifR24.OP.equals(n.op)?\"双路径交汇与分层校正\":\n");
            body=revert369(body,"        if(n.ints[1]>=BoardJourneyR24.TAG&&!BoardJourneyR24.direct(n))return false;\n        int a=BoardJourneyR24.raw(n.ints[0]),b=BoardJourneyR24.raw(n.ints[1]);\n        if(!word(a)||!word(b))return false;\n        if(BoardSpectrumR24.kind(n.op)||BoardMotionTreeR24.kind(n.op))return a!=b&&BoardJourneyR24.direct(n);\n        if(BoardCohortR24.OP.equals(n.op)||BoardInnovationR24.OP.equals(n.op))return a!=b;\n        if(BoardMotifR24.OP.equals(n.op))return a!=0&&b!=0&&a!=b;\n        if(BoardGeometryR24.supports(n.op)||BoardSequenceR24.supports(n.op)||BoardAdaptiveR24.ORBIT.equals(n.op)||BoardProcessR24.supports(n.op)||BoardOrderR24.OP.equals(n.op)||BoardContrastR24.OP.equals(n.op))return a!=b;\n","        if(n.ints[1]>=BoardJourneyR24.TAG&&!BoardJourneyR24.direct(n))return false;\n        int a=BoardJourneyR24.raw(n.ints[0]),b=BoardJourneyR24.raw(n.ints[1]);\n        if(!word(a)||!word(b))return false;\n        if(BoardMotionTreeR24.kind(n.op))return a!=b&&BoardJourneyR24.direct(n);\n        if(BoardCohortR24.OP.equals(n.op)||BoardInnovationR24.OP.equals(n.op))return a!=b;\n        if(BoardMotifR24.OP.equals(n.op))return a!=0&&b!=0&&a!=b;\n        if(BoardGeometryR24.supports(n.op)||BoardSequenceR24.supports(n.op)||BoardAdaptiveR24.ORBIT.equals(n.op)||BoardProcessR24.supports(n.op)||BoardOrderR24.OP.equals(n.op)||BoardContrastR24.OP.equals(n.op))return a!=b;\n");
            body=revert369(body,"        if(BoardMotifR24.OP.equals(op))return \"I12\";\n        if(BoardOrderR24.OP.equals(op))return \"I05\";\n        if(BoardNeuralR24.OP.equals(op)||BoardContrastR24.OP.equals(op))return \"I08\";\n        if(BoardSpectrumR24.kind(op))return BoardSpectrumR24.family(op);\n        if(BoardMotionTreeR24.kind(op))return \"I07\";\n        if(BoardProcessR24.supports(op))return BoardProcessR24.source(op);\n        if(BoardAdaptiveR24.supports(op))return BoardAdaptiveR24.source(op);\n        if(BoardSequenceR24.supports(op))return BoardSequenceR24.source(op);\n        return EXCHANGE.equals(op)?\"I08\":COMPATIBLE.equals(op)?\"I05\":\"I04\";\n    }\n    static boolean structured(String op){return BoardSpectrumR24.kind(op)||BoardMotionTreeR24.kind(op)||EXCHANGE.equals(op)||COMPATIBLE.equals(op)||BoardSequenceR24.supports(op)||BoardAdaptiveR24.supports(op)||BoardProcessR24.supports(op)||BoardAssignmentR24.kind(op);}\n    static final int MAX_LAG=31;\n    static boolean kind(String op){\n        return TRANSPORT.equals(op)||RELATION.equals(op)||POOL.equals(op)||structured(op)||BoardPreferenceR24.OP.equals(op)||BoardBlendR24.OP.equals(op);\n","        if(BoardMotifR24.OP.equals(op))return \"I12\";\n        if(BoardOrderR24.OP.equals(op))return \"I05\";\n        if(BoardNeuralR24.OP.equals(op)||BoardContrastR24.OP.equals(op))return \"I08\";\n        if(BoardMotionTreeR24.kind(op))return \"I07\";\n        if(BoardProcessR24.supports(op))return BoardProcessR24.source(op);\n        if(BoardAdaptiveR24.supports(op))return BoardAdaptiveR24.source(op);\n        if(BoardSequenceR24.supports(op))return BoardSequenceR24.source(op);\n        return EXCHANGE.equals(op)?\"I08\":COMPATIBLE.equals(op)?\"I05\":\"I04\";\n    }\n    static boolean structured(String op){return BoardMotionTreeR24.kind(op)||EXCHANGE.equals(op)||COMPATIBLE.equals(op)||BoardSequenceR24.supports(op)||BoardAdaptiveR24.supports(op)||BoardProcessR24.supports(op)||BoardAssignmentR24.kind(op);}\n    static final int MAX_LAG=31;\n    static boolean kind(String op){\n        return TRANSPORT.equals(op)||RELATION.equals(op)||POOL.equals(op)||structured(op)||BoardPreferenceR24.OP.equals(op)||BoardBlendR24.OP.equals(op);\n");
        }
        if("CooperativeContinuationR26".equals(name)){
            body=revert369(body,"        task.checkpoint();\n    }\n    public static boolean installed() { return CURRENT.get() != null; }\n\n    // A second durable page may use slack on this exact grant. A pause,\n    // a replacement permit, active settlement or cancellation all close it.\n    static long remainingGrantR24(){\n        var task=CURRENT.get();\n        if(task==null||task.closed||task.criticalDepth!=0||SPARE_R24.get()!=null||\n                Thread.currentThread().isInterrupted()||task.preempt!=null&&task.preempt.getAsBoolean())return 0;\n        return task.endNanos;\n    }\n    /** Monotonic elapsed clock on this worker excluding time parked by the\n     * scheduler. No wall clock, ownership, lease or writer timeout uses it. */\n    static long computeClockR24(){\n","        task.checkpoint();\n    }\n    public static boolean installed() { return CURRENT.get() != null; }\n    /** Monotonic elapsed clock on this worker excluding time parked by the\n     * scheduler. No wall clock, ownership, lease or writer timeout uses it. */\n    static long computeClockR24(){\n");
        }
        if("EvolutionLoopR27".equals(name)){
            body=revert369(body,"        // places against the last completed generation's actual queue.\n        DiscoveryTurnR24.submit(ctx,generation,gateMaxDepth,total,flexibleActions,\n                creation,genStats,sourceCommit,births);\n        // Each study compares an independently relearnt no-spectrum\n        // reference. Preserve all earlier reservations, including typed\n        // discovery. Alternate first use of spare generator positions.\n        if(ctx.split.trainSize()>=300)for(int turn=0;turn<2&&births.size()<total;turn++){\n            String law=((generation+turn)&1)==0?BoardSpectrumR24.CYCLE:BoardSpectrumR24.ORDER;\n            if(neutral.getOrDefault(BoardSpectrumR24.family(law),0)==0)continue;\n            birthBoundaryR24(\"R24_BIRTH_PERMUTATION_LAW\");\n            birthProgressR24(\"检验\"+BoardSpectrumR24.title(law),births);\n            var item=ic.board.create(rng,null,null,law);\n            if(item!=null)births.add(item);\n        }\n        // Fill any rounding/operator shortfall from generators so every generation has the configured size.\n        for (PolicySpecR27 s : births.subList(familyBirths, births.size())) creation.record(familyR31(s), \"attempts\", 1); // operator/expert/research births\n        while (births.size() < total) {\n","        // places against the last completed generation's actual queue.\n        DiscoveryTurnR24.submit(ctx,generation,gateMaxDepth,total,flexibleActions,\n                creation,genStats,sourceCommit,births);\n        // Fill any rounding/operator shortfall from generators so every generation has the configured size.\n        for (PolicySpecR27 s : births.subList(familyBirths, births.size())) creation.record(familyR31(s), \"attempts\", 1); // operator/expert/research births\n        while (births.size() < total) {\n");
        }
        if("FormulaDescriptionR24".equals(name)){
            body=revert369(body,"                (BoardNeuralR24.member(root)?\"同时读取同一期、同一版本的十行模型概率。结合四个时间尺度的迁移矩阵，计算一组号码不重复的联合分配。缺少任一行时暂停本期预测。\":\"\")+\n                (BoardOrderR24.OP.equals(BoardPreferenceR24.base(root))?\n                        \"比较号码在本位的次序、各位置对同一号码的竞争，以及四个时间尺度间的变化。联合计算十个号码不重复的分配，揭晓后按整盘误差学习。先核对整盘分配能否优于等可能对照，逐期比较换位建议与原选，历史结果支持换位且近期没有转差时才采纳。\":\"\")+\n                BoardSpectrumR24.detail(BoardPreferenceR24.base(root))+\n                BoardProcessR24.detail(BoardPreferenceR24.base(root))+\n                (BoardMotionTreeR24.scalar(root)?BoardMotionTreeR24.DETAIL:\"\")+\n                (BoardInteractionR24.member(root)?BoardInteractionR24.DETAIL:\"\")+\n","                (BoardNeuralR24.member(root)?\"同时读取同一期、同一版本的十行模型概率。结合四个时间尺度的迁移矩阵，计算一组号码不重复的联合分配。缺少任一行时暂停本期预测。\":\"\")+\n                (BoardOrderR24.OP.equals(BoardPreferenceR24.base(root))?\n                        \"比较号码在本位的次序、各位置对同一号码的竞争，以及四个时间尺度间的变化。联合计算十个号码不重复的分配，揭晓后按整盘误差学习。先核对整盘分配能否优于等可能对照，逐期比较换位建议与原选，历史结果支持换位且近期没有转差时才采纳。\":\"\")+\n                BoardProcessR24.detail(BoardPreferenceR24.base(root))+\n                (BoardMotionTreeR24.scalar(root)?BoardMotionTreeR24.DETAIL:\"\")+\n                (BoardInteractionR24.member(root)?BoardInteractionR24.DETAIL:\"\")+\n");
        }
        if("LiveShadowsR27".equals(name)){
            body=revert369(body,"            b.guardBefore(db -> {\n                if (sourceRevision!=SchemaR27.liveSourceRevision(db) || sourceSchema!=SchemaR27.liveSourceSchemaVersion(db)\n                        || !sameDrawHead(db, latestIssue, dl)) throw new IllegalStateException(\"R30_FREEZE_SOURCE_CHANGED\");\n                if(pages!=null)ObserverPagesR24.requireCurrent(db,todo,target);\n                return System.currentTimeMillis() < dl - FREEZE_MARGIN_MS ? 0 : -1;\n            });\n            b.after = b.before; // Both the source and the original 5 s margin must still hold before commit.\n","            b.guardBefore(db -> {\n                if (sourceRevision!=SchemaR27.liveSourceRevision(db) || sourceSchema!=SchemaR27.liveSourceSchemaVersion(db)\n                        || !sameDrawHead(db, latestIssue, dl)) throw new IllegalStateException(\"R30_FREEZE_SOURCE_CHANGED\");\n                return System.currentTimeMillis() < dl - FREEZE_MARGIN_MS ? 0 : -1;\n            });\n            b.after = b.before; // Both the source and the original 5 s margin must still hold before commit.\n");
            body=revert369(body,"            if (sourceRevision<0 || sourceSchema<0 || !SchemaR27.liveSourceTriggersValid(w.ro)) {\n                recordSourceWait(w,todo,target,\"SOURCE_REVISION_UNAVAILABLE\"); return 0;\n            }\n            final MainlineChoiceStoreR31.Choice typedChoice=opportunity&&!pair&&MainlineChoiceStoreR31.ready(w.ro)?MainlineChoiceStoreR31.current(w.ro):null;\n            final boolean[] typedWasAbsent={false};\n            FeatureCacheR27 cache;\n            if(pages!=null&&pages.frame!=null){\n                if(!pages.sameFrame(rt.liveCache,sourceRevision,sourceSchema)){\n                    recordSourceWait(w,todo,target,\"SOURCE_CHANGED_BETWEEN_OBSERVER_PAGES\");return 0;\n                }\n                cache=pages.frame;\n            }else{\n                cache=rt.liveCacheWithPlaceholder(w,latestOrd,sourceRevision,sourceSchema);\n                if(pages!=null){pages.frame=cache;pages.revision=sourceRevision;pages.schema=sourceSchema;}\n            }\n            if (cache == null) { recordSourceWait(w,todo,target,\"SOURCE_HEAD_CHANGED_OR_INVALID\"); return 0; }\n            if (sourceRevision!=SchemaR27.liveSourceRevision(w.ro) || sourceSchema!=SchemaR27.liveSourceSchemaVersion(w.ro)) {\n                recordSourceWait(w,todo,target,\"SOURCE_CHANGED_DURING_PREPARATION\"); return 0;\n","            if (sourceRevision<0 || sourceSchema<0 || !SchemaR27.liveSourceTriggersValid(w.ro)) {\n                recordSourceWait(w,todo,target,\"SOURCE_REVISION_UNAVAILABLE\"); return 0;\n            }\n            final MainlineChoiceStoreR31.Choice typedChoice=!pair&&MainlineChoiceStoreR31.ready(w.ro)?MainlineChoiceStoreR31.current(w.ro):null;\n            final boolean[] typedWasAbsent={false};\n            FeatureCacheR27 cache = rt.liveCacheWithPlaceholder(w, latestOrd, sourceRevision, sourceSchema);\n            if (cache == null) { recordSourceWait(w,todo,target,\"SOURCE_HEAD_CHANGED_OR_INVALID\"); return 0; }\n            if (sourceRevision!=SchemaR27.liveSourceRevision(w.ro) || sourceSchema!=SchemaR27.liveSourceSchemaVersion(w.ro)) {\n                recordSourceWait(w,todo,target,\"SOURCE_CHANGED_DURING_PREPARATION\"); return 0;\n");
            body=revert369(body,"            }\n        }\n        if (todo.isEmpty()) return 0;\n        if(!opportunity&&OBSERVE_STATES.equals(statuses)&&todo.size()>1&&\n                System.currentTimeMillis()<deadline-FREEZE_MARGIN_MS){\n            var pages=new ObserverPagesR24(todo,target);\n            try{\n                RuntimeR27.submit(w,ObserverPagesR24.RESERVE,\n                        pages.roster(latestIssue,deadline,System.currentTimeMillis()),true);\n            }catch(IllegalStateException changed){\n                if(!ObserverPagesR24.rolledBackRoster(changed))throw changed;\n                if(System.currentTimeMillis()<deadline-FREEZE_MARGIN_MS||\n                        !sameDrawHead(w.ro,latestIssue,deadline)||!pages.samePending(w.ro))return 0;\n                // The clock expired before the first schedule write.\n                // Use the normal explicit missed-deadline path below.\n                return freezePage(rt,w,latestIssue,latestOrd,deadline,false,false,false,todo,null);\n            }\n            long written=0;\n            for(int at=0;at<pages.order.size();){\n                CooperativeContinuationR26.poll();\n                if(w.cancelled())throw new InterruptedException(\"R27_CANCELLED\");\n                var page=pages.page(at,System.currentTimeMillis(),deadline);\n                written+=freezePage(rt,w,latestIssue,latestOrd,deadline,false,false,false,page,pages);\n                at+=page.size();\n            }\n            return written;\n        }\n        return freezePage(rt,w,latestIssue,latestOrd,deadline,opportunity,pair,lineage,todo,null);\n    }\n\n    private static long freezePage(RuntimeR27 rt,ResearchPoolR27.Worker w,String latestIssue,long latestOrd,\n                                   long deadline,boolean opportunity,boolean pair,boolean lineage,\n                                   List<Shadow> todo,ObserverPagesR24 pages)throws Exception{\n        long target=latestOrd+1;String targetIssue=TargetIssueResolver.fromSequenceOrdinalSU1(target);\n        final String pairHash=pair&&!lineage?ImprovementStoreR31.pairSnapshot(w.ro,todo,target):null;\n        final var group=lineage?LineageObserverR24.snapshot(w.ro,todo,target):null;\n        if(lineage?group==null:pair&&pairHash==null)return 0;\n","            }\n        }\n        if (todo.isEmpty()) return 0;\n        final String pairHash=pair&&!lineage?ImprovementStoreR31.pairSnapshot(w.ro,todo,target):null;\n        final var group=lineage?LineageObserverR24.snapshot(w.ro,todo,target):null;\n        if(lineage?group==null:pair&&pairHash==null)return 0;\n");
        }
        if("OperatorGoldenR27".equals(name)){
            body=revert369(body,"        if(BoardPreferenceR24.OP.equals(kind))return PolicyAstR27.leaf(kind,1,3,BoardPreferenceR24.code(0,1,5,3));\n        // Both learned split operators require two distinct, calendar-aware\n        // paths. Keep the established, untagged probes of every earlier law.\n        if(BoardSpectrumR24.kind(kind)||BoardMotionTreeR24.kind(kind))return PolicyAstR27.leaf(kind,\n                BoardJourneyR24.TAG|1,BoardJourneyR24.TAG|3);\n        if(BoardProgramR24.kind(kind))return PolicyAstR27.leaf(kind,1,3);\n        if(MatrixProgramR24.kind(kind))return MatrixProgramR24.sample(kind);\n","        if(BoardPreferenceR24.OP.equals(kind))return PolicyAstR27.leaf(kind,1,3,BoardPreferenceR24.code(0,1,5,3));\n        // Both learned split operators require two distinct, calendar-aware\n        // paths. Keep the established, untagged probes of every earlier law.\n        if(BoardMotionTreeR24.kind(kind))return PolicyAstR27.leaf(kind,\n                BoardJourneyR24.TAG|1,BoardJourneyR24.TAG|3);\n        if(BoardProgramR24.kind(kind))return PolicyAstR27.leaf(kind,1,3);\n        if(MatrixProgramR24.kind(kind))return MatrixProgramR24.sample(kind);\n");
        }
        if("PolicyAstR27".equals(name)){
            body=revert369(body,"            case BoardGeometryR24.ODDS:case BoardGeometryR24.ORDER:case BoardGeometryR24.PASSAGE:\n            case BoardGeometryR24.REGRET:case BoardGeometryR24.MODE:case BoardGeometryR24.COMMON:\n            case BoardTriplesR24.OP:\n            case BoardSpectrumR24.CYCLE:case BoardSpectrumR24.ORDER:\n            case BoardInteractionR24.OP:case BoardMotionTreeR24.OP:case BoardSequenceR24.LINK:case BoardSequenceR24.PATH:case BoardSequenceR24.SWITCH:case BoardEpochR24.OP:case BoardChoiceR24.OP:\n            case BoardBlendR24.OP:\n            case BoardProgramR24.TRANSPORT:case BoardProgramR24.POOL:case BoardProgramR24.RELATION:\n","            case BoardGeometryR24.ODDS:case BoardGeometryR24.ORDER:case BoardGeometryR24.PASSAGE:\n            case BoardGeometryR24.REGRET:case BoardGeometryR24.MODE:case BoardGeometryR24.COMMON:\n            case BoardTriplesR24.OP:\n            case BoardInteractionR24.OP:case BoardMotionTreeR24.OP:case BoardSequenceR24.LINK:case BoardSequenceR24.PATH:case BoardSequenceR24.SWITCH:case BoardEpochR24.OP:case BoardChoiceR24.OP:\n            case BoardBlendR24.OP:\n            case BoardProgramR24.TRANSPORT:case BoardProgramR24.POOL:case BoardProgramR24.RELATION:\n");
            body=revert369(body,"        LEAVES.put(BoardInnovationR24.OP,new Object[]{2,Type.PROB});\n        LEAVES.put(BoardMotionTreeR24.OP,new Object[]{2,Type.PROB});\n        LEAVES.put(BoardInteractionR24.OP,new Object[]{2,Type.PROB});\n        LEAVES.put(BoardSpectrumR24.CYCLE,new Object[]{2,Type.PROB});\n        LEAVES.put(BoardSpectrumR24.ORDER,new Object[]{2,Type.PROB});\n        LEAVES.put(BoardCohortR24.OP,new Object[]{2,Type.PROB});\n        LEAVES.put(BoardMotifR24.OP,new Object[]{2,Type.PROB});\n        LEAVES.put(BoardContrastR24.OP,new Object[]{2,Type.PROB});\n","        LEAVES.put(BoardInnovationR24.OP,new Object[]{2,Type.PROB});\n        LEAVES.put(BoardMotionTreeR24.OP,new Object[]{2,Type.PROB});\n        LEAVES.put(BoardInteractionR24.OP,new Object[]{2,Type.PROB});\n        LEAVES.put(BoardCohortR24.OP,new Object[]{2,Type.PROB});\n        LEAVES.put(BoardMotifR24.OP,new Object[]{2,Type.PROB});\n        LEAVES.put(BoardContrastR24.OP,new Object[]{2,Type.PROB});\n");
        }
        if("PolicySpecR27".equals(name)){
            body=revert369(body,"        Map<String, Object> up = new LinkedHashMap<>(); up.put(\"lr\", lr); up.put(\"forget\", forget); up.put(\"rule\",SetIntersectionPolicyR30.exact(this)?\"NO_UPDATE_FIXED_CONDITIONAL_SET_V1\":\"PER_NUMBER_BIAS_SGD_V1\"); root.put(\"updater\", up);\n        if(adaptiveFieldR24()){\n            readout.put(\"surface\",\"ALL_TEN_DELAYED_ASSIGNMENT_K3_V1\");\n            up.put(\"rule\",BoardSpectrumR24.member(ast)?\"DELAYED_PERMUTATION_POSTERIOR_1\":BoardInnovationR24.member(ast)?\"DELAYED_TWO_SIDED_GRADIENT_1\":BoardCohortR24.member(ast)?\"DELAYED_SUBSET_RIDGE_1\":BoardMotifR24.member(ast)?\"DELAYED_PROJECTION_ADVICE_1\":BoardContrastR24.member(ast)?\"DELAYED_RECTANGLE_ADVICE_1\":BoardNeuralR24.member(ast)?\"DELAYED_NEURAL_ASSIGNMENT_PATH_1\":BoardOrderR24.member(ast)?\"DELAYED_RANK_MATCHING_GRADIENT_1\":\"ENDPOINT_RIDGE_WITH_SITE_MIXTURE_V1\");\n        }\n        return root;\n    }\n","        Map<String, Object> up = new LinkedHashMap<>(); up.put(\"lr\", lr); up.put(\"forget\", forget); up.put(\"rule\",SetIntersectionPolicyR30.exact(this)?\"NO_UPDATE_FIXED_CONDITIONAL_SET_V1\":\"PER_NUMBER_BIAS_SGD_V1\"); root.put(\"updater\", up);\n        if(adaptiveFieldR24()){\n            readout.put(\"surface\",\"ALL_TEN_DELAYED_ASSIGNMENT_K3_V1\");\n            up.put(\"rule\",BoardInnovationR24.member(ast)?\"DELAYED_TWO_SIDED_GRADIENT_1\":BoardCohortR24.member(ast)?\"DELAYED_SUBSET_RIDGE_1\":BoardMotifR24.member(ast)?\"DELAYED_PROJECTION_ADVICE_1\":BoardContrastR24.member(ast)?\"DELAYED_RECTANGLE_ADVICE_1\":BoardNeuralR24.member(ast)?\"DELAYED_NEURAL_ASSIGNMENT_PATH_1\":BoardOrderR24.member(ast)?\"DELAYED_RANK_MATCHING_GRADIENT_1\":\"ENDPOINT_RIDGE_WITH_SITE_MIXTURE_V1\");\n        }\n        return root;\n    }\n");
            body=revert369(body,"            if(PermutationCreditR24.arms(ast)>0)m.put(PermutationCreditR24.KEY,PermutationCreditR24.ABI);\n            if(BoardEpochR24.member(ast))m.put(\"jointEpochs\",BoardEpochR24.ABI);\n            if(BoardMotionTreeR24.scalar(ast))m.put(\"jointMotionTree\",BoardMotionTreeR24.ABI);\n        if(BoardSpectrumR24.member(ast))m.put(\"jointPermutationPosterior\",BoardSpectrumR24.ABI);\n            if(BoardInteractionR24.member(ast))m.put(\"jointInteractionTree\",BoardInteractionR24.ABI);\n            if(BoardChoiceR24.member(ast))m.put(\"jointK3Comparison\",BoardChoiceR24.ABI);\n            if(BoardNeuralR24.member(ast))m.put(\"jointAtomNet\",BoardNeuralR24.ABI);\n            if(BoardOrderR24.member(ast))m.put(\"jointRanks\",BoardOrderR24.ABI);\n","            if(PermutationCreditR24.arms(ast)>0)m.put(PermutationCreditR24.KEY,PermutationCreditR24.ABI);\n            if(BoardEpochR24.member(ast))m.put(\"jointEpochs\",BoardEpochR24.ABI);\n            if(BoardMotionTreeR24.scalar(ast))m.put(\"jointMotionTree\",BoardMotionTreeR24.ABI);\n        if(BoardInteractionR24.member(ast))m.put(\"jointInteractionTree\",BoardInteractionR24.ABI);\n            if(BoardChoiceR24.member(ast))m.put(\"jointK3Comparison\",BoardChoiceR24.ABI);\n            if(BoardNeuralR24.member(ast))m.put(\"jointAtomNet\",BoardNeuralR24.ABI);\n            if(BoardOrderR24.member(ast))m.put(\"jointRanks\",BoardOrderR24.ABI);\n");
        }
        return body.getBytes(UTF_8);
    }
    @Test public void jointArchiveGeneration413IsPinned() throws Exception {
        Path root=R27TestSupport.root().toPath().resolve(ROOT+"strategyv2");
        String[][] reviewed={
                {"AtomWorldR27","c22e7101da8876ca7048af42987f96b531cb6122cd0d609e1779853608373cd7"},
                {"BoardEpochR24","e70d59be9267369641dd16bf5dd2d6dcf1727f8740323be815f3c4009c5ecef2"},
                {"BoardFieldR24","67a1043be108cdea441f5b200d3ef6a9a1bf7ef0ba60ae5695d0407e93f83cfb"},
                {"BoardGrowthR24","f7b323f96453a80d31eb3ab76cfe17a06ab1a90481738c3e6974f08d2146b071"},
                {"BoardPreferenceR24","38b5ca2e14cb6ae808b8c826422c3cb906f40441b02ee4294192c965d99f0cd9"},
                {"BoardProcessNoteR24","244571c163cfa9a5fdd654b091c55a2b4ffa93c1aee044dec19f433819671b69"},
                {"BoardProgramR24","7e7773a51d3d5e78c415fb7eeeb4eaf23795b9964ae680cfbc7f7c71df08e09d"},
                {"BoardSpectrumAxesR24","9d6141e8bf607137e665db5add061194ad5735c7867b4e68e5fdb3b35d228b3b"},
                {"BoardSpectrumR24","9ef98d99323f3cd53fb5aa1ab1c18827fe2da8e719c3a70ce3418df18ce6ff0f"},
                {"BoardSpectrumSpaceR24","faa3ec567c65e6837d9559adc48c14db4f50ec07f9ed37e3236e94315e16b31f"},
                {"BoardSpectrumTrialR24","fc76be1b74c918f7805cc640071b03d366dc48fe600357ac3a1fe3f6dd084a21"},
                {"BoardSpectrumWindowsR24","125c9355890eca31f33530ce3f251d46da0a2020df805ec0541561e168245afa"},
                {"CooperativeContinuationR26","569af5c822a9d5c29c1ccbc094f280c0400701eef9dd0e36a326dbf7a9907697"},
                {"EvolutionLoopR27","b0bd553fea687b3f6bf0f06c3a218c28b19209e7a3b0797f556ff18371ff9877"},
                {"FormulaDescriptionR24","fbabd5b3eec7c5c4186e1e37e43839dc93e8c2f4b6cdc9912a562220bd0184a9"},
                {"LiveShadowsR27","b14e7eeea39afcfb56aeeb34c28d42c6e6dc8ea20309a5af0cd3375e28360531"},
                {"ObserverPagesR24","3eba388718c4a8b60580661486c662c3ede91071b3af844725550880573ba331"},
                {"OperatorGoldenR27","6118cf2c80f1fd08224a3bf5335f6c33430e5d27141f94e3c367f54683a52bba"},
                {"PolicyAstR27","c6f61f6a78bd523c8dd6811668e7946a5a595502c31589ecd6bd99e1b0f754e4"},
                {"PolicySpecR27","09a701c104f506637b4e889061fb2428a433cd6c7b1b504f3a028693be952f5d"},
                {"TrainPagesR24","8b0a425187720a5958207fc4ef4ff7577b51bb3aaf6a82f715f56eb99068b413"}
        };
        for(String[] x:reviewed){
            byte[] source=ReviewedDelta35Test.from414("strategyv2/"+x[0],Files.readAllBytes(root.resolve(x[0]+".java")));
            source=before414(x[0],source);
            assertEquals(x[0],x[1],StatsR27.sha256(source));
            source[source.length/2]^=1;
            assertNotEquals(x[1],StatsR27.sha256(source));
        }
    }

    private static byte[] before414(String name,byte[] src){
        String body=new String(src,UTF_8);
        if("LiveShadowsR27".equals(name)){
            body=revert369(body,"                var windows=ForecastWindowR24.tracked(s.spec.ast)?new ForecastWindowR24.Capture():null;\n                var board=BoardProgramR24.root(s.spec)?new BoardFieldR24.Frame[1]:null;\n                double[] out = ReplayEvaluatorR27.predictNext(s.spec,cache,s.tau,pair?null:rt.warmMatrices,windows,board);\n                if(opportunity&&!pair&&OpportunityR24.LIVE.equals(OpportunityR24.role(s.status)))\n                    rt.warmMatrices.serving(s.spec);\n                if(pair)pairCost.put(s.id,measuredPairCpu(startCpu,android.os.Debug.threadCpuTimeNanos()));\n                boolean ok = Double.isFinite(out[0]);\n                if(ok&&board!=null&&BoardNeuralR24.member(s.spec.ast)&&\n","                var windows=ForecastWindowR24.tracked(s.spec.ast)?new ForecastWindowR24.Capture():null;\n                var board=BoardProgramR24.root(s.spec)?new BoardFieldR24.Frame[1]:null;\n                double[] out = ReplayEvaluatorR27.predictNext(s.spec,cache,s.tau,pair?null:rt.warmMatrices,windows,board);\n                if(pair)pairCost.put(s.id,measuredPairCpu(startCpu,android.os.Debug.threadCpuTimeNanos()));\n                boolean ok = Double.isFinite(out[0]);\n                if(ok&&board!=null&&BoardNeuralR24.member(s.spec.ast)&&\n");
        }
        if("MatrixWarmR24".equals(name)){
            body=revert369(body,"        }\n        int n=prefix.size(),done=0;\n\n        var turns=new MatrixTurnsR24(requests,actual.ordinals[actual.size()-1]+1);\n        while(done<maxRows){\n            String k=turns.next();\n            if(k==null)break;\n            Draft draft=building.get(k);\n            if(draft!=null&&draft.done==n){turns.close(0,false);continue;}\n            if(stop.getAsBoolean())break;\n            Node root=requests.get(k).node;\n            long begin=System.nanoTime();\n            boolean more=false;\n            try{\n                if(BoardProgramR24.kind(root.op)&&windowCost==null)\n                    windowCost=new BoardFieldR24.WindowCost(prefix,n);\n                long bytes=(BoardProgramR24.kind(root.op)?windowCost.bytes(root)+80L*(n+2):\n                        transport(root)?ActionSetR24.bytes(root.op,n+2)+252L*(n+2):\n                        destination(root)?RankDestinationR24.bytes(root)+160L*(n+2):\n                        (OrthogonalPathR24.legal(root)?PathMarketR24.storage(root):MatrixPolicyR24.BYTES)\n                                +80L*(n+2))+(512L<<10);\n                if(draft==null){\n                    // This is a cache, not a claim on critical-path capacity.\n                    // A large blend can exceed the remaining cache allowance\n                    // while a later single program still fits. Defer it\n                    // only for this call and keep the other turns.\n                    if(bytes>budget.heapLimitR24()/8-spent){denied++;continue;}\n                    var admit=budget.tryAcquire(\"live-matrix-fit\",MemoryBudgetR31.Kind.FEATURE_CACHE,\n                            bytes,()->Thread.currentThread().isInterrupted());\n                    if(!admit.acquired()){\n                        denied++;\n                        if(admit.reason==MemoryBudgetR31.WaitReason.DECLARED_CAPACITY)continue;\n                        break;\n                    }\n                    boolean retained=false;\n                    try{\n                        draft=new Draft(requests.get(k),prefix,frame,admit.lease,stop);\n                        building.put(k,draft);retained=true;spent+=bytes;\n                    }catch(CooperativeContinuationR26.EndSpareR24 timeout){\n                        denied++;break;\n                    }catch(MemoryBudgetR31.CapacityWait pressure){\n                        denied++;continue;\n                    }finally{if(!retained)admit.lease.close();}\n                }\n                boolean clean=false;\n                try{\n                    int end=Math.min(n,draft.done+MatrixTurnsR24.PAGE);\n                    while(draft.done<end&&done<maxRows){\n                        if((done&7)==0){\n                            CooperativeContinuationR26.poll();\n                            if(stop.getAsBoolean()){clean=true;return done;}\n                        }\n                        draft.advance(prefix);\n                        done++;staged++;\n                    }\n                    more=draft.done<n;\n                    clean=true;\n                }finally{\n                    if(!clean){building.remove(k);draft.close();spent-=bytes;}\n                }\n            }finally{turns.close(System.nanoTime()-begin,more);}\n        }\n        if(building.isEmpty()){prefix=null;spent=0;windowCost=null;releaseInput();}\n        return done;\n","        }\n        int n=prefix.size(),done=0;\n\n        for(var entry:requests.entrySet()){\n            String k=entry.getKey();\n            Draft draft=building.get(k);\n            if(draft!=null&&draft.done==n)continue;\n            if(done>=maxRows||stop.getAsBoolean())break;\n            Node root=entry.getValue().node;\n            if(BoardProgramR24.kind(root.op)&&windowCost==null)\n                windowCost=new BoardFieldR24.WindowCost(prefix,n);\n            long bytes=(BoardProgramR24.kind(root.op)?windowCost.bytes(root)+80L*(n+2):\n                    transport(root)?ActionSetR24.bytes(root.op,n+2)+252L*(n+2):\n                    destination(root)?RankDestinationR24.bytes(root)+160L*(n+2):\n                    (OrthogonalPathR24.legal(root)?PathMarketR24.storage(root):MatrixPolicyR24.BYTES)\n                            +80L*(n+2))+(512L<<10);\n            if(draft==null){\n                // This is a cache, not a claim on critical-path capacity.\n                // A large blend can exceed the remaining cache allowance\n                // while a later single program still fits. Keep insertion\n                // priority, but don't strand that row or a partial draft.\n                if(bytes>budget.heapLimitR24()/8-spent){denied++;continue;}\n                var admit=budget.tryAcquire(\"live-matrix-fit\",MemoryBudgetR31.Kind.FEATURE_CACHE,\n                        bytes,()->Thread.currentThread().isInterrupted());\n                if(!admit.acquired()){\n                    denied++;\n                    if(admit.reason==MemoryBudgetR31.WaitReason.DECLARED_CAPACITY)continue;\n                    break;\n                }\n                boolean retained=false;\n                try{\n                    draft=new Draft(entry.getValue(),prefix,frame,admit.lease,stop);\n                    building.put(k,draft);retained=true;spent+=bytes;\n                }catch(CooperativeContinuationR26.EndSpareR24 timeout){\n                    denied++;break;\n                }catch(MemoryBudgetR31.CapacityWait pressure){\n                    denied++;continue;\n                }finally{if(!retained)admit.lease.close();}\n            }\n            boolean clean=false;\n            try{\n                while(draft.done<n&&done<maxRows){\n                    if((done&7)==0){\n                        CooperativeContinuationR26.poll();\n                        if(stop.getAsBoolean()){clean=true;return done;}\n                    }\n                    draft.advance(prefix);\n                    done++;staged++;\n                }\n                clean=true;\n            }finally{\n                if(!clean){building.remove(k);draft.close();spent-=bytes;}\n            }\n        }\n        if(building.isEmpty()){prefix=null;spent=0;windowCost=null;releaseInput();}\n        return done;\n");
            body=revert369(body,"    private String key(PolicySpecR27 spec){\n        return spec.position+\"|\"+spec.ast.toString();\n    }\n    // Invoked only after the existing live consumer has asked for this key.\n    // Never fabricate a request for a formula the owner did not evaluate.\n    void serving(PolicySpecR27 spec){\n        Request r=requests.get(key(spec));\n        if(r!=null)r.cost.first=true;\n    }\n    PolicyAstR27.ScopedScoresR31 input(PolicySpecR27 p,FeatureCacheR27 cache){\n        if(p.ast.modelPositions!=0||cache!=frame||scope==null||(!(BoardProgramR24.root(p)&&BoardProgramR24.contract(p))&&!destination(p.ast)&&!transport(p.ast)&&!OrthogonalPathR24.legal(p.ast)&&(!head(p.ast.op)||!valid(p.ast)))||LearningStepsR24.measuring()\n                ||!cache.data.causal.placeholder(cache.data.size()-1))\n","    private String key(PolicySpecR27 spec){\n        return spec.position+\"|\"+spec.ast.toString();\n    }\n    PolicyAstR27.ScopedScoresR31 input(PolicySpecR27 p,FeatureCacheR27 cache){\n        if(p.ast.modelPositions!=0||cache!=frame||scope==null||(!(BoardProgramR24.root(p)&&BoardProgramR24.contract(p))&&!destination(p.ast)&&!transport(p.ast)&&!OrthogonalPathR24.legal(p.ast)&&(!head(p.ast.op)||!valid(p.ast)))||LearningStepsR24.measuring()\n                ||!cache.data.causal.placeholder(cache.data.size()-1))\n");
            body=revert369(body,"    static final class Request {\n        final Node node;\n        final int position;\n        final MatrixTurnsR24.Cost cost;\n        Request(PolicySpecR27 p){node=p.ast;position=p.position;cost=new MatrixTurnsR24.Cost(p);}\n    }\n    private static boolean isolated(Node node){\n        if(node.modelPositions!=0||\"family\".equals(node.op)||\"model_surface\".equals(node.op))return false;\n","    static final class Request {\n        final Node node;\n        final int position;\n        Request(PolicySpecR27 p){node=p.ast;position=p.position;}\n    }\n    private static boolean isolated(Node node){\n        if(node.modelPositions!=0||\"family\".equals(node.op)||\"model_surface\".equals(node.op))return false;\n");
        }
        if("ReplayEvaluatorR27".equals(name)){
            body=revert369(body,"                    if(!pitReplaySampleR30(spec,data,t,guardK3,p,pos))continue;\n                }\n                double k3mass=p[order[0]]+p[order[1]]+p[order[2]];\n                if(singleVote&&t<from)selector.scorePrefix(data.ordinals[t],k3mass);\n                else selected=BoardMatchedR24.root(spec.ast)?\n                        BoardMatchedR24.choose(selector,data.ordinals[t],p,k3mass,field.parentScore[t]):\n                        selector.step(data.ordinals[t],k3mass,p);\n            }\n","                    if(!pitReplaySampleR30(spec,data,t,guardK3,p,pos))continue;\n                }\n                double k3mass=p[order[0]]+p[order[1]]+p[order[2]];\n                selected=BoardMatchedR24.root(spec.ast)?\n                        BoardMatchedR24.choose(selector,data.ordinals[t],p,k3mass,field.parentScore[t]):\n                        selector.step(data.ordinals[t],k3mass,p);\n            }\n");
            body=revert369(body,"        double[] z = new double[10], p = new double[10]; int[] order = new int[10],sortedK3=new int[3],guardK3=new int[3];\n        SelectorStateR31 selector=new SelectorStateR31(spec);\n        if(selector.origin!=null)selector.joint=new BoardTimingR24(spec.program.joint,data,labels,field);\n        // Only the last live row is observable here. Scores before it\n        // still run the complete model, causal clock, probability and PIT\n        // checks. Their unused quantile votes have no feedback edge.\n        final boolean singleVote=field!=null&&from==to-1&&to==data.size()&&data.causal.placeholder(from)\n                &&spec.rule==PolicySpecR27.Rule.SCORE_QUANTILE&&spec.program==null&&!BoardMatchedR24.root(spec.ast)\n                &&trainingEnd<0&&!capture&&!average&&third==null;\n        for (int t = 0; t < to; t++) {\n            if((t&31)==0)CooperativeContinuationR26.poll();\n            selector.beginRow(data,t);\n","        double[] z = new double[10], p = new double[10]; int[] order = new int[10],sortedK3=new int[3],guardK3=new int[3];\n        SelectorStateR31 selector=new SelectorStateR31(spec);\n        if(selector.origin!=null)selector.joint=new BoardTimingR24(spec.program.joint,data,labels,field);\n        for (int t = 0; t < to; t++) {\n            if((t&31)==0)CooperativeContinuationR26.poll();\n            selector.beginRow(data,t);\n");
            body=revert369(body,"                            &&(!spec.program.needsDraws()||frame.available(ordinal))&&spec.program.choose(frame.x,original);\n                    break;\n                case SCORE_QUANTILE:\n                    mass=rankMass(mass);\n                    act=calendar.decide(ordinal,mass,ring,head,filled,spec.rate);\n                    break;\n                case QUANTILE:int below=0;for(int i=0;i<filled;i++)if(ring[i]<mass)below++;act=filled>=50&&below>=(1-spec.rate)*filled;break;\n                default:act=mass-StatsR27.BASE>=spec.threshold;break;\n            }\n            if(RuleProgramR24.ring(spec))append(mass);\n            return act;\n        }\n        Map<String,Object> snapshot(){\n","                            &&(!spec.program.needsDraws()||frame.available(ordinal))&&spec.program.choose(frame.x,original);\n                    break;\n                case SCORE_QUANTILE:\n                    if(!Double.isFinite(mass)||mass<0||mass>1+1e-12)throw new IllegalArgumentException(\"R24_SCORE_DOMAIN\");\n                    mass=Math.min(1,mass);\n                    act=calendar.decide(ordinal,mass,ring,head,filled,spec.rate);\n                    break;\n                case QUANTILE:int below=0;for(int i=0;i<filled;i++)if(ring[i]<mass)below++;act=filled>=50&&below>=(1-spec.rate)*filled;break;\n                default:act=mass-StatsR27.BASE>=spec.threshold;break;\n            }\n            if(RuleProgramR24.ring(spec)){ring[head]=mass;head=(head+1)%QUANTILE_WINDOW;filled=Math.min(QUANTILE_WINDOW,filled+1);}\n            return act;\n        }\n        Map<String,Object> snapshot(){\n");
            body=revert369(body,"            if(calendar!=null)calendar.beforeResume(head,filled,d,cursor);\n        }\n        boolean step(long ordinal,double mass){return step(ordinal,mass,null);}\n        private static double rankMass(double mass){\n            if(!Double.isFinite(mass)||mass<0||mass>1+1e-12)throw new IllegalArgumentException(\"R24_SCORE_DOMAIN\");\n            return Math.min(1,mass);\n        }\n        private void append(double mass){\n            ring[head]=mass;head=(head+1)%QUANTILE_WINDOW;filled=Math.min(QUANTILE_WINDOW,filled+1);\n        }\n        void scorePrefix(long ordinal,double mass){\n            if(spec.rule!=PolicySpecR27.Rule.SCORE_QUANTILE||BoardMatchedR24.root(spec.ast)||spec.program!=null)\n                throw new IllegalArgumentException(\"R24_DEPENDENT_SCORE_PREFIX\");\n            mass=rankMass(mass);\n            calendar.stampOnly(ordinal,mass,head,filled);\n            append(mass);\n        }\n        boolean step(long ordinal,double mass,double[] probabilities){\n            boolean act;\n            switch(spec.rule){\n","            if(calendar!=null)calendar.beforeResume(head,filled,d,cursor);\n        }\n        boolean step(long ordinal,double mass){return step(ordinal,mass,null);}\n        boolean step(long ordinal,double mass,double[] probabilities){\n            boolean act;\n            switch(spec.rule){\n");
        }
        if("ScoreCalendarR24".equals(name)){
            body=revert369(body,"        at[head]=issue;\n        return accept;\n    }\n    private void validScore(long issue,double mass,int head,int count){\n        if(issue<0||!Double.isFinite(mass)||mass<0||mass>1.0+1e-12||\n                (count>0&&issue<=at[(head+at.length-1)%at.length]))\n            throw new IllegalArgumentException(\"R24_SCORE_CLOCK\");\n    }\n    // When the caller needs only a later decision, the vote on this\n    // particular date is unobserved. Stamp it under the exact same clock.\n    void stampOnly(long issue,double mass,int head,int count){\n        validScore(issue,mass,head,count);\n        at[head]=issue;\n    }\n    boolean preview(long issue,double mass,double[] ring,int head,int count,double rate){\n        validScore(issue,mass,head,count);\n        int eligible=0,below=0;\n        for(int n=1;n<=count;n++){\n            int i=(head+at.length-n)%at.length;\n","        at[head]=issue;\n        return accept;\n    }\n    boolean preview(long issue,double mass,double[] ring,int head,int count,double rate){\n        if(issue<0||!Double.isFinite(mass)||mass<0||mass>1.0+1e-12||\n                (count>0&&issue<=at[(head+at.length-1)%at.length]))\n            throw new IllegalArgumentException(\"R24_SCORE_CLOCK\");\n        int eligible=0,below=0;\n        for(int n=1;n<=count;n++){\n            int i=(head+at.length-n)%at.length;\n");
        }
        if("SourceWitnessR24".equals(name)){
            body=revert369(body,"        for(int i=0;i<=EVENTS.length;i++){\n            if(guard.present(read,i))continue;\n            final int which=i;\n            boolean critical=which!=0&&FEEDBACK.equals(source);\n            DatabaseCoordinator.WriteContext work=unit(true);\n            if(critical)work=work.withWorkload(2,2048L,3,1,true);\n            writer.write(work,db->{\n                if(!db.inTransaction())throw new IllegalStateException(\"R24_WITNESS_OWNER\");\n                if(!guard.present(db,which)){\n                    if(critical)SchemaDomainCoordinatorR926.migrateFeedbackWitnessR24(db,which);\n                    else db.execSQL(guard.sql(which));\n                }\n                if(!guard.present(db,which))throw new IllegalStateException(\"R24_WITNESS_DDL\");\n            });\n        }\n","        for(int i=0;i<=EVENTS.length;i++){\n            if(guard.present(read,i))continue;\n            final int which=i;\n            writer.write(unit(true),db->{\n                if(!db.inTransaction())throw new IllegalStateException(\"R24_WITNESS_OWNER\");\n                if(!guard.present(db,which))db.execSQL(guard.sql(which));\n                if(!guard.present(db,which))throw new IllegalStateException(\"R24_WITNESS_DDL\");\n            });\n        }\n");
            body=revert369(body,"    private void verified(SQLiteDatabase db){\n        for(int i=0;i<=EVENTS.length;i++)\n            if(!present(db,i))throw new IllegalStateException(\"R24_WITNESS_MISSING\");\n        verifyEpoch(db);\n    }\n    private static void verifyEpoch(SQLiteDatabase db){\n        try(Cursor c=db.rawQuery(\"SELECT 1 FROM main.sqlite_master WHERE tbl_name=? COLLATE NOCASE \"+\n                \"AND (type='trigger' OR type='index' AND sql IS NOT NULL) LIMIT 1\",new String[]{TABLE})){\n            if(c.moveToFirst())throw new IllegalStateException(\"R24_WITNESS_ATTACHMENT\");\n        }\n    }\n    /** Also used by startup. 411-413 committed these statements in order,\n     * one per writer grant, before assigning the first per-source token.\n     * Never infer the SQL or the set of removable names from a name pattern. */\n    public static Set<String> feedbackPrefix(SQLiteDatabase db){\n        SourceWitnessR24 guard=new SourceWitnessR24(FEEDBACK);\n        Set<String> exact=new LinkedHashSet<>();\n        if(!guard.present(db,0))return exact;\n        verifyEpoch(db);\n        for(int i=1;i<=EVENTS.length;i++){\n            if(!guard.present(db,i))continue;\n            if(i!=exact.size()+1)throw new IllegalStateException(\"R24_WITNESS_GAP\");\n            exact.add(guard.name(i));\n        }\n        return exact;\n    }\n    public static String feedbackDdl(int index){\n        if(index<1||index>EVENTS.length)throw new IllegalArgumentException(\"R24_WITNESS_INDEX\");\n        return new SourceWitnessR24(FEEDBACK).sql(index);\n    }\n    private static DatabaseCoordinator.WriteContext unit(boolean ddl){\n        return DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.MIGRATION,OP)\n","    private void verified(SQLiteDatabase db){\n        for(int i=0;i<=EVENTS.length;i++)\n            if(!present(db,i))throw new IllegalStateException(\"R24_WITNESS_MISSING\");\n        try(Cursor c=db.rawQuery(\"SELECT 1 FROM main.sqlite_master WHERE tbl_name=? COLLATE NOCASE \"+\n                \"AND (type='trigger' OR type='index' AND sql IS NOT NULL) LIMIT 1\",new String[]{TABLE})){\n            if(c.moveToFirst())throw new IllegalStateException(\"R24_WITNESS_ATTACHMENT\");\n        }\n    }\n    private static DatabaseCoordinator.WriteContext unit(boolean ddl){\n        return DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.MIGRATION,OP)\n");
            body=revert369(body," * invalidates this attempt inside that very transaction, on any connection.\n * Neither a row count nor a prior digest is accepted as proof.\n */\npublic final class SourceWitnessR24 {\n    private static final String FEEDBACK=\"r26_feedback\";\n    static final String OP=\"R34_RETENTION_SOURCE_WITNESS\";\n    static final String TABLE=\"r24_retention_read_epoch\";\n    private static final String CREATE=\"CREATE TABLE \"+TABLE+\n"," * invalidates this attempt inside that very transaction, on any connection.\n * Neither a row count nor a prior digest is accepted as proof.\n */\nfinal class SourceWitnessR24 {\n    static final String OP=\"R34_RETENTION_SOURCE_WITNESS\";\n    static final String TABLE=\"r24_retention_read_epoch\";\n    private static final String CREATE=\"CREATE TABLE \"+TABLE+\n");
            body=revert369(body,"import android.database.sqlite.SQLiteDatabase;\nimport android.os.SystemClock;\nimport com.ethk3.novaonepro.DatabaseCoordinator;\nimport com.ethk3.novaonepro.SchemaDomainCoordinatorR926;\nimport java.util.LinkedHashSet;\nimport java.util.Set;\nimport java.util.UUID;\n\n/**\n","import android.database.sqlite.SQLiteDatabase;\nimport android.os.SystemClock;\nimport com.ethk3.novaonepro.DatabaseCoordinator;\nimport java.util.UUID;\n\n/**\n");
        }
        return body.getBytes(UTF_8);
    }
    @Test public void jointArchiveGeneration414IsPinned() throws Exception {
        Path root=R27TestSupport.root().toPath().resolve(ROOT+"strategyv2");
        String[][] reviewed={
                {"LiveShadowsR27","b5c03061a5f223239d2ac0d08109c66d89dd64eb730eb08b9873e184872c9851"},
                {"MatrixTurnsR24","a98f5dd8c037f00126b69aa1d0e0092bc4595773269b802206fcdd3ecbbec061"},
                {"MatrixWarmR24","fe3654f4c059d5c969a92e63354ff4246ea32502651cf6a605b51a8a163be176"},
                {"ObservationTrailR24","41f4ffbb046a0b635bfc3898825d37907d48c18377528538cc8f1b477d707b88"},
                {"ReplayEvaluatorR27","0ba95d03736e25ad8afccddb70712b000cd7a5e384c47eaa11d13bffcf6e0698"},
                {"ScoreCalendarR24","76d8aa52274fc1ed6547b61ec70a19116e608c586de2b64be350a997547a28af"},
                {"SourceWitnessR24","2ded9d6c18ec781e94db5d1cd1192ee0038be7d5ef134cf0f9cb5f921bf17e91"}
        };
        for(String[] x:reviewed){
            byte[] source=ReviewedDelta35Test.from414("strategyv2/"+x[0],Files.readAllBytes(root.resolve(x[0]+".java")));
            assertEquals(x[0],x[1],StatsR27.sha256(source));
            source[source.length/2]^=1;
            assertNotEquals(x[1],StatsR27.sha256(source));
        }
    }

    @Test public void selectorPairAndOutOfSampleGatesRemainPinned() throws Exception {
        Path root=R27TestSupport.root().toPath().resolve(ROOT+"strategyv2");
        String[][] reviewed={
                {"BoardProgramR24","75ebc626be1c28e4681f1a04aee280be0091545d0b4b228a3461bdfd706f84f7"},
                {"BoardFieldR24","dfbe9187ef2db327feeaa77232059c5eb006aa140d4b3778c7125208897c7c17"},
                {"BoardReceiptR24","616246f43b589169deafc3204af69f18c698cb6edfc5453d36d51f00637c35fa"},
                {"BoardRowsR24","a2afe8ebafccdca4ae6b1263896554078c3003ba939cd6792e2d8540b1125e50"},
                {"BoardTimingR24","678bd67a1d12c5d8a34a1048c3643367f6d8c73e0055e39f865ac7833a7742cc"},
                {"BoardActionStudyR24","428303b8ea868871e440af75d9f3a071775251de888286aa8cf9fb81a891ad35"},
                {"BoardActionNoteR24","3031e7fcb5ae1f690683f2eb70f2c2d012b5ff6ee580c6be32677e475c01895a"},
                {"BoardPairR24","3905c43ca7da61ceb67629f35597689c63cfe600858af5918ef6bea33b893355"},
                {"PairedReplayRunnerR30R1","e76923116e6c2036217aa651598c707b3227334e120f284bb51e2ecb55e50a90"},
                {"EvalContextR27","486a745ff5a49610e3f93e2865c97979dddf58aa874dd80d9f00c5cc303a55e5"},
                {"ReplayEvaluatorR27","bf90bea02c394c91c64b735512f683e526a1f9dde2bf0251f4f3f993b95e2f94"},
                {"RuleProgramR24","c63798f569b743523a163b1e70017d5dd52a386964627894439526890165bb37"},
                {"ResearchAdviceR30R1","55a13985ad61abb0aecf2f0f4d8ba324003dcbfe9999fefd9d44fa80cc217bb2"},
                {"SwitchGraphR24","c3ec141a35b1802e814392b9fc7ce38ed68ff6e067a00c567a64dcccebad8a1d"},
                {"OrderClockR24","30aa4543a70713602465144b9c0d76dd4ff1b711c98a0f3848b359f782dba549"},
                {"RankedResultR24","4182b9fea1af6690c10f541ca04ecdb7ce4a196a0115e2c0c626e9b32731a1ac"}
        };
        for(String[] x:reviewed){
            byte[] source=ReviewedDelta35Test.from414("strategyv2/"+x[0],Files.readAllBytes(root.resolve(x[0]+".java")));
            source=before414(x[0],source);
            source=before413(x[0],source);
            source=before412(x[0],source);
            source=before411(x[0],source);
            source=before410(x[0],source);
            source=before409(x[0],source);
            source=before408(x[0],source);
            source=before407(x[0],source);
            source=before406(x[0],source);
            source=before405(x[0],source);
            source=before404(x[0],source);
            source=before403(x[0],source);
            source=before402(x[0],source);
            source=before401(x[0],source);
            source=before400(x[0],source);
            source=before399(x[0],source);
            source=before398(x[0],source);
            source=before397(x[0],source);
            source=before396(x[0],source);
            source=before395(x[0],source);
            source=before394(x[0],source);
            source=before393(x[0],source);
            source=before392(x[0],source);
            source=before391(x[0],source);
            source=before390(x[0],source);
            source=before389(x[0],source);
            source=before388(x[0],source);
            source=before387(x[0],source);
            source=before386(x[0],source);
            source=before385(x[0],source);
            source=before384(x[0],source);
            source=before383(x[0],source);
            source=before382(x[0],source);
            source=before381(x[0],source);
            source=before380(x[0],source);
            source=before379(x[0],source);
            source=before378(x[0],source);
            source=before377(x[0],source);
            source=before376(x[0],source);
            source=before375(x[0],source);
            source=before374(x[0],source);
            source=before373(x[0],source);
            source=before372(x[0],source);
            assertEquals(x[0],x[1],StatsR27.sha256(source));
            source[source.length/2]^=1;
            assertNotEquals(x[1],StatsR27.sha256(source));
        }
    }

    @Test public void jointFeedbackAndFieldSelectorRemainPinned() throws Exception {
        Path root=R27TestSupport.root().toPath().resolve(ROOT+"strategyv2");
        String[][] reviewed={
                {"BoardProgramR24","13d1f2fce28d3654a7b419c31fb262de53f3f096862948cef03f530debe9c347"},
                {"BoardFieldR24","a984d45d050032df029474d875fbdfa0ebf4a5c82c0348c3a615bd452fc24434"},
                {"BoardBlendR24","677a17e331d8b324acdf696a0f1ec5b68b36a79838c3f49c8c3934f386739539"},
                {"BoardPreferenceR24","f6ba4c11f0eaaefb96b446a3d386fa8f41d05d48fc92b9541ece36e55733f83c"},
                {"BoardOriginalR24","eb813986fabe3291f8c7f315c765a83c2a564dac56e3a287b975a8facd7476d0"},
                {"BoardAdaptiveR24","d55c88cc9cd6f1985069f770f064117c071ef3ef6f40532a604ba4e0a8f7ff55"},
                {"BoardFeedbackR24","c688a10ce0a6a9a7a6fee046f2db906b4866982f7a678aedcfa911502dde9277"},
                {"BoardFeedReaderR24","fd522e7df47a54d9eaf698aca0c6ea9c5beb960c570845753a06c5d599ff3c8f"},
                {"BoardReceiptR24","5f297697267e13668cb80622024904efef318be85f15d23085a96e31fd8201b6"},
                {"BoardGrowthR24","6d3e13c817fe52f2be8351b51e605724b7177716a43ab8fae951fecda3af7e03"},
                {"ResearchIntakeR24","90726b68f1ebd914192d466a4f426a1c8f1754c2e47ea884fc043448b60fd841"},
                {"PolicySpecR27","32327483bef7e5127560b495ad42dd768dcd6e0bc7683931f7abc7c8d71d82ff"},
                {"PolicyAstR27","40f98f1b7c3273d2f0c1159636a7606181b6403a24c54e597a40393e913e63cc"}
        };
        for(String[] x:reviewed){
            byte[] source=ReviewedDelta35Test.from414("strategyv2/"+x[0],Files.readAllBytes(root.resolve(x[0]+".java")));
            source=before414(x[0],source);
            source=before413(x[0],source);
            source=before412(x[0],source);
            source=before411(x[0],source);
            source=before410(x[0],source);
            source=before409(x[0],source);
            source=before408(x[0],source);
            source=before407(x[0],source);
            source=before406(x[0],source);
            source=before405(x[0],source);
            source=before404(x[0],source);
            source=before403(x[0],source);
            source=before402(x[0],source);
            source=before401(x[0],source);
            source=before400(x[0],source);
            source=before399(x[0],source);
            source=before398(x[0],source);
            source=before397(x[0],source);
            source=before396(x[0],source);
            source=before395(x[0],source);
            source=before394(x[0],source);
            source=before393(x[0],source);
            source=before392(x[0],source);
            source=before391(x[0],source);
            source=before390(x[0],source);
            source=before389(x[0],source);
            source=before388(x[0],source);
            source=before387(x[0],source);
            source=before386(x[0],source);
            source=before385(x[0],source);
            source=before384(x[0],source);
            source=before383(x[0],source);
            source=before382(x[0],source);
            source=before381(x[0],source);
            source=before380(x[0],source);
            source=before379(x[0],source);
            source=before378(x[0],source);
            source=before377(x[0],source);
            source=before376(x[0],source);
            source=before375(x[0],source);
            source=before374(x[0],source);
            source=before373(x[0],source);
            source=before372(x[0],source);
            source=before371(x[0],source);
            assertEquals(x[0],x[1],StatsR27.sha256(source));
            source[source.length/2]^=1;
            assertNotEquals(x[1],StatsR27.sha256(source));
        }
    }

    @Test public void tenPositionPredictionAndPairedControlsRemainPinned() throws Exception {
        Path root=R27TestSupport.root().toPath().resolve(ROOT+"strategyv2");
        String[][] reviewed={
                {"BoardProgramR24","7d14c71067dae52a69737d7e1478079d294fb5f90d0f1c7678f3cb807e3394a1"},
                {"BoardFieldR24","d4b63442458e221497cdcbd2d9aa2b0cb1cc0c11b5d42eac9862606226d1ceaa"},
                {"BoardBlendR24","2b282f89746ab2591c124f6596692cb0cadbc041c36f32f78d110a407398afcc"},
                {"BoardContestR24","fb93e300503672d6141bf098a1abfb7e12c034941b9c4f40cf1483d8edd07c92"},
                {"BoardCalendarR24","eaa7289372ed6ea866c731b205818cd461b5d2ad3e25b5a0e7038ea92d79b4a5"},
                {"BoardPreferenceR24","5975b8fa636757e17cc3a1ef8c4e7f47d96630ef8ba06042bf39a5b01fc1dc54"},
                {"BoardSequenceR24","66d6fda908fbeee227b8a50d86696cfc0b2439158e2eb8478f42173d02487d8f"},
                {"PreferenceDiscoveryR24","3eae84f172e9454ed44a564edb19b6e3493b50ddfa6441f627ca918974a65bf5"}
        };
        for(String[] x:reviewed){
            byte[] source=ReviewedDelta35Test.from414("strategyv2/"+x[0],Files.readAllBytes(root.resolve(x[0]+".java")));
            source=before414(x[0],source);
            source=before413(x[0],source);
            source=before412(x[0],source);
            source=before411(x[0],source);
            source=before410(x[0],source);
            source=before409(x[0],source);
            source=before408(x[0],source);
            source=before407(x[0],source);
            source=before406(x[0],source);
            source=before405(x[0],source);
            source=before404(x[0],source);
            source=before403(x[0],source);
            source=before402(x[0],source);
            source=before401(x[0],source);
            source=before400(x[0],source);
            source=before399(x[0],source);
            source=before398(x[0],source);
            source=before397(x[0],source);
            source=before396(x[0],source);
            source=before395(x[0],source);
            source=before394(x[0],source);
            source=before393(x[0],source);
            source=before392(x[0],source);
            source=before391(x[0],source);
            source=before390(x[0],source);
            source=before389(x[0],source);
            source=before388(x[0],source);
            source=before387(x[0],source);
            source=before386(x[0],source);
            source=before385(x[0],source);
            source=before384(x[0],source);
            source=before383(x[0],source);
            source=before382(x[0],source);
            source=before381(x[0],source);
            source=before380(x[0],source);
            source=before379(x[0],source);
            source=before378(x[0],source);
            source=before377(x[0],source);
            source=before376(x[0],source);
            source=before375(x[0],source);
            source=before374(x[0],source);
            source=before373(x[0],source);
            source=before372(x[0],source);
            source=before371(x[0],source);
            source=before370(x[0],source);
            assertEquals(x[0],x[1],StatsR27.sha256(source));
            source[source.length/2]^=1;
            assertNotEquals(x[1],StatsR27.sha256(source));
        }
    }

    @Test public void fullBoardOriginalAndArchivedSelectionRemainPinned() throws Exception {
        Path root=R27TestSupport.root().toPath().resolve(ROOT+"strategyv2");
        String[][] deps={
                {"BoardOriginalR24","dc1d0203830b0a5764b69f86e5dffe05735febdd463df93a85906c450e539aa8"},
                {"BoardProgramR24","d8df075edfce4fc90ccb16fcb3dc78c7ed9495505256ceeecf3f6f187c6694d9"},
                {"BoardFieldR24","0d7e96e58dfef7391d716c6768e064e8374febed56bb2412c038e7c6097808bd"},
                {"BoardAlignmentR24","42bee83984ea73ada254f390e67f44879390df914cced2e1ba65831a2918c553"},
                {"RegisteredOriginR24","5eff5c73d0e0a49bd2c80e8126d8220da8b45d9fdd6839af297603e673976ccf"}
        };
        for(String[] x:deps){
            byte[] source=ReviewedDelta35Test.from414("strategyv2/"+x[0],Files.readAllBytes(root.resolve(x[0]+".java")));
            source=before414(x[0],source);
            source=before413(x[0],source);
            source=before412(x[0],source);
            source=before411(x[0],source);
            source=before410(x[0],source);
            source=before409(x[0],source);
            source=before408(x[0],source);
            source=before407(x[0],source);
            source=before406(x[0],source);
            source=before405(x[0],source);
            source=before404(x[0],source);
            source=before403(x[0],source);
            source=before402(x[0],source);
            source=before401(x[0],source);
            source=before400(x[0],source);
            source=before399(x[0],source);
            source=before398(x[0],source);
            source=before397(x[0],source);
            source=before396(x[0],source);
            source=before395(x[0],source);
            source=before394(x[0],source);
            source=before393(x[0],source);
            source=before392(x[0],source);
            source=before391(x[0],source);
            source=before390(x[0],source);
            source=before389(x[0],source);
            source=before388(x[0],source);
            source=before387(x[0],source);
            source=before386(x[0],source);
            source=before385(x[0],source);
            source=before384(x[0],source);
            source=before383(x[0],source);
            source=before382(x[0],source);
            source=before381(x[0],source);
            source=before380(x[0],source);
            source=before379(x[0],source);
            source=before378(x[0],source);
            source=before377(x[0],source);
            source=before376(x[0],source);
            source=before375(x[0],source);
            source=before374(x[0],source);
            source=before373(x[0],source);
            source=before372(x[0],source);
            source=before371(x[0],source);
            source=before370(x[0],source);
            source=before369(x[0],source);
            assertEquals(x[0],x[1],StatsR27.sha256(source));
            source[source.length/2]^=1;
            assertNotEquals(x[1],StatsR27.sha256(source));
        }
    }

    @Test public void neitherOutsideBytesNorChangedProofDependenciesAreExempt() throws Exception {
        Map<String,Object> data=read();
        Path root=R27TestSupport.root().toPath();
        Map<String,String> deps=(Map<String,String>)data.get("dependencies");
        assertEquals(14,deps.size());
        for(Map.Entry<String,String> x:deps.entrySet()){
            byte[] bytes=Files.readAllBytes(root.resolve(x.getKey()));
            if(x.getKey().equals(ROOT+"CertifiedPredictionR974.java")){
                byte[] changed=bytes.clone();changed[changed.length/2]^=1;
                assertThrows(AssertionError.class,()->ReviewedDelta35Test.from414("CertifiedPredictionR974",changed));
                bytes=ReviewedDelta35Test.from414("CertifiedPredictionR974",bytes);
            }
            if(x.getKey().equals(ROOT+"strategyv2/MainlineFreezeProofR31.java")){
                // Both boundaries must reject mutation. Keep the 368 / 377
                // board receipt and the original H15 hashes unchanged.
                byte[] raw=bytes.clone();raw[raw.length/2]^=1;
                assertThrows(AssertionError.class,()->ReviewedDelta35Test.from414("strategyv2/MainlineFreezeProofR31",raw));
                bytes=ReviewedDelta35Test.from414("strategyv2/MainlineFreezeProofR31",bytes);
                byte[] changed=bytes.clone();changed[changed.length/2]^=1;
                assertThrows(AssertionError.class,()->boardReceipt368(changed));
                bytes=boardReceipt368(bytes);
            }
            if(x.getKey().equals(ROOT+"V51OwnerReceiptR24.java")){
                byte[] changed=bytes.clone();changed[changed.length/2]^=1;
                assertThrows(AssertionError.class,()->ownerReceipt320(changed));
                bytes=ownerReceipt320(bytes);
            }
            assertEquals(x.getKey(),x.getValue(),StatsR27.sha256(bytes));
            bytes[bytes.length/2]^=1;
            assertNotEquals(x.getValue(),StatsR27.sha256(bytes));
        }
        Map<String,Object> owners=(Map<String,Object>)data.get("owners");
        assertEquals(5,owners.size());
        int total=0;
        for(String id:owners.keySet()){
            byte[] bytes=Files.readAllBytes(root.resolve(ROOT+id+".java"));
            assertFalse(Arrays.equals(bytes,restore(id,bytes)));
            Map<String,Object> entry=(Map<String,Object>)owners.get(id);
            for(Map<String,Object> change:(List<Map<String,Object>>)entry.get("hunks")){
                int at=((Number)change.get("start")).intValue()+((Number)change.get("length")).intValue()/2;
                bytes[at]^=1;
                assertThrows(AssertionError.class,()->restore(id,bytes));
                bytes[at]^=1;
                total++;
            }
            assertThrows(AssertionError.class,()->restore(id,Arrays.copyOf(bytes,bytes.length+1)));
        }
        assertEquals(52,total);
    }
}
