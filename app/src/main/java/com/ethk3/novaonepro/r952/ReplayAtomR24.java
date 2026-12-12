package com.ethk3.novaonepro.r952;

import com.ethk3.novaonepro.TrainingCodeIdentityR964;
import com.ethk3.novaonepro.V51ChecksumEngine;

/** Plain, pre-normalization, draw-only scalar. The source file, header
 * (including bindings), timing, exact preceding range, operator and missing
 * policy are part of the key. No feature row, label or task hash is shared. */
final class ReplayAtomR24 {
    private ReplayAtomR24(){}
    static final String ROLE="SCDEV1_ORDERED_REPLAY";
    static final String EMPTY_RECEIPT=V51ChecksumEngine.sha256("CP12_NO_BOUND_FEATURES");
    /** Block identity plus slot uniquely specifies the original index, issue,
     * open-minus-one cutoff and prefix in the full verified immutable input.
     * The boundary between validation and fitting starts a separate block. */
    static final class Block {
        final int from,to;
        final String key;
        Block(DevelopmentInputCP9.Input data,int i,int position,AtomSpecCP4 spec,String role){
            int boundary=data.rowCount()-120;
            int lower=i>=boundary?boundary:1;
            int width=MemoryBudgetCP4.BLOCK_ROWS_R24;
            from=lower+(i-lower)/width*width;
            to=Math.min(from+width,i>=boundary?data.rowCount():boundary);
            key=V51ChecksumEngine.sha256("R24_BLOCK1|"+(i>=boundary?"VALIDATION":"TRAIN")+'|'+to+'|'
                    +data.issue(to-1)+'|'+(data.openTime(to-1)-1)+'|'+
                    ReplayAtomR24.key(data,from,position,spec,EMPTY_RECEIPT,role));
        }
    }
    static CandidateCompilerR952.Program checkedProgram(android.database.sqlite.SQLiteDatabase db,
            String canonical,MemoryBudgetCP4 memory){
        String key="SCDEV_AST3|"+TrainingCodeIdentityR964.SHA256+'|'+V51ChecksumEngine.sha256(canonical);
        CandidateCompilerR952.Program seen=memory.lookupR24(key,CandidateCompilerR952.Program.class);
        if(seen!=null&&canonical.equals(seen.ast.canonical)&&unchanged(db,seen))return seen;
        CandidateAstR952 ast=CandidateAstR952.parse(canonical);
        CandidateCompilerR952.Program fresh=CandidateCompilerR952.compile(ast,ast.graphSpec.manifest,
                DevelopmentProductionCP12.readSpecs(db,ast));
        // A changed registration is always recompiled, even if the old program
        // is still pinned by a reader. No runtime inputs or weights are cached.
        if(seen==null)memory.rememberR24(key,fresh,1L<<20);
        return fresh;
    }
    private static boolean unchanged(android.database.sqlite.SQLiteDatabase db,CandidateCompilerR952.Program seen){
        for(AtomSpecCP4 s:seen.specs){
            try(android.database.Cursor c=db.rawQuery("SELECT spec_hash,params_json,output_type,min_history,missing_policy,state"
                    +" FROM research_atom_spec_v2 WHERE atom_id=?",new String[]{s.atomId})){
                if(!c.moveToFirst()||!s.specHash.equals(c.getString(0))||!s.canonicalSpec.equals(c.getString(1))
                        ||!s.outputType.equals(c.getString(2))||s.minimumHistory!=c.getInt(3)
                        ||!s.missingPolicy.equals(c.getString(4))||!s.state.equals(c.getString(5))||c.moveToNext())return false;
            }
        }
        return true;
    }
    static String fold(MemoryBudgetCP4 memory,String prior,String records){
        if(prior.length()!=64||records.length()==0||records.length()>32*64||records.length()%64!=0)
            throw new IllegalArgumentException("R24_REPLAY_GROUP");
        String key=V51ChecksumEngine.sha256("SCDEV_PREFIX_GROUP|"+prior+'|'+records);
        String hash=memory.lookupR24(key,String.class);
        if(hash!=null)return hash;
        hash=prior;
        for(int i=0;i<records.length();i+=64)hash=V51ChecksumEngine.sha256(hash+'|'+records.substring(i,i+64));
        memory.rememberR24(key,hash,640);
        return hash;
    }
    static String key(DevelopmentInputCP9.Input input,int i,int position,AtomSpecCP4 atom,String receipt){
        return key(input,i,position,atom,receipt,TrainingEvidenceR24.DEV);
    }
    static String key(DevelopmentInputCP9.Input input,int i,int position,AtomSpecCP4 atom,String receipt,String role){
        if(!(TrainingEvidenceR24.DEV.equals(role)||TrainingEvidenceR24.ROLL.equals(role)))
            throw new IllegalArgumentException("R24_REPLAY_ROLE");
        if(i<=0||i>=input.rowCount()||atom.position!=position||atom.requiresBinding||atom.requiresSummary
                ||receipt==null||receipt.length()!=64)throw new IllegalArgumentException("R24_REPLAY_ATOM_BINDING");
        return V51ChecksumEngine.sha256(ROLE+'|'+role+'|'+TrainingCodeIdentityR964.SHA256+'|'+input.header.hash+'|'
                +input.inputHash+'|'+input.issue(i)+'|'+(input.openTime(i)-1)+'|'+i+'|'+input.issue(0)+'|'
                +input.issue(i-1)+'|'+position+'|'+atom.specHash+'|'+receipt+'|'+atom.missingPolicy);
    }
}
