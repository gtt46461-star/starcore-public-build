package com.ethk3.novaonepro.strategyv2;

import com.ethk3.novaonepro.K3ActionSpaceEngine;
import com.ethk3.novaonepro.V51Models;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public final class BoardActionSurfaceR24Test {
    static final long T=3330000,END=890000;
    static final String ISSUE="202612220222",OWNER=StatsR27.sha256("example owner"),SOURCE=StatsR27.sha256("source");
    static V51Models.PositionAction[] universe(){
        var actions=new V51Models.PositionAction[K3ActionSpaceEngine.TOTAL_ACTIONS];
        for(var id:K3ActionSpaceEngine.enumerateIdentityUniverse()){
            int n=1;while(n==id.n1||n==id.n2||n==id.n3)n++;
            actions[actions.length-id.globalOrdinal-1]=new V51Models.PositionAction(id.position,id.n1,id.n2,id.n3,
                    n,.30,.30,0.,0.,0.,0.,new double[0],"fixture",id.globalOrdinal+1,"test");
        }
        return actions;
    }
    static final class Fixture {
        final PolicySpecR27 joint=BoardFieldR24Test.contract(BoardProgramR24.RELATION,0,1);
        final TreeMap<String,Object> proof=new TreeMap<>(),entry=new TreeMap<>();
        final double[] board=new double[100],row;
        final int pos;
        Fixture(int site){
            pos=site;
            var masks=new int[10];var merit=new double[10];
            for(int i=0;i<10;i++){
                for(int k=0;k<10;k++)board[i*10+k]=(10-k)/55.;
                double move=i*.002;
                board[i*10]+=move;board[i*10+9]-=move;
                masks[i]=BoardFieldR24.top(board,i*10);
                merit[i]=site==i+1?.4:.2;
            }
            row=Arrays.copyOfRange(board,10*(site-1),site*10);
            var frame=new BoardFieldR24.Frame(70,T,site,54,board,merit,masks,new double[]{.1,.2,.3,.4});
            byte[] data=BoardOriginalR24.pack(frame);
            var hex=new StringBuilder();
            for(byte b:data)hex.append(String.format(Locale.ROOT,"%02x",b&255));
            entry.put("edges",hex.toString());entry.put("source",SOURCE);
            entry.put("binding",FreezeReturnR24.hash("R24_BOARD_ORIGINAL_1",OWNER,T,ISSUE,site,
                    StatsR27.sha256(StoreR27.pack(row)),1,2,3,1,END,joint.policyHash(),SOURCE,4L,5L,StatsR27.sha256(data)));
            proof.put("predrawBoardR24",entry);
        }
        BoardActionSurfaceR24 open(){
            return BoardActionSurfaceR24.read(proof,joint,OWNER,T,ISSUE,pos,row,1,2,3,END,4,5);
        }
    }
    @Test public void allTenChoicesKeepTheOriginalLeaderAndAllTwelveHundredDifferentInputs(){
        var actions=universe();
        for(int pos=1;pos<=10;pos++){
            var f=new Fixture(pos);var surface=f.open();assertTrue(surface.joint());
            var masses=new double[actions.length];var order=new Integer[actions.length];
            int leader=surface.project(actions,masses,order);
            assertEquals(leader,order[0].intValue());
            var winner=actions[leader];
            assertEquals(pos,winner.position);
            assertEquals(1,winner.n1);assertEquals(2,winner.n2);assertEquals(3,winner.n3);
            if(pos<10)assertTrue(masses[order[1]]>masses[order[0]]);
            double[] total=new double[10];int selected=0;
            for(int k=0;k<order.length;k++){
                int j=order[k];var x=actions[j];int base=10*(x.position-1);
                assertEquals(f.board[base+x.n1-1]+f.board[base+x.n2-1]+f.board[base+x.n3-1],masses[j],0.);
                if(k>1)assertTrue(masses[order[k-1]]>=masses[j]);
                if(surface.selected(x))selected++;
                total[x.position-1]+=masses[j];
            }
            assertEquals(1,selected);
            for(double sum:total)assertEquals(36.,sum,1.e-10);
        }
    }
    @Test public void noSilentUniformSubstitutionWhenProofOrAnUnselectedRowChanges(){
        var f=new Fixture(3);var opened=f.open();
        String edges=(String)f.entry.get("edges");
        int p=18;f.entry.put("edges",edges.substring(0,p)+(edges.charAt(p)=='a'?"b":"a")+edges.substring(p+1));
        assertThrows(IllegalArgumentException.class,f::open);
        f.entry.put("edges",edges);
        f.row[0]-=.01;f.row[1]+=.01;
        assertThrows(IllegalArgumentException.class,f::open);
        f.proof.clear();
        assertThrows(IllegalArgumentException.class,f::open);
        var actions=universe();
        var a=actions[0];
        assertEquals(f.board[90+a.n1-1]+f.board[90+a.n2-1]+f.board[90+a.n3-1],opened.mass(a),0.);
        actions[0]=actions[1];
        assertThrows(RuntimeException.class,()->opened.project(actions,new double[1200],new Integer[1200]));
    }
    @Test public void singleSiteOriginalMustNeverBeReadAsAnEntireBoard(){
        var f=new Fixture(7);
        var base=new PolicySpecR27(PolicyAstR27.leaf("freq",7,10),7,PolicySpecR27.Rule.ALWAYS,
                0,1.,1.,false,0,1.,null);
        assertThrows(IllegalArgumentException.class,()->BoardActionSurfaceR24.read(f.proof,base,OWNER,T,ISSUE,
                7,f.row,1,2,3,END,4,5));
        var surface=BoardActionSurfaceR24.read(Collections.emptyMap(),base,OWNER,T,ISSUE,7,f.row,1,2,3,END,4,5);
        assertFalse(surface.joint());
        for(var a:universe())assertEquals(a.position==7?f.row[a.n1-1]+f.row[a.n2-1]+f.row[a.n3-1]:.30d,
                surface.mass(a),0.);
    }
}
