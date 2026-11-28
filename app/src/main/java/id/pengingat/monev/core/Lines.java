package id.pengingat.monev.core;

/**
 * Semua kalimat Mei Lin di satu tempat (murni Java supaya bisa diuji: tidak ada duplikat, tidak ada kata terlarang).
 * Kalimat diurutkan per pose dan per tingkat; pemilihnya ada di Bag dan MeiLin.
 */
public final class Lines {
    private Lines() {}

    public static final String[][][] PENDING = {
        { // Kalem
            {"Monev hari ini belum diisi, ya.", "Nanti malam jangan sampai lupa Monev.", "Kalau sempat, isi Monev sekarang saja.", "Semangat hari ini. Monev jangan terlupa.", "Pengingat ada di sini, ya. Monev belum diisi."},
            {"Sudah waktunya. Monev-nya diisi, ya.", "Jangan ditunda terlalu lama, ya.", "Masih ada waktu. Isi pelan-pelan saja.", "Kalau sudah luang, isi Monev, ya.", "Monev menunggu, tapi nggak buru-buru."},
            {"Monev belum diisi juga.", "Isi Monev dulu, biar tenang, ya.", "Sebentar saja. Monev dulu, ya.", "Monev masih kosong. Yuk, isi sekarang.", "Pelan-pelan, tapi mulai ya."},
            {"Sudah hampir tengah malam. Isi sekarang, ya.", "Waktunya tinggal sedikit. Monev dulu, ya.", "Tinggal sebentar lagi. Isi Monev sekarang.", "Sebelum tengah malam, Monev dulu, ya."},
        },
        { // Normal
            {"Monev hari ini jangan lupa.", "Nanti malam jangan sampai lupa lagi.", "Isi sekarang, biar malamnya tenang.", "Semangat! Tapi Monev jangan sampai lupa.", "Pantau dulu hari ini. Monev masih kosong."},
            {"Monev-nya udah belum? Aku nanya serius.", "Masih belum diisi. Hmph.", "Jangan pura-pura lupa.", "Monev belum. Aku cuma ingatkan, lho.", "Ayo, jangan tunggu mepet."},
            {"Jam segini Monev belum diisi. Ayo isi sekarang.", "Kamu tahu harus ngapain.", "Monev belum diisi. Aku ngomel nih.", "Sudah agak malam, Monev belum diisi.", "Aku mulai gelisah nih. Isi Monev, ya."},
            {"Sebentar lagi 23.59! Isi sekarang!", "Gawat, waktunya mepet. Buka Monev!", "Jangan sampai bolong lagi. Cepat!", "Detik-detik terakhir! Buka Monev!", "Tinggal sedikit lagi, ayo isi!"},
        },
        { // Galak
            {"Monev. Hari ini. Jangan lupa.", "Aku pantau dari sini, lho.", "Isi pagi-pagi, jangan tunggu disuruh.", "Hari ini Monev. Catat di kepalamu.", "Awas lupa. Aku mengawasi."},
            {"Masih belum juga? Serius?", "Isi sekarang, sebelum aku ngomel.", "Sudah waktunya, lho. Masih santai?", "Monev belum diisi. Aku lihat, lho.", "Mau kutunggu sampai kapan?"},
            {"ISI MONEV. Sekarang.", "Mau bolong lagi? Jangan, ya!", "Aku nggak mau ngomong sebelum diisi.", "Ini sudah malam. Monev mana?", "Jangan buat aku ngomel lagi."},
            {"23.59 tinggal sebentar! SEKARANG!", "Kalau bolong, aku nggak mau tahu!", "Cepat buka Monev! Cepat!", "Waktu hampir habis. ISI!", "Jangan sampai bolong. Sekarang!"},
        },
    };

    public static final String[][] DONE = {
        {"Tercatat. Terima kasih, ya.", "Aman hari ini. Istirahat yang cukup.", "Sudah beres. Kerja bagus.", "Sudah tercatat. Tenang sekarang.", "Terima kasih. Hari ini aman."},
        {"Tercatat. Besok jangan bikin aku ngomel.", "Aman. Hari ini aku nggak perlu ngomel.", "Gitu dong. Kan nggak susah.", "Beres. Sekarang aku bisa santai.", "Bagus. Kamu nggak bikin aku khawatir."},
        {"Akhirnya. Besok isi lebih cepat.", "Oke, tercatat. Jangan senang dulu.", "Hmph. Lumayan.", "Hmph. Akhirnya kelar.", "Oke, tercatat. Jangan diulang telat."},
    };

    public static final String[] HOLIDAY = {"Hari libur. Monev nggak perlu diisi.", "Libur. Istirahat yang benar.", "Tanggal merah. Monev libur hari ini.", "Hari libur nasional. Santai saja.", "Libur. Nggak ada yang perlu kamu isi.", "Selamat hari libur. Istirahat yang cukup.", "Hari ini kantor tutup. Monev ikut libur.", "Libur dulu dari Monev, ya.", "Nikmati liburmu. Aku jaga di sini.", "Libur begini, nggak usah mikir Monev."};
    public static final String[] WEEKEND = {"Akhir pekan. Monev libur, kamu juga.", "Hari ini nggak ada Monev. Aku santai dulu.", "Akhir pekan. Nggak ada Monev hari ini.", "Sabtu-Minggu itu waktunya istirahat.", "Hari ini bebas Monev. Nikmati.", "Akhir pekan, saatnya lepas penat.", "Monev libur. Kamu boleh santai.", "Nggak ada yang ditagih hari ini.", "Istirahat dulu. Monev lagi di hari kerja.", "Selamat akhir pekan!"};
    public static final String[] REST = {"Kantor libur, jadi aku istirahat dulu.", "Hari ini libur kantor. Santai saja.", "Hari ini ditandai kantor libur. Santai saja.", "Kantor libur, jadi Monev nggak perlu diisi.", "Libur kantor. Aku ikut istirahat.", "Tenang, hari ini nggak ada yang ditagih.", "Kantor libur. Nikmati harimu.", "Nggak perlu Monev hari ini. Istirahat, ya.", "Libur kantor itu waktunya santai.", "Hari ini kamu bebas. Aku juga."};
    public static final String[] DROWSY = {"Hoam... Monev libur, aku ngantuk.", "Libur gini enaknya ngantuk.", "Hoam... mataku berat. Libur, kan?", "Hmm... ngantuk. Untung hari ini libur.", "Hoam... aku mau rebahan.", "Libur bikin mataku berat...", "Mmh... hari libur, aku ngantuk.", "Hoam... jangan ajak aku mikir Monev.", "Aku mulai ngantuk... libur ini enak.", "Hoam... selamat istirahat."};


    /** Kalimat sentuh biasa (ketukan 1-3) per pose, 3 variasi. */
    public static final String[][] BASE = {
        {"Apa? Aku lagi mantau, lho.", "Iya, aku di sini.", "Monev dulu, baru ngobrol.", "Iya? Aku lagi jaga jam Monev.", "Hai. Monev-mu sudah kamu pikirkan?", "Aku di sini, kok. Santai saja.", "Ada yang bisa kubantu? Monev, misalnya.", "Pelan-pelan, tapi jangan sampai lupa Monev.", "Aku catat waktunya, kamu isi, ya.", "Tenang, aku yang ingatkan.", "Sudah makan? Jangan lupa Monev juga.", "Hari ini lancar? Semoga Monev-nya juga.", "Kalau sudah siap, buka Monev, ya.", "Aku masih jaga. Kamu kerja saja dulu.", "Ketuk kecil boleh. Isi Monev lebih baik."},                  // NETRAL
        {"Apa? Monev-mu masih kosong.", "Jangan alihkan topik.", "Hmph. Isi dulu.", "Kamu ketuk aku, tapi Monev-nya belum.", "Aku nggak marah. Cuma kesal sedikit.", "Isi dulu, baru boleh main sama aku.", "Monev kosong, kamu malah ketuk-ketuk.", "Hmph. Aku tahu Monev-mu belum.", "Jangan senyum-senyum. Isi dulu.", "Aku nunggu, lho. Dari tadi.", "Kamu pasti tahu aku mau bilang apa.", "Ketuk berapa kali pun, Monev nggak keisi sendiri.", "Aku cemberut sampai Monev terisi.", "Sebentar saja butuhnya. Kenapa belum?", "Hmph. Aku tetap di sini sampai diisi."},                         // CEMBERUT
        {"Jangan ketuk, buka Monev!", "Waktunya tinggal sedikit!", "Cepat, cepat!", "Waktunya mepet! Buka Monev!", "Jangan ketuk aku, ketuk Monev!", "Jam terus jalan! Isi sekarang!", "Aku deg-degan! Cepat isi!", "Sebentar saja. Ayo isi!", "Monev dulu, ngobrol nanti!", "Ya ampun, jam berapa ini?!", "Jangan sampai lewat 23.59!", "Aku nggak tenang. Isi, ya!", "Tinggal isi, lalu selesai!", "Cepat! Batasnya sebentar lagi!", "Aku panik beneran, lho!"},                        // PANIK
        {"Hehe, apa?", "Aman hari ini.", "Kerja bagus, ya.", "Hehe, ada apa?", "Monev sudah aman. Aku senang.", "Kamu hebat hari ini.", "Tenang, nggak ada yang perlu dikejar.", "Terima kasih sudah ingat.", "Hari ini beres. Tinggal santai.", "Aku senyum terus, nih.", "Besok kita ulang yang sama, ya.", "Kamu rajin. Aku senang.", "Ketuk lagi juga boleh, hehe.", "Semuanya tercatat. Tenang saja.", "Istirahat yang cukup, ya."},                                              // SENYUM
        {"Zzz...", "Zzz... mmh...", "Hmm... zzz..."},                                                     // TIDUR
        {"Akhir pekan. Monev libur.", "Santai saja hari ini.", "Apa? Aku lagi santai.", "Akhir pekan! Aku santai dulu.", "Hari ini bebas Monev. Nikmati, ya.", "Aku lagi leyeh-leyeh. Kamu juga, ya.", "Nggak ada yang perlu dikejar hari ini.", "Akhir pekan itu waktunya diam sebentar.", "Aku nonton awan dulu.", "Teh hangat, lalu rebahan. Cocok.", "Kamu sudah istirahat hari ini?", "Pekerjaan kantor tinggalkan dulu, ya.", "Akhir pekan itu hakmu, lho.", "Aku siaga lagi di hari kerja nanti.", "Hari ini cukup nyantai saja.", "Kalau bosan, jalan-jalan sebentar.", "Monev kembali di hari kerja. Hari ini libur."},                    // SANTAI
        {"Aku bingung. Login lagi dulu, ya.", "Aku nggak bisa ngecek Monev-mu.", "Eh? Sesinya habis.", "Aku belum bisa lihat Monev-mu. Login dulu, ya.", "Login sekali saja, setelah itu aku jaga sendiri.", "Tanpa login, aku buta soal Monev-mu.", "Aku bingung. Statusnya nggak kelihatan.", "Tolong login dulu. Habis itu aku tenang.", "Sesi habis, jadi aku nggak tahu apa-apa.", "Tombol Login ada di bawah, ya.", "Aku mau bantu, tapi harus login dulu.", "Sebentar saja login-nya. Aku tunggu.", "Aku nggak bisa ngecek kalau belum login.", "Login dulu, baru aku bisa ingatkan dengan benar.", "Eh? Aku nggak bisa lihat statusnya."},     // BINGUNG
        {"Libur, kok. Aku istirahat dulu.", "Hari ini nggak ada Monev.", "Ssst, aku lagi istirahat.", "Libur hari ini. Aku istirahat dulu.", "Kantor tutup, Monev ikut libur.", "Ssst, aku lagi rehat.", "Nggak ada yang perlu diisi hari ini.", "Hari libur itu waktunya santai.", "Aku lagi mengisi tenaga.", "Tenang, hari ini nggak ada tugas Monev.", "Libur ya libur. Nikmati.", "Aku rebahan dulu, ya.", "Kamu juga istirahat, ya.", "Aku lagi diam. Tapi boleh kok kamu ketuk.", "Hari ini aman, nggak ada yang ditagih.", "Tarik napas dulu. Sudah libur.", "Aku istirahat dengan tenang di sini."},      // ISTIRAHAT
        {"Hoam... libur, aku ngantuk.", "Hmm? Ada apa?", "Aku mau diam dulu, ya.", "Hoam... mataku berat.", "Hmm... aku mau merem sebentar.", "Maaf, aku ngantuk.", "Ngantuk banget... tapi aku dengar kok.", "Hoam... ada apa?", "Kepalaku mulai terkulai...", "Aku nggak tidur. Cuma merem.", "Selimut mana, ya?", "Hoam... libur memang bikin ngantuk.", "Pelan-pelan saja ngobrolnya, ya.", "Hmm... apa tadi?", "Aku mau nyender dulu.", "Mmh... jangan keras-keras.", "Hoam... nanti kita ngobrol lagi."},                         // MENGANTUK
    };

    /** Zona kritis, ketukan 4-6: hanya untuk CEMBERUT, PANIK, BINGUNG (pose lain null). */
    public static final String[][] UPSET = {
        null,
        {"Kamu ini, bukannya isi Monev.", "Berhenti ketuk, mulai ngisi.", "Aku lagi kesal, tahu.", "Kamu terus ketuk, Monev tetap kosong.", "Aku makin kesal, lho.", "Berhenti ketuk. Mulai isi.", "Sabarku mulai habis."},
        {"Aku lagi panik, jangan ganggu!", "Kamu nggak lihat jam?!", "Ya ampun, ISI SEKARANG!", "Waktu terus jalan, jangan ketuk aku!", "Aku makin panik! Buka Monev!", "Tolong, jangan buang waktu!", "Aku nggak bisa tenang sebelum kamu isi!"},
        null, null, null,
        {"Login dulu, baru kita ngobrol.", "Aku masih nggak ngerti. Login ulang!", "Jangan diketuk, perbaiki dulu loginnya.", "Aku makin bingung. Login dulu, ya.", "Ketuk lagi pun aku tetap nggak bisa ngecek.", "Perbaiki loginnya dulu, ya.", "Aku masih belum bisa lihat Monev-mu."},
        null, null,
    };

    /** Zona kritis, ketukan 7+: kalimat lama ditambah kalimat "tidak ke mana-mana". */
    public static final String[][] CRIT = {
        null,
        {"Terserah.", "Aku nggak mau ngomong lagi.", "Ketuk sampai pagi pun Monev tetap kosong.",
                "Aku nggak ke mana-mana sebelum Monev-mu terisi.", "Mau ngambek pun, Monev tetap harus diisi.", "Ketuk terus pun, jam nggak berhenti."},
        {"...cepat buka Monev.", "Aku sudah nggak sanggup ngomel.", "Tolong. Isi saja.",
                "Aku nggak ke mana-mana sebelum Monev-mu terisi.", "Mau ngambek pun, Monev tetap harus diisi.", "Ketuk terus pun, jam nggak berhenti."},
        null, null, null,
        {"...aku nyerah.", "Terserah kamu deh.", "Aku nggak bisa bantu kalau belum login.",
                "Aku nggak ke mana-mana sebelum Monev-mu terisi.", "Mau ngambek pun, Monev tetap harus diisi.", "Ketuk terus pun, jam nggak berhenti."},
        null, null,
    };

    public static final String[] ANNOY = {"Jangan ganggu aku.", "Aku bukan mainan, tahu.", "Hmph. Kamu ini iseng banget."};
    public static final String[] WAKE = {"Eh... kenapa? Aku lagi istirahat.", "Hmm? Baru juga merem.", "Hah? Kamu ganggu istirahatku."};
    /** Adegan Tidur: tidak ada reaksi, hanya bunyi tidur atau minta dibiarkan. Tanpa janji waktu bangun. */
    public static final String[] SLEEP_DEEP = {"Zzz...", "Zzz... mmh...", "Hmm... zzz...", "...zzz...", "Zzz... mm...", "...zzz... hmm...", "Zzzz...", "Mmh... zzz...", "Hhh... zzz...", "...mm... zzz...", "Zz... zz...", "Hmm... mmh... zzz...", "Zzz... hhh...", "...zzzz..."};
    public static final String[] SLEEP_LEAVE_ME = {"Ssst... aku lagi tidur.", "Jangan ganggu, ya...", "Mmh... biarkan aku tidur...", "Zzz... jangan sekarang...", "Ssst... jangan sekarang...", "Mmh... aku lagi tidur...", "Biarkan aku... zzz...", "Pelan-pelan... aku tidur...", "Hmm... nanti saja...", "Jangan berisik, ya... zzz...", "Mmh... masih tidur...", "Ssst... lagi mimpi...", "Aku lagi istirahat... mmh...", "Sebentar... mataku berat..."};
    public static final String[] WARN = {"Sekali lagi kamu ganggu, aku pergi, lho.", "Aku serius. Berhenti, atau aku pergi.", "Ini peringatan terakhir.", "Kamu mau aku benar-benar pergi?", "Jangan sampai aku ngambek beneran.", "Satu ketukan lagi, dan aku hilang."};
    public static final String[] LEAVE = {"Ya sudah, aku pergi. Dadah.", "Aku capek. Aku pergi.", "Hmph. Jangan cari aku.", "Cukup. Aku pergi dulu.", "Aku ngambek. Sampai nanti.", "Hmph. Panggil aku kalau sudah serius."};
    public static final String[] COAX = {"...Hmph. Cuma kali ini, ya.", "Awas kalau diulang.", "Iya, iya. Aku kembali.", "Iya, iya. Aku muncul lagi.", "Baiklah. Tapi jangan diulang.", "...Oke. Aku kasih kesempatan."};
    public static final String[] BACK = {"Aku kembali. Jangan bandel lagi, ya.", "Sudah tenang. Jangan diulang.", "Aku sudah tenang. Sekarang Monev, ya.", "Aku kembali. Ayo fokus ke Monev.", "Sudah baikan. Jangan bandel lagi.", "Aku kembali. Monev dulu, ya.", "Sudah reda. Sekarang isi Monev.", "Aku di sini lagi. Jangan dibuat kesal.", "Oke, aku balik. Ayo selesaikan."};
    public static final String CALLED = "Aku kembali dulu. Monev-mu belum diisi!";

    /** Login lebih utama dari semuanya: dipakai di beranda selama belum login atau sesi habis. */
    public static final String[] LOGIN_NEW = {
        "Kamu belum login Monev. Login sekali, biar aku bisa cek sendiri.",
        "Aku belum bisa lihat status Monev-mu. Login dulu, ya.",
    };
    public static final String[] LOGIN_EXPIRED = {
        "Sesi Monev-mu habis. Login lagi supaya cek otomatis jalan.",
        "Sesinya habis, jadi aku nggak bisa cek Monev-mu. Login lagi, ya.",
    };

    /** Hari non-kerja, ketukan ke-7 dan seterusnya: tidak pergi, tapi tetap menjawab. */
    public static final String[] ENDED = {"Magang selesai. Kerja bagus selama ini.", "Masa magang sudah selesai. Terima kasih sudah bertahan.", "Magang tuntas. Aku bangga padamu.", "Selesai sudah. Kamu hebat selama ini.", "Sampai di sini, ya. Kerja bagus."};
    public static final String[] BEFORE = {"Magang belum mulai. Cek tanggalnya di pengaturan.", "Magang belum mulai. Tanggalnya bisa dicek di Pengaturan.", "Belum waktunya. Cek tanggal magang di Pengaturan.", "Aku siap saat magangmu mulai. Cek tanggalnya, ya.", "Magangnya belum mulai. Periksa tanggal di Pengaturan."};

    public static final String[] NOLEAVE = {
        "Hmph. Kamu iseng sekali hari ini.",
        "Iya, iya, aku di sini. Cukup, ya.",
        "Ketuk terus pun aku nggak ke mana-mana.",
        "Aku lagi santai. Jangan diketuk terus, ya.",
        "Sudah, sudah. Biarkan aku santai.",
        "Kamu nggak ada kerjaan lain, ya?",
    };

    /** Semua daftar kalimat bernama, untuk tes. */
    public static java.util.Map<String, String[]> all() {
        java.util.Map<String, String[]> m = new java.util.LinkedHashMap<String, String[]>();
        String[] lv = {"kalem", "normal", "galak"};
        for (int i = 0; i < PENDING.length; i++) for (int p = 0; p < PENDING[i].length; p++) m.put("pending." + lv[i] + "." + p, PENDING[i][p]);
        for (int i = 0; i < DONE.length; i++) m.put("done." + lv[i], DONE[i]);
        m.put("holiday", HOLIDAY); m.put("weekend", WEEKEND); m.put("rest", REST); m.put("drowsy", DROWSY);
        for (int i = 0; i < BASE.length; i++) m.put("base." + i, BASE[i]);
        for (int i = 0; i < UPSET.length; i++) if (UPSET[i] != null) m.put("upset." + i, UPSET[i]);
        for (int i = 0; i < CRIT.length; i++) if (CRIT[i] != null) m.put("crit." + i, CRIT[i]);
        m.put("annoy", ANNOY); m.put("wake", WAKE); m.put("sleep.deep", SLEEP_DEEP); m.put("sleep.leaveme", SLEEP_LEAVE_ME);
        m.put("warn", WARN); m.put("leave", LEAVE); m.put("coax", COAX); m.put("back", BACK);
        m.put("login.new", LOGIN_NEW); m.put("login.expired", LOGIN_EXPIRED); m.put("noleave", NOLEAVE); m.put("ended", ENDED); m.put("before", BEFORE);
        return m;
    }
}
