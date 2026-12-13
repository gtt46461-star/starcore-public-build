package android.os;

public final class OperationCanceledException extends RuntimeException {
    public OperationCanceledException(){super("Operation cancelled");}
    public OperationCanceledException(String message){super(message);}
}
