package com.ethk3.novaonepro;

import java.util.Arrays;
import java.util.List;

/**
 * Last-definition slice of the unchanged R908 interpreter. Fourteen X inputs,
 * eight S slots and eight G slots occupy different bits. PEER reads the pre-step
 * local slots of the other nine positions. A path is necessary, never sufficient
 * evidence of learning. No historical result or state is mutated here.
 */
public final class LegacyFlowR24 {
    private static final long RESULTS=(1L<<9)|(1L<<12)|(1L<<13);
    private static final long MEMORY=((1L<<16)-1)<<14;
    public final int output,lastDefinition,historyInputs,variableInputs;
    public final long reachableInputs,liveInstructions,readSlots,updatedSlots,outcomeSlots,feedbackSlots,constantZeroSlots;
    public final String disposition;
    private final int[] scoreDefinitions,updateDefinitions,lastWrites;
    private final long[] sources,updates;
    private final double[] lo,hi;
    private LegacyFlowR24(AlgorithmGenomeR908 program,AlgorithmGenomeVmR908.State initial){
        Slice score=new Slice(),update=new Slice();
        score.run(program.scoreProgram,false);update.run(program.updateProgram,true);
        output=program.scoreOutputReg;
        scoreDefinitions=score.definition;updateDefinitions=update.definition;lastWrites=update.writes;
        sources=score.reg;updates=update.reg;
        lastDefinition=scoreDefinitions[output];reachableInputs=score.reg[output];liveInstructions=score.used[output];
        historyInputs=Long.bitCount(reachableInputs&127);
        variableInputs=Long.bitCount(reachableInputs&511);
        readSlots=(reachableInputs&MEMORY)>>>14;
        long direct=0,written=0,zero=0;
        lo=new double[16];hi=new double[16];
        for(int i=0;i<16;i++){
            if((update.memory[i]&RESULTS)!=0)direct|=1L<<i;
            if(update.writes[i]!=0)written|=1L<<i;
            if(i<8){
                lo[i]=Double.POSITIVE_INFINITY;hi[i]=Double.NEGATIVE_INFINITY;
                for(double[] one:initial.position){lo[i]=Math.min(lo[i],one[i]);hi[i]=Math.max(hi[i],one[i]);}
            }else lo[i]=hi[i]=initial.global[i-8];
            if(lo[i]==0&&hi[i]==0&&update.writes[i]==0)zero|=1L<<i;
        }
        updatedSlots=written;constantZeroSlots=zero;outcomeSlots=direct;
        long paths=direct,previous;
        do{
            previous=paths;
            for(int i=0;i<16;i++)if((update.memory[i]&(previous<<14))!=0)paths|=1L<<i;
        }while(paths!=previous);
        feedbackSlots=paths&readSlots;
        disposition=RetiredProgramsR24.contains(program.structuralHash)?"RETIRED_SNAPSHOT_CONFLICT":
                !program.algorithmGrade()?"ORIGINAL_GRADE_REJECTED":
                lastDefinition==0?"OUTPUT_UNDEFINED":reachableInputs==0?"CONSTANT_OUTPUT":
                (reachableInputs&0x3e00L)!=0?"POST_RESULT_INPUT":
                historyInputs==0?"NO_HISTORICAL_INPUT":variableInputs<2?"TOO_FEW_LIVE_INPUTS":
                feedbackSlots==0?"NO_FEEDBACK_TO_SCORE":"RESEARCH_PROBE_REQUIRED";
    }
    public static LegacyFlowR24 inspect(AlgorithmGenomeR908 program,AlgorithmGenomeVmR908.State initial){
        if(program==null||initial==null)throw new IllegalArgumentException("R24_FLOW_INPUT");
        return new LegacyFlowR24(program,initial);
    }
    public boolean researchable(){return "RESEARCH_PROBE_REQUIRED".equals(disposition);}
    public static boolean unavailable(String state){
        return state!=null&&(state.startsWith("QUARANTINED")||state.startsWith("PRUNED")
                ||state.startsWith("RETIRED")||state.startsWith("ARCHIVED"));
    }
    public String summary(){
        return disposition+"|out="+output+"|definition="+lastDefinition+"|live="+Long.toHexString(liveInstructions)
                +"|inputs="+Long.toHexString(reachableInputs)+"|read="+Long.toHexString(readSlots)
                +"|written="+Long.toHexString(updatedSlots)+"|result="+Long.toHexString(outcomeSlots)
                +"|feedback="+Long.toHexString(feedbackSlots)+"|zero="+Long.toHexString(constantZeroSlots);
    }
    public String detail(){
        return summary()+"|scoreDefinitions="+Arrays.toString(scoreDefinitions)+"|scoreSources="+Arrays.toString(sources)
                +"|updateDefinitions="+Arrays.toString(updateDefinitions)+"|updateSources="+Arrays.toString(updates)
                +"|slotWrites="+Arrays.toString(lastWrites)+"|initialMin="+Arrays.toString(lo)+"|initialMax="+Arrays.toString(hi);
    }
    private static final class Slice {
        final long[] reg=new long[16],memory=new long[16],used=new long[16];
        final int[] definition=new int[16],writes=new int[16];
        Slice(){for(int i=0;i<16;i++)memory[i]=1L<<(14+i);}
        void run(List<AlgorithmGenomeR908.Insn> program,boolean update){
            int step=0;
            for(AlgorithmGenomeR908.Insn ins:program){
                int d=ins.dst,a=ins.a,b=ins.b;
                long value,trace=1L<<step++;
                switch(ins.op){
                    case LOAD_X:value=1L<<a;break;
                    case LOAD_PEER:value=1L<<(14+a);break;
                    case LOAD_S:value=memory[a];break;
                    case LOAD_G:value=memory[a+8];break;
                    case CONST:value=0;break;
                    case WRITE_S:case WRITE_G:
                        if(!update)throw new IllegalArgumentException("R24_SCORE_WRITE");
                        int slot=a+(ins.op==AlgorithmGenomeR908.Op.WRITE_G?8:0);
                        value=reg[d];trace|=used[d];memory[slot]=value;writes[slot]=step;break;
                    case ABS:case NEG:case TANH:case SIGMOID:case SOFTSIGN:case CLIP01:case SQ:
                        value=reg[a];trace|=used[a];break;
                    case MIX:
                        if(ins.k==0||Math.abs(ins.k)>=1){
                            int chosen=ins.k==0?a:b;value=reg[chosen];trace|=used[chosen];break;
                        }
                        value=reg[a]|reg[b];trace|=used[a]|used[b];break;
                    case ADD:case SUB:case MUL:case SAFE_DIV:case MIN:case MAX:case GT_SELECT:
                        value=reg[a]|reg[b];trace|=used[a]|used[b];break;
                    default:throw new IllegalArgumentException("R24_UNKNOWN_OPCODE");
                }
                reg[d]=value;used[d]=trace;definition[d]=step;
            }
        }
    }
}
