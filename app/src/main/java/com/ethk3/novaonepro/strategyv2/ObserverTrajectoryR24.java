package com.ethk3.novaonepro.strategyv2;

import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;

/** RESEARCH ONLY. Compare complete realized H_SELECT choices inside a single population.
 * No labels, returns, future queue scores, family names or fitted coefficients define
 * a choice. Representatives are temporary. Neither program nor its own evidence moves. */
final class ObserverTrajectoryR24 {
    static final String ABI="R24_SELECT_OBSERVER_CHOICE_1";
    private ObserverTrajectoryR24(){}

    static String signature(EvolutionLoopR27.Member member,EvalContextR27 context){
        return signature(member,context,null);
    }
    /** Export only the calendar decisions already committed by the digest. */
    static String signature(EvolutionLoopR27.Member member,EvalContextR27 context,short[] claims){
        ReplayEvaluatorR27.Trace t=member.trace;
        SplitR27 s=context.split;
        if(claims!=null&&(claims.length!=s.selectSize()||member.spec.position!=BoardProgramR24.DOMAIN))
            throw new IllegalArgumentException("R24_EXPOSURE_RANGE");
        if(t==null&&member.kept==null||context.labels!=context.data.draws||s.selectFrom>=s.selectTo)return null;
        if(member.kept!=null)member.kept.verify(member,context);
        else if(t.position!=member.spec.position||!BoardProgramR24.contract(member.spec)||t.from!=s.trainFrom
                ||t.to!=s.selectTo||s.trainTo!=s.selectFrom||s.selectTo>s.holdoutFrom
                ||Double.compare(t.temperature,member.tau)!=0||!Double.isFinite(t.temperature))
            throw new IllegalArgumentException("R24_OBSERVER_TRAJECTORY_SCOPE");
        MessageDigest sha;
        try{sha=MessageDigest.getInstance("SHA-256");}
        catch(NoSuchAlgorithmException missing){throw new IllegalStateException(missing);}
        // The calendar and observation source are common to a completed cursor. This
        // digest is never used outside its cohort or compared across stored cursors.
        ByteBuffer bytes=ByteBuffer.allocate(1280);
        bytes.putInt(member.spec.position).putInt(s.selectFrom).putInt(s.selectTo);
        boolean any=false;
        for(int i=s.selectFrom;i<s.selectTo;i++){
            if((i&127)==0)CooperativeContinuationR26.poll();
            int code=member.kept!=null?member.kept.decision(i):MemberChoicesR24.choice(t,i);
            if(code>0&&member.spec.position==0)code|=(member.kept!=null?member.kept.at(i):t.at(i))<<11;
            if(code>=0){
                if(!context.data.causal.label(i)||context.data.causal.placeholder(i))
                    throw new IllegalArgumentException("R24_OBSERVER_UNAVAILABLE");
                any=true;
            }
            if(bytes.remaining()<10){sha.update(bytes.array(),0,bytes.position());bytes.clear();}
            if(claims!=null)claims[i-s.selectFrom]=(short)code;
            bytes.putLong(context.data.ordinals[i]).putShort((short)code);
        }
        sha.update(bytes.array(),0,bytes.position());
        return any?HashingSU1.bytes(sha.digest()):null;
    }

    /** Supply candidates in the existing H_SELECT rank order. Each pass starts empty.
     * Do not consume a signature for an ineligible candidate. A reserved slot is never
     * offered here, even when several registered experiments predict the same K3. */
    static final class Seats {
        private final Set<String> protectedIds,protectedBases,accepted=new HashSet<>();
        private final Map<String,String> first=new HashMap<>();
        private final int capacity;
        private final List<List<String>> examples=new ArrayList<>();
        private int merged,absent;
        Seats(Map<String,String> registration,int reservedPairs,int reservedLineage){
            if(reservedPairs<0||reservedLineage<0)throw new IllegalArgumentException("R24_OBSERVER_RESERVATIONS");
            capacity=(int)Math.max(0L,(long)RuntimeR27.OBSERVE_CAP-registration.size()-reservedPairs-reservedLineage);
            protectedIds=new HashSet<>(registration.keySet());
            protectedBases=new HashSet<>(registration.values());
        }
        boolean full(){return accepted.size()>=capacity;}
        boolean take(String id,String base,double tau,String key){
            if(full()||!Double.isFinite(tau)||protectedIds.contains(id)||protectedBases.contains(base)
                    ||accepted.contains(id))return false;
            if(key==null)absent++;
            else{
                String leader=first.get(key);
                if(leader!=null){
                    merged++;
                    if(examples.size()<8)examples.add(Arrays.asList(leader,base,key));
                    return false;
                }
                first.put(key,base);
            }
            accepted.add(id);
            return true;
        }
        Map<String,Object> report(){
            Map<String,Object> out=new LinkedHashMap<>();
            out.put("protocol",ABI);out.put("capacity",capacity);out.put("selected",accepted.size());
            out.put("sameTrajectory",merged);out.put("unmeasured",absent);
            out.put("leaderAliasDigest",new ArrayList<>(examples));
            return out;
        }
    }

    /** This is a pre-allocation census. The original writer checks the actual
     * available seats and the confirmation and paired reservations independently. */
    static Map<String,Object> census(List<EvolutionLoopR27.Member> population){
        Map<String,String> first=new HashMap<>();
        List<List<String>> examples=new ArrayList<>();
        int absent=0,repeated=0;
        for(var m:population){
            CooperativeContinuationR26.poll();
            String key=m.selectActionsR24;
            if(key==null){absent++;continue;}
            String leader=first.putIfAbsent(key,m.hash());
            if(leader!=null){
                repeated++;
                if(examples.size()<8)examples.add(Arrays.asList(leader,m.hash(),key));
            }
        }
        Map<String,Object> out=new LinkedHashMap<>();
        out.put("protocol",ABI);out.put("phase","POPULATION_BEFORE_RESERVATIONS");
        out.put("programs",population.size());out.put("distinctTracks",first.size());
        out.put("repeatedTracks",repeated);out.put("unmeasured",absent);out.put("examples",examples);
        return out;
    }
}
