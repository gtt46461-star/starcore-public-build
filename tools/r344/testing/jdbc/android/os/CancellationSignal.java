package android.os;

/** Host-only Android query cancellation state. Does not emulate Android IO timing. */
public final class CancellationSignal {
    public interface OnCancelListener { void onCancel(); }
    private boolean cancelled;
    private OnCancelListener listener;
    public synchronized boolean isCanceled(){return cancelled;}
    public void cancel(){
        OnCancelListener callback;
        synchronized(this){
            if(cancelled)return;
            cancelled=true;
            callback=listener;
        }
        if(callback!=null)callback.onCancel();
    }
    public void setOnCancelListener(OnCancelListener callback){
        synchronized(this){
            if(listener==callback)return;
            listener=callback;
            if(!cancelled)return;
        }
        if(callback!=null)callback.onCancel();
    }
    public void throwIfCanceled(){if(isCanceled())throw new OperationCanceledException();}
}
