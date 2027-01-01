package com.local.waylith.port;

import android.content.*;
import android.os.*;
import java.util.Arrays;
import java.util.UUID;
import org.json.JSONObject;

/** A private service binding transfers a single input. Only a random ticket goes through the file queue. */
final class SteamGuardBridge {
    private static final String NAME = "com.local.waylith.port.guard";
    private static final GuardMailbox box = new GuardMailbox();
    private static final int SUBMIT = IBinder.FIRST_CALL_TRANSACTION;

    static byte[] consume(String ticket) { return box.take(ticket, SystemClock.elapsedRealtime()); }
    static void stop() { box.clear(); }

    static IBinder receiver(Context app) {
        Handler main = new Handler(Looper.getMainLooper());
        return new Binder() {
            @Override protected boolean onTransact(int what, Parcel data, Parcel reply, int flags) throws RemoteException {
                if (what != SUBMIT) return super.onTransact(what, data, reply, flags);
                if (Binder.getCallingUid() != android.os.Process.myUid() || reply == null) return false;
                data.enforceInterface(NAME);
                byte[] value = data.createByteArray();
                if (value == null) return false;
                String ticket = UUID.randomUUID().toString().replace("-", "");
                boolean queued = false;
                try {
                    if (box.offer(ticket, value, SystemClock.elapsedRealtime())) {
                        JSONObject request = new JSONObject().put("cmd", "guard_input")
                                .put("ticket", ticket).put("expires", System.currentTimeMillis() + GuardMailbox.TTL);
                        queued = LauncherBackend.sendWorkshopCommand(app, request);
                        if (queued) main.postDelayed(() -> box.discard(ticket), GuardMailbox.TTL);
                    }
                } catch (Exception ignored) {
                    // Never log the parcel or its contents.
                } finally {
                    if (!queued) box.discard(ticket);
                    Arrays.fill(value, (byte)0);
                }
                reply.writeInt(queued ? 1 : 0);
                return true;
            }
        };
    }

    static void submit(Context context, byte[] value) {
        Context app = context.getApplicationContext();
        Handler main = new Handler(Looper.getMainLooper());
        class Delivery implements ServiceConnection, Runnable {
            boolean bound, done;
            void finish(boolean ok) {
                if (done) return;
                done = true;
                main.removeCallbacks(this);
                Arrays.fill(value, (byte)0);
                if (bound) {
                    try { app.unbindService(this); } catch (IllegalArgumentException ignored) {}
                }
                if (!ok) android.widget.Toast.makeText(app, "工坊未收到输入，请重新连接后再试", android.widget.Toast.LENGTH_SHORT).show();
            }
            public void run() { finish(false); }
            @Override public void onServiceDisconnected(ComponentName name) { finish(false); }
            @Override public void onServiceConnected(ComponentName name, IBinder service) {
                if (done) return;
                Parcel data = Parcel.obtain(), reply = Parcel.obtain();
                boolean success = false;
                try {
                    data.writeInterfaceToken(NAME);
                    data.writeByteArray(value);
                    success = service.transact(SUBMIT, data, reply, 0) && reply.readInt() == 1;
                } catch (Exception ignored) {
                    // Stopped or disconnected workshop.
                } finally { data.recycle(); reply.recycle(); finish(success); }
            }
        }
        Delivery delivery = new Delivery();
        try { delivery.bound = app.bindService(new Intent(app, WorkshopService.class), delivery, 0); }
        catch (RuntimeException ignored) {}
        if (!delivery.bound) delivery.finish(false);
        else main.postDelayed(delivery, 4000);
    }
}
