package com.ethk3.novaonepro;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.widget.TextView;
import com.ethk3.novaonepro.strategyv2.ResearchGraphSpecsR30R1;

/** The small fixed header glyph is metadata. It never counts as a data mark. */
final class ChartHeadingR17 {
    private ChartHeadingR17() {}
    static final class Header {
        final String kind, title;
        Header(String kind,String title) { this.kind = kind; this.title = title; }
    }
    static Header lookup(String id) {
        for (ResearchGraphSpecsR30R1.Spec s : ResearchGraphSpecsR30R1.ALL)
            if (s.id.equals(id)) return new Header(s.kind, s.title);
        switch (id) {
            case "p01_three_scores": return new Header("TRIPLE", "三类评估");
            case "p02_generation_holdout": return new Header("LINE3", "代际留出对照");
            case "p03_evolution_events": return new Header("STACK", "进化事件");
            case "p04_seven_counters": return new Header("LINES", "七项计数");
            case "p05_lineage": return new Header("GRAPH", "策略谱系");
            case "p06_idea_survival": return new Header("BAR", "思路存活");
            case "p07_funnel": return new Header("BAR", "策略筛选");
            case "p08_bss": return new Header("LINE", "Brier 技能评分");
            case "p09_rolling200": return new Header("LINE", "滚动 200 期");
            case "p10_train_holdout_loss": return new Header("LINES", "训练与留出损失");
            case "p11_eprocess": return new Header("BAR", "独立证据");
            case "p12_mainline_weight": return new Header("LINE", "主链参与权重");
            case "p13_runtime_health": return new Header("BAR", "运行健康");
            case "p14_atom_scores": return new Header("BAR", "原子评分");
            case "p15_paired_improvement_r30": return new Header("LINE", "代际提升");
            case "p16_capability_coverage_r30": return new Header("STACK", "能力覆盖");
            case "r83_act_hit": return new Header("LINE", "探索影子命中率");
            case "r83_action_candles": return new Header("CANDLE", "探索影子模拟资金");
            case "r83_algorithm_all": return new Header("BAR", "全部算法逐期榜");
            case "r83_algorithm_rank": return new Header("BAR", "冻结观察榜");
            case "r83_all_hit": return new Header("LINE", "全部影子命中率");
            case "r83_best_curve": return new Header("LINE", "事后最佳曲线");
            case "r83_brier20": return new Header("LINE", "滚动 20 期 Brier");
            case "r83_calibration": return new Header("RELIABILITY", "概率校准");
            case "r83_hot_cold": return new Header("BAR", "号码冷热");
            case "r83_number_candles": return new Header("CANDLE", "号码 K 线");
            case "r83_number_line": return new Header("LINE", "号码轨迹");
            case "r83_omission_heat": return new Header("HEATMAP", "号码遗漏");
            case "status": return new Header("STATUS", "当前状态");
            default: return new Header("STATUS",id);
        }
    }
    static void attach(TextView title, String id, ResearchVisualDataR82.Panel panel) {
        Header spec = lookup(id);
        boolean noTitle = panel.title.isEmpty() || id.equals(panel.title);
        String caption = noTitle ? spec.title : panel.title;
        if (!id.equals(caption) && !caption.startsWith(id + " ")) caption = id + "  " + caption;
        title.setText(caption);
        title.setContentDescription(caption + "，" + (panel.canDraw() ? "有可绘数据" : "状态 " + panel.status));
        float density = title.getResources().getDisplayMetrics().density;
        int side = Math.round(24 * density);
        Drawable icon = new Glyph(panel.canDraw() ? panel.kind : spec.kind);
        icon.setBounds(0, 0, side, side);
        title.setCompoundDrawablePadding(Math.round(8 * density));
        title.setCompoundDrawablesRelative(icon, null, null, null);
    }

    private static final class Glyph extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final String kind;
        Glyph(String kind) {
            this.kind = kind;
            paint.setColor(Color.rgb(101,216,206));
            paint.setStrokeWidth(2);
            paint.setStrokeCap(Paint.Cap.ROUND);
        }
        @Override public void draw(Canvas c) {
            int save = c.save();
            c.translate(getBounds().left, getBounds().top);
            c.scale(getBounds().width()/24f, getBounds().height()/24f);
            paint.setStyle(Paint.Style.FILL);
            switch (kind) {
                case "STATUS":
                    paint.setStyle(Paint.Style.STROKE);
                    c.drawCircle(12,12,9,paint);
                    c.drawLine(12,11,12,17,paint);
                    c.drawPoint(12,7,paint);
                    break;
                case "GRAPH":
                    c.drawLine(5,7,18,12,paint); c.drawLine(18,12,8,19,paint);
                    c.drawCircle(5,7,3,paint); c.drawCircle(18,12,3,paint); c.drawCircle(8,19,3,paint);
                    break;
                case "RELIABILITY":
                    c.drawLine(3,21,21,3,paint);
                    c.drawCircle(6,11,2.5f,paint); c.drawCircle(16,15,2.5f,paint);
                    break;
                case "HEATMAP":
                    for (int x=2;x<21;x+=7) for(int y=2;y<21;y+=7)
                        c.drawRect(x,y,x+5,y+5,paint);
                    break;
                case "STACK": case "BAR": case "TRIPLE": case "CANDLE":
                    c.drawRect(3,12,7,20,paint); c.drawRect(10,5,14,20,paint); c.drawRect(17,9,21,20,paint);
                    break;
                default:
                    c.drawLine(3,17,9,8,paint); c.drawLine(9,8,14,14,paint); c.drawLine(14,14,21,4,paint);
            }
            c.restoreToCount(save);
        }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        @Override public void setAlpha(int a) { paint.setAlpha(a); invalidateSelf(); }
        @Override public void setColorFilter(ColorFilter f) { paint.setColorFilter(f); invalidateSelf(); }
    }
}
