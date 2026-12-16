package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import com.ethk3.novaonepro.r952.*;
import java.util.*;

import static com.ethk3.novaonepro.V51ChecksumEngine.sha256;

/** Display-only projection from the frozen executable and its exact input.
 * Do not query the current atom registry or train from a chart. The opportunity
 * and payment readers do not depend on optional recipe retention. */
final class FrozenFormulaR24 {
    private FrozenFormulaR24(){}
    static String title(FrozenCandidateAdapterR958.Frozen f){
        if(f.ast.formatVersion!=3)return f.model.isNeural()?"神经网络 · 旧图":"概率校正 · 旧图";
        switch(f.ast.graphSpec.modelKind){
            case FIXED_GRAPH:return "固定计算图";
            case SOFTMAX_LINEAR:return "线性多分类";
            case OVR_LOGISTIC:return "逐类逻辑回归";
            case HISTOGRAM_TREE:return "直方图决策树";
            case EXPERT_HEDGE:return "专家加权融合";
            case MLP_D32_16_10:return "多层神经网络";
            default:throw new IllegalArgumentException("GRAPH_KIND");
        }
    }
    static String outline(FrozenCandidateAdapterR958.Frozen f){
        CandidateAstR952 ast=f.ast;
        StringBuilder b=new StringBuilder("第 ").append(ast.position).append(" 位 · ")
                .append(f.model.inputDimension()).append(" 维输入");
        if(ast.formatVersion!=3){
            b.append(" · 更新 ").append(f.model.updates).append(" 次\n").append(legacy(ast));
        }else{
            int atoms=0;
            for(var n:ast.graphSpec.nodes)if(n.kind==TypedAtomMoleculeGraphR930.NodeKind.ATOM)atoms++;
            b.append(" · 训练样本 ").append(f.model.updates)
                    .append("\n最少历史 ").append(ast.graphSpec.requiredHistory).append(" 期")
                    .append(" · 原子节点 ").append(atoms)
                    .append(" · 运算节点 ").append(ast.graphSpec.nodes.size()-atoms);
            if(!ast.graphSpec.experts.isEmpty())b.append(" · 专家 ").append(ast.graphSpec.experts.size());
        }
        return b.toString();
    }
    private static String legacy(CandidateAstR952 a){
        String term;
        switch(a.operator){
            case FUSION:return a.weightPercent+"% × ("+legacy(a.left)+") + "+(100-a.weightPercent)+"% × ("+legacy(a.right)+")";
            case MARKOV_TRANSITION:term="同位相邻期条件转移";break;
            case POSITION_FREQUENCY:term="同位频率";break;
            case RECENCY_BLEND:term="近期加权频率";break;
            case CROSS_POSITION_LAG:term="跨位滞后转移（第 "+(a.position%10+1)+" 位到第 "+a.position+" 位）";break;
            case MOLECULAR_BLEND:term="频率、近期加权、同位及跨位转移各 25%";break;
            default:throw new IllegalArgumentException("GRAPH_LEGACY_OPERATOR");
        }
        return term+" · 窗口上限 "+a.lookback+" 期";
    }

    /** Explain only a partition that actually selects the incoming source
     * digit at the given lag. Historical latestRow metrics use a different
     * selector and must never inherit this caption. */
    static String transition(String type,String partition,String metric,int window,int target){
        if(!"TransitionMatrix".equals(type)||partition==null||metric==null||window<=0
                ||target<1||target>10)return "";
        var match=java.util.regex.Pattern.compile(
                "position:([1-9]|10)(?:\\|sourcePosition:([1-9]|10))?\\|lag:([1-9][0-9]{0,3})").matcher(partition);
        var row=java.util.regex.Pattern.compile("(sourceRowV2|sourceSmoothedRowV2)~([0-9])").matcher(metric);
        if(!match.matches()||!row.matches()||Integer.parseInt(match.group(1))!=target)return "";
        String source=match.group(2)==null?match.group(1):match.group(2);
        int label=Integer.parseInt(row.group(2))+1;
        return "第 "+source+" 位 → 第 "+target+" 位  ·  滞后 "+match.group(3)+" 期"+
                "\n取 "+window+" 期窗口中来源号码相同的转移行，读取目标号码 "+label+" 的条件概率。"+
                "\n（该号码次数 + 0.5）÷（同行总次数 + 5）"+
                (row.group(1).equals("sourceSmoothedRowV2")
                ?"\n完整连续窗口内，空行可用 10% 先验。先验没有新增观测。":"\n该行没有观测时保留缺值。");
    }
    static String explain(TypedAtomMoleculeGraphR930.NodeSpec n){
        List<String> ids=n.parents;
        String x=ids.size()>0?ids.get(0):"",y=ids.size()>1?ids.get(1):"";
        double[] p=n.parametersCopy();
        switch(n.operator){
            case IDENTITY:return "保留 "+x;
            case ADD:return x+" + "+y;
            case RESIDUAL:case SUBTRACT:return x+" − "+y;
            case MULTIPLY:return x+" × "+y;
            case SAFE_DIVIDE:return x+" ÷ "+y+"，除数绝对值小于 10⁻⁹ 时保留缺值";
            case MINIMUM:return "取较小值（"+x+"，"+y+"）";
            case MAXIMUM:return "取较大值（"+x+"，"+y+"）";
            case ABS_DIFFERENCE:return "|"+x+" − "+y+"|";
            case SIGNED_PRODUCT:return "取 "+x+" 的符号，大小为 |"+x+" × "+y+"|";
            case MEAN:return "平均值（"+String.join("，",ids)+"）";
            case SUM:return String.join(" + ",ids);
            case LOG1P_ABS:return "ln(1 + |"+x+"|)";
            case SIGMOID:return "对 "+x+" 做 S 形逻辑变换";
            case CLIP:return "把 "+x+" 限制在 "+Arrays.toString(p);
            case ORTHOGONAL_RESIDUAL:return x+" − "+p[0]+" × "+y;
            case INTERACTION3:return String.join(" × ",ids);
            case CONSTANT:return "常量 "+Arrays.toString(p);
            case WEIGHTED_SUM:case WEIGHTED_MEAN:{
                StringBuilder sum=new StringBuilder();
                for(int k=0;k<p.length;k++){
                    if(k>0)sum.append(" + ");
                    sum.append('(').append(p[k]).append(" × ").append(ids.get(k)).append(')');
                }
                if(n.operator==TypedAtomMoleculeGraphR930.Operator.WEIGHTED_SUM)return sum.toString();
                return "（"+sum+"）÷ 权重绝对值之和";
            }
            case NUMERIC_TO_DOUBLE:return "把 "+x+" 转为实数";
            case PACK10:return "十维向量（"+String.join("，",ids)+"）";
            case SCALAR_MULTIPLY_VECTOR10:return x+" × "+y;
            case THRESHOLD_GE:return x+" ≥ "+y;
            case THRESHOLD_GT:return x+" > "+y;
            case THRESHOLD_LE:return x+" ≤ "+y;
            case CONDITIONAL:return "按 "+x+" 选择 "+y+" 或 "+ids.get(2);
            case REGIME_GATE:return "按状态 "+x+" 筛选 "+y+"，状态参数 "+Arrays.toString(p);
            case TEMPORAL_PATTERN:return "时序模式（"+String.join("，",ids)+"）";
            case RANK:return "按 "+x+" 排序";
            case TOP_K3:return "从 "+x+" 取排名前三的号码";
            case NORMALIZE_POSITIVE:return "对 "+x+" 做正值归一化";
            default:return n.operator.name()+"（"+String.join("，",ids)+"）";
        }
    }

    /** Only created for a verified, settled GRAPH_V3 point on a drill-down
     * page. Opening the detail never prepares a replacement snapshot. */
    static final class Origin {
        final FrozenCandidateAdapterR958.Frozen model;
        final String issue,base,input,record;
        final long captured;
        Origin(FrozenCandidateAdapterR958.Frozen f,String target,String previous,String features,String prediction,long at){
            model=f;issue=target;base=previous;input=features;record=prediction;captured=at;
        }
        private static String owner(SQLiteDatabase db,CancellationSignal signal,String table,String target){
            try(Cursor c=db.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name=?",new String[]{table},signal)){
                if(!c.moveToFirst())return null;
            }
            try(Cursor c=db.rawQuery("SELECT input_hash FROM "+table+" WHERE target_issue=? LIMIT 2",new String[]{target},signal)){
                if(!c.moveToFirst())return null;
                String found=c.getString(0);
                require(CalibrationInputR24.hash(found)&&!c.moveToNext());
                return found;
            }
        }
        String read(SQLiteDatabase db,CancellationSignal signal){
            long version=dataVersion(db,signal);
            String snapshot=null;
            for(String table:new String[]{GlobalResearchScheduleR932.PLAN,StagedResearchRosterR943.MANIFEST,StagedResearchRosterR943.TABLE}){
                String s=owner(db,signal,table,issue);
                if(s!=null){require(snapshot==null||snapshot.equals(s));snapshot=s;}
            }
            if(snapshot==null)return "缺少该期原始调度快照，无法核对原子输入。";
            String json,hash;
            try(Cursor c=db.rawQuery("SELECT CASE WHEN length(CAST(frozen_context AS BLOB)) BETWEEN 1 AND 262144 THEN frozen_context END,"+
                    "context_hash FROM "+FrozenCandidateAdapterR958.PREDRAW+
                    " WHERE target_issue=? AND candidate_id=? AND input_hash=? AND record_hash=? AND captured_at=? AND settled=1 LIMIT 2",
                    new String[]{issue,model.id,input,record,Long.toString(captured)},signal)){
                require(c.moveToFirst()&&c.getType(0)==Cursor.FIELD_TYPE_STRING&&c.getType(1)==Cursor.FIELD_TYPE_STRING);
                json=c.getString(0);hash=c.getString(1);require(!c.moveToNext());
            }
            require(version==dataVersion(db,signal));
            signal.throwIfCanceled();
            return render(json,hash,snapshot,signal);
        }
        private static long dataVersion(SQLiteDatabase db,CancellationSignal signal){
            try(Cursor c=db.rawQuery("PRAGMA data_version",null,signal)){
                require(c.moveToFirst());return c.getLong(0);
            }
        }

        // The proof in FrozenAccountR24 has already bound input to all 1,200
        // scores. Reconnect that input to this exact recipe and roster hash.
        // A matching program alone would not bind the atom values to the draw.
        private String render(String json,String hash,String snapshot,CancellationSignal signal){
            require(CalibrationInputR24.hash(hash)&&hash.equals(sha256(json)));
            Map<String,Object> x=StrictCanonicalJson.readContextObject(json);
            String pit=string(x,"pitHash"),revision=string(x,"revision");
            long when=number(x,"frozenAt");
            require((FrozenGraphContextCP4.REVISION.equals(revision)||FrozenGraphContextCP4.MATRIX_REVISION.equals(revision)
                    ||LongSummaryBindingsR80.CONTEXT_REVISION.equals(revision))
                    &&json.equals(StrictCanonicalJson.writeContext(x))
                    &&model.createdAt<=when&&when<=captured
                    &&issue.equals(x.get("target"))&&model.modelHash.equals(x.get("modelHash"))
                    &&model.structure.equals(x.get("freezeHash"))&&CalibrationInputR24.hash(pit)
                    &&sha256(snapshot+'|'+pit+'|'+hash).equals(input));
            List<AtomSpecCP4> specs=new ArrayList<>();
            for(Object row:list(x.get("specs"))){
                signal.throwIfCanceled();
                Map<String,Object> r=map(row);
                specs.add(AtomSpecCP4.fromRegistry(string(r,"atomId"),string(r,"specHash"),string(r,"specJson"),
                        string(r,"outputType"),Math.toIntExact(number(r,"minimumHistory")),string(r,"missingPolicy"),string(r,"state")));
            }
            var ast=model.ast;
            var program=CandidateCompilerR952.compile(ast,FeatureManifestR952.forAst(ast),specs);
            var fitted=model.model.modern();
            fitted.requireManifest(program.manifest);
            require(ast.graphSpec.modelKind==fitted.kind&&program.manifest.hash.equals(x.get("manifestHash"))
                    &&program.codeHash.equals(x.get("programHash"))&&fitted.normalizerHash.equals(x.get("normalizerHash")));
            Map<String,Object> atoms=map(x.get("atoms"));
            boolean summaryRevision=LongSummaryBindingsR80.CONTEXT_REVISION.equals(revision);
            boolean includesMatrices=summaryRevision||FrozenGraphContextCP4.MATRIX_REVISION.equals(revision);
            require(includesMatrices==x.containsKey("matrices")&&summaryRevision==x.containsKey("summaries"));
            Map<String,MatrixBindingsCP12.Frozen> matrices=includesMatrices?
                    MatrixBindingsCP12.fromCanonicalObject(x.get("matrices")):Collections.emptyMap();
            Map<String,LongSummaryBindingsR80.Frozen> summaries=summaryRevision?
                    LongSummaryBindingsR80.fromCanonicalObject(x.get("summaries")):Collections.emptyMap();
            require((summaryRevision?!summaries.isEmpty():includesMatrices==!matrices.isEmpty())
                    &&TargetIssueResolver.exact(base,issue).valid);
            Map<String,TypedAtomMoleculeGraphR930.Value> inputs=new TreeMap<>();
            StringBuilder b=new StringBuilder("第 ").append(issue).append(" 期 · 冻结输入\n")
                    .append(title(model)).append(" · ").append(ast.family.name())
                    .append("\n").append(outline(model));
            StringBuilder path=new StringBuilder("\n\n计算步骤");
            int insertAt=b.length();
            int seen=0;
            for(var n:ast.graphSpec.nodes){
                signal.throwIfCanceled();
                b.append("\n\n").append(n.qualifiedId()).append("  ");
                path.append("\n\n").append(n.qualifiedId()).append("  ");
                if(n.kind==TypedAtomMoleculeGraphR930.NodeKind.ATOM){
                    AtomSpecCP4 spec=program.specById(n.source);
                    var v=value(map(atoms.get(n.qualifiedId())),n.shape.elements(),when);
                    seen++;
                    inputs.put(n.qualifiedId(),v);
                    var matrix=matrices.get(n.qualifiedId());
                    var summary=summaries.get(n.qualifiedId());
                    if(matrix!=null){
                        String relation=transition(matrix.type,matrix.partition,matrix.metric,matrix.window,ast.position);
                        if(relation.isEmpty())path.append("矩阵 ").append(matrix.type).append(" · 取值 ").append(matrix.metric)
                                .append("\n窗口 ").append(matrix.window).append(" 期");
                        else path.append(relation);
                        path.append("\n冻结值  ").append(matrix.present?Double.toString(matrix.value):"缺值");
                        b.append("矩阵输入 · ").append(matrix.type)
                            .append("\n窗口 ").append(matrix.window).append(" 期 · 截至 ").append(matrix.throughIssue)
                            .append("\n分区 ").append(matrix.partition)
                            .append("\n指标 ").append(matrix.metric)
                            .append("\n矩阵版本 ").append(matrix.version)
                            .append("\n矩阵回执 ").append(matrix.lastReceipt)
                            .append("\n绑定节点 ");
                    }else if(summary!=null){
                        path.append("长期摘要 ").append(summary.ref.metric).append(" · ").append(summary.ref.window).append(" 期");
                        b.append("长期摘要 · ").append(summary.ref.metric).append(" · 第 ").append(spec.position).append(" 位")
                            .append("\n窗口 ").append(summary.ref.window).append(" 期 · 批次 ").append(summary.ref.epochHash)
                            .append("\n绑定节点 ");
                    }else {
                        path.append(atomLabel(spec)).append(" · 第 ").append(spec.position).append(" 位");
                        b.append(atomLabel(spec)).append(" · 第 ").append(spec.position).append(" 位\n");
                    }
                    b.append(spec.atomId).append("\n")
                        .append(spec.family).append(" · ").append(spec.transform)
                        .append("\n规格 ").append(StrictCanonicalJson.writeAtom(StrictCanonicalJson.readAtomObject(spec.canonicalSpec).get("params")))
                        .append("\n截至 ").append(v.maxSourceIssue).append(" · 输入 ");
                    for(int i=0;i<v.size();i++){
                        if(i!=0)b.append(" / ");
                        b.append(v.present(i)?Double.toString(v.get(i)):"缺值");
                    }
                }else{
                    path.append("= ").append(explain(n));
                    b.append(n.semantic).append(" ← ").append(String.join("、",n.parents));
                    double[] parameters=n.parametersCopy();
                    if(parameters.length>0)b.append("  参数 ").append(Arrays.toString(parameters));
                }
            }
            require(seen==atoms.size());
            MatrixBindingsCP12.validateFrozen(program,issue,base,when,matrices,inputs);
            LongSummaryBindingsR80.validateFrozen(program,issue,when,summaries,inputs);
            path.append("\n\n以上是当期冻结的计算步骤。条件概率是模型输入，不能作为该策略的已结命中率。")
                    .append("\n\n逐项核对原始输入");
            b.insert(insertAt,path);
            for(var e:ast.graphSpec.experts){
                b.append("\n\n专家 · 第 ").append(e.position).append(" 位\n父图 ").append(e.freezeHash)
                        .append("\n模型 ").append(e.modelHash);
            }
            if(!ast.graphSpec.featureOutputIds.isEmpty())
                b.append("\n\n特征顺序 ").append(String.join(" → ",ast.graphSpec.featureOutputIds));
            if(!ast.graphSpec.outputId.isEmpty())b.append("\n图输出 ").append(ast.graphSpec.outputId);
            b.append("\n\n计算程序 ").append(program.codeHash).append("\n历史前缀 ").append(pit)
                    .append("\n冻结上下文 ").append(hash).append("\n输入摘要 ").append(input);
            return b.toString();
        }
        private TypedAtomMoleculeGraphR930.Value value(Map<String,Object> row,int width,long at){
            String last=string(row,"maxSourceIssue"),source=string(row,"sourceHash");
            long available=number(row,"availableAt");
            List<?> values=list(row.get("values")),flags=list(row.get("present"));
            require(TargetIssueResolver.isValid(last)&&last.compareTo(issue)<0&&available<=at
                    &&values.size()==width&&flags.size()==width&&width>0&&width<=10);
            double[] v=new double[width];boolean[] present=new boolean[width];
            for(int i=0;i<width;i++){
                require(flags.get(i) instanceof Boolean&&values.get(i) instanceof String);
                present[i]=(Boolean)flags.get(i);
                v[i]=Double.parseDouble((String)values.get(i));
                require(Double.isFinite(v[i])&&(present[i]||v[i]==0)&&Double.toHexString(v[i]).equals(values.get(i)));
            }
            var result=new TypedAtomMoleculeGraphR930.Value(v,present,last,available,0,source);
            require(result.valueHash.equals(row.get("valueHash")));
            return result;
        }
    }

    private static String atomLabel(AtomSpecCP4 s){
        switch(s.family){
            case "LONG_FREQUENCY_R80":return "长期频率";
            case "LONG_ENTROPY_R80":return "长期信息熵";
            case "LAG_DIGIT_EQ":return "滞后值比较";
            case "DELTA_NUMERIC":return "跨期差分";
            case "DIRECTION":return "差分方向";
            case "FREQUENCY":return "出现频率";
            case "OMISSION_RATE":return "遗漏比例";
            case "ROLLING_VARIANCE_INDICATOR":return "指示变量方差";
            case "FREQUENCY_SLOPE":return "频率斜率";
            case "GAP_LAST_GAP":return "最近间隔";
            case "GAP_MEAN_GAP":return "平均间隔";
            case "GAP_VAR_GAP":return "间隔方差";
            case "GAP_GAP_Z":return "间隔标准分";
            case "OMISSION":return "遗漏期数";
            case "TRANSITION_P1":return "相邻期转移";
            case "MARKOV_SCORE":return s.mathSpec.order==2?"二阶马尔可夫转移":"一阶马尔可夫转移";
            case "PERIODICITY":return "周期关联";
            case "ENTROPY":return "信息熵";
            case "ROLLING_MEAN_DIGIT":return "滑动均值";
            case "ROLLING_VARIANCE_DIGIT":return "滑动方差";
            case "CONDITIONAL_ENTROPY":return "条件熵";
            case "MUTUAL_INFORMATION":return "互信息";
            case "HOT_COLD_Z":return "双窗频率标准分";
            case "DRIFT_JS":return "分布漂移 · JS 散度";
            case "DRIFT_PSI":return "分布漂移 · 稳定性指标";
            case "REGIME_SCORE":return "状态评分";
            case "RESIDUAL_MEAN_TEMPLATE":return "预测残差均值";
            case "LOSS_STREAK_TEMPLATE":return "连续未中次数";
            case "CONFIDENCE_TEMPLATE":return "预测置信度";
            case "STRATEGY_DISAGREEMENT_TEMPLATE":return "策略分歧";
            default:return "原子";
        }
    }
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("FROZEN_GRAPH_ORIGIN");}
    @SuppressWarnings("unchecked")
    private static Map<String,Object> map(Object value){require(value instanceof Map);return (Map<String,Object>)value;}
    private static List<?> list(Object value){require(value instanceof List);return (List<?>)value;}
    private static String string(Map<String,Object> row,String key){Object v=row.get(key);require(v instanceof String);return (String)v;}
    private static long number(Map<String,Object> row,String key){
        Object v=row.get(key);require(v instanceof Long||v instanceof Integer);return ((Number)v).longValue();
    }
}
