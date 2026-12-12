package com.ethk3.novaonepro;

import java.io.*;
import java.util.*;
import android.util.Base64;

/** Canonical binary schema for the isolated frozen-candidate profile. These
 * profile rewards have no access to an order, a production gate or its thresholds. */
final class ProfileModelR24 {
    private ProfileModelR24(){}
    static final int MAGIC=0x53435031;
    static void check(boolean valid,String reason){
        if(!valid)throw new IllegalArgumentException("R24_PROFILE_"+reason);
    }
    static String digest(byte[] data){return V51ChecksumEngine.sha256(Base64.encodeToString(data,Base64.NO_WRAP));}
    static byte[] encode(Models.DeepProfile p){
        try{
            ByteArrayOutputStream buffer=new ByteArrayOutputStream(320);
            DataOutputStream io=new DataOutputStream(buffer);
            io.writeInt(MAGIC);
            io.writeUTF(p.profileKey);
            io.writeInt(p.position);
            io.writeUTF(p.stateMode);
            io.writeInt(p.trendBucket);
            io.writeInt(p.driftBucket);
            io.writeInt(p.breakBucket);
            io.writeInt(p.recoveryBucket);
            io.writeInt(p.cycleBucket);
            io.writeInt(p.relationBucket);
            io.writeInt(p.totalSample);
            io.writeInt(p.totalHit);
            check(Double.isFinite(p.totalHitRate),"NONFINITE");
            io.writeDouble(p.totalHitRate);
            io.writeInt(p.recentSample);
            io.writeInt(p.recentHit);
            check(Double.isFinite(p.recentHitRate),"NONFINITE");
            io.writeDouble(p.recentHitRate);
            check(Double.isFinite(p.decayWeight),"NONFINITE");
            io.writeDouble(p.decayWeight);
            io.writeInt(p.activeFlag);
            io.writeInt(p.staleFlag);
            io.writeInt(p.recoverFlag);
            io.writeLong(p.lastHitAt);
            io.writeLong(p.lastMissAt);
            io.writeInt(p.failCount);
            io.writeInt(p.recoverCount);
            check(Double.isFinite(p.avgFinalP),"NONFINITE");
            io.writeDouble(p.avgFinalP);
            check(Double.isFinite(p.avgEdge),"NONFINITE");
            io.writeDouble(p.avgEdge);
            check(Double.isFinite(p.avgDeepScore),"NONFINITE");
            io.writeDouble(p.avgDeepScore);
            check(Double.isFinite(p.teacherMatrixScore),"NONFINITE");
            io.writeDouble(p.teacherMatrixScore);
            check(Double.isFinite(p.reasonScore),"NONFINITE");
            io.writeDouble(p.reasonScore);
            io.writeLong(p.updatedAt);
            io.flush();check(buffer.size()<4096,"LIMIT");
            return buffer.toByteArray();
        }catch(IOException impossible){throw new IllegalArgumentException("R24_PROFILE_WRITE",impossible);}
    }
    static Models.DeepProfile decode(byte[] bytes,String expected){
        check(bytes!=null&&bytes.length<4096&&digest(bytes).equals(expected),"BYTES");
        try{
            DataInputStream io=new DataInputStream(new ByteArrayInputStream(bytes));
            check(io.readInt()==MAGIC,"SCHEMA");
            Models.DeepProfile p=new Models.DeepProfile();
            p.profileKey=io.readUTF();
            p.position=io.readInt();
            p.stateMode=io.readUTF();
            p.trendBucket=io.readInt();
            p.driftBucket=io.readInt();
            p.breakBucket=io.readInt();
            p.recoveryBucket=io.readInt();
            p.cycleBucket=io.readInt();
            p.relationBucket=io.readInt();
            p.totalSample=io.readInt();
            p.totalHit=io.readInt();
            p.totalHitRate=io.readDouble();
            p.recentSample=io.readInt();
            p.recentHit=io.readInt();
            p.recentHitRate=io.readDouble();
            p.decayWeight=io.readDouble();
            p.activeFlag=io.readInt();
            p.staleFlag=io.readInt();
            p.recoverFlag=io.readInt();
            p.lastHitAt=io.readLong();
            p.lastMissAt=io.readLong();
            p.failCount=io.readInt();
            p.recoverCount=io.readInt();
            p.avgFinalP=io.readDouble();
            p.avgEdge=io.readDouble();
            p.avgDeepScore=io.readDouble();
            p.teacherMatrixScore=io.readDouble();
            p.reasonScore=io.readDouble();
            p.updatedAt=io.readLong();
            check(io.available()==0&&Arrays.equals(bytes,encode(p)),"CANONICAL");
            check(p.totalSample>0&&p.totalHit>=0&&p.totalHit<=p.totalSample,"COUNT");
            return p;
        }catch(IOException malformed){throw new IllegalArgumentException("R24_PROFILE_READ",malformed);}
    }
    static final class Delta {
        final String key,profile,action;
        final byte[] bytes;
        final double feedback;
        final int total,hit;
        Delta(DeepLearningBridgeEngine.BridgeResult r){
            key=r.profileKey;bytes=encode(r.deepProfile);profile=digest(bytes);action=r.moduleAction;
            feedback=r.moduleWeightDelta;total=r.deepProfile.totalSample;hit=r.hit;
            check(Double.isFinite(feedback)&&action!=null&&!action.isEmpty(),"FEEDBACK");
        }
    }
    static Delta learn(Models.ComboCandidate c,Models.Draw d,long completed,Models.DeepProfile old){
        check(c!=null&&d!=null&&d.isValid()&&d.dirty==0&&d.issue.equals(c.targetIssue)
                &&d.openTime>0&&completed>=d.openTime&&Models.isValidK3Mask(c.k3Mask)
                &&c.k3Mask==Models.buildK3Mask(c.n1,c.n2,c.n3)&&AppConfig.isValidPosition(c.position)
                &&Double.isFinite(c.rawP)&&c.rawP>=0&&c.rawP<=1,"LABEL");
        List<Models.DeepProfile> profiles=new ArrayList<>(1);
        String key=new DeepProfileEngine().buildProfileKey(c);
        if(old!=null){
            check(key.equals(old.profileKey)&&old.position==c.position,"PARENT");
            profiles.add(old);
        }
        int before=old==null?0:old.totalSample,success=old==null?0:old.totalHit;
        int hit=Models.maskContains(c.k3Mask,d.getNumberAtPosition(c.position))?1:0;
        // This overload only mutates a private, one-candidate list. The CP12
        // feedback transaction below is the sole persistence owner.
        DeepLearningBridgeEngine.BridgeResult r=new DeepLearningBridgeEngine().learnFromCandidate(profiles,c,d);
        check(r!=null&&r.hit==hit&&r.actualNumber==d.getNumberAtPosition(c.position)&&r.k3Mask==c.k3Mask
                &&(hit==1?"LEARN_HIT":"LEARN_MISS").equals(r.status)&&key.equals(r.profileKey),"RESULT");
        Models.DeepProfile p=r.deepProfile;
        check(profiles.size()==1&&p!=null&&p.totalSample==before+1&&p.totalHit==success+hit,"ADVANCE");
        // Processing time varies after a crash. Bind timestamps to the authenticated
        // development settlement instead of reusing the device clock at replay.
        p.updatedAt=old==null?completed:Math.max(old.updatedAt,completed);
        if(hit==1)p.lastHitAt=completed;else p.lastMissAt=completed;
        return new Delta(r);
    }
}
