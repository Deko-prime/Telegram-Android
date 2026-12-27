package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.telegram.messenger.R;
import org.telegram.messenger.TLRPC;
import org.telegram.messenger.UserObject;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;

/**
 * NEXGRAM's native home for its own services.
 *
 * Telegram remains responsible for accounts and messaging. NEX balance and
 * collectibles are intentionally shown as not connected until the trusted
 * NEXGRAM backend is configured; this screen never fabricates balances.
 */
public class NexgramHubActivity extends BaseFragment {

    @Override
    public View createView(Context context) {
        actionBar.setTitle("NEXGRAM Hub");
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);

        int background = Theme.getColor(Theme.key_windowBackgroundWhite);
        int primary = Theme.getColor(Theme.key_windowBackgroundWhiteBlackText);
        int secondary = Theme.getColor(Theme.key_windowBackgroundWhiteGrayText2);

        ScrollView scrollView = new ScrollView(context);
        scrollView.setFillViewport(true);
        scrollView.setBackgroundColor(background);

        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20), dp(18), dp(20), dp(32));
        scrollView.addView(content, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));

        TextView eyebrow = text(context, "NEXGRAM ECOSYSTEM", 12, 0xFF22AFA5, true);
        content.addView(eyebrow, matchWrap());

        TextView title = text(context, "Всё NEXGRAM — в одном месте", 25, primary, true);
        LinearLayout.LayoutParams titleParams = matchWrap();
        titleParams.topMargin = dp(8);
        content.addView(title, titleParams);

        TextView subtitle = text(context,
                "Ваш аккаунт и переписки работают через Telegram. Здесь будут отдельные функции NEXGRAM.",
                14, secondary, false);
        LinearLayout.LayoutParams subtitleParams = matchWrap();
        subtitleParams.topMargin = dp(8);
        content.addView(subtitle, subtitleParams);

        TLRPC.User user = getUserConfig().getCurrentUser();
        String accountName = user == null ? "Telegram не подключён"
                : UserObject.getUserName(user);
        String accountStatus = user == null ? "Войдите в Telegram, чтобы использовать NEXGRAM."
                : "Telegram-аккаунт подключён · " + accountName;
        addCard(context, content, "TELEGRAM PROFILE", accountStatus,
                "Авторизация, контакты и облачные чаты остаются частью Telegram.",
                0xFF3478E5, primary, secondary, background);

        addCard(context, content, "NEX WALLET", "Баланс пока не подключён",
                "NEX — внутренняя виртуальная валюта приложения. Реальный баланс появится после подключения защищённого сервера.",
                0xFF20B7A7, primary, secondary, background);

        addCard(context, content, "COLLECTIBLES · NFT", "Коллекция пока не подключена",
                "Цифровые коллекционные предметы NEXGRAM будут храниться отдельно от TON и Telegram Stars.",
                0xFF9565E8, primary, secondary, background);

        addCard(context, content, "NEXGRAM CONTROL CENTER", "Защищённая админ-панель",
                "Управление NEX и коллекциями станет доступно после настройки Cloudflare Access и серверной проверки прав администратора.",
                0xFFE09A35, primary, secondary, background);

        TextView footer = text(context,
                "Статус: интерфейс установлен. Сервер NEXGRAM ещё не подключён — никаких фиктивных балансов или NFT.",
                12, secondary, false);
        LinearLayout.LayoutParams footerParams = matchWrap();
        footerParams.topMargin = dp(8);
        content.addView(footer, footerParams);

        fragmentView = scrollView;
        return fragmentView;
    }

    private static void addCard(Context context, LinearLayout parent, String label,
                                String heading, String description, int accent,
                                int primary, int secondary, int background) {
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(16), dp(16), dp(16));
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(Theme.getColor(Theme.key_windowBackgroundWhite));
        shape.setCornerRadius(dp(16));
        shape.setStroke(dp(1), 0x22000000);
        card.setBackground(shape);

        View stripe = new View(context);
        stripe.setBackgroundColor(accent);
        card.addView(stripe, new LinearLayout.LayoutParams(dp(34), dp(4)));

        TextView labelView = text(context, label, 11, accent, true);
        LinearLayout.LayoutParams labelParams = matchWrap();
        labelParams.topMargin = dp(13);
        card.addView(labelView, labelParams);

        TextView headingView = text(context, heading, 18, primary, true);
        LinearLayout.LayoutParams headingParams = matchWrap();
        headingParams.topMargin = dp(5);
        card.addView(headingView, headingParams);

        TextView descriptionView = text(context, description, 13, secondary, false);
        LinearLayout.LayoutParams descriptionParams = matchWrap();
        descriptionParams.topMargin = dp(7);
        card.addView(descriptionView, descriptionParams);

        LinearLayout.LayoutParams cardParams = matchWrap();
        cardParams.topMargin = dp(14);
        parent.addView(card, cardParams);
    }

    private static TextView text(Context context, String value, int size, int color, boolean bold) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setGravity(Gravity.START);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    private static LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    }
}
