package id.pengingat.monev;

import android.app.Application;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;


import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class App extends Application {
    public interface Listener { void onStateChanged(); }

    static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final List<WeakReference<Listener>> LISTENERS = new ArrayList<WeakReference<Listener>>();

    @Override
    public void onCreate() {
        super.onCreate();
        Store.init(this);
        Notifs.ensureChannels(this);
        Scheduler.reschedule(this);
    }

    /** Dipanggil di thread utama. */
    static void listen(Listener l) {
        LISTENERS.add(new WeakReference<Listener>(l));
    }

    static void unlisten(Listener l) {
        Iterator<WeakReference<Listener>> it = LISTENERS.iterator();
        while (it.hasNext()) {
            Listener x = it.next().get();
            if (x == null || x == l) it.remove();
        }
    }

    /** Status berubah: jadwalkan ulang, perbarui widget, dan layar yang terbuka. Aman dari thread mana pun. */
    static void changed(Context c) {
        Context app = c.getApplicationContext();
        Scheduler.reschedule(app);
        StatusWidget.updateAll(app);
        MAIN.post(new Runnable() {
            @Override
            public void run() {
                for (WeakReference<Listener> w : new ArrayList<WeakReference<Listener>>(LISTENERS)) {
                    Listener l = w.get();
                    if (l != null) l.onStateChanged();
                }
            }
        });
    }
}
