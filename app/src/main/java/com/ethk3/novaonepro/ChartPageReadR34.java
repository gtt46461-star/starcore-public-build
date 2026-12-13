package com.ethk3.novaonepro;

import android.os.CancellationSignal;
import android.os.Handler;
import android.os.OperationCanceledException;

/** Each chart has its own read deadline. Closing the page cancels the active read. */
final class ChartPageReadR34 {
    private ChartPageReadR34() {}

    interface Read<T> {
        T run(CancellationSignal signal);
    }

    static <T> T read(CancellationSignal page, Handler timer, long timeoutMs, Read<T> reader) {
        page.throwIfCanceled();
        CancellationSignal item = new CancellationSignal();
        Runnable deadline = item::cancel;
        page.setOnCancelListener(item::cancel);
        long started = android.os.SystemClock.elapsedRealtime();
        try {
            if (timeoutMs <= 0 || !timer.postDelayed(deadline, timeoutMs))
                throw new OperationCanceledException();
            item.throwIfCanceled();
            T value = reader.run(item);
            page.throwIfCanceled();
            if (android.os.SystemClock.elapsedRealtime() - started >= timeoutMs) item.cancel();
            item.throwIfCanceled();
            return value;
        } finally {
            timer.removeCallbacks(deadline);
            page.setOnCancelListener(null);
        }
    }

    static ResearchVisualDataR82.Panel panel(CancellationSignal page, Handler timer,
            long timeoutMs, Read<ResearchVisualDataR82.Panel> reader,
            ResearchVisualDataR82.Panel timedOut) {
        try {
            return read(page, timer, timeoutMs, reader);
        } catch (OperationCanceledException stopped) {
            page.throwIfCanceled();
            if ("READ_TIMEOUT".equals(timedOut.status)) return timedOut;
            return new ResearchVisualDataR82.Panel(timedOut.page,timedOut.title,timedOut.kind,
                    timedOut.source,timedOut.window,timedOut.note,"READ_TIMEOUT",null,null);
        } catch (RuntimeException failure) {
            page.throwIfCanceled();
            return new ResearchVisualDataR82.Panel(timedOut.page,timedOut.title,timedOut.kind,
                    timedOut.source,timedOut.window,"读取失败，刷新重试。" + failure.getClass().getSimpleName(),
                    "READ_ERROR",null,null);
        }
    }
}
