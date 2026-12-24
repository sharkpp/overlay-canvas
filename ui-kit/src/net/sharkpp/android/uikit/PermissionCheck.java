package net.sharkpp.android.uikit;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/**
 * Permission / setup checklist rows: state mark (✓ / ! / ?), label,
 * optional description, and an action button for items that still need
 * work. When everything is OK the list can collapse to a single summary
 * row, the pattern the setup screens use once setup is complete.
 *
 * <p>An item marked {@code optional} (e.g. the battery-optimisation
 * exemption) shows a muted mark instead of the red "!" while it is
 * missing, and does not hold back {@link #allOk(List)} or the
 * collapse: missing-but-optional must not read as setup incomplete.
 */
public final class PermissionCheck {
    private PermissionCheck() {}

    public enum State { OK, NG, UNKNOWN }

    public static final class Item {
        public final String id;
        public final String label;
        public String description;
        public State state = State.UNKNOWN;
        public String actionLabel = "設定する";
        /** Missing is acceptable; shown muted, ignored by allOk. */
        public boolean optional = false;

        public Item(String id, String label, String description, State state) {
            this.id = id;
            this.label = label;
            this.description = description;
            this.state = state;
        }
    }

    public interface Listener {
        void onAction(Item item);
    }

    public static final class Options {
        public boolean showDescription = true;
        public boolean showActionButton = true;
        public boolean showStateMark = true;
        /** Collapse to one "すべて完了" row when every item is OK. */
        public boolean collapseWhenAllOk = false;
    }

    public static boolean allOk(List<Item> items) {
        for (Item it : items) {
            if (it.state != State.OK && !it.optional) return false;
        }
        return !items.isEmpty();
    }

    public static LinearLayout build(Context c, Theme t, List<Item> items,
                                     Options o, Listener l) {
        LinearLayout root = Ui.column(c);
        if (o.collapseWhenAllOk && allOk(items)) {
            root.addView(row(c, t, new Item("all", "すべての項目が完了しています",
                    null, State.OK), o, null, true));
            return root;
        }
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) root.addView(Ui.divider(c, t));
            root.addView(row(c, t, items.get(i), o, l, false));
        }
        return root;
    }

    private static LinearLayout row(final Context c, Theme t, final Item it,
                                    Options o, final Listener l, boolean summary) {
        LinearLayout r = Ui.row(c);
        r.setPadding(0, Ui.dp(c, 8), 0, Ui.dp(c, 8));

        if (o.showStateMark) {
            String mark;
            int color;
            switch (it.state) {
                case OK: mark = "✓"; color = t.ok; break;
                case NG:
                    if (it.optional) { mark = "−"; color = t.faint; }
                    else { mark = "!"; color = t.warn; }
                    break;
                default: mark = "?"; color = t.unknown; break;
            }
            TextView badge = Ui.text(c, mark, 15, 0xFFFFFFFF, true);
            badge.setGravity(Gravity.CENTER);
            badge.setBackground(Ui.rounded(color, 14, c));
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                    Ui.dp(c, 28), Ui.dp(c, 28));
            blp.rightMargin = Ui.dp(c, 12);
            badge.setLayoutParams(blp);
            r.addView(badge);
        }

        LinearLayout texts = Ui.column(c);
        texts.setLayoutParams(Ui.weight());
        texts.addView(Ui.text(c, it.label, 15, t.ink, false));
        String sub = null;
        if (o.showDescription && it.description != null && !it.description.isEmpty()) {
            sub = it.description;
        }
        String stateText = it.state == State.OK ? "完了"
                : it.state == State.NG
                        ? (it.optional ? "任意（未許可でも可）" : "未完了")
                        : "未確認";
        TextView d = Ui.text(c, sub == null ? stateText : sub + "（" + stateText + "）",
                12, it.state == State.OK ? t.ok : t.muted, false);
        d.setPadding(0, Ui.dp(c, 2), Ui.dp(c, 8), 0);
        texts.addView(d);
        r.addView(texts);

        if (!summary && o.showActionButton && it.state != State.OK && l != null) {
            Button b = Ui.button(c, t, it.actionLabel, v -> l.onAction(it));
            r.addView(b);
        }
        return r;
    }
}
