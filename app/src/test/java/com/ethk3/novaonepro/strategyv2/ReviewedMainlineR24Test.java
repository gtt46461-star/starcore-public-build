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
            byte[] source=Files.readAllBytes(root.resolve(x[0]+".java"));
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
            byte[] source=Files.readAllBytes(root.resolve(x[0]+".java"));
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
            byte[] source=Files.readAllBytes(root.resolve(x[0]+".java"));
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
            if(x.getKey().equals(ROOT+"strategyv2/MainlineFreezeProofR31.java")){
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
