package net.sharkpp.android.uikit;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Hamburger drawer: scrim + sliding panel with an app header (icon + name)
 * and menu items. The selected item is highlighted; hidden items (for
 * example デバッグ before developer mode is enabled) simply are not added,
 * or are added with {@code visible = false}.
 *
 * <p>Attach it to the root {@link FrameLayout} that holds the page, then
 * call {@link #open()} from the header's hamburger button. Back-key handling
 * stays with the activity: check {@link #isOpen()} and {@link #close()}.
 */
public final class DrawerMenu {
    public static final class Item {
        public final String id;
        public final String label;
        public String iconText;      // short glyph shown left of the label
        public boolean selected;
        public boolean visible = true;

        public Item(String id, String label) {
            this.id = id;
            this.label = label;
        }
    }

    public interface Listener {
        void onItemSelected(Item item);
    }

    private final Context context;
    private final Theme theme;
    private final View scrim;
    private final LinearLayout panel;
    private final LinearLayout itemsColumn;
    private final List<Item> items = new ArrayList<Item>();
    private final boolean showIcons;
    private final int panelWidthDp = 280;
    private Listener listener;
    private boolean open;

    /**
     * @param appName   shown in the drawer header; null hides the header
     * @param showIcons whether item icon glyphs are shown
     */
    public DrawerMenu(Context c, Theme t, String appName, boolean showIcons) {
        context = c;
        theme = t;
        this.showIcons = showIcons;

        scrim = new View(c);
        scrim.setBackgroundColor(0x66000000);
        scrim.setVisibility(View.GONE);
        scrim.setClickable(true);
        scrim.setOnClickListener(v -> close());

        panel = Ui.column(c);
        panel.setBackgroundColor(t.card);
        panel.setElevation(Ui.dp(c, 8));
        panel.setVisibility(View.GONE);

        if (appName != null) {
            LinearLayout header = Ui.row(c);
            header.setPadding(Ui.dp(c, 16), Ui.dp(c, 16), Ui.dp(c, 16), Ui.dp(c, 12));
            ImageView icon = new ImageView(c);
            try {
                icon.setImageDrawable(c.getPackageManager()
                        .getApplicationIcon(c.getPackageName()));
            } catch (Exception ignored) {}
            icon.setLayoutParams(new LinearLayout.LayoutParams(
                    Ui.dp(c, 40), Ui.dp(c, 40)));
            header.addView(icon);
            TextView name = Ui.text(c, appName, 18, t.ink, true);
            name.setPadding(Ui.dp(c, 12), 0, 0, 0);
            header.addView(name);
            panel.addView(header);
            panel.addView(Ui.divider(c, t));
        }

        itemsColumn = Ui.column(c);
        itemsColumn.setPadding(0, Ui.dp(c, 8), 0, Ui.dp(c, 16));
        ScrollView scroll = new ScrollView(c);
        scroll.addView(itemsColumn);
        panel.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
    }

    public void setListener(Listener l) {
        listener = l;
    }

    public void setItems(List<Item> newItems) {
        items.clear();
        items.addAll(newItems);
        rebuild();
    }

    public void setSelected(String id) {
        for (Item it : items) it.selected = it.id.equals(id);
        rebuild();
    }

    private void rebuild() {
        itemsColumn.removeAllViews();
        for (final Item it : items) {
            if (!it.visible) continue;
            LinearLayout row = Ui.row(context);
            row.setPadding(Ui.dp(context, 20), Ui.dp(context, 14),
                    Ui.dp(context, 16), Ui.dp(context, 14));
            if (it.selected) row.setBackgroundColor(theme.accentSoft);
            if (showIcons && it.iconText != null && !it.iconText.isEmpty()) {
                TextView icon = Ui.text(context, it.iconText, 16,
                        it.selected ? theme.accent : theme.muted, false);
                icon.setWidth(Ui.dp(context, 36));
                row.addView(icon);
            }
            TextView label = Ui.text(context, it.label, 16,
                    it.selected ? theme.accent : theme.ink, it.selected);
            label.setLayoutParams(Ui.weight());
            row.addView(label);
            row.setOnClickListener(v -> {
                close();
                if (listener != null) listener.onItemSelected(it);
            });
            itemsColumn.addView(row);
        }
    }

    /** Add scrim + panel on top of {@code root}. Call once, after the page. */
    public void attachTo(FrameLayout root) {
        root.addView(scrim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                Ui.dp(context, panelWidthDp),
                ViewGroup.LayoutParams.MATCH_PARENT);
        lp.gravity = Gravity.START;
        root.addView(panel, lp);
    }

    /**
     * Remove the scrim + panel added by {@link #attachTo(FrameLayout)}.
     * For rebuilding only the header/drawer chrome with a new theme
     * (light/dark switch) while keeping the page underneath — and any
     * state it holds, such as a running camera preview — untouched.
     * Safe to call when not attached.
     */
    public void detach() {
        open = false;
        panel.animate().cancel();
        panel.setVisibility(View.GONE);
        scrim.setVisibility(View.GONE);
        ViewGroup parent = (ViewGroup) scrim.getParent();
        if (parent != null) parent.removeView(scrim);
        parent = (ViewGroup) panel.getParent();
        if (parent != null) parent.removeView(panel);
    }

    public boolean isOpen() {
        return open;
    }

    public void open() {
        if (open) return;
        open = true;
        panel.setTranslationX(-Ui.dp(context, panelWidthDp));
        panel.setVisibility(View.VISIBLE);
        scrim.setVisibility(View.VISIBLE);
        panel.animate().translationX(0).setDuration(180).start();
    }

    public void close() {
        if (!open) return;
        open = false;
        scrim.setVisibility(View.GONE);
        panel.animate().translationX(-Ui.dp(context, panelWidthDp))
                .setDuration(180)
                .withEndAction(() -> panel.setVisibility(View.GONE))
                .start();
    }

    public void toggle() {
        if (open) close(); else open();
    }
}
