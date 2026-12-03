package com.ethk3.novaonepro;

import com.ethk3.novaonepro.ResearchVisualDataR82.Edge;
import com.ethk3.novaonepro.ResearchVisualDataR82.Panel;
import com.ethk3.novaonepro.ResearchVisualDataR82.Point;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public final class R344B08MatrixContractTest {
    private static final double MISSING = Double.NaN;

    private static Panel panel(String kind, Point point) {
        return new Panel("charts","sample",kind,"original","window","","READY",
                Collections.singletonList(point),Collections.emptyList());
    }

    @Test public void finiteSamplesFollowTheSelectedDrawingKind() {
        Point bounds = new Point("sample",MISSING,-1,1,2,"");
        Point expected = new Point("sample",MISSING,MISSING,MISSING,2,"",MISSING,0);
        assertFalse(panel("LINE",bounds).canDraw());
        assertFalse(panel("CANDLE",bounds).canDraw());
        assertEquals(1,panel("TRIPLE",expected).finitePointCount);
        assertTrue(panel("LINE3",expected).canDraw());
        assertTrue(panel("CANDLE",new Point("c",-1,-2,0,2,"",-1)).canDraw());
        assertFalse(panel("CANDLE",new Point("c",-1,-2,MISSING,2,"",-1)).canDraw());
        assertTrue(panel("LINE",new Point("zero",0,MISSING,MISSING,0,"")).canDraw());
        assertFalse(panel("HEATMAP",bounds).canDraw());
        assertFalse(panel("STATUS",expected).canDraw());
        assertFalse(panel("RELIABILITY",new Point("invalid",1,MISSING,MISSING,4,"")).canDraw());
        assertTrue(panel("RELIABILITY",new Point("bin:0.4",0,MISSING,MISSING,4,"")).canDraw());
    }

    @Test public void onlyEdgesBetweenExistingNodesCountAsTopology() {
        List<Edge> edges = Arrays.asList(new Edge("a","b","actual"),new Edge("a","c","absent"));
        Panel noNodes = new Panel("research","graph","GRAPH","source","","","READY",
                Collections.emptyList(),edges);
        assertFalse(noNodes.canDraw());
        assertEquals(0,noNodes.drawableEdges);
        List<Point> nodes = Arrays.asList(new Point("a",MISSING,MISSING,MISSING,-1,""),
                new Point("b",MISSING,MISSING,MISSING,-1,""));
        Panel graph = new Panel("research","graph","GRAPH","source","","","READY",nodes,edges);
        assertTrue(graph.canDraw());
        assertEquals(2,graph.drawableNodes);
        assertEquals(1,graph.drawableEdges);
        assertEquals(0,graph.finitePointCount);
        assertFalse(new Panel("research","timeout","GRAPH","source","","","READ_TIMEOUT",nodes,edges).canDraw());
    }
}
