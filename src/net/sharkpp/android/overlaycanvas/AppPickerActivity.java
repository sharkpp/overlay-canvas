package net.sharkpp.android.overlaycanvas;

import android.app.Activity;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;
import java.util.Locale;

/** Pick target apps for a canvas; selecting none means "all apps". */
public final class AppPickerActivity extends Activity {
    public static final String EXTRA_CANVAS_ID = "canvasId";

    private Store store;
    private Model.Config config;
    private Model.CanvasDef canvas;
    private LinearLayout listBody;
    private TextView summary;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        store = new Store(this);
        config = store.load();
        canvas = config.findCanvas(getIntent().getStringExtra(EXTRA_CANVAS_ID));
        if (canvas == null) {
            finish();
            return;
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.PAGE);
        root.addView(Ui.appBar(this, "表示するアプリ", new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        }));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), 0);
        summary = Ui.text(this, "", 14, Ui.INK, true);
        head.addView(summary);
        if (!Perms.hasUsageAccess(this)) {
            TextView warn = Ui.text(this,
                    "⚠ アプリ指定を有効にするには「使用状況へのアクセス」が必要です。",
                    12, Ui.WARN, false);
            head.addView(warn);
            head.addView(Ui.button(this, "使用状況へのアクセスを許可する",
                    new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            startActivity(Perms.usageIntent());
                        }
                    }), Ui.matchWrap());
        }
        EditText search = new EditText(this);
        search.setHint("アプリ名・IDで検索");
        search.setSingleLine(true);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int n) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int n) {}
            @Override public void afterTextChanged(Editable s) {
                rebuildList(s.toString());
            }
        });
        head.addView(search, Ui.matchWrap());
        root.addView(head);

        ScrollView scroll = new ScrollView(this);
        listBody = new LinearLayout(this);
        listBody.setOrientation(LinearLayout.VERTICAL);
        listBody.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 24));
        scroll.addView(listBody);
        root.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
        rebuildList("");
        updateSummary();
    }

    private void updateSummary() {
        summary.setText(canvas.apps.isEmpty()
                ? "登録なし = 全てのアプリで表示"
                : canvas.apps.size() + "件のアプリで表示");
    }

    private void rebuildList(String query) {
        listBody.removeAllViews();
        String q = query.trim().toLowerCase(Locale.ROOT);
        List<Apps.Entry> apps = Apps.list(this);
        // Selected apps first so the current choice is visible at a glance.
        java.util.Collections.sort(apps, new java.util.Comparator<Apps.Entry>() {
            @Override
            public int compare(Apps.Entry a, Apps.Entry b) {
                boolean sa = canvas.apps.contains(a.pkg);
                boolean sb = canvas.apps.contains(b.pkg);
                if (sa != sb) return sa ? -1 : 1;
                return a.label.compareToIgnoreCase(b.label);
            }
        });
        for (final Apps.Entry e : apps) {
            if (q.length() > 0
                    && !e.label.toLowerCase(Locale.ROOT).contains(q)
                    && !e.pkg.toLowerCase(Locale.ROOT).contains(q)) {
                continue;
            }
            LinearLayout card = Ui.card(this);
            LinearLayout row = Ui.row(this);
            if (e.icon != null) {
                ImageView iv = new ImageView(this);
                iv.setImageDrawable(e.icon);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        Ui.dp(this, 36), Ui.dp(this, 36));
                lp.rightMargin = Ui.dp(this, 10);
                row.addView(iv, lp);
            }
            LinearLayout texts = new LinearLayout(this);
            texts.setOrientation(LinearLayout.VERTICAL);
            texts.addView(Ui.text(this, e.label, 15, Ui.INK, false));
            texts.addView(Ui.text(this, e.pkg, 11, Ui.MUTED, false));
            row.addView(texts, Ui.weight());
            CheckBox cb = new CheckBox(this);
            cb.setChecked(canvas.apps.contains(e.pkg));
            cb.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(CompoundButton b, boolean checked) {
                    if (checked) {
                        if (!canvas.apps.contains(e.pkg)) canvas.apps.add(e.pkg);
                    } else {
                        canvas.apps.remove(e.pkg);
                    }
                    store.save(config);
                    OverlayService.refresh(AppPickerActivity.this);
                    updateSummary();
                }
            });
            row.addView(cb);
            card.addView(row);
            card.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { cb.setChecked(!cb.isChecked()); }
            });
            listBody.addView(card);
        }
    }
}
