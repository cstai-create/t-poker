package com.example.poker;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public class PokerLogic {

    public static final String[] RANKS = {"2","3","4","5","6","7","8","9","10","J","Q","K","A"};
    public static final char[] SUITS = {'\u2660','\u2665','\u2666','\u2663'}; // ♠♥♦♣

    public static String cardText(int c) {
        return RANKS[c / 4] + String.valueOf(SUITS[c % 4]);
    }

    public static List<Integer> newDeck(Random r) {
        List<Integer> d = new ArrayList<>();
        for (int i = 0; i < 52; i++) d.add(i);
        Collections.shuffle(d, r);
        return d;
    }

    /** 计算 5~7 张牌中最优 5 张的得分：高 4 位为牌型(0-8)，其后 5 个字节为依次比较的关键牌点 */
    public static long evaluate(int... cards) {
        int n = cards.length;
        if (n == 5) return eval5(cards[0], cards[1], cards[2], cards[3], cards[4]);
        long best = -1;
        for (int a = 0; a < n - 4; a++)
            for (int b = a + 1; b < n - 3; b++)
                for (int c = b + 1; c < n - 2; c++)
                    for (int d = c + 1; d < n - 1; d++)
                        for (int e = d + 1; e < n; e++) {
                            long s = eval5(cards[a], cards[b], cards[c], cards[d], cards[e]);
                            if (s > best) best = s;
                        }
        return best;
    }

    private static long eval5(int a, int b, int c, int d, int e) {
        int[] cs = {a, b, c, d, e};
        int[] cnt = new int[13];
        int[] scnt = new int[4];
        for (int x : cs) { cnt[x / 4]++; scnt[x % 4]++; }
        boolean flush = false;
        for (int s : scnt) if (s == 5) flush = true;

        int mask = 0;
        for (int i = 0; i < 13; i++) if (cnt[i] > 0) mask |= (1 << i);
        int straightHigh = -1;
        for (int h = 12; h >= 4; h--) {
            boolean ok = true;
            for (int k = 0; k < 5; k++) if ((mask & (1 << (h - k))) == 0) { ok = false; break; }
            if (ok) { straightHigh = h; break; }
        }
        // 轮子顺 A-2-3-4-5，最大牌记为 5
        if (straightHigh < 0 && (mask & 0x100F) == 0x100F) straightHigh = 3;

        int cat;
        int[] sig = new int[5];
        if (flush && straightHigh >= 0) {
            cat = 8; sig[0] = straightHigh;
        } else {
            int quad = -1, trip = -1;
            List<Integer> pairs = new ArrayList<>(), singles = new ArrayList<>();
            for (int i = 12; i >= 0; i--) {
                if (cnt[i] == 4) quad = i;
                else if (cnt[i] == 3) trip = i;
                else if (cnt[i] == 2) pairs.add(i);
                else if (cnt[i] == 1) singles.add(i);
            }
            if (quad >= 0) {
                cat = 7; sig[0] = quad; sig[1] = singles.get(0);
            } else if (trip >= 0 && !pairs.isEmpty()) {
                cat = 6; sig[0] = trip; sig[1] = pairs.get(0);
            } else if (flush) {
                cat = 5;
                int idx = 0;
                for (int i = 12; i >= 0 && idx < 5; i--) if (cnt[i] > 0) sig[idx++] = i;
            } else if (straightHigh >= 0) {
                cat = 4; sig[0] = straightHigh;
            } else if (trip >= 0) {
                cat = 3; sig[0] = trip;
                int idx = 1;
                for (int i : singles) { if (idx < 5) sig[idx++] = i; }
            } else if (pairs.size() == 2) {
                cat = 2; sig[0] = pairs.get(0); sig[1] = pairs.get(1); sig[2] = singles.get(0);
            } else if (pairs.size() == 1) {
                cat = 1; sig[0] = pairs.get(0);
                int idx = 1;
                for (int i : singles) { if (idx < 5) sig[idx++] = i; }
            } else {
                cat = 0;
                int idx = 0;
                for (int i = 12; i >= 0 && idx < 5; i--) if (cnt[i] > 0) sig[idx++] = i;
            }
        }
        long score = cat;
        for (int i = 0; i < 5; i++) score = (score << 8) | (sig[i] & 0xFF);
        return score;
    }

    public static String scoreName(long s) {
        int cat = (int) (s >> 40);
        String[] names = {"高牌","一对","两对","三条","顺子","同花","葫芦","四条","同花顺"};
        return names[cat];
    }
}
