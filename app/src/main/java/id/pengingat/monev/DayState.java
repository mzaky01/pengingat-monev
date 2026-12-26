package id.pengingat.monev;

import android.content.Context;

import id.pengingat.monev.core.Plan;

/** Ringkasan status hari ini, dipakai beranda, widget, dan alarm. */
final class DayState {
    String today, title, sub, next, chipBold, chipRest;
    /** "Masuk lagi Senin, 28 Desember" di hari libur; selain itu null. */
    String back;
    int kind, status;
    /** true = hari kerja dan belum absen. */
    boolean pending;
    /** true = sudah diisi (latar senyum). */
    boolean done;

    static DayState of(Context c, long now) {
        DayState s = new DayState();
        Plan.Config cfg = Store.config(c);
        s.today = Plan.dateKey(now);
        s.kind = cfg.kind(s.today);
        s.status = Store.status(c, s.today);
        String raw = Store.raw(c, s.today);
        if (s.status == Plan.S_DONE) {
            long t = 0;
            try { t = Long.parseLong(Store.part(raw, 2)); } catch (NumberFormatException ignored) { }
            s.done = true;
            s.title = "Sudah diisi";
            s.chipBold = "Sudah diisi";
            s.chipRest = t > 0 ? Plan.fmtClock(t).replace(':', '.') : "";
            s.sub = Store.describeDone(raw);
        } else if (s.status == Plan.S_SKIP) {
            s.title = s.chipBold = "Libur";
            s.chipRest = "";
            s.sub = "Tidak ada pengingat hari ini.";
        } else if (s.kind == Plan.K_HOLIDAY) {
            Plan.Holiday h = cfg.holidays.get(s.today);
            s.title = s.chipBold = "Libur";
            s.chipRest = h != null ? h.name : "";
            s.sub = "Hari libur, tidak perlu mengisi Monev.";
        } else if (s.kind == Plan.K_OFF) {
            s.title = s.chipBold = Plan.dow(s.today) >= 5 ? "Akhir pekan" : "Jadwal libur";
            s.chipRest = "";
            s.sub = "Tidak perlu mengisi Monev hari ini.";
        } else if (s.kind == Plan.K_ENDED) {
            s.title = s.chipBold = "Magang selesai";
            s.chipRest = "";
            s.sub = "Periode magang sudah lewat.";
        } else if (s.kind == Plan.K_BEFORE) {
            s.title = s.chipBold = "Belum mulai";
            s.chipRest = "";
            s.sub = "Cek tanggal mulai di pengaturan.";
        } else {
            s.pending = true;
            long left = Plan.deadline(s.today) - now;
            s.title = s.chipBold = "Belum diisi";
            s.chipRest = left > 0 ? "sisa " + Plan.fmtRemaining(left) : "batas lewat";
            s.sub = s.kind == Plan.K_UNSURE ? "Data libur hari ini belum terbaca" : "Batas 23.59 WIB";
        }
        if (s.libur()) s.back = backText(cfg, s.today);
        Plan.Event e = Plan.nextReminder(cfg, now, Store.lookup(c), Store.snooze(c));
        if (e != null) {
            String when = Plan.dateKey(e.time).equals(s.today) ? Plan.fmtClock(e.time).replace(':', '.')
                    : Plan.shortDate(Plan.dateKey(e.time));
            s.next = "Pengingat berikutnya " + when;
        } else {
            s.next = "Tidak ada pengingat terjadwal";
        }
        return s;
    }

    /** Hari ini libur menurut MagangHub (atau tanda libur dari versi lama) dan tidak ada laporan yang tercatat. */
    boolean libur() { return status == Plan.S_SKIP || status == Plan.S_NONE && Plan.isOff(kind); }

    private static String backText(Plan.Config cfg, String today) {
        String d = Plan.nextWork(cfg, today);
        if (d == null) return null;
        String l = Plan.longDate(d);
        return "Masuk lagi " + l.substring(0, l.lastIndexOf(' '));
    }

    /** Hari kerja berturut-turut yang sudah diisi, mundur dari hari ini (hari ini dihitung kalau sudah). */
    static int streak(Context c, long now) {
        Plan.Config cfg = Store.config(c);
        String today = Plan.dateKey(now);
        String install = Sync.trackedFrom(c, today); // ikut riwayat Monev yang sudah tersinkron
        String d = today;
        int n = 0;
        for (int i = 0; i < 400; i++, d = Plan.addDays(d, -1)) {
            if (d.compareTo(install) < 0) break;
            int st = Store.status(c, d);
            if (st == Plan.S_DONE) { n++; continue; }
            if (st == Plan.S_SKIP) continue;
            int k = cfg.kind(d);
            if (k == Plan.K_OFF || k == Plan.K_HOLIDAY) continue;
            if (k == Plan.K_BEFORE) break;
            if (d.equals(today)) continue; // hari ini belum: rantai belum putus
            break;
        }
        return n;
    }
}
