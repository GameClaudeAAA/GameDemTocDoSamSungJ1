package android.content.pm;

// Compile-time stub for the hidden framework interface. At runtime the
// framework's own class is loaded first, so this body is never used.
public interface IPackageStatsObserver extends android.os.IInterface {
    public static abstract class Stub extends android.os.Binder implements IPackageStatsObserver {
        public Stub() { }
        public android.os.IBinder asBinder() { return this; }
    }
    void onGetStatsCompleted(PackageStats pStats, boolean succeeded) throws android.os.RemoteException;
}
