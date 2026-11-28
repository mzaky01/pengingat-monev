package id.pengingat.monev.core;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Kantong kocok: setiap daftar kalimat dipakai sampai habis (acak, tanpa ulang) baru dikocok lagi,
 * dan kalimat pertama putaran baru tidak sama dengan kalimat terakhir putaran lama.
 * Dengan begitu tidak ada kalimat yang menganggur dan tidak ada yang berulang beruntun.
 */
public final class Bag {
    private final Map<String[], List<Integer>> left = new IdentityHashMap<String[], List<Integer>>();
    private final Map<String[], Integer> lastIdx = new IdentityHashMap<String[], Integer>();
    private final Random rnd;

    public Bag(Random rnd) { this.rnd = rnd; }

    public String next(String[] set) {
        if (set.length == 1) return set[0];
        List<Integer> l = left.get(set);
        if (l == null || l.isEmpty()) {
            l = new ArrayList<Integer>();
            for (int i = 0; i < set.length; i++) l.add(i);
            java.util.Collections.shuffle(l, rnd);
            Integer last = lastIdx.get(set);
            if (last != null && l.get(l.size() - 1).equals(last)) { // elemen yang diambil pertama = ujung daftar
                int j = rnd.nextInt(l.size() - 1);
                Integer t = l.get(j);
                l.set(j, l.get(l.size() - 1));
                l.set(l.size() - 1, t);
            }
            left.put(set, l);
        }
        int idx = l.remove(l.size() - 1);
        lastIdx.put(set, idx);
        return set[idx];
    }
}
