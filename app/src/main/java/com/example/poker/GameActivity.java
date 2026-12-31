package com.example.poker;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.SpannableStringBuilder;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

public class GameActivity extends Activity {

    int N, startChips;
    Player[] players;
    List<Integer> deck;
    final int[] community = new int[5];
    int communityCount = 0;
    int buttonPos = 0;
    int pot = 0;
    int currentBet = 0;
    int current = 0;
    boolean handOver = true;
    final Random random = new Random();

    TextView tvInfo, tvCommunity, tvOwn, tvChips, tvLog;
    LinearLayout opponentsBox;
    Button btnFold, btnCall, btnRaise;
    ScrollView logScroll;

    static class Player {
        String name;
        int chips, bet;
        boolean folded, acted;
        final int[] hand = new int[2];
        Player(String n, int c) { name = n; chips = c; }
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        N = getIntent().getIntExtra("players", 6);
        startChips = getIntent().getIntExtra("chips", 1000);
        setContentView(R.layout.activity_game);
        tvInfo = findViewById(R.id.tvInfo);
        tvCommunity = findViewById(R.id.tvCommunity);
        tvOwn = findViewById(R.id.tvOwn);
        tvChips = findViewById(R.id.tvChips);
        tvLog = findViewById(R.id.tvLog);
        opponentsBox = findViewById(R.id.opponents);
        btnFold = findViewById(R.id.btnFold);
        btnCall = findViewById(R.id.btnCall);
        btnRaise = findViewById(R.id.btnRaise);
        logScroll = findViewById(R.id.logScroll);
        btnFold.setOnClickListener(v -> humanAct(0));
        btnCall.setOnClickListener(v -> humanAct(1));
        btnRaise.setOnClickListener(v -> humanAct(2));
        newHand();
    }

    // ---------- 工具 ----------

    int bigBlind() { return Math.max(4, startChips / 50); }
    int smallBlind() { return Math.max(2, bigBlind() / 2); }

    void log(String s) {
        tvLog.append(s + "\n");
        logScroll.post(() -> logScroll.fullScroll(View.FOCUS_DOWN));
    }

    CharSequence coloredCards(String text) {
        SpannableStringBuilder ssb = new SpannableStringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            SpannableString s = new SpannableString(String.valueOf(ch));
            if (ch == '\u2665' || ch == '\u2666') {
                s.setSpan(new ForegroundColorSpan(Color.parseColor("#D32F2F")), 0, 1, 0);
            }
            ssb.append(s);
        }
        return ssb;
    }

    // ---------- 牌局流程 ----------

    void newHand() {
        if (players == null) {
            players = new Player[N];
            for (int i = 0; i < N; i++) players[i] = new Player(i == 0 ? "你" : "电脑" + i, startChips);
        }
        deck = PokerLogic.newDeck(random);
        communityCount = 0;
        pot = 0;
        currentBet = 0;
        handOver = false;
        for (Player p : players) {
            p.bet = 0;
            p.folded = false;
            p.acted = false;
            p.hand[0] = deck.remove(0);
            p.hand[1] = deck.remove(0);
            if (p.chips == 0) {
                p.folded = true;
                p.acted = true;
                log(p.name + " 筹码耗尽，本局旁观");
            }
        }
        int sb = (N == 2) ? buttonPos : (buttonPos + 1) % N;
        int bb = (N == 2) ? (buttonPos + 1) % N : (buttonPos + 2) % N;
        postBlind(players[sb], smallBlind());
        postBlind(players[bb], bigBlind());
        currentBet = bigBlind();
        log("--- 新一局，庄家: " + players[buttonPos].name + " ---");
        current = (N == 2) ? sb : (buttonPos + 3) % N;
        proceed();
    }

    void postBlind(Player p, int amt) {
        amt = Math.min(amt, p.chips);
        p.chips -= amt;
        p.bet += amt;
        pot += amt;
        p.acted = false;
    }

    void proceed() {
        updateUI();
        while (true) {
            if (onlyOneLeft()) { awardUncontested(); return; }
            if (roundDone()) { nextStreet(); return; }
            Player p = players[current];
            if (p.folded || (p.chips == 0 && p.acted)) {
                current = (current + 1) % N;
                continue;
            }
            if (current == 0) { updateUI(); return; } // 等待玩家操作
            aiAct(p);
            current = (current + 1) % N;
        }
    }

    boolean onlyOneLeft() {
        int alive = 0;
        for (Player p : players) if (!p.folded) alive++;
        return alive <= 1;
    }

    boolean roundDone() {
        for (Player p : players) {
            if (p.folded) continue;
            if (!p.acted || p.bet != currentBet) return false;
        }
        return true;
    }

    void nextStreet() {
        if (communityCount == 0) {
            for (int i = 0; i < 3; i++) community[i] = deck.remove(0);
            communityCount = 3;
            log("翻牌: " + PokerLogic.cardText(community[0]) + " "
                    + PokerLogic.cardText(community[1]) + " " + PokerLogic.cardText(community[2]));
        } else if (communityCount == 3) {
            community[3] = deck.remove(0);
            communityCount = 4;
            log("转牌: " + PokerLogic.cardText(community[3]));
        } else if (communityCount == 4) {
            community[4] = deck.remove(0);
            communityCount = 5;
            log("河牌: " + PokerLogic.cardText(community[4]));
        } else {
            showdown();
            return;
        }
        for (Player p : players) { p.bet = 0; p.acted = false; }
        currentBet = 0;
        current = (buttonPos + 1) % N;
        proceed();
    }

    void showdown() {
        handOver = true;
        long best = -1;
        List<Integer> winners = new ArrayList<>();
        StringBuilder sb = new StringBuilder("摊牌: ");
        for (int i = 0; i < N; i++) {
            Player p = players[i];
            if (p.folded) continue;
            long sc = PokerLogic.evaluate(p.hand[0], p.hand[1],
                    community[0], community[1], community[2], community[3], community[4]);
            sb.append(p.name).append("[")
                    .append(PokerLogic.cardText(p.hand[0])).append(" ")
                    .append(PokerLogic.cardText(p.hand[1])).append("]=")
                    .append(PokerLogic.scoreName(sc)).append("  ");
            if (sc > best) { best = sc; winners.clear(); winners.add(i); }
            else if (sc == best) winners.add(i);
        }
        log(sb.toString());
        int share = pot / Math.max(1, winners.size());
        for (int w : winners) {
            players[w].chips += share;
            log(players[w].name + " 赢得 " + share);
        }
        pot = 0;
        updateUI();
        checkGameOver();
    }

    void awardUncontested() {
        handOver = true;
        for (Player p : players) {
            if (!p.folded) {
                p.chips += pot;
                log(p.name + " 赢得底池 " + pot);
                break;
            }
        }
        pot = 0;
        updateUI();
        checkGameOver();
    }

    void checkGameOver() {
        if (players[0].chips == 0) {
            showEnd("游戏结束", "你的筹码已输光。再接再厉！");
            return;
        }
        int alive = 0;
        String winner = "";
        for (Player p : players) if (p.chips > 0) { alive++; winner = p.name; }
        if (alive == 1) {
            showEnd("游戏结束", winner + " 赢得全部筹码！");
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("本局结束")
                .setMessage("点击开始下一局")
                .setPositiveButton("下一局", (d, w) -> { buttonPos = (buttonPos + 1) % N; newHand(); })
                .setNegativeButton("返回主菜单", (d, w) -> finish())
                .setCancelable(false)
                .show();
    }

    void showEnd(String title, String msg) {
        handOver = true;
        updateUI();
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(msg)
                .setPositiveButton("重新开始", (d, w) -> {
                    players = null;
                    buttonPos = 0;
                    tvLog.setText("");
                    newHand();
                })
                .setNegativeButton("返回主菜单", (d, w) -> finish())
                .setCancelable(false)
                .show();
    }

    // ---------- 行动 ----------

    void humanAct(int type) {
        if (handOver || current != 0) return;
        applyAction(players[0], type);
        current = 1 % N;
        proceed();
    }

    void applyAction(Player p, int type) {
        int toCall = currentBet - p.bet;
        switch (type) {
            case 0:
                p.folded = true;
                p.acted = true;
                log(p.name + " 弃牌");
                break;
            case 1:
                if (toCall <= 0) {
                    p.acted = true;
                    log(p.name + " 过牌");
                } else {
                    int amt = Math.min(toCall, p.chips);
                    p.chips -= amt;
                    p.bet += amt;
                    pot += amt;
                    p.acted = true;
                    log(p.name + (amt < toCall ? " 全下跟注 " : " 跟注 ") + amt);
                }
                break;
            case 2: {
                int raiseTo = currentBet + bigBlind();
                if (p.bet + p.chips >= raiseTo) {
                    int cost = raiseTo - p.bet;
                    p.chips -= cost;
                    p.bet = raiseTo;
                    pot += cost;
                    currentBet = raiseTo;
                    p.acted = true;
                    resetActed(p);
                    log(p.name + " 加注到 " + raiseTo);
                } else {
                    int amt = p.chips;
                    p.bet += amt;
                    pot += amt;
                    p.chips = 0;
                    p.acted = true;
                    if (p.bet > currentBet) {
                        currentBet = p.bet;
                        resetActed(p);
                    }
                    log(p.name + " 全下 " + p.bet);
                }
                break;
            }
        }
        updateUI();
    }

    void resetActed(Player raiser) {
        for (Player q : players) {
            if (q != raiser && !q.folded && q.chips > 0) q.acted = false;
        }
    }

    // ---------- AI ----------

    double handStrength(Player p) {
        if (communityCount < 3) {
            int a = p.hand[0] / 4, b = p.hand[1] / 4;
            int sa = p.hand[0] % 4, sb = p.hand[1] % 4;
            double s = (a + b) / 24.0;
            if (a == b) s += 0.35;
            if (sa == sb) s += 0.06;
            if (Math.abs(a - b) == 1) s += 0.05;
            if (a >= 10 || b >= 10) s += 0.08;
            return Math.min(1.0, s);
        }
        int[] cards = new int[2 + communityCount];
        cards[0] = p.hand[0];
        cards[1] = p.hand[1];
        for (int i = 0; i < communityCount; i++) cards[2 + i] = community[i];
        long sc = PokerLogic.evaluate(cards);
        int cat = (int) (sc >> 40);
        double tie = (sc & 0xFFFFFFFFFFL) / (double) 0xFFFFFFFFFFL;
        return Math.min(1.0, cat / 8.0 + tie * 0.12);
    }

    void aiAct(Player p) {
        int toCall = currentBet - p.bet;
        double strength = handStrength(p);
        if (toCall <= 0) {
            if ((strength > 0.72 && random.nextDouble() < 0.45)
                    || random.nextDouble() < 0.06) {
                applyAction(p, 2);
            } else {
                applyAction(p, 1);
            }
        } else {
            double pressure = toCall / (double) (pot + toCall + 1);
            if (strength > 0.8 && random.nextDouble() < 0.35
                    && p.chips > toCall + bigBlind()) {
                applyAction(p, 2);
            } else if (strength + random.nextDouble() * 0.25 > 0.42 + pressure
                    || random.nextDouble() < 0.06) {
                applyAction(p, 1);
            } else {
                applyAction(p, 0);
            }
        }
    }

    // ---------- UI ----------

    void updateUI() {
        String stage = communityCount == 0 ? "翻牌前" : communityCount == 3 ? "翻牌"
                : communityCount == 4 ? "转牌" : communityCount == 5 ? "河牌" : "翻牌前";
        tvInfo.setText(String.format(Locale.CHINA, "阶段: %s    底池: %d    当前注: %d",
                stage, pot, currentBet));
        StringBuilder cs = new StringBuilder();
        for (int i = 0; i < communityCount; i++) cs.append(PokerLogic.cardText(community[i])).append("  ");
        tvCommunity.setText(coloredCards(cs.toString().trim()));
        tvOwn.setText("你的手牌: ");
        tvOwn.append(coloredCards(PokerLogic.cardText(players[0].hand[0]) + " "
                + PokerLogic.cardText(players[0].hand[1])));
        tvChips.setText("你的筹码: " + players[0].chips
                + (players[0].folded ? "（已弃牌）" : ""));

        opponentsBox.removeAllViews();
        for (int i = 1; i < N; i++) {
            Player p = players[i];
            TextView t = new TextView(this);
            String status;
            if (p.folded) status = "已弃牌";
            else if (p.chips == 0) status = "全下";
            else if (p.bet > 0) status = "下注 " + p.bet;
            else status = "等待";
            t.setText(p.name + "\n筹码: " + p.chips + "\n" + status);
            t.setTextSize(12);
            t.setGravity(Gravity.CENTER);
            t.setTextColor(Color.parseColor("#333333"));
            t.setBackgroundColor(p.folded ? 0xFFDDDDDD : 0xFFEEEEEE);
            LinearLayout.LayoutParams lp =
                    new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
            lp.setMargins(4, 4, 4, 4);
            opponentsBox.addView(t, lp);
        }
        updateButtons();
    }

    void updateButtons() {
        boolean humanTurn = !handOver && current == 0 && !players[0].folded
                && !(players[0].chips == 0 && players[0].acted) && !roundDone();
        btnFold.setEnabled(humanTurn);
        btnCall.setEnabled(humanTurn);
        btnRaise.setEnabled(humanTurn);
        if (humanTurn) {
            int toCall = currentBet - players[0].bet;
            btnCall.setText(toCall <= 0 ? "过牌" : "跟注 " + Math.min(toCall, players[0].chips));
            btnRaise.setText("加注到 " + (currentBet + bigBlind()));
            btnRaise.setEnabled(players[0].chips > toCall);
        } else {
            btnCall.setText("跟注/过牌");
            btnRaise.setText("加注");
        }
    }
}
