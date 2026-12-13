package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.TypedFrontierR24.*;

/** Completes the scan on the original gate, not the proposal stage.
 * A competing factory, a metadata-only change and a stale donor are never
 * sufficient to attribute a birth to the typed rule. */
final class TypedDeliveryR24 {
    private final String ticket,scope,prior,draft;
    private final long serial;
    private final String originalCommit,originalAbi;
    private final int generation;
    private final List<Edge> edges=new ArrayList<>();

    static void verifyStaged(SQLiteDatabase db,String ticket,int n){
        try(Cursor c=db.rawQuery("SELECT e.rule,e.generation,e.child,e.body_hash,e.mask_turn,p.payload_hash,"
                +"p.payload_json,s.target FROM "+CHILD+" e JOIN "+SCAN+" s ON s.ticket=e.ticket AND s.scope=e.scope"
                +" AND s.generation=e.generation JOIN r344_typed_raw_child r ON r.source_commit=s.source_commit"
                +" AND r.abi=s.abi AND r.dataset_hash=s.target AND r.revision=s.revision AND r.generation=e.generation"
                +" AND r.rule_id=e.rule AND r.child_hash=e.child AND r.structure_hash=e.structure"
                +" JOIN r30r1_proposal p ON p.proposal_id=e.proposal AND p.kind='TYPED_GENERATION_RULE'"
                +" WHERE e.ticket=? AND e.state='WAIT_GATE' AND p.state='READY' LIMIT 3",new String[]{ticket})){
            int found=0;
            while(c.moveToNext()){
                String body=c.getString(6);
                check(c.getString(5).equals(StatsR27.sha256(body)),"PAYLOAD_HASH");
                Map<?,?> v=(Map<?,?>)JsonR27.parse(body);
                check(c.getString(0).equals(v.get("typedRule"))&&c.getString(2).equals(v.get("candidateHash"))
                        &&c.getString(3).equals(StatsR27.sha256((String)v.get("candidate")))
                        &&Long.valueOf(c.getLong(4)).equals(v.get("typedRuleTurnR17"))
                        &&c.getString(7).equals(v.get("ruleTransferDataset")),"PAYLOAD_BODY");
                found++;
            }
            check(found==n&&n>=1&&n<=2,"STAGED_LINKS");
        }
    }
    private static final class Edge {
        final String child,rule,proposal,donor;
        final long turn,revision;
        final EvolutionLoopR27.Pending pending;
        Edge(Cursor c,List<EvolutionLoopR27.Pending> list,int generation){
            child=c.getString(0);rule=c.getString(1);proposal=c.getString(2);turn=c.getLong(3);
            donor=c.getString(4);revision=c.getLong(5);
            EvolutionLoopR27.Pending match=null;
            for(EvolutionLoopR27.Pending p:list)if(proposal.equals(p.researchProposal)){
                check(match==null,"SECOND_PROPOSAL");match=p;
            }
            check(match!=null&&match.spec!=null&&match.spec.meta!=null,"PENDING_ABSENT");
            PolicySpecR27 s=match.spec;
            check(child.equals(s.policyHash())&&c.getString(6).equals(StatsR27.sha256(s.fullJson()))
                    &&c.getString(7).equals(FormulaIdentityR341.structure(s))
                    &&Arrays.asList(c.getString(8),c.getString(9)).equals(s.meta.parents)
                    &&generation==s.meta.generation&&c.getLong(10)==s.meta.seed
                    &&"TYPED_GENERATION_RULE".equals(s.meta.operator),"PENDING_BODY");
            pending=match;
        }
    }
    TypedDeliveryR24(SQLiteDatabase db,String ticket,String target,int generation,List<EvolutionLoopR27.Pending> list){
        this.ticket=ticket;this.generation=generation;
        String abi=FrozenConfirmationR30.currentSemantics();
        try(Cursor c=db.rawQuery("SELECT scope,serial,checkpoint,draft,revision,first,last,source_commit,abi FROM "+SCAN
                +" WHERE ticket=? AND ticket<>'' AND target=? AND generation=?",
                new String[]{ticket,target,""+generation})){
            check(c.moveToFirst(),"GATE_TICKET");
            scope=c.getString(0);serial=c.getLong(1);prior=c.getString(2);draft=c.getString(3);
            originalCommit=c.getString(7);originalAbi=c.getString(8);
            check(scope.equals(sourceScope(originalCommit,originalAbi,target,c.getLong(4),c.getLong(5),c.getLong(6))),"GATE_SCOPE");
            new Position().restore(scope,draft);
        }
        try(Cursor c=db.rawQuery("SELECT child,rule,proposal,mask_turn,donor,source_revision,body_hash,"
                +"structure,parent_a,parent_b,mask FROM "+CHILD
                +" WHERE scope=? AND ticket=? AND generation=? AND state='WAIT_GATE' ORDER BY child LIMIT 3",
                new String[]{scope,ticket,""+generation})){
            while(c.moveToNext())edges.add(new Edge(c,list,generation));
        }
        check(!edges.isEmpty()&&edges.size()<=2,"GATE_EDGES");
        verifyStaged(db,ticket,edges.size());
        boolean current=COMMIT.equals(originalCommit)&&abi.equals(originalAbi);
        Edge first=edges.get(0);boolean admitted;
        try{admitted=ResearchInputPinR30R1.admittedRevisionR341(db,first.donor)==first.revision;}
        catch(ResearchStoreR30R1.StaleResearch invalid){admitted=false;}
        for(Edge e:edges){
            check(e.rule.equals(first.rule)&&e.turn==first.turn&&e.donor.equals(first.donor)&&e.revision==first.revision,"ORIGIN");
            if(!admitted||!current){
                e.pending.state="RESEARCH_STALE";
                e.pending.reason=current?"TYPED_SOURCE_PIN_CHANGED":"TYPED_VERSION_RETIRED";
            }
        }
    }

    void invalidateTarget(ResearchWriteQueueR27.Batch b,long at){
        for(Edge e:edges){
            e.pending.state="RESEARCH_STALE";e.pending.reason="TARGET_PIN_INVALIDATED";
            b.add("UPDATE r30r1_proposal SET state=?,reason=? WHERE proposal_id=? AND state='READY'",
                    "STALE",e.pending.reason,e.proposal);
        }
        publish(b,at);
    }
    void publish(ResearchWriteQueueR27.Batch batch,long at){
        Edge first=edges.get(0);
        StringBuilder outcome=new StringBuilder();
        boolean stale=false;
        for(Edge e:edges){
            String status=e.pending.state;
            check(status!=null&&!status.isEmpty()&&!"NEW".equals(status)&&!"WAIT_GATE".equals(status),"MISSING_OUTCOME");
            String signature=e.pending.sig==null?"":HashingSU1.fields("TYPED_BEHAVIOR",scope,
                    ""+e.pending.spec.position,Arrays.toString(e.pending.sig));
            if("BORN".equals(status))check(!signature.isEmpty(),"UNPROBED");
            if("RESEARCH_STALE".equals(status)&&"TYPED_SOURCE_PIN_CHANGED".equals(e.pending.reason))stale=true;
            check(!"BORN".equals(status)||(COMMIT.equals(originalCommit)
                    &&FrozenConfirmationR30.currentSemantics().equals(originalAbi)),"VERSION_CHANGED");
            if(outcome.length()!=0)outcome.append('|');
            outcome.append(status);
            String reason=e.pending.reason==null?"":e.pending.reason;
            batch.add("UPDATE "+CHILD+" SET state=?,reason=?,behavior=?,updated=? WHERE scope=? AND child=? AND ticket=?",
                    status,reason.length()>256?reason.substring(0,256):reason,signature,at,scope,e.child,ticket);
        }
        batch.guardBefore(db->{
            checkpoint(db,scope,serial,prior,ticket);
            verifyStaged(db,ticket,edges.size());
            try(Cursor c=db.rawQuery("SELECT draft FROM "+SCAN+" WHERE scope=?",new String[]{scope})){
                check(c.moveToFirst()&&draft.equals(c.getString(0)),"DRAFT_CHANGED");
            }
            return 0;
        });
        batch.add("UPDATE "+STATUS+" SET mask_turn=?,reason=?,checked=? WHERE scope=? AND rule=?",
                Math.addExact(first.turn,1L),outcome.toString(),at,scope,first.rule);
        if(stale)batch.add("INSERT OR REPLACE INTO "+RETRY+" VALUES(?,?,?,?,?,?)",
                COMMIT,FrozenConfirmationR30.currentSemantics(),first.rule,"SOURCE_CHANGED_AT_GATE",at,Math.addExact(at,RETRY_MS));
        batch.add("UPDATE "+SCAN+" SET checkpoint=?,draft='',ticket='',updated=? WHERE scope=?",
                draft,at,scope);
        batch.guardAfter(db->{
            checkpoint(db,scope,serial,draft,"");
            verifyResults(db,ticket,edges.size());
            return 0;
        });
    }

    static void verifyResults(SQLiteDatabase db,String ticket,int count){
        String sql="SELECT e.state,e.behavior,p.state,u.rule_id,u.child_hash,u.generation,u.dataset_hash,"
                +"e.rule,e.child,e.generation,s.target,u.source_run,p.run_id FROM "+CHILD+" e"
                +" JOIN "+SCAN+" s ON s.scope=e.scope JOIN r30r1_proposal p ON p.proposal_id=e.proposal"
                +" LEFT JOIN "+AtomPublicationStoreR31.RULE_USES_R342+" u ON u.proposal_id=p.proposal_id"
                +" WHERE e.ticket=? LIMIT 3";
        try(Cursor c=db.rawQuery(sql,new String[]{ticket})){
            int n=0;
            while(c.moveToNext()){
                String state=c.getString(0);
                if("BORN".equals(state)){
                    check(!c.getString(1).isEmpty()&&"CONSUMED".equals(c.getString(2))
                            &&c.getString(7).equals(c.getString(3))&&c.getString(8).equals(c.getString(4))
                            &&c.getLong(9)==c.getLong(5)&&c.getString(10).equals(c.getString(6))
                            &&c.getString(12).equals(c.getString(11)),"BIRTH_WITHOUT_USE");
                }else check(!"WAIT_GATE".equals(state)&&c.isNull(3)
                        &&("REJECTED".equals(c.getString(2))||"STALE".equals(c.getString(2))),"UNPROVEN_REJECTION");
                n++;
            }
            check(n==count,"GATE_COUNT");
        }
    }
}
