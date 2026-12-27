package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.telegram.messenger.R;
import org.telegram.messenger.UserObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

/** Native NEXGRAM Hub. Test wallet data is stored locally on this device only. */
public class NexgramHubActivity extends BaseFragment {
    private SharedPreferences prefs;
    private long userId;
    private TextView balanceView, collectionView;

    private String key(String suffix) { return "user_" + userId + "_" + suffix; }

    @Override
    public View createView(Context context) {
        actionBar.setTitle("NEXGRAM Hub");
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        userId = getUserConfig().getClientUserId();
        prefs = context.getSharedPreferences("nexgram_local_wallet", Context.MODE_PRIVATE);

        int bg = Theme.getColor(Theme.key_windowBackgroundWhite);
        int primary = Theme.getColor(Theme.key_windowBackgroundWhiteBlackText);
        int secondary = Theme.getColor(Theme.key_windowBackgroundWhiteGrayText2);
        ScrollView scroll = new ScrollView(context);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(bg);
        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(18), dp(20), dp(30));
        scroll.addView(root, new ScrollView.LayoutParams(-1, -2));

        root.addView(text(context, "NEXGRAM ECOSYSTEM", 12, 0xFF20B7A7, true), matchWrap());
        TextView heading = text(context, "Твой NEXGRAM", 27, primary, true);
        LinearLayout.LayoutParams hp = matchWrap(); hp.topMargin = dp(7); root.addView(heading, hp);

        TLRPC.User user = getUserConfig().getCurrentUser();
        String account = user == null ? "Telegram не подключён" : UserObject.getUserName(user);
        card(context, root, "TELEGRAM ACCOUNT", account,
                "Аккаунт, контакты и переписки обслуживает Telegram.", 0xFF3478E5, primary, secondary);

        balanceView = text(context, formatNex(prefs.getLong(key("balance"), 0)), 31, primary, true);
        cardView(context, root, "NEX WALLET", balanceView,
                "Внутренние тестовые баллы NEX. Не TON, не Stars и не реальные деньги.", 0xFF20B7A7, secondary);

        Set<String> owned = new HashSet<>(prefs.getStringSet(key("collectibles"), new HashSet<>()));
        collectionView = text(context, collectionText(owned), 14, primary, false);
        cardView(context, root, "МОЯ КОЛЛЕКЦИЯ · NFT", collectionView,
                "Локальные демонстрационные предметы, не блокчейн-токены.", 0xFF9565E8, secondary);

        card(context, root, "CONTROL CENTER", "Локальная панель разработчика",
                "Инструменты ниже меняют тестовые данные только на этом устройстве. Они не выдают валюту другим аккаунтам.",
                0xFFE09A35, primary, secondary);
        button(context, root, "+ Выдать NEX", 0xFF168F83, () -> grant(context));
        button(context, root, "+ Добавить NFT-предмет", 0xFF7952B8, () -> addNft(context));
        button(context, root, "Сбросить тестовые данные", 0xFFB64B4B, () -> reset(context));

        TextView note = text(context,
                "OFFLINE DEV · Баланс и коллекция сохраняются на этом устройстве и привязаны к текущему Telegram ID. Для синхронизации между устройствами нужна серверная часть; сейчас её нет.",
                12, secondary, false);
        LinearLayout.LayoutParams np = matchWrap(); np.topMargin = dp(18); root.addView(note, np);
        fragmentView = scroll;
        return fragmentView;
    }

    private void refresh() {
        balanceView.setText(formatNex(prefs.getLong(key("balance"), 0)));
        collectionView.setText(collectionText(new HashSet<>(prefs.getStringSet(key("collectibles"), new HashSet<>()))));
    }

    private void grant(Context c) {
        EditText input = new EditText(c);
        input.setSingleLine(true); input.setInputType(InputType.TYPE_CLASS_NUMBER); input.setHint("Например, 1000");
        new AlertDialog.Builder(c).setTitle("Выдать тестовые NEX")
                .setMessage("Начисление сохранится только на этом устройстве.")
                .setView(input).setNegativeButton("Отмена", null)
                .setPositiveButton("Выдать", (d, w) -> {
                    try {
                        long amount = Long.parseLong(input.getText().toString().trim());
                        long current = prefs.getLong(key("balance"), 0);
                        if (amount < 1 || amount > 1000000000L || current > Long.MAX_VALUE - amount) {
                            Toast.makeText(c, "Сумма должна быть от 1 до 1 000 000 000", Toast.LENGTH_LONG).show();
                            return;
                        }
                        prefs.edit().putLong(key("balance"), current + amount).apply();
                        refresh();
                        Toast.makeText(c, "+" + amount + " NEX начислено локально", Toast.LENGTH_SHORT).show();
                    } catch (NumberFormatException e) {
                        Toast.makeText(c, "Введи целое число", Toast.LENGTH_SHORT).show();
                    }
                }).show();
    }

    private void addNft(Context c) {
        EditText input = new EditText(c); input.setSingleLine(true); input.setHint("Например, NEX Neon Badge");
        new AlertDialog.Builder(c).setTitle("Добавить предмет")
                .setView(input).setNegativeButton("Отмена", null)
                .setPositiveButton("Добавить", (d, w) -> {
                    String name = input.getText().toString().trim();
                    if (name.isEmpty()) { Toast.makeText(c, "Название пустое", Toast.LENGTH_SHORT).show(); return; }
                    Set<String> items = new HashSet<>(prefs.getStringSet(key("collectibles"), new HashSet<>()));
                    items.add(name); prefs.edit().putStringSet(key("collectibles"), items).apply();
                    refresh(); Toast.makeText(c, "Предмет добавлен локально", Toast.LENGTH_SHORT).show();
                }).show();
    }

    private void reset(Context c) {
        new AlertDialog.Builder(c).setTitle("Сбросить локальные данные?")
                .setMessage("Баланс и коллекция текущего аккаунта на этом устройстве будут очищены.")
                .setNegativeButton("Отмена", null).setPositiveButton("Сбросить", (d, w) -> {
                    prefs.edit().remove(key("balance")).remove(key("collectibles")).apply();
                    refresh(); Toast.makeText(c, "Данные сброшены", Toast.LENGTH_SHORT).show();
                }).show();
    }

    private static String formatNex(long n) { return String.format(java.util.Locale.US, "%,d NEX", n); }
    private static String collectionText(Set<String> items) {
        if (items.isEmpty()) return "Коллекция пока пуста";
        ArrayList<String> sorted = new ArrayList<>(items);
        java.util.Collections.sort(sorted, String.CASE_INSENSITIVE_ORDER);
        StringBuilder b = new StringBuilder();
        for (String item : sorted) { if (b.length() > 0) b.append("\n"); b.append("✦  ").append(item); }
        return b.toString();
    }

    private static void card(Context c, LinearLayout p, String label, String title, String desc,
                             int accent, int primary, int secondary) {
        cardView(c, p, label, text(c, title, 18, primary, true), desc, accent, secondary);
    }
    private static void cardView(Context c, LinearLayout p, String label, View title, String desc,
                                 int accent, int secondary) {
        LinearLayout box = new LinearLayout(c); box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(15), dp(16), dp(15));
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(Theme.getColor(Theme.key_windowBackgroundWhite));
        shape.setCornerRadius(dp(16)); shape.setStroke(dp(1), 0x22000000); box.setBackground(shape);
        View stripe = new View(c); stripe.setBackgroundColor(accent);
        box.addView(stripe, new LinearLayout.LayoutParams(dp(34), dp(4)));
        TextView l = text(c, label, 11, accent, true);
        LinearLayout.LayoutParams lp = matchWrap(); lp.topMargin = dp(12); box.addView(l, lp);
        LinearLayout.LayoutParams tp = matchWrap(); tp.topMargin = dp(5); box.addView(title, tp);
        TextView descView = text(c, desc, 13, secondary, false);
        LinearLayout.LayoutParams dpv = matchWrap(); dpv.topMargin = dp(7); box.addView(descView, dpv);
        LinearLayout.LayoutParams cp = matchWrap(); cp.topMargin = dp(13); p.addView(box, cp);
    }
    private static void button(Context c, LinearLayout p, String label, int color, Runnable action) {
        TextView b = text(c, label, 14, 0xFFFFFFFF, true);
        b.setGravity(Gravity.CENTER); b.setPadding(dp(14), dp(13), dp(14), dp(13));
        GradientDrawable shape = new GradientDrawable(); shape.setColor(color); shape.setCornerRadius(dp(12)); b.setBackground(shape);
        b.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams bp = matchWrap(); bp.topMargin = dp(9); p.addView(b, bp);
    }
    private static TextView text(Context c, String value, int size, int color, boolean bold) {
        TextView v = new TextView(c); v.setText(value); v.setTextSize(size); v.setTextColor(color); v.setGravity(Gravity.START);
        if (bold) v.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return v;
    }
    private static LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    }
}