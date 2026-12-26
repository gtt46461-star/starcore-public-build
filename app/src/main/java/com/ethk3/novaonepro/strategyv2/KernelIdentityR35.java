package com.ethk3.novaonepro.strategyv2;

import java.util.*;

/**
 * Numerical identity of a constructed member. Pool, outer state features, calibrator,
 * readout, role, lineage and checkpoint still belong to the original policy.
 * No object in this class supplies weights, approval, evidence or action authority.
 */
public final class KernelIdentityR35 {
    public final String graph,law,initialization,parameters,topology,kernel;
    public final boolean recognized;
    static String topology(String graph){return StatsR27.sha256("R35_EDGES_V1|"+graph);}
    private KernelIdentityR35(String graph,String law,String init,String params,boolean known){
        this.graph=graph;this.law=law;initialization=init;parameters=params;recognized=known;
        topology=topology(graph);
        kernel=StatsR27.sha256(JsonR27.write(Arrays.asList("R35_EXECUTABLE_V1",graph,law,init,params)));
    }
    private static KernelIdentityR35 id(String graph,String law,String init,Object... p){
        return new KernelIdentityR35(graph,law,init,Arrays.deepToString(p),true);
    }
    private static long seed(Map<String,String> p){return (long)Double.parseDouble(p.get("seed"));}
    private static String protocol(OnlineModelsSU2.Model model){
        if(model instanceof TrainingDiagnosticsR26)return ((TrainingDiagnosticsR26)model).optimizerProtocol();
        if(model instanceof StatisticalTrainingDiagnosticsR26)return ((StatisticalTrainingDiagnosticsR26)model).optimizerProtocol();
        throw new IllegalArgumentException("R35_KERNEL_UPDATE_LAW");
    }

    // The wire codec and diagnostics of the wrappers remain separate. Only
    // the actual predictive/learning kernel underneath them is equivalent.
    static KernelIdentityR35 of(ModelGenomeSU2.Member m,OnlineModelsSU2.Model model){
        Objects.requireNonNull(model);
        Map<String,String> p=m.params;
        String kind=m.kind;
        if(model instanceof PermutationModelR26)
            return id("previous[10]->W[100,10,10]/10+bias[10,10]->exactPermutation",
                    protocol(model),"zero",((PermutationModelR26)model).rateR35());
        if(model instanceof OnlineModelsSU2.Bocpd){
            OnlineModelsSU2.Bocpd b=(OnlineModelsSU2.Bocpd)model;
            return id("BOCPD[10,R,10]->Dirichlet mixture","run survival+reset+categorical counts v1","run=0",b.R,b.hazard,b.alpha);
        }
        if(model instanceof FamilyF08KernelR26){
            model=((FamilyF08KernelR26)model).emissionsR35();
            p=ModelEvolutionSU2.centralParams("HMM");
        }
        if(model instanceof OnlineModelsSU2.Hmm){
            OnlineModelsSU2.Hmm h=(OnlineModelsSU2.Hmm)model;
            return id("HMM[K="+h.K+",10,10]->"+(h.stay==1.0/h.K?"iid":"Markov")+" filter",
                    "tempered posterior emission relaxation v2","HMM seed="+seed(p),h.stay,h.lr,h.temper);
        }
        if(model instanceof FamilyF21KernelR26)model=((FamilyF21KernelR26)model).relationsR35();
        if(model instanceof OnlineModelsSU2.RelBayes){
            OnlineModelsSU2.RelBayes b=(OnlineModelsSU2.RelBayes)model;
            return id("relation[10,10,"+Arrays.toString(b.lags)+",4] -> positive vote",
                    "discounted beta v1","empty counts",b.positiveOnly,b.temp,b.decay,b.kappa);
        }
        if(model instanceof OnlineModelsSU2.RegMem){
            OnlineModelsSU2.RegMem h=(OnlineModelsSU2.RegMem)model;
            if(kind.equals("R26F20"))p=ModelEvolutionSU2.centralParams("REGMEM");
            return id("RegMem[K,10,10]->regime filter","regime emission relaxation v1",
                    "RegMem init=.05 seed="+seed(p),h.K,h.stay,h.lr,h.temper);
        }
        if(model instanceof OnlineModelsSU2.RelMem){
            OnlineModelsSU2.RelMem a=(OnlineModelsSU2.RelMem)model;
            return id("RelMem[K,10,10] sources="+Arrays.deepToString(a.sources)+" lags="+Arrays.toString(a.lags),
                    "regime emission+discounted adaptive logit v1","RelMem init=.05 seed="+seed(p),
                    a.K,a.stay,a.lr,a.l2,a.gd,a.temper);
        }
        if(model instanceof OnlineModelsSU2.LogLin){
            OnlineModelsSU2.LogLin a=(OnlineModelsSU2.LogLin)model;
            return id("log-linear[10,10] sources="+Arrays.deepToString(a.sources),"online categorical AdaGrad v1","zero",a.lr,a.l2);
        }
        if(model instanceof OnlineModelsSU2.MsDir){
            OnlineModelsSU2.MsDir a=(OnlineModelsSU2.MsDir)model;
            return id("Dirichlet[S,10,10]->share","exponential counts+share v1","prior",a.scales,a.alpha,a.share);
        }
        if(model instanceof OnlineModelsSU2.Kalman){
            OnlineModelsSU2.Kalman a=(OnlineModelsSU2.Kalman)model;
            return id("level+slope[10,10]->forecast","two-state Kalman v1","prior",a.qLevel,a.qSlope,a.r,a.horizon,a.temp);
        }
        if(model instanceof NeuralFamilyR26){
            NeuralFamilyR26 n=(NeuralFamilyR26)model;
            return id(n.edgesR35(),protocol(model),"xorshift:uniform[-.1,.1);seed="+n.seedR35());
        }
        if(model instanceof FamilyF01KernelR26)
            return id("lag groups["+p.getOrDefault("lags","3")+",10,1000],cross="+p.getOrDefault("cross","true")+"->exactPermutation",
                    protocol(model),"zero");
        if(model instanceof FamilyF02KernelR26)
            return id("chain[9,10,10]+lag1[100,10] order="+("false".equals(p.get("factors"))?"no-pairs":p.getOrDefault("graph","0")),
                    protocol(model),"zero");
        if(model instanceof FamilyF09KernelR26)
            return id("semi-Markov[3,32]->mixture of exact permutations",protocol(model),"uniform;sin logits .03;exit 1;stay 9+3s");
        if(model instanceof FamilyF11KernelR26)
            return id("episode[256,10]->learned diagonal distance",protocol(model),"empty memory");
        if(model instanceof FamilyF12KernelR26)
            return id("relation suffix[111,10,10]->parent shrinkage",protocol(model),"empty counts",20,4);
        if(model instanceof SymbolicFamilyR26){
            int f=Integer.parseInt(p.getOrDefault("formula","0"));
            boolean macro="R26F14".equals(kind)&&f!=2;
            return id("lag AST[100,5],formula="+f+",macro="+macro+"->exactPermutation",protocol(model),"zero");
        }
        if(model instanceof SetFamilyR26){
            boolean two=kind.equals("R26F16");
            return id((two?"F01+F11 sigmoid":"F01")+"->risk[10,57]->1200 sets",
                    "miss logistic .1 clip8"+(two?"+router momentum .9 lr.03":"")+" v1","zero risk and router");
        }
        if(model instanceof FamilyF18KernelR26)
            return id("lag[100,10]+used mask[1024]->subset flow",protocol(model),"zero");
        if(model instanceof FamilyF19KernelR26)
            return id("legacy CP[10,10,10,10,3] rank3->exactPermutation","SGD .02 v1","xorshift 1719");
        if(model instanceof FamilyF19TensorR26){
            FamilyF19TensorR26 a=(FamilyF19TensorR26)model;
            return id("CP2[10,10,10,10,3,2] rank3,position="+a.usesPositionR24()+",state="+a.usesStateR24()+"->exactPermutation",
                    protocol(model),"xorshift 1719;state ones",.02);
        }
        if(model instanceof FamilyF20KernelR26)
            return id("signature[8,10]->slot[200+100+100] retrieval="+p.get("retrieval"),protocol(model),"global .1",p.get("slots"));
        if(model instanceof ResidualFamilyR26)
            return id("F01 bootstrap->frozen+gated residual[10,10]",protocol(model),"new parent",128);
        if(model instanceof DistillationFamilyR26){
            String reason=FamilyRegistryR26.originalTeacherDependencyR344(p);
            if(reason.isEmpty())return id("legacy preference VM->student bias+context[100,10]",protocol(model),
                    "teacher projection",p.get("asset"),p.get("teacher"),p.get("state"),p.get("scope"));
        }
        if(model instanceof PortfolioFamilyR26)
            return id("F01+F09+F11->softmax router[3,3]","contextual momentum mixture v1","zero gate");
        if(model instanceof ScaleEncoderR26)
            return id("window counts[6,10,10] mask="+((ScaleEncoderR26)model).configuredScaleMask()+"->exactPermutation",
                    "masked mixture joint NLL v1","empty counts");
        // Plugins without a verified executable ABI get no structural exploration credit.
        return new KernelIdentityR35("UNRESOLVED","UNRESOLVED","UNRESOLVED",StatsR27.sha256(m.modelKey()),false);
    }
}
