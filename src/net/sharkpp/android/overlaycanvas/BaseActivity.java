package net.sharkpp.android.overlaycanvas;

import android.app.Activity;
import android.content.res.Configuration;
import android.os.Bundle;
import android.view.View;
import android.view.ViewTreeObserver;
import android.widget.EditText;

import net.sharkpp.android.uikit.Appearance;
import net.sharkpp.android.uikit.Theme;

/**
 * Shared appearance handling built on ui-kit: light/dark
 * (自動/ライト/ダーク) resolved before any view is created, and
 * following a system switch while the app is showing.
 *
 * <p>The accent keeps the blue the app's own Ui.java used before the
 * ui-kit migration, so the light appearance is unchanged; only the
 * neutral colours gain a dark variant. The canvas surfaces themselves
 * (placement editor, thumbnails, widget preview, full-screen preview
 * backgrounds) intentionally keep their fixed dark colours in both
 * appearances: they stand in for other apps' screens, and the widget
 * colours the user picked must judge the same there as on the real
 * overlay.
 *
 * <p>Subclasses rebuild their views in place from their in-memory
 * state ({@link #onAppearanceRebuild()}) instead of recreating the
 * activity, so screen, selection and editor zoom survive a switch.
 * While a text field has focus the rebuild is deferred until focus
 * leaves it, so typing (canvas name, custom clock format, colour
 * code, geometry, app search) is never interrupted mid-edit; the
 * screen simply keeps the old appearance until then.
 */
public abstract class BaseActivity extends Activity {
    private static final Theme APP_THEME = new Theme("ブルー",
            0xFF1565C0, 0xFF0D47A1, 0xFFE3F2FD, 0xFF16324F);

    protected Theme theme;
    protected Appearance.Mode appearanceMode;
    private boolean appearanceRebuildPending;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        appearanceMode = Store.appearanceMode(this);
        applyAppearance();
        getWindow().getDecorView().getViewTreeObserver()
                .addOnGlobalFocusChangeListener(
                        new ViewTreeObserver.OnGlobalFocusChangeListener() {
                            @Override
                            public void onGlobalFocusChanged(View oldFocus,
                                                             View newFocus) {
                                if (appearanceRebuildPending
                                        && !(newFocus instanceof EditText)) {
                                    appearanceRebuildPending = false;
                                    // Post so the field's own focus-loss
                                    // handling (restore-on-invalid etc.)
                                    // runs before the views are rebuilt.
                                    getWindow().getDecorView().post(new Runnable() {
                                        @Override public void run() {
                                            if (isFinishing()) return;
                                            applyAppearance();
                                            onAppearanceRebuild();
                                        }
                                    });
                                }
                            }
                        });
    }

    protected void applyAppearance() {
        boolean dark = Appearance.isDark(this, appearanceMode);
        Appearance.applyActivityTheme(this, dark);
        theme = APP_THEME.withDark(dark);
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (appearanceMode == Appearance.Mode.AUTO
                && Appearance.isDark(this, appearanceMode) != theme.dark) {
            requestAppearanceRebuild();
        }
    }

    /**
     * Re-read the saved appearance when returning to a screen that
     * stayed in the back stack while it changed elsewhere (manual
     * switch in 共通設定, or a system switch while paused). Returns
     * true when the resolved light/dark value changed and the theme
     * was re-applied; the caller then rebuilds its views (or is about
     * to rebuild them anyway in onResume).
     */
    protected boolean syncAppearanceOnResume() {
        Appearance.Mode mode = Store.appearanceMode(this);
        boolean dark = Appearance.isDark(this, mode);
        boolean changed = dark != theme.dark;
        appearanceMode = mode;
        if (changed) applyAppearance();
        return changed;
    }

    /** Apply a manual appearance choice and rebuild right away. */
    protected void setAppearanceMode(Appearance.Mode mode) {
        appearanceMode = mode;
        Store.setAppearanceMode(this, mode);
        applyAppearance();
        onAppearanceRebuild();
    }

    private void requestAppearanceRebuild() {
        if (getCurrentFocus() instanceof EditText) {
            // Do not yank the field away mid-typing; the focus
            // listener above applies the switch once editing ends.
            appearanceRebuildPending = true;
            return;
        }
        applyAppearance();
        onAppearanceRebuild();
    }

    /**
     * Rebuild the views with the current theme, keeping in-memory
     * state. The default recreates the activity; every screen here
     * overrides it with an in-place rebuild.
     */
    protected void onAppearanceRebuild() {
        recreate();
    }
}
