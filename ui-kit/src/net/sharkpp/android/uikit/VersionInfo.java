package net.sharkpp.android.uikit;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * バージョン情報ページの共通部品（ちょこっとさがって！の画面が原型）。
 *
 * <p>カード1枚の中に、96dp のアプリアイコン（中央、ダブルタップ検出
 * 付き）、アプリ名 20sp 太字（中央）、「バージョン x.y.z」14sp 補足色
 * （中央）、続けてリポジトリ行・ライセンス行・追加行を区切り線で
 * つないで並べる。色はすべて {@link Theme} 経由なのでダーク表示にも
 * 自動で追従する。
 *
 * <p>開発者モードの切り替え自体（保存キー、通知、メニューの更新、
 * 切り替え後の遷移）はアプリ側の責務で、この部品はアイコンの
 * ダブルタップを {@link Options#onIconDoubleTap} で知らせるだけ。
 *
 * <p>ライセンス本文ページは {@link #licensePage} で組み立てる。
 * MIT 全文＋注記を原型どおり1枚のカードに出し、第三者ライブラリ
 * などの長い注記は追加セクションとしてカードを分けて足せる。
 */
public final class VersionInfo {
    private VersionInfo() {}

    /** 追加の行（ラベル＋値、タップ処理は任意）。 */
    public static final class Row {
        public final String label;
        public final String value;
        public final View.OnClickListener onClick;

        public Row(String label, String value, View.OnClickListener onClick) {
            this.label = label;
            this.value = value;
            this.onClick = onClick;
        }
    }

    public static final class Options {
        /** アプリ名（必須）。 */
        public String appName;
        /** アプリ名の下に出す副題（英名・仮名など）。null なら出さない。 */
        public String subName;
        /**
         * バージョン行の全文（例 "バージョン 1.2.3"）。null なら
         * PackageManager から versionName を自動取得して
         * 「バージョン x.y.z」と出す。
         */
        public String versionText;
        /** 自動取得時に versionCode も付けるか（"バージョン x.y.z (42)"）。 */
        public boolean showVersionCode;
        /** アイコン。null なら自アプリのアイコンを自動取得する。 */
        public Drawable icon;
        /** アイコンのダブルタップ（400ms 以内の2回目）で呼ばれる。 */
        public Runnable onIconDoubleTap;

        /** リポジトリ行を出すか。 */
        public boolean showRepository = true;
        public String repositoryLabel = "リポジトリ";
        /** リポジトリ行の値（例 "github.com/sharkpp/foo"、未公開なら "未公開" 等）。 */
        public String repositoryValue;
        /**
         * 開く URL。指定するとタップでブラウザを開く行になる。
         * null で {@link #onRepositoryClick} も null なら、リンクに
         * ならない素の行（シェブロンなし）になる。未公開アプリは
         * こちらを使う。
         */
        public String repositoryUrl;
        /** URL の代わりに使うタップ処理（エラー通知などを自前で出したい場合）。 */
        public View.OnClickListener onRepositoryClick;

        /** ライセンス行を出すか。 */
        public boolean showLicense = true;
        public String licenseLabel = "ライセンス表示";
        public String licenseValue = "MIT License";
        public View.OnClickListener onLicenseClick;

        /** ライセンス行の後に区切り線つきで並べる追加の行。 */
        public final List<Row> extraRows = new ArrayList<Row>();

        /**
         * カードの下に出す補足（例「開発者モード: 有効…」）。
         * null なら出さない。
         */
        public String footerText;
    }

    /**
     * バージョン情報カードを組み立てる。戻り値をページにそのまま
     * addView する（footerText がある場合はカード＋補足の縦並び）。
     */
    public static LinearLayout build(final Context c, Theme t, final Options o) {
        LinearLayout root = Ui.column(c);
        LinearLayout card = Ui.card(c, t);

        ImageView icon = new ImageView(c);
        Drawable d = o.icon;
        if (d == null) {
            try {
                d = c.getPackageManager().getApplicationIcon(c.getPackageName());
            } catch (Exception ignored) {}
        }
        if (d != null) icon.setImageDrawable(d);
        LinearLayout.LayoutParams iconLp =
                new LinearLayout.LayoutParams(Ui.dp(c, 96), Ui.dp(c, 96));
        iconLp.gravity = Gravity.CENTER_HORIZONTAL;
        iconLp.setMargins(0, Ui.dp(c, 16), 0, Ui.dp(c, 8));
        icon.setLayoutParams(iconLp);
        if (o.onIconDoubleTap != null) {
            icon.setClickable(true);
            icon.setOnClickListener(new View.OnClickListener() {
                private long lastTapAt;
                @Override public void onClick(View v) {
                    long now = SystemClock.uptimeMillis();
                    if (now - lastTapAt < 400) {
                        lastTapAt = 0;
                        o.onIconDoubleTap.run();
                    } else {
                        lastTapAt = now;
                    }
                }
            });
        }
        card.addView(icon);

        TextView name = Ui.text(c, o.appName, 20, t.ink, true);
        name.setGravity(Gravity.CENTER);
        card.addView(name);

        if (o.subName != null && !o.subName.isEmpty()) {
            TextView sub = Ui.text(c, o.subName, 13, t.muted, false);
            sub.setGravity(Gravity.CENTER);
            sub.setPadding(0, Ui.dp(c, 2), 0, 0);
            card.addView(sub);
        }

        TextView ver = Ui.text(c,
                o.versionText != null ? o.versionText : autoVersionText(c, o),
                14, t.muted, false);
        ver.setGravity(Gravity.CENTER);
        ver.setPadding(0, Ui.dp(c, 4), 0, Ui.dp(c, 12));
        card.addView(ver);

        boolean firstRow = true;
        if (o.showRepository) {
            View.OnClickListener click = o.onRepositoryClick;
            if (click == null && o.repositoryUrl != null) {
                final String url = o.repositoryUrl;
                click = v -> {
                    try {
                        c.startActivity(new Intent(Intent.ACTION_VIEW,
                                Uri.parse(url)));
                    } catch (Exception ignored) {}
                };
            }
            card.addView(row(c, t, o.repositoryLabel, o.repositoryValue, click));
            firstRow = false;
        }
        if (o.showLicense) {
            if (!firstRow) card.addView(Ui.divider(c, t));
            card.addView(row(c, t, o.licenseLabel, o.licenseValue,
                    o.onLicenseClick));
            firstRow = false;
        }
        for (Row r : o.extraRows) {
            if (!firstRow) card.addView(Ui.divider(c, t));
            card.addView(row(c, t, r.label, r.value, r.onClick));
            firstRow = false;
        }
        root.addView(card);

        if (o.footerText != null && !o.footerText.isEmpty()) {
            root.addView(Ui.text(c, o.footerText, 13, t.muted, false));
        }
        return root;
    }

    /** タップできる行はシェブロン付き、できない行は素の値表示。 */
    private static LinearLayout row(Context c, Theme t, String label,
                                    String value, View.OnClickListener click) {
        if (click != null) {
            return Ui.valueRow(c, t, label, value == null ? "" : value,
                    false, click);
        }
        TextView v = Ui.text(c, value == null ? "" : value, 14, t.muted, false);
        v.setGravity(Gravity.END);
        return Ui.settingRow(c, t, label, null, v, false);
    }

    private static String autoVersionText(Context c, Options o) {
        try {
            PackageInfo pi = c.getPackageManager()
                    .getPackageInfo(c.getPackageName(), 0);
            String s = "バージョン " + pi.versionName;
            if (o.showVersionCode) s += " (" + pi.versionCode + ")";
            return s;
        } catch (Exception e) {
            return "バージョン 不明";
        }
    }

    // ---------------------------------------------------------- ライセンス

    /** ライセンスページの追加セクション（見出し＋本文のカード1枚）。 */
    public static final class LicenseSection {
        public final String title;
        public final String body;

        public LicenseSection(String title, String body) {
            this.title = title;
            this.body = body;
        }
    }

    public static final class LicenseOptions {
        /** 著作権者（MIT 全文の Copyright 行）。 */
        public String copyrightHolder = "sharkpp";
        public int copyrightYear = 2026;
        /**
         * MIT 全文の後に続ける注記（同梱アセット、ui-kit 使用、
         * 第三者ライブラリの有無など）。null なら注記なし。
         */
        public String note;
        /**
         * MIT カードの前に出す見出し（アプリ名など）。null なら
         * 原型どおり見出しなしで MIT 全文から始まる。
         */
        public String title;
        /** MIT カードの後に並べる追加セクション（第三者ライセンス等）。 */
        public final List<LicenseSection> extraSections =
                new ArrayList<LicenseSection>();
    }

    /** MIT License 全文（著作権行つき）。 */
    public static String mitLicenseText(String holder, int year) {
        return "MIT License\n\n"
                + "Copyright (c) " + year + " " + holder + "\n\n"
                + "Permission is hereby granted, free of charge, to any person obtaining a copy "
                + "of this software and associated documentation files (the \"Software\"), to deal "
                + "in the Software without restriction, including without limitation the rights "
                + "to use, copy, modify, merge, publish, distribute, sublicense, and/or sell "
                + "copies of the Software, and to permit persons to whom the Software is "
                + "furnished to do so, subject to the following conditions:\n\n"
                + "The above copyright notice and this permission notice shall be included in all "
                + "copies or substantial portions of the Software.\n\n"
                + "THE SOFTWARE IS PROVIDED \"AS IS\", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR "
                + "IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, "
                + "FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE "
                + "AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER "
                + "LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, "
                + "OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE "
                + "SOFTWARE.";
    }

    /**
     * ライセンス本文ページを組み立てる。MIT 全文＋注記のカード
     * （テキスト選択可）と、追加セクションのカードを縦に並べた
     * ものを返すので、ページにそのまま addView する。
     */
    public static LinearLayout licensePage(Context c, Theme t,
                                           LicenseOptions o) {
        LinearLayout root = Ui.column(c);
        LinearLayout card = Ui.card(c, t);
        if (o.title != null && !o.title.isEmpty()) {
            TextView title = Ui.text(c, o.title, 16, t.ink, true);
            title.setPadding(0, 0, 0, Ui.dp(c, 8));
            card.addView(title);
        }
        String body = mitLicenseText(o.copyrightHolder, o.copyrightYear);
        if (o.note != null && !o.note.isEmpty()) body += "\n\n" + o.note;
        TextView tv = Ui.text(c, body, 13, t.ink, false);
        tv.setTextIsSelectable(true);
        card.addView(tv);
        root.addView(card);

        for (LicenseSection s : o.extraSections) {
            LinearLayout extra = Ui.card(c, t);
            if (s.title != null && !s.title.isEmpty()) {
                TextView title = Ui.text(c, s.title, 16, t.ink, true);
                title.setPadding(0, 0, 0, Ui.dp(c, 8));
                extra.addView(title);
            }
            TextView b = Ui.text(c, s.body, 13, t.ink, false);
            b.setTextIsSelectable(true);
            extra.addView(b);
            root.addView(extra);
        }
        return root;
    }
}
