package dz.spygame.aljassous;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * الجاسوس DZ — Single-activity native Android pass-and-play party game in Algerian Darja (RTL).
 */
public class MainActivity extends Activity {

    private enum Screen {
        HOME,
        SETUP,
        CUSTOM_WORDS,
        REVEAL,
        DISCUSSION,
        VOTE_HANDOFF,
        VOTE_CAST,
        REVEAL_RESULT,
        SPY_GUESS,
        FINAL_SUMMARY
    }

    private GameStore store;
    private SoundHaptics sfx;
    private final GameSession session = new GameSession();

    private FrameLayout rootFrame;
    private NeonViews.AmbientBackgroundView ambientBg;
    private FrameLayout contentContainer;
    private Screen currentScreen = Screen.HOME;

    // Setup editable state
    private final List<String> draftPlayerNames = new ArrayList<>();
    private Category draftCategory = Category.FOOD;
    private int draftTimerSeconds = 180;
    private List<String> customWords = new ArrayList<>();

    // Reveal screen state
    private int revealPlayerIdx = 0;
    private boolean currentPlayerHasPeeked = false;

    // Discussion timer state
    private final Handler handler = new Handler(Looper.getMainLooper());
    private int timerRemaining = 180;
    private int timerTotal = 180;
    private boolean timerRunning = false;
    private boolean timerDisabled = false;
    private NeonViews.CircularTimerView activeTimerView = null;
    private TextView activeTimerToggleBtn = null;

    // Voting screen state
    private Integer selectedVoteTargetId = null;

    // Timer runnable
    private final Runnable timerTickRunnable = new Runnable() {
        @Override
        public void run() {
            if (!timerRunning || timerDisabled) return;
            timerRemaining--;
            if (activeTimerView != null) {
                activeTimerView.update(timerRemaining, timerTotal, timerRunning, false);
            }
            if (timerRemaining <= 5 && timerRemaining > 0) {
                sfx.timerTick();
            }
            if (timerRemaining <= 0) {
                timerRunning = false;
                if (activeTimerView != null) {
                    activeTimerView.update(0, timerTotal, false, false);
                }
                if (activeTimerToggleBtn != null) {
                    activeTimerToggleBtn.setText("إعادة");
                }
                sfx.timerEnd();
                showToast("خلاص الوقت! يلا للتصويت 🗳️");
                return;
            }
            handler.postDelayed(this, 1000);
        }
    };

    private Runnable pendingRevealRunnable = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Fonts.init(this);

        // Edge-to-edge dark system bars
        Window w = getWindow();
        w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        w.setStatusBarColor(Color.TRANSPARENT);
        w.setNavigationBarColor(Color.TRANSPARENT);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            w.setDecorFitsSystemWindows(false);
        } else {
            w.getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        }
        w.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        store = new GameStore(this);
        sfx = new SoundHaptics(this, store.isMuted());

        draftPlayerNames.addAll(store.getSavedPlayerNames());
        draftCategory = store.getSelectedCategory();
        draftTimerSeconds = store.getTimerSeconds();
        customWords = store.getCustomWords();
        session.syncPlayers(draftPlayerNames, true);

        rootFrame = new FrameLayout(this);
        rootFrame.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        rootFrame.setBackgroundColor(NeonViews.BG_DEEP);

        ambientBg = new NeonViews.AmbientBackgroundView(this);
        rootFrame.addView(ambientBg, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        contentContainer = new FrameLayout(this);
        contentContainer.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        rootFrame.addView(contentContainer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Respect status bar, notch, gesture bar, and keyboard insets on Android 7..16
        rootFrame.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public android.view.WindowInsets onApplyWindowInsets(View v, android.view.WindowInsets insets) {
                int top, bottom, left, right;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    android.graphics.Insets sys = insets.getInsets(
                            android.view.WindowInsets.Type.systemBars() | android.view.WindowInsets.Type.ime());
                    top = sys.top;
                    bottom = sys.bottom;
                    left = sys.left;
                    right = sys.right;
                } else {
                    top = insets.getSystemWindowInsetTop();
                    bottom = insets.getSystemWindowInsetBottom();
                    left = insets.getSystemWindowInsetLeft();
                    right = insets.getSystemWindowInsetRight();
                }
                contentContainer.setPadding(left, top, right, bottom);
                return insets;
            }
        });

        setContentView(rootFrame);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            rootFrame.requestApplyInsets();
        }

        navigate(Screen.HOME, false);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (timerRunning) {
            pauseTimer();
        }
    }

    @Override
    protected void onDestroy() {
        stopTimer();
        cancelPendingReveal();
        if (sfx != null) sfx.release();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        sfx.click();
        switch (currentScreen) {
            case HOME:
                super.onBackPressed();
                break;
            case SETUP:
            case CUSTOM_WORDS:
                navigate(Screen.HOME, true);
                break;
            case REVEAL:
            case DISCUSSION:
            case VOTE_HANDOFF:
            case VOTE_CAST:
                showConfirmExitRoundDialog();
                break;
            case REVEAL_RESULT:
            case SPY_GUESS:
                // Avoid accidental skip of critical reveal
                showToast("كمّل الجولة باش تبان النتيجة!");
                break;
            case FINAL_SUMMARY:
                navigate(Screen.SETUP, true);
                break;
        }
    }

    private void cancelPendingReveal() {
        if (pendingRevealRunnable != null) {
            handler.removeCallbacks(pendingRevealRunnable);
            pendingRevealRunnable = null;
        }
    }

    private void stopTimer() {
        timerRunning = false;
        handler.removeCallbacks(timerTickRunnable);
    }

    private void pauseTimer() {
        timerRunning = false;
        handler.removeCallbacks(timerTickRunnable);
        if (activeTimerToggleBtn != null) {
            activeTimerToggleBtn.setText("كمّل");
        }
        if (activeTimerView != null) {
            activeTimerView.update(timerRemaining, timerTotal, false, timerDisabled);
        }
    }

    private void startTimer() {
        if (timerDisabled) return;
        if (timerRemaining <= 0) {
            timerRemaining = timerTotal;
        }
        timerRunning = true;
        handler.removeCallbacks(timerTickRunnable);
        handler.postDelayed(timerTickRunnable, 1000);
        if (activeTimerToggleBtn != null) {
            activeTimerToggleBtn.setText("حبّس");
        }
        if (activeTimerView != null) {
            activeTimerView.update(timerRemaining, timerTotal, true, false);
        }
    }

    private void showToast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }

    private void hideKeyboard() {
        try {
            View v = getCurrentFocus();
            if (v != null) {
                InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
                if (imm != null) imm.hideSoftInputFromWindow(v.getWindowToken(), 0);
            }
        } catch (Exception ignored) {}
    }

    private void navigate(Screen target, boolean animate) {
        hideKeyboard();
        cancelPendingReveal();
        if (target != Screen.DISCUSSION) {
            stopTimer();
            activeTimerView = null;
            activeTimerToggleBtn = null;
        }
        currentScreen = target;

        // Shift ambient glow colors slightly per phase for extra drama
        if (target == Screen.REVEAL_RESULT || target == Screen.SPY_GUESS) {
            ambientBg.setAccentColors(NeonViews.NEON_MAGENTA, NeonViews.NEON_PURPLE);
        } else if (target == Screen.DISCUSSION) {
            ambientBg.setAccentColors(NeonViews.NEON_GOLD, NeonViews.NEON_CYAN);
        } else if (target == Screen.FINAL_SUMMARY) {
            ambientBg.setAccentColors(NeonViews.NEON_EMERALD, NeonViews.NEON_GOLD);
        } else if (target == Screen.CUSTOM_WORDS) {
            ambientBg.setAccentColors(NeonViews.NEON_PURPLE, NeonViews.NEON_CYAN);
        } else {
            ambientBg.setAccentColors(NeonViews.NEON_CYAN, NeonViews.NEON_EMERALD);
        }

        View next;
        switch (target) {
            case HOME:
                next = buildHomeScreen();
                break;
            case SETUP:
                next = buildSetupScreen();
                break;
            case CUSTOM_WORDS:
                next = buildCustomWordsScreen();
                break;
            case REVEAL:
                next = buildRevealScreen();
                break;
            case DISCUSSION:
                next = buildDiscussionScreen();
                break;
            case VOTE_HANDOFF:
                next = buildVoteHandoffScreen();
                break;
            case VOTE_CAST:
                next = buildVoteCastScreen();
                break;
            case REVEAL_RESULT:
                next = buildRevealResultScreen();
                break;
            case SPY_GUESS:
                next = buildSpyGuessScreen();
                break;
            case FINAL_SUMMARY:
            default:
                next = buildFinalSummaryScreen();
                break;
        }

        contentContainer.removeAllViews();
        contentContainer.addView(next, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        if (animate) {
            next.setAlpha(0f);
            next.setTranslationY(dp(18));
            next.animate().alpha(1f).translationY(0f)
                    .setDuration(230)
                    .setInterpolator(new AccelerateDecelerateInterpolator())
                    .start();
        }
    }

    private int dp(float val) {
        return NeonViews.dp(this, val);
    }

    private LinearLayout vStack() {
        LinearLayout ll = new LinearLayout(this);
        ll.setOrientation(LinearLayout.VERTICAL);
        ll.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        return ll;
    }

    private LinearLayout hStack() {
        LinearLayout ll = new LinearLayout(this);
        ll.setOrientation(LinearLayout.HORIZONTAL);
        ll.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        ll.setGravity(Gravity.CENTER_VERTICAL);
        return ll;
    }

    private View spacer(int heightDp) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(heightDp)));
        return v;
    }

    private View hSpacer(int widthDp) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(widthDp), 1));
        return v;
    }

    private LinearLayout.LayoutParams matchWrap(int topMarginDp, int bottomMarginDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(topMarginDp);
        lp.bottomMargin = dp(bottomMarginDp);
        return lp;
    }

    private LinearLayout buildTopBar(String title, final Runnable onBack, View extraRightAction) {
        LinearLayout bar = hStack();
        bar.setPadding(dp(16), dp(10), dp(16), dp(8));

        if (onBack != null) {
            TextView backBtn = NeonViews.iconCircleButton(this, "→", NeonViews.NEON_CYAN, 44);
            backBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
            backBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    sfx.click();
                    onBack.run();
                }
            });
            bar.addView(backBtn);
            bar.addView(hSpacer(10));
        }

        TextView tvTitle = NeonViews.label(this, title, 20f, NeonViews.TEXT_PRIMARY, Fonts.extraBold());
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tvTitle.setLayoutParams(titleLp);
        tvTitle.setGravity(onBack != null ? Gravity.CENTER_VERTICAL : Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        bar.addView(tvTitle);

        if (extraRightAction != null) {
            bar.addView(extraRightAction);
            bar.addView(hSpacer(8));
        }

        bar.addView(buildMuteButton());
        return bar;
    }

    private View buildMuteButton() {
        final TextView muteBtn = NeonViews.iconCircleButton(this,
                sfx.isMuted() ? "🔇" : "🔊",
                sfx.isMuted() ? NeonViews.NEON_MAGENTA : NeonViews.NEON_EMERALD,
                44);
        muteBtn.setContentDescription("كتم الصوت");
        muteBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean nowMuted = !sfx.isMuted();
                sfx.setMuted(nowMuted);
                store.setMuted(nowMuted);
                muteBtn.setText(nowMuted ? "🔇" : "🔊");
                int color = nowMuted ? NeonViews.NEON_MAGENTA : NeonViews.NEON_EMERALD;
                muteBtn.setTextColor(color);
                muteBtn.setBackground(NeonViews.rippleCard(MainActivity.this,
                        NeonViews.withAlpha(NeonViews.BG_CARD_ELEVATED, 230),
                        NeonViews.withAlpha(color, 130), 1.3f, 22, color));
                if (!nowMuted) {
                    sfx.click();
                    showToast("الصوت شغّال 🔊");
                } else {
                    showToast("الصوت مكتوم 🔇");
                }
            }
        });
        return muteBtn;
    }

    private ScrollView wrapScroll(View inner) {
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.setVerticalScrollBarEnabled(false);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        sv.addView(inner);
        return sv;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 1. HOME SCREEN
    // ─────────────────────────────────────────────────────────────────────────
    private View buildHomeScreen() {
        LinearLayout root = vStack();

        // Top action row (mute + rules quick access)
        LinearLayout top = hStack();
        top.setPadding(dp(18), dp(12), dp(18), dp(4));
        TextView badge = NeonViews.pillBadge(this, "🇩🇿 100% دزايري • بلا نت", NeonViews.NEON_EMERALD);
        top.addView(badge);
        View gap = new View(this);
        gap.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        top.addView(gap);
        top.addView(buildMuteButton());
        root.addView(top);

        LinearLayout center = vStack();
        center.setGravity(Gravity.CENTER_HORIZONTAL);
        center.setPadding(dp(24), dp(8), dp(24), dp(20));

        // Animated radar + logo emblem
        FrameLayout logoWrap = new FrameLayout(this);
        int radarPx = dp(215);
        LinearLayout.LayoutParams logoLp = new LinearLayout.LayoutParams(radarPx, radarPx);
        logoLp.gravity = Gravity.CENTER_HORIZONTAL;
        logoWrap.setLayoutParams(logoLp);

        NeonViews.RadarPulseView radar = new NeonViews.RadarPulseView(this);
        logoWrap.addView(radar, new FrameLayout.LayoutParams(radarPx, radarPx));

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.spy_logo);
        logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int iconPx = dp(132);
        FrameLayout.LayoutParams iconLp = new FrameLayout.LayoutParams(iconPx, iconPx, Gravity.CENTER);
        logoWrap.addView(logo, iconLp);

        center.addView(logoWrap);
        center.addView(spacer(6));

        TextView title = NeonViews.label(this, "الجاسوس DZ", 36f, NeonViews.TEXT_PRIMARY, Fonts.extraBold());
        title.setGravity(Gravity.CENTER);
        title.setShadowLayer(dp(14), 0, 0, NeonViews.withAlpha(NeonViews.NEON_CYAN, 160));
        center.addView(title);

        center.addView(spacer(6));
        TextView subtitle = NeonViews.label(this, "تيليفون واحد • دور واحد • شكون يبلّف بيناتكم؟", 15.5f, NeonViews.TEXT_SECONDARY, Fonts.medium());
        subtitle.setGravity(Gravity.CENTER);
        center.addView(subtitle);

        center.addView(spacer(22));

        // Stats mini bar
        LinearLayout statsRow = hStack();
        statsRow.setGravity(Gravity.CENTER);
        int totalWords = WordBank.getWordCount(Category.MIXED, customWords);
        statsRow.addView(NeonViews.pillBadge(this, "3 - 12 لاعب", NeonViews.NEON_CYAN));
        statsRow.addView(hSpacer(8));
        statsRow.addView(NeonViews.pillBadge(this, totalWords + "+ كلمة", NeonViews.NEON_GOLD));
        statsRow.addView(hSpacer(8));
        statsRow.addView(NeonViews.pillBadge(this, "بلا إعلانات", NeonViews.NEON_PURPLE));
        center.addView(statsRow);

        center.addView(spacer(26));

        TextView playBtn = NeonViews.primaryButton(this, "ابدأ اللعب 🎮", NeonViews.NEON_CYAN, NeonViews.NEON_EMERALD, NeonViews.BG_DEEP);
        playBtn.setLayoutParams(matchWrap(0, 12));
        playBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sfx.click();
                navigate(Screen.SETUP, true);
            }
        });
        center.addView(playBtn);

        TextView customBtn = NeonViews.outlineButton(this, "✍️  زيد كلمات من عندك (" + customWords.size() + ")", NeonViews.NEON_PURPLE);
        customBtn.setLayoutParams(matchWrap(0, 12));
        customBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sfx.click();
                navigate(Screen.CUSTOM_WORDS, true);
            }
        });
        center.addView(customBtn);

        LinearLayout bottomRow = hStack();
        bottomRow.setLayoutParams(matchWrap(0, 0));

        TextView rulesBtn = NeonViews.outlineButton(this, "❓ كيفاش تلعب؟", NeonViews.NEON_GOLD);
        LinearLayout.LayoutParams halfLp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        rulesBtn.setLayoutParams(halfLp1);
        rulesBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        rulesBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sfx.click();
                showRulesDialog();
            }
        });
        bottomRow.addView(rulesBtn);

        bottomRow.addView(hSpacer(10));

        TextView scoresBtn = NeonViews.outlineButton(this, "🏆 الترتيب", NeonViews.NEON_CYAN);
        LinearLayout.LayoutParams halfLp2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        scoresBtn.setLayoutParams(halfLp2);
        scoresBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        scoresBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sfx.click();
                showLeaderboardDialog();
            }
        });
        bottomRow.addView(scoresBtn);

        center.addView(bottomRow);

        ScrollView sv = wrapScroll(center);
        LinearLayout.LayoutParams svLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        sv.setLayoutParams(svLp);
        root.addView(sv);

        return root;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 2. SETUP SCREEN (Players 3-12, Category, Timer)
    // ─────────────────────────────────────────────────────────────────────────
    private View buildSetupScreen() {
        LinearLayout root = vStack();
        TextView scoresQuick = NeonViews.iconCircleButton(this, "🏆", NeonViews.NEON_GOLD, 44);
        scoresQuick.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sfx.click();
                showLeaderboardDialog();
            }
        });
        root.addView(buildTopBar("إعداد الجولة", new Runnable() {
            @Override
            public void run() {
                saveDraftSettings();
                navigate(Screen.HOME, true);
            }
        }, scoresQuick));

        final LinearLayout body = vStack();
        body.setPadding(dp(18), dp(6), dp(18), dp(22));

        // ── Players Card ──
        final LinearLayout playersCard = vStack();
        playersCard.setPadding(dp(16), dp(14), dp(16), dp(14));
        playersCard.setBackground(NeonViews.cardDrawable(this, NeonViews.BG_CARD, NeonViews.BORDER_SUBTLE, 1.3f, 20));
        playersCard.setLayoutParams(matchWrap(4, 14));

        LinearLayout pHeader = hStack();
        TextView pTitle = NeonViews.label(this, "👥 اللاعبين", 18f, NeonViews.TEXT_PRIMARY, Fonts.extraBold());
        pHeader.addView(pTitle);
        View pGap = new View(this);
        pGap.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        pHeader.addView(pGap);

        final TextView spyCountBadge = NeonViews.pillBadge(this, "", NeonViews.NEON_MAGENTA);
        pHeader.addView(spyCountBadge);
        pHeader.addView(hSpacer(6));
        final TextView countBadge = NeonViews.pillBadge(this, "", NeonViews.NEON_CYAN);
        pHeader.addView(countBadge);
        playersCard.addView(pHeader);
        playersCard.addView(spacer(10));

        final LinearLayout playerListContainer = vStack();
        playersCard.addView(playerListContainer);

        final TextView addPlayerBtn = NeonViews.outlineButton(this, "+ زيد لاعب", NeonViews.NEON_EMERALD);
        addPlayerBtn.setLayoutParams(matchWrap(8, 0));
        addPlayerBtn.setMinimumHeight(dp(48));

        final Runnable[] refreshPlayersRef = new Runnable[1];
        refreshPlayersRef[0] = new Runnable() {
            @Override
            public void run() {
                playerListContainer.removeAllViews();
                int count = draftPlayerNames.size();
                countBadge.setText(count + " / 12");
                boolean twoSpies = count >= 8;
                spyCountBadge.setText(twoSpies ? "2 جواسيس 🕵️🕵️" : "جاسوس واحد 🕵️");
                int sc = twoSpies ? NeonViews.NEON_MAGENTA : NeonViews.NEON_GOLD;
                spyCountBadge.setTextColor(sc);
                spyCountBadge.setBackground(NeonViews.cardDrawable(MainActivity.this,
                        NeonViews.withAlpha(sc, 28), NeonViews.withAlpha(sc, 145), 1.2f, 20));

                for (int i = 0; i < count; i++) {
                    final int idx = i;
                    LinearLayout row = hStack();
                    row.setLayoutParams(matchWrap(0, 8));

                    TextView num = NeonViews.label(MainActivity.this, String.valueOf(i + 1), 14f, NeonViews.NEON_CYAN, Fonts.extraBold());
                    num.setGravity(Gravity.CENTER);
                    num.setBackground(NeonViews.cardDrawable(MainActivity.this,
                            NeonViews.withAlpha(NeonViews.NEON_CYAN, 25),
                            NeonViews.withAlpha(NeonViews.NEON_CYAN, 110), 1f, 12));
                    LinearLayout.LayoutParams numLp = new LinearLayout.LayoutParams(dp(34), dp(46));
                    num.setLayoutParams(numLp);
                    row.addView(num);
                    row.addView(hSpacer(8));

                    EditText et = new EditText(MainActivity.this);
                    et.setText(draftPlayerNames.get(i));
                    et.setHint("اسم اللاعب " + (i + 1));
                    et.setHintTextColor(0xFF64748B);
                    et.setTextColor(NeonViews.TEXT_PRIMARY);
                    et.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
                    et.setTypeface(Fonts.bold());
                    et.setSingleLine(true);
                    et.setImeOptions(EditorInfo.IME_ACTION_NEXT);
                    et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
                    et.setTextDirection(View.TEXT_DIRECTION_RTL);
                    et.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
                    et.setPadding(dp(14), dp(10), dp(14), dp(10));
                    et.setBackground(NeonViews.cardDrawable(MainActivity.this, NeonViews.BG_INPUT, NeonViews.BORDER_SUBTLE, 1.1f, 12));
                    et.setLayoutParams(new LinearLayout.LayoutParams(0, dp(46), 1f));
                    et.addTextChangedListener(new TextWatcher() {
                        @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                        @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
                        @Override public void afterTextChanged(Editable s) {
                            if (idx < draftPlayerNames.size()) {
                                draftPlayerNames.set(idx, s.toString());
                            }
                        }
                    });
                    row.addView(et);

                    if (count > 3) {
                        row.addView(hSpacer(8));
                        TextView delBtn = NeonViews.label(MainActivity.this, "✕", 16f, NeonViews.NEON_MAGENTA, Fonts.extraBold());
                        delBtn.setGravity(Gravity.CENTER);
                        delBtn.setBackground(NeonViews.rippleCard(MainActivity.this,
                                NeonViews.withAlpha(NeonViews.NEON_MAGENTA, 25),
                                NeonViews.withAlpha(NeonViews.NEON_MAGENTA, 130), 1.1f, 12, NeonViews.NEON_MAGENTA));
                        delBtn.setLayoutParams(new LinearLayout.LayoutParams(dp(42), dp(46)));
                        delBtn.setOnClickListener(new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                sfx.click();
                                if (draftPlayerNames.size() > 3) {
                                    draftPlayerNames.remove(idx);
                                    refreshPlayersRef[0].run();
                                }
                            }
                        });
                        row.addView(delBtn);
                    }

                    playerListContainer.addView(row);
                }

                addPlayerBtn.setVisibility(count < 12 ? View.VISIBLE : View.GONE);
            }
        };

        addPlayerBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sfx.click();
                if (draftPlayerNames.size() < 12) {
                    draftPlayerNames.add("");
                    refreshPlayersRef[0].run();
                }
            }
        });
        playersCard.addView(addPlayerBtn);
        refreshPlayersRef[0].run();
        body.addView(playersCard);

        // ── Category Picker ──
        LinearLayout catHeader = hStack();
        catHeader.setLayoutParams(matchWrap(2, 8));
        catHeader.addView(NeonViews.label(this, "🎯 خير الصنف", 18f, NeonViews.TEXT_PRIMARY, Fonts.extraBold()));
        View cGap = new View(this);
        cGap.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        catHeader.addView(cGap);
        TextView manageCustomLink = NeonViews.pillBadge(this, "إدارة كلماتي ✍️", NeonViews.NEON_PURPLE);
        manageCustomLink.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sfx.click();
                saveDraftSettings();
                navigate(Screen.CUSTOM_WORDS, true);
            }
        });
        catHeader.addView(manageCustomLink);
        body.addView(catHeader);

        final LinearLayout catGrid = vStack();
        body.addView(catGrid);

        final Runnable[] refreshCatsRef = new Runnable[1];
        refreshCatsRef[0] = new Runnable() {
            @Override
            public void run() {
                catGrid.removeAllViews();
                Category[] all = Category.values();
                for (int i = 0; i < all.length; i += 2) {
                    LinearLayout row = hStack();
                    row.setLayoutParams(matchWrap(0, 10));
                    row.addView(buildCategoryCard(all[i], refreshCatsRef[0]));
                    row.addView(hSpacer(10));
                    if (i + 1 < all.length) {
                        row.addView(buildCategoryCard(all[i + 1], refreshCatsRef[0]));
                    } else {
                        View empty = new View(MainActivity.this);
                        empty.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
                        row.addView(empty);
                    }
                    catGrid.addView(row);
                }
            }
        };
        refreshCatsRef[0].run();

        // ── Timer Picker ──
        body.addView(spacer(6));
        TextView timerLabel = NeonViews.label(this, "⏱️ مؤقت النقاش", 18f, NeonViews.TEXT_PRIMARY, Fonts.extraBold());
        timerLabel.setLayoutParams(matchWrap(0, 8));
        body.addView(timerLabel);

        final int[] timerOptions = new int[]{60, 120, 180, 300, 0};
        final String[] timerNames = new String[]{"1 د", "2 د", "3 د", "5 د", "بلا"};
        final LinearLayout timerRow = hStack();
        timerRow.setLayoutParams(matchWrap(0, 12));

        final Runnable[] refreshTimersRef = new Runnable[1];
        refreshTimersRef[0] = new Runnable() {
            @Override
            public void run() {
                timerRow.removeAllViews();
                for (int i = 0; i < timerOptions.length; i++) {
                    final int secs = timerOptions[i];
                    boolean selected = draftTimerSeconds == secs;
                    TextView chip = NeonViews.label(MainActivity.this, timerNames[i], 15f,
                            selected ? NeonViews.BG_DEEP : NeonViews.TEXT_PRIMARY,
                            Fonts.extraBold());
                    chip.setGravity(Gravity.CENTER);
                    chip.setPadding(dp(4), dp(12), dp(4), dp(12));
                    chip.setBackground(selected
                            ? NeonViews.cardDrawable(MainActivity.this, NeonViews.NEON_CYAN, NeonViews.NEON_CYAN, 0, 14)
                            : NeonViews.rippleCard(MainActivity.this, NeonViews.BG_CARD, NeonViews.BORDER_SUBTLE, 1.2f, 14, NeonViews.NEON_CYAN));
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                    if (i < timerOptions.length - 1) lp.leftMargin = dp(6);
                    chip.setLayoutParams(lp);
                    chip.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            sfx.click();
                            draftTimerSeconds = secs;
                            refreshTimersRef[0].run();
                        }
                    });
                    timerRow.addView(chip);
                }
            }
        };
        refreshTimersRef[0].run();
        body.addView(timerRow);

        ScrollView sv = wrapScroll(body);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // ── Sticky Bottom Start Button ──
        LinearLayout footer = vStack();
        footer.setPadding(dp(18), dp(10), dp(18), dp(14));
        footer.setBackgroundColor(0xCC070913);

        TextView startBtn = NeonViews.primaryButton(this, "وزّع الأدوار 🕵️",
                NeonViews.NEON_CYAN, NeonViews.NEON_EMERALD, NeonViews.BG_DEEP);
        startBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sfx.click();
                tryStartRoundFromSetup();
            }
        });
        footer.addView(startBtn);
        root.addView(footer);

        return root;
    }

    private View buildCategoryCard(final Category cat, final Runnable refreshCats) {
        boolean selected = draftCategory == cat;
        int count = WordBank.getWordCount(cat, customWords);

        LinearLayout card = vStack();
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(dp(10), dp(14), dp(10), dp(12));
        card.setBackground(selected
                ? NeonViews.gradientCardDrawable(this,
                NeonViews.withAlpha(cat.color, 55),
                NeonViews.withAlpha(NeonViews.BG_CARD_ELEVATED, 240),
                cat.color, 2.2f, 18)
                : NeonViews.rippleCard(this, NeonViews.BG_CARD, NeonViews.BORDER_SUBTLE, 1.2f, 18, cat.color));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        card.setLayoutParams(lp);
        NeonViews.attachBounce(card);

        TextView emoji = NeonViews.label(this, cat.emoji, 26f, NeonViews.TEXT_PRIMARY, Fonts.bold());
        emoji.setGravity(Gravity.CENTER);
        card.addView(emoji);
        card.addView(spacer(4));

        TextView name = NeonViews.label(this, cat.title, 15.5f,
                selected ? cat.color : NeonViews.TEXT_PRIMARY, Fonts.extraBold());
        name.setGravity(Gravity.CENTER);
        name.setMaxLines(1);
        card.addView(name);
        card.addView(spacer(3));

        String meta = cat == Category.CUSTOM && count < 4
                ? "زيد على الأقل 4 (" + count + ")"
                : count + " كلمة";
        TextView sub = NeonViews.label(this, meta, 11.5f,
                cat == Category.CUSTOM && count < 4 ? NeonViews.NEON_MAGENTA : NeonViews.TEXT_SECONDARY,
                Fonts.medium());
        sub.setGravity(Gravity.CENTER);
        card.addView(sub);

        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sfx.click();
                draftCategory = cat;
                refreshCats.run();
            }
        });
        return card;
    }

    private void saveDraftSettings() {
        List<String> cleaned = new ArrayList<>();
        for (int i = 0; i < draftPlayerNames.size(); i++) {
            String n = draftPlayerNames.get(i).trim();
            if (n.isEmpty()) n = "اللاعب " + (i + 1);
            cleaned.add(n);
        }
        store.savePlayerNames(cleaned);
        store.setSelectedCategory(draftCategory);
        store.setTimerSeconds(draftTimerSeconds);
    }

    private void tryStartRoundFromSetup() {
        List<String> cleaned = new ArrayList<>();
        for (int i = 0; i < draftPlayerNames.size(); i++) {
            String n = draftPlayerNames.get(i).trim();
            if (n.isEmpty()) n = "اللاعب " + (i + 1);
            // Make duplicate names unique so voting/scores never collide
            String unique = n;
            int suffix = 2;
            while (cleaned.contains(unique)) {
                unique = n + " " + suffix;
                suffix++;
            }
            cleaned.add(unique);
        }
        if (cleaned.size() < 3) {
            showToast("لازم على الأقل 3 لاعبين!");
            return;
        }
        if (draftCategory == Category.CUSTOM && customWords.size() < 4) {
            showToast("زيد على الأقل 4 كلمات من عندك باش تلعب بهاد الصنف!");
            navigate(Screen.CUSTOM_WORDS, true);
            return;
        }

        draftPlayerNames.clear();
        draftPlayerNames.addAll(cleaned);
        store.savePlayerNames(cleaned);
        store.setSelectedCategory(draftCategory);
        store.setTimerSeconds(draftTimerSeconds);

        // Preserve scores if player names match
        session.syncPlayers(cleaned, false);
        launchNewRound();
    }

    private void launchNewRound() {
        if (draftCategory == Category.CUSTOM && customWords.size() < 4) {
            showToast("رجعناك لصنف الأكلات لأن كلماتك أقل من 4");
            draftCategory = Category.FOOD;
        }
        boolean reshuffled = session.startRound(draftCategory, customWords, draftTimerSeconds);
        if (reshuffled) {
            showToast("خلصو الكلمات، عاودنا خلطناهم من جديد! 🔄");
        }
        revealPlayerIdx = 0;
        currentPlayerHasPeeked = false;
        navigate(Screen.REVEAL, true);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 3. CUSTOM WORDS SCREEN
    // ─────────────────────────────────────────────────────────────────────────
    private View buildCustomWordsScreen() {
        LinearLayout root = vStack();
        root.addView(buildTopBar("كلمات من عندي", new Runnable() {
            @Override
            public void run() {
                navigate(Screen.SETUP, true);
            }
        }, null));

        LinearLayout body = vStack();
        body.setPadding(dp(18), dp(8), dp(18), dp(22));

        // Info Card
        LinearLayout info = vStack();
        info.setPadding(dp(16), dp(14), dp(16), dp(14));
        info.setBackground(NeonViews.cardDrawable(this,
                NeonViews.withAlpha(NeonViews.NEON_PURPLE, 26),
                NeonViews.withAlpha(NeonViews.NEON_PURPLE, 140), 1.3f, 18));
        info.addView(NeonViews.label(this, "✍️ زيد الكلمات اللي تحبها!", 17f, NeonViews.TEXT_PRIMARY, Fonts.extraBold()));
        info.addView(spacer(4));
        info.addView(NeonViews.label(this, "تقدر تزيد كلمة وحدة ولا بزاف كلمات مفصولين بفاصلة (،). الكلمات تتحفظ بلا إنترنت وتدخل تاني مع صنف \"مخلط\".",
                13.5f, NeonViews.TEXT_SECONDARY, Fonts.regular()));
        info.setLayoutParams(matchWrap(0, 14));
        body.addView(info);

        // Input Row
        LinearLayout inputRow = hStack();
        inputRow.setLayoutParams(matchWrap(0, 12));

        final EditText input = new EditText(this);
        input.setHint("مثال: زلابية، تمنراست، مقهى...");
        input.setHintTextColor(0xFF64748B);
        input.setTextColor(NeonViews.TEXT_PRIMARY);
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        input.setTypeface(Fonts.bold());
        input.setSingleLine(true);
        input.setImeOptions(EditorInfo.IME_ACTION_DONE);
        input.setTextDirection(View.TEXT_DIRECTION_RTL);
        input.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        input.setPadding(dp(14), dp(12), dp(14), dp(12));
        input.setBackground(NeonViews.cardDrawable(this, NeonViews.BG_INPUT, NeonViews.NEON_PURPLE, 1.4f, 14));
        input.setLayoutParams(new LinearLayout.LayoutParams(0, dp(52), 1f));
        inputRow.addView(input);
        inputRow.addView(hSpacer(8));

        TextView addBtn = NeonViews.primaryButton(this, "+ زيد", NeonViews.NEON_PURPLE, NeonViews.NEON_CYAN, NeonViews.BG_DEEP);
        addBtn.setMinimumHeight(dp(52));
        addBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        addBtn.setLayoutParams(new LinearLayout.LayoutParams(dp(92), dp(52)));
        inputRow.addView(addBtn);
        body.addView(inputRow);

        // Status row
        LinearLayout statusRow = hStack();
        statusRow.setLayoutParams(matchWrap(2, 10));
        final TextView statusBadge = NeonViews.pillBadge(this, "", NeonViews.NEON_PURPLE);
        statusRow.addView(statusBadge);
        View sGap = new View(this);
        sGap.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        statusRow.addView(sGap);

        final TextView clearAllBtn = NeonViews.label(this, "امسح الكل", 13.5f, NeonViews.NEON_MAGENTA, Fonts.bold());
        clearAllBtn.setPadding(dp(10), dp(6), dp(10), dp(6));
        statusRow.addView(clearAllBtn);
        body.addView(statusRow);

        final LinearLayout listContainer = vStack();
        body.addView(listContainer);

        final Runnable[] refreshListRef = new Runnable[1];
        refreshListRef[0] = new Runnable() {
            @Override
            public void run() {
                listContainer.removeAllViews();
                int sz = customWords.size();
                statusBadge.setText(sz >= 4 ? "عندك " + sz + " كلمة • جاهز للعب ✓" : "عندك " + sz + " كلمة (لازم 4 على الأقل)");
                int sc = sz >= 4 ? NeonViews.NEON_EMERALD : NeonViews.NEON_GOLD;
                statusBadge.setTextColor(sc);
                statusBadge.setBackground(NeonViews.cardDrawable(MainActivity.this,
                        NeonViews.withAlpha(sc, 25), NeonViews.withAlpha(sc, 140), 1.2f, 20));
                clearAllBtn.setVisibility(sz > 0 ? View.VISIBLE : View.GONE);

                if (sz == 0) {
                    TextView empty = NeonViews.label(MainActivity.this, "مازال ما زدتش كلمات.\nابدأ زيد كلمات صحابك، بلايصكم، ولا نكتكم!",
                            15f, NeonViews.TEXT_SECONDARY, Fonts.medium());
                    empty.setGravity(Gravity.CENTER);
                    empty.setPadding(dp(20), dp(36), dp(20), dp(36));
                    empty.setBackground(NeonViews.cardDrawable(MainActivity.this, NeonViews.BG_CARD, NeonViews.BORDER_SUBTLE, 1f, 18));
                    listContainer.addView(empty);
                    return;
                }

                for (int i = 0; i < sz; i++) {
                    final int idx = i;
                    String word = customWords.get(i);
                    LinearLayout row = hStack();
                    row.setPadding(dp(14), dp(10), dp(14), dp(10));
                    row.setBackground(NeonViews.cardDrawable(MainActivity.this, NeonViews.BG_CARD, NeonViews.BORDER_SUBTLE, 1f, 14));
                    row.setLayoutParams(matchWrap(0, 8));

                    TextView wTv = NeonViews.label(MainActivity.this, word, 16.5f, NeonViews.TEXT_PRIMARY, Fonts.bold());
                    wTv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                    row.addView(wTv);

                    TextView del = NeonViews.label(MainActivity.this, "✕", 15f, NeonViews.NEON_MAGENTA, Fonts.extraBold());
                    del.setGravity(Gravity.CENTER);
                    del.setBackground(NeonViews.rippleCard(MainActivity.this,
                            NeonViews.withAlpha(NeonViews.NEON_MAGENTA, 28),
                            NeonViews.withAlpha(NeonViews.NEON_MAGENTA, 120), 1f, 10, NeonViews.NEON_MAGENTA));
                    del.setLayoutParams(new LinearLayout.LayoutParams(dp(36), dp(36)));
                    del.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            sfx.click();
                            customWords.remove(idx);
                            store.saveCustomWords(customWords);
                            refreshListRef[0].run();
                        }
                    });
                    row.addView(del);
                    listContainer.addView(row);
                }
            }
        };

        final Runnable doAdd = new Runnable() {
            @Override
            public void run() {
                String raw = input.getText().toString().trim();
                if (raw.isEmpty()) return;
                String[] parts = raw.split("[,،;\\n]+");
                int added = 0;
                for (String p : parts) {
                    String w = p.trim();
                    if (!w.isEmpty() && !customWords.contains(w)) {
                        customWords.add(0, w);
                        added++;
                    }
                }
                if (added > 0) {
                    sfx.click();
                    store.saveCustomWords(customWords);
                    input.setText("");
                    refreshListRef[0].run();
                    showToast(added == 1 ? "تزادت الكلمة ✓" : "تزادو " + added + " كلمات ✓");
                } else {
                    showToast("هاد الكلمة كاينة من قبل!");
                }
            }
        };

        addBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                doAdd.run();
            }
        });
        input.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, android.view.KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_DONE) {
                    doAdd.run();
                    return true;
                }
                return false;
            }
        });
        clearAllBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sfx.click();
                customWords.clear();
                store.saveCustomWords(customWords);
                refreshListRef[0].run();
                showToast("تمسحو كامل الكلمات");
            }
        });

        refreshListRef[0].run();

        ScrollView sv = wrapScroll(body);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return root;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 4. PASS & HOLD REVEAL SCREEN
    // ─────────────────────────────────────────────────────────────────────────
    private View buildRevealScreen() {
        final GameSession.Player player = session.getPlayers().get(revealPlayerIdx);
        final boolean isSpy = session.isSpy(player.id);
        final boolean isLast = revealPlayerIdx == session.getPlayerCount() - 1;
        final Category trueCat = session.getTrueWordCategory();

        LinearLayout root = vStack();
        root.addView(buildTopBar("الجولة " + session.getRoundNumber(), new Runnable() {
            @Override
            public void run() {
                showConfirmExitRoundDialog();
            }
        }, NeonViews.pillBadge(this, (revealPlayerIdx + 1) + " / " + session.getPlayerCount(), NeonViews.NEON_CYAN)));

        // Thin neon progress bar
        FrameLayout progTrack = new FrameLayout(this);
        LinearLayout.LayoutParams ptLp = matchWrap(0, 6);
        ptLp.height = dp(5);
        ptLp.leftMargin = dp(18);
        ptLp.rightMargin = dp(18);
        progTrack.setLayoutParams(ptLp);
        progTrack.setBackground(NeonViews.cardDrawable(this, 0x3364748B, 0, 0, 4));
        View progFill = new View(this);
        progFill.setBackground(NeonViews.cardDrawable(this, NeonViews.NEON_CYAN, 0, 0, 4));
        float pct = (revealPlayerIdx + 1) / (float) session.getPlayerCount();
        int usableWidth = getResources().getDisplayMetrics().widthPixels - dp(36);
        FrameLayout.LayoutParams pfLp = new FrameLayout.LayoutParams(
                Math.max(dp(12), (int) (usableWidth * pct)), dp(5));
        pfLp.gravity = Gravity.RIGHT;
        progTrack.addView(progFill, pfLp);
        root.addView(progTrack);

        LinearLayout center = vStack();
        center.setGravity(Gravity.CENTER_HORIZONTAL);
        center.setPadding(dp(20), dp(14), dp(20), dp(20));

        // Hand-off player name banner
        TextView handLabel = NeonViews.label(this, "أعطي التيليفون لـ", 16f, NeonViews.TEXT_SECONDARY, Fonts.bold());
        handLabel.setGravity(Gravity.CENTER);
        center.addView(handLabel);
        center.addView(spacer(4));

        TextView playerNameTv = NeonViews.label(this, player.name, 34f, NeonViews.NEON_CYAN, Fonts.extraBold());
        playerNameTv.setGravity(Gravity.CENTER);
        playerNameTv.setShadowLayer(dp(12), 0, 0, NeonViews.withAlpha(NeonViews.NEON_CYAN, 150));
        center.addView(playerNameTv);
        center.addView(spacer(4));

        TextView warnTv = NeonViews.label(this, "تأكد بلي غير نتا تشوف الشاشة 👀", 13.5f, NeonViews.TEXT_SECONDARY, Fonts.medium());
        warnTv.setGravity(Gravity.CENTER);
        center.addView(warnTv);

        center.addView(spacer(20));

        // HUGE HOLD-TO-REVEAL CARD
        final FrameLayout holdCard = new FrameLayout(this);
        LinearLayout.LayoutParams hcLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(310));
        holdCard.setLayoutParams(hcLp);
        final GradientDrawable idleBg = NeonViews.gradientCardDrawable(this,
                0xFF121C35, 0xFF0C1224, NeonViews.NEON_CYAN, 2.2f, 28);
        holdCard.setBackground(idleBg);
        holdCard.setElevation(dp(10));

        // Idle hidden content
        final LinearLayout hiddenContent = vStack();
        hiddenContent.setGravity(Gravity.CENTER);
        hiddenContent.setPadding(dp(24), dp(24), dp(24), dp(24));
        TextView lockIcon = NeonViews.label(this, "🔒", 56f, NeonViews.TEXT_PRIMARY, Fonts.bold());
        lockIcon.setGravity(Gravity.CENTER);
        hiddenContent.addView(lockIcon);
        hiddenContent.addView(spacer(14));
        final TextView holdPrompt = NeonViews.label(this, "اضغط مطوّلا هنا\nباش تشوف كلمتك", 23f, NeonViews.TEXT_PRIMARY, Fonts.extraBold());
        holdPrompt.setGravity(Gravity.CENTER);
        holdPrompt.setLineSpacing(dp(4), 1f);
        hiddenContent.addView(holdPrompt);
        hiddenContent.addView(spacer(10));
        final TextView releaseHint = NeonViews.label(this, "كي تنحي صبعك تتخبّى طول!", 14f, NeonViews.NEON_CYAN, Fonts.bold());
        releaseHint.setGravity(Gravity.CENTER);
        hiddenContent.addView(releaseHint);
        holdCard.addView(hiddenContent, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Revealed content (STRICTLY visible ONLY while finger is held down!)
        final LinearLayout revealedContent = vStack();
        revealedContent.setGravity(Gravity.CENTER);
        revealedContent.setPadding(dp(22), dp(22), dp(22), dp(22));
        revealedContent.setVisibility(View.INVISIBLE);

        if (isSpy) {
            TextView spyEmoji = NeonViews.label(this, "🕵️", 58f, NeonViews.TEXT_PRIMARY, Fonts.bold());
            spyEmoji.setGravity(Gravity.CENTER);
            revealedContent.addView(spyEmoji);
            revealedContent.addView(spacer(8));

            TextView spyTitle = NeonViews.label(this, "نتا الجاسوس!", 31f, NeonViews.NEON_MAGENTA, Fonts.extraBold());
            spyTitle.setGravity(Gravity.CENTER);
            spyTitle.setShadowLayer(dp(12), 0, 0, NeonViews.withAlpha(NeonViews.NEON_MAGENTA, 180));
            revealedContent.addView(spyTitle);
            revealedContent.addView(spacer(12));

            TextView catBadge = NeonViews.pillBadge(this, "الصنف: " + trueCat.spyLabel, NeonViews.NEON_GOLD);
            catBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f);
            catBadge.setPadding(dp(18), dp(9), dp(18), dp(9));
            revealedContent.addView(catBadge);
            revealedContent.addView(spacer(12));

            List<GameSession.Player> otherSpies = session.getOtherSpies(player.id);
            String spyHint = otherSpies.isEmpty()
                    ? "بلّف وسقسي بذكاء باش ما يكشفوكش!"
                    : "الجاسوس اللي معاك: " + otherSpies.get(0).name;
            TextView spySub = NeonViews.label(this, spyHint, 15f,
                    otherSpies.isEmpty() ? NeonViews.TEXT_SECONDARY : NeonViews.NEON_MAGENTA, Fonts.bold());
            spySub.setGravity(Gravity.CENTER);
            revealedContent.addView(spySub);
        } else {
            TextView catChip = NeonViews.pillBadge(this, "الصنف: " + trueCat.title + " " + trueCat.emoji, NeonViews.NEON_CYAN);
            catChip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
            revealedContent.addView(catChip);
            revealedContent.addView(spacer(16));

            TextView wordHint = NeonViews.label(this, "الكلمة السرية:", 14.5f, NeonViews.TEXT_SECONDARY, Fonts.bold());
            wordHint.setGravity(Gravity.CENTER);
            revealedContent.addView(wordHint);
            revealedContent.addView(spacer(6));

            TextView secretTv = NeonViews.label(this, session.getSecretWord(), 38f, NeonViews.NEON_EMERALD, Fonts.extraBold());
            secretTv.setGravity(Gravity.CENTER);
            secretTv.setShadowLayer(dp(14), 0, 0, NeonViews.withAlpha(NeonViews.NEON_EMERALD, 170));
            revealedContent.addView(secretTv);
            revealedContent.addView(spacer(14));

            TextView ruleTv = NeonViews.label(this, "وصفها بجملة وحدة بلا ما تنطقها!", 14.5f, NeonViews.TEXT_PRIMARY, Fonts.medium());
            ruleTv.setGravity(Gravity.CENTER);
            revealedContent.addView(ruleTv);
        }

        holdCard.addView(revealedContent, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Next player button (shown after player has held at least once)
        final TextView nextBtn = NeonViews.primaryButton(this,
                isLast ? "كمّلت، ابدأ النقاش! ⏱️" : "كمّلت، أعطيه لـ " + session.getPlayers().get(revealPlayerIdx + 1).name,
                isLast ? NeonViews.NEON_GOLD : NeonViews.NEON_CYAN,
                isLast ? NeonViews.NEON_EMERALD : NeonViews.NEON_EMERALD,
                NeonViews.BG_DEEP);
        nextBtn.setLayoutParams(matchWrap(20, 0));
        nextBtn.setAlpha(currentPlayerHasPeeked ? 1f : 0.35f);
        nextBtn.setEnabled(currentPlayerHasPeeked);
        nextBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!currentPlayerHasPeeked) return;
                sfx.click();
                if (isLast) {
                    timerTotal = session.getTimerDurationSeconds();
                    timerDisabled = timerTotal <= 0;
                    timerRemaining = timerTotal;
                    timerRunning = false;
                    navigate(Screen.DISCUSSION, true);
                } else {
                    revealPlayerIdx++;
                    currentPlayerHasPeeked = false;
                    navigate(Screen.REVEAL, true);
                }
            }
        });

        // Strict press-and-hold reveal listener:
        // ACTION_DOWN reveals immediately; ACTION_UP/ACTION_CANCEL hides immediately!
        holdCard.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                int action = event.getActionMasked();
                if (action == MotionEvent.ACTION_DOWN) {
                    v.getParent().requestDisallowInterceptTouchEvent(true);
                    sfx.neutralHoldReveal(); // IDENTICAL for spy & citizen!
                    hiddenContent.setVisibility(View.INVISIBLE);
                    revealedContent.setVisibility(View.VISIBLE);
                    int accent = isSpy ? NeonViews.NEON_MAGENTA : NeonViews.NEON_EMERALD;
                    int bgTop = isSpy ? 0xFF2E0D1D : 0xFF0A2A22;
                    holdCard.setBackground(NeonViews.gradientCardDrawable(MainActivity.this,
                            bgTop, 0xFF0B1120, accent, 3f, 28));
                    holdCard.animate().scaleX(0.985f).scaleY(0.985f).setDuration(70).start();
                    currentPlayerHasPeeked = true;
                    return true;
                } else if (action == MotionEvent.ACTION_UP
                        || action == MotionEvent.ACTION_CANCEL
                        || action == MotionEvent.ACTION_POINTER_UP) {
                    revealedContent.setVisibility(View.INVISIBLE);
                    hiddenContent.setVisibility(View.VISIBLE);
                    holdCard.setBackground(idleBg);
                    holdPrompt.setText("شفت دورك ✓\nاضغط مطوّلا إذا بغيت تعاود");
                    releaseHint.setText("تخبّات الكلمة — أعطي التيليفون للي بعدك");
                    releaseHint.setTextColor(NeonViews.NEON_EMERALD);
                    holdCard.animate().scaleX(1f).scaleY(1f).setDuration(100).start();
                    nextBtn.setEnabled(true);
                    nextBtn.animate().alpha(1f).setDuration(180).start();
                    return true;
                }
                return true;
            }
        });

        center.addView(holdCard);
        center.addView(nextBtn);

        ScrollView sv = wrapScroll(center);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return root;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 5. DISCUSSION & TIMER SCREEN
    // ─────────────────────────────────────────────────────────────────────────
    private View buildDiscussionScreen() {
        LinearLayout root = vStack();
        root.addView(buildTopBar("وقت النقاش", new Runnable() {
            @Override
            public void run() {
                showConfirmExitRoundDialog();
            }
        }, NeonViews.pillBadge(this, session.getExpectedSpyCount() == 2 ? "2 جواسيس" : "جاسوس واحد", NeonViews.NEON_MAGENTA)));

        LinearLayout body = vStack();
        body.setGravity(Gravity.CENTER_HORIZONTAL);
        body.setPadding(dp(18), dp(6), dp(18), dp(22));

        // First Speaker Card (guaranteed NOT a spy!)
        GameSession.Player starter = session.getFirstSpeaker();
        LinearLayout starterCard = vStack();
        starterCard.setGravity(Gravity.CENTER_HORIZONTAL);
        starterCard.setPadding(dp(16), dp(14), dp(16), dp(14));
        starterCard.setBackground(NeonViews.gradientCardDrawable(this,
                0xFF2B210B, 0xFF101628, NeonViews.NEON_GOLD, 2f, 22));
        starterCard.setLayoutParams(matchWrap(2, 14));

        starterCard.addView(NeonViews.label(this, "🎤 اللي يبدأ يوصف الأول (ماشي الجاسوس!):", 14f, NeonViews.NEON_GOLD, Fonts.bold()));
        starterCard.addView(spacer(4));
        TextView starterName = NeonViews.label(this, starter != null ? starter.name : "", 30f, NeonViews.TEXT_PRIMARY, Fonts.extraBold());
        starterName.setShadowLayer(dp(10), 0, 0, NeonViews.withAlpha(NeonViews.NEON_GOLD, 160));
        starterCard.addView(starterName);
        starterCard.addView(spacer(4));
        starterCard.addView(NeonViews.label(this, "كل واحد يوصف الكلمة بجملة وحدة بلا ما يقولها", 13f, NeonViews.TEXT_SECONDARY, Fonts.medium()));
        body.addView(starterCard);

        // Circular Neon Timer
        final NeonViews.CircularTimerView timerView = new NeonViews.CircularTimerView(this);
        activeTimerView = timerView;
        int tPx = dp(222);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(tPx, tPx);
        tLp.gravity = Gravity.CENTER_HORIZONTAL;
        timerView.setLayoutParams(tLp);
        timerView.update(timerRemaining, timerTotal, timerRunning, timerDisabled);
        body.addView(timerView);

        // Timer controls
        LinearLayout timerControls = hStack();
        timerControls.setGravity(Gravity.CENTER);
        timerControls.setLayoutParams(matchWrap(10, 14));

        TextView minusBtn = NeonViews.outlineButton(this, "30ث-", NeonViews.NEON_GOLD);
        minusBtn.setMinimumHeight(dp(44));
        minusBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        minusBtn.setLayoutParams(new LinearLayout.LayoutParams(dp(74), dp(44)));
        minusBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sfx.click();
                if (timerDisabled) {
                    timerDisabled = false;
                    timerTotal = 60;
                    timerRemaining = 60;
                } else {
                    timerRemaining = Math.max(0, timerRemaining - 30);
                }
                timerView.update(timerRemaining, Math.max(timerTotal, timerRemaining), timerRunning, false);
            }
        });

        final TextView toggleBtn = NeonViews.primaryButton(this,
                timerDisabled ? "فعّل المؤقت" : (timerRunning ? "حبّس" : "ابدأ"),
                NeonViews.NEON_CYAN, NeonViews.NEON_EMERALD, NeonViews.BG_DEEP);
        activeTimerToggleBtn = toggleBtn;
        toggleBtn.setMinimumHeight(dp(48));
        toggleBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        LinearLayout.LayoutParams togLp = new LinearLayout.LayoutParams(0, dp(48), 1f);
        toggleBtn.setLayoutParams(togLp);
        toggleBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sfx.click();
                if (timerDisabled) {
                    timerDisabled = false;
                    timerTotal = 180;
                    timerRemaining = 180;
                    startTimer();
                    return;
                }
                if (timerRunning) {
                    pauseTimer();
                } else {
                    startTimer();
                }
            }
        });

        TextView plusBtn = NeonViews.outlineButton(this, "30ث+", NeonViews.NEON_CYAN);
        plusBtn.setMinimumHeight(dp(44));
        plusBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        plusBtn.setLayoutParams(new LinearLayout.LayoutParams(dp(74), dp(44)));
        plusBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sfx.click();
                if (timerDisabled) {
                    timerDisabled = false;
                    timerTotal = 60;
                    timerRemaining = 60;
                } else {
                    timerRemaining += 30;
                    if (timerRemaining > timerTotal) timerTotal = timerRemaining;
                }
                timerView.update(timerRemaining, timerTotal, timerRunning, false);
            }
        });

        timerControls.addView(minusBtn);
        timerControls.addView(hSpacer(8));
        timerControls.addView(toggleBtn);
        timerControls.addView(hSpacer(8));
        timerControls.addView(plusBtn);
        body.addView(timerControls);

        // Speaking Order Chips
        LinearLayout orderCard = vStack();
        orderCard.setPadding(dp(14), dp(12), dp(14), dp(12));
        orderCard.setBackground(NeonViews.cardDrawable(this, NeonViews.BG_CARD, NeonViews.BORDER_SUBTLE, 1.1f, 18));
        orderCard.setLayoutParams(matchWrap(0, 14));

        LinearLayout oHead = hStack();
        oHead.addView(NeonViews.label(this, "ترتيب الكلام", 14.5f, NeonViews.TEXT_SECONDARY, Fonts.bold()));
        View oGap = new View(this);
        oGap.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        oHead.addView(oGap);
        oHead.addView(NeonViews.label(this, "الصنف: " + session.getSelectedCategory().title, 13f, NeonViews.NEON_CYAN, Fonts.bold()));
        orderCard.addView(oHead);
        orderCard.addView(spacer(6));

        StringBuilder orderText = new StringBuilder();
        List<GameSession.Player> order = session.getSpeakingOrder();
        for (int i = 0; i < order.size(); i++) {
            orderText.append(i + 1).append(". ").append(order.get(i).name);
            if (i < order.size() - 1) orderText.append("   ⬅   ");
        }
        TextView orderTv = NeonViews.label(this, orderText.toString(), 14.5f, NeonViews.TEXT_PRIMARY, Fonts.bold());
        orderTv.setLineSpacing(dp(5), 1f);
        orderCard.addView(orderTv);
        body.addView(orderCard);

        // Go to Voting CTA
        TextView voteBtn = NeonViews.primaryButton(this, "دخلنا للتصويت 🗳️",
                NeonViews.NEON_MAGENTA, NeonViews.NEON_PURPLE, NeonViews.TEXT_PRIMARY);
        voteBtn.setLayoutParams(matchWrap(2, 0));
        voteBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sfx.click();
                stopTimer();
                session.resetVoting(null);
                selectedVoteTargetId = null;
                navigate(Screen.VOTE_HANDOFF, true);
            }
        });
        body.addView(voteBtn);

        ScrollView sv = wrapScroll(body);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // Auto-start timer nicely if enabled
        if (!timerDisabled && !timerRunning && timerRemaining == timerTotal) {
            startTimer();
        }
        return root;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 6A. SECRET VOTE HAND-OFF INTERSTITIAL
    // ─────────────────────────────────────────────────────────────────────────
    private View buildVoteHandoffScreen() {
        final GameSession.Player voter = session.getCurrentVoter();
        if (voter == null) {
            finishVotingRound();
            return new View(this);
        }

        LinearLayout root = vStack();
        root.addView(buildTopBar(session.isRunoffActive() ? "تصويت فاصل!" : "وقت التصويت", new Runnable() {
            @Override
            public void run() {
                showConfirmExitRoundDialog();
            }
        }, NeonViews.pillBadge(this, session.getCurrentVoterPosition() + " / " + session.getPlayerCount(), NeonViews.NEON_MAGENTA)));

        LinearLayout center = vStack();
        center.setGravity(Gravity.CENTER);
        center.setPadding(dp(24), dp(20), dp(24), dp(24));

        if (session.isRunoffActive()) {
            TextView runoffBadge = NeonViews.pillBadge(this, "⚖️ تعادل! عاودو صوتو بين المتعادلين", NeonViews.NEON_GOLD);
            runoffBadge.setLayoutParams(matchWrap(0, 18));
            center.addView(runoffBadge);
        }

        TextView icon = NeonViews.label(this, "🗳️", 64f, NeonViews.TEXT_PRIMARY, Fonts.bold());
        icon.setGravity(Gravity.CENTER);
        center.addView(icon);
        center.addView(spacer(12));

        TextView lbl = NeonViews.label(this, "أعطي التيليفون لـ", 17f, NeonViews.TEXT_SECONDARY, Fonts.bold());
        lbl.setGravity(Gravity.CENTER);
        center.addView(lbl);
        center.addView(spacer(6));

        TextView nameTv = NeonViews.label(this, voter.name, 36f, NeonViews.NEON_MAGENTA, Fonts.extraBold());
        nameTv.setGravity(Gravity.CENTER);
        nameTv.setShadowLayer(dp(12), 0, 0, NeonViews.withAlpha(NeonViews.NEON_MAGENTA, 160));
        center.addView(nameTv);
        center.addView(spacer(8));

        TextView hint = NeonViews.label(this, "تصويت سري — ما تخلي حتى واحد يشوف اختيارك", 14.5f, NeonViews.TEXT_SECONDARY, Fonts.medium());
        hint.setGravity(Gravity.CENTER);
        center.addView(hint);
        center.addView(spacer(30));

        TextView readyBtn = NeonViews.primaryButton(this, "أنا " + voter.name + "، نبدأ نصوت",
                NeonViews.NEON_MAGENTA, NeonViews.NEON_PURPLE, NeonViews.TEXT_PRIMARY);
        readyBtn.setLayoutParams(matchWrap(0, 14));
        readyBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sfx.click();
                selectedVoteTargetId = null;
                navigate(Screen.VOTE_CAST, true);
            }
        });
        center.addView(readyBtn);

        // Quick group vote shortcut (only on first voter of normal vote)
        if (!session.isRunoffActive() && session.getCurrentVoterPosition() == 1) {
            TextView quickBtn = NeonViews.outlineButton(this, "⚡ اختصار: صوتوا جماعي بلا سرية", NeonViews.NEON_CYAN);
            quickBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
            quickBtn.setLayoutParams(matchWrap(4, 0));
            quickBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    sfx.click();
                    showGroupVoteDialog();
                }
            });
            center.addView(quickBtn);
        }

        root.addView(center, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return root;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 6B. SECRET VOTE SELECTION SCREEN
    // ─────────────────────────────────────────────────────────────────────────
    private View buildVoteCastScreen() {
        final GameSession.Player voter = session.getCurrentVoter();
        if (voter == null) {
            finishVotingRound();
            return new View(this);
        }

        LinearLayout root = vStack();
        root.addView(buildTopBar("صوّت يا " + voter.name, new Runnable() {
            @Override
            public void run() {
                navigate(Screen.VOTE_HANDOFF, true);
            }
        }, NeonViews.pillBadge(this, session.getCurrentVoterPosition() + " / " + session.getPlayerCount(), NeonViews.NEON_MAGENTA)));

        LinearLayout body = vStack();
        body.setPadding(dp(18), dp(8), dp(18), dp(18));

        TextView sub = NeonViews.label(this, "شكون راك شاك فيه بلي هو الجاسوس؟", 17f, NeonViews.TEXT_PRIMARY, Fonts.bold());
        sub.setGravity(Gravity.CENTER);
        sub.setLayoutParams(matchWrap(4, 14));
        body.addView(sub);

        final List<GameSession.Player> candidates = session.getVoteCandidatesForCurrentVoter();
        final LinearLayout list = vStack();
        body.addView(list);

        final TextView confirmBtn = NeonViews.primaryButton(this, "أكّد التصويت ✓",
                NeonViews.NEON_MAGENTA, NeonViews.NEON_PURPLE, NeonViews.TEXT_PRIMARY);
        confirmBtn.setAlpha(0.38f);
        confirmBtn.setEnabled(false);

        final Runnable[] refreshCandidatesRef = new Runnable[1];
        refreshCandidatesRef[0] = new Runnable() {
            @Override
            public void run() {
                list.removeAllViews();
                for (final GameSession.Player p : candidates) {
                    boolean isSel = selectedVoteTargetId != null && selectedVoteTargetId == p.id;
                    LinearLayout card = hStack();
                    card.setPadding(dp(16), dp(16), dp(16), dp(16));
                    card.setBackground(isSel
                            ? NeonViews.gradientCardDrawable(MainActivity.this,
                            0xFF341023, 0xFF17102E, NeonViews.NEON_MAGENTA, 2.2f, 18)
                            : NeonViews.rippleCard(MainActivity.this, NeonViews.BG_CARD, NeonViews.BORDER_SUBTLE, 1.2f, 18, NeonViews.NEON_MAGENTA));
                    card.setLayoutParams(matchWrap(0, 10));
                    NeonViews.attachBounce(card);

                    TextView name = NeonViews.label(MainActivity.this, p.name, 19f,
                            isSel ? NeonViews.NEON_MAGENTA : NeonViews.TEXT_PRIMARY, Fonts.extraBold());
                    name.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                    card.addView(name);

                    TextView indicator = NeonViews.label(MainActivity.this, isSel ? "🎯 مشبوه" : "اختار", 14f,
                            isSel ? NeonViews.NEON_MAGENTA : NeonViews.TEXT_SECONDARY, Fonts.bold());
                    card.addView(indicator);

                    card.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            sfx.click();
                            selectedVoteTargetId = p.id;
                            confirmBtn.setEnabled(true);
                            confirmBtn.animate().alpha(1f).setDuration(150).start();
                            refreshCandidatesRef[0].run();
                        }
                    });
                    list.addView(card);
                }
            }
        };
        refreshCandidatesRef[0].run();

        ScrollView sv = wrapScroll(body);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout footer = vStack();
        footer.setPadding(dp(18), dp(10), dp(18), dp(14));
        footer.setBackgroundColor(0xCC070913);
        confirmBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (selectedVoteTargetId == null) return;
                sfx.click();
                boolean done = session.submitVote(selectedVoteTargetId);
                selectedVoteTargetId = null;
                if (done) {
                    finishVotingRound();
                } else {
                    navigate(Screen.VOTE_HANDOFF, true);
                }
            }
        });
        footer.addView(confirmBtn);
        root.addView(footer);

        return root;
    }

    private void finishVotingRound() {
        List<Integer> topIds = session.getTopVotedIds();
        if (topIds.size() > 1 && !session.isRunoffActive()) {
            // Tie! Run one fair tie-break vote between tied players.
            session.resetVoting(topIds);
            showToast("كاين تعادل! تصويت فاصل بيناتهم ⚖️");
            navigate(Screen.VOTE_HANDOFF, true);
            return;
        }
        // Finalize accusation (if still tied after runoff, pick first tied)
        session.finalizeAccusation(topIds.get(0));
        if (!session.isAccusedSpy()) {
            session.scoreSpyEscaped();
        }
        navigate(Screen.REVEAL_RESULT, true);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 7. DRAMATIC VOTE TALLY & SPY REVEAL SCREEN
    // ─────────────────────────────────────────────────────────────────────────
    private View buildRevealResultScreen() {
        final GameSession.Player accused = session.getAccusedPlayer();
        final boolean caughtSpy = session.isAccusedSpy();

        // Trigger vibration + dramatic spy reveal sound sting!
        pendingRevealRunnable = new Runnable() {
            @Override
            public void run() {
                sfx.spyRevealSting();
            }
        };
        handler.postDelayed(pendingRevealRunnable, 160);

        LinearLayout root = vStack();
        root.addView(buildTopBar("نتيجة التصويت", null, NeonViews.pillBadge(this, "كشف الحقيقة", NeonViews.NEON_MAGENTA)));

        LinearLayout body = vStack();
        body.setGravity(Gravity.CENTER_HORIZONTAL);
        body.setPadding(dp(18), dp(8), dp(18), dp(24));

        // Accused Reveal Card
        int accent = caughtSpy ? NeonViews.NEON_EMERALD : NeonViews.NEON_MAGENTA;
        LinearLayout hero = vStack();
        hero.setGravity(Gravity.CENTER_HORIZONTAL);
        hero.setPadding(dp(20), dp(22), dp(20), dp(22));
        hero.setBackground(NeonViews.gradientCardDrawable(this,
                caughtSpy ? 0xFF0A2E23 : 0xFF330D1E, 0xFF0C1222, accent, 2.5f, 26));
        hero.setLayoutParams(matchWrap(4, 16));

        TextView bigIcon = NeonViews.label(this, caughtSpy ? "🎯🕵️" : "😱", 52f, NeonViews.TEXT_PRIMARY, Fonts.bold());
        bigIcon.setGravity(Gravity.CENTER);
        hero.addView(bigIcon);
        hero.addView(spacer(10));

        TextView verdictTitle = NeonViews.label(this,
                caughtSpy ? "كشفتو الجاسوس!" : "غلّطتو! هذا ماشي الجاسوس",
                26f, accent, Fonts.extraBold());
        verdictTitle.setGravity(Gravity.CENTER);
        verdictTitle.setShadowLayer(dp(12), 0, 0, NeonViews.withAlpha(accent, 170));
        hero.addView(verdictTitle);
        hero.addView(spacer(6));

        String accusedName = accused != null ? accused.name : "";
        TextView nameTv = NeonViews.label(this,
                caughtSpy ? accusedName + " طلع هو الجاسوس!" : accusedName + " بريء يا مسكين 😅",
                20f, NeonViews.TEXT_PRIMARY, Fonts.bold());
        nameTv.setGravity(Gravity.CENTER);
        hero.addView(nameTv);

        hero.addView(spacer(10));
        TextView subMsg = NeonViews.label(this,
                caughtSpy
                        ? "بصح مازال عندو فرصة أخيرة يخمن الكلمة من 4 اختيارات!"
                        : "الجاسوس سلكها هاد المرة وربح +2 نقاط!",
                14.5f, NeonViews.TEXT_SECONDARY, Fonts.medium());
        subMsg.setGravity(Gravity.CENTER);
        hero.addView(subMsg);

        // Animate pop-in
        hero.setScaleX(0.88f);
        hero.setScaleY(0.88f);
        hero.animate().scaleX(1f).scaleY(1f).setDuration(380)
                .setInterpolator(new OvershootInterpolator(1.2f)).start();

        body.addView(hero);

        // Vote tally bars
        LinearLayout tallyCard = vStack();
        tallyCard.setPadding(dp(16), dp(14), dp(16), dp(10));
        tallyCard.setBackground(NeonViews.cardDrawable(this, NeonViews.BG_CARD, NeonViews.BORDER_SUBTLE, 1.2f, 20));
        tallyCard.setLayoutParams(matchWrap(0, 16));
        tallyCard.addView(NeonViews.label(this, "📊 نتائج الأصوات", 16f, NeonViews.TEXT_PRIMARY, Fonts.extraBold()));
        tallyCard.addView(spacer(10));

        Map<Integer, Integer> counts = session.getVoteCounts();
        int maxVotes = 1;
        for (Integer c : counts.values()) if (c > maxVotes) maxVotes = c;

        for (GameSession.Player p : session.getPlayersSortedByVotes()) {
            int vc = counts.containsKey(p.id) ? counts.get(p.id) : 0;
            boolean isAccused = accused != null && p.id == accused.id;

            LinearLayout row = vStack();
            row.setLayoutParams(matchWrap(0, 10));
            LinearLayout topRow = hStack();
            TextView pName = NeonViews.label(this, p.name, 15.5f,
                    isAccused ? accent : NeonViews.TEXT_PRIMARY, Fonts.bold());
            pName.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            topRow.addView(pName);
            topRow.addView(NeonViews.label(this, vc + (vc == 1 ? " صوت" : " أصوات"), 13.5f,
                    isAccused ? accent : NeonViews.TEXT_SECONDARY, Fonts.bold()));
            row.addView(topRow);
            row.addView(spacer(4));

            FrameLayout barTrack = new FrameLayout(this);
            barTrack.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(8)));
            barTrack.setBackground(NeonViews.cardDrawable(this, 0x2864748B, 0, 0, 4));
            if (vc > 0) {
                View barFill = new View(this);
                barFill.setBackground(NeonViews.cardDrawable(this,
                        isAccused ? accent : NeonViews.NEON_CYAN, 0, 0, 4));
                float wRatio = vc / (float) maxVotes;
                int fullW = Math.max(dp(12), (int) ((getResources().getDisplayMetrics().widthPixels - dp(72)) * wRatio));
                FrameLayout.LayoutParams bfLp = new FrameLayout.LayoutParams(fullW, dp(8));
                bfLp.gravity = Gravity.RIGHT;
                barTrack.addView(barFill, bfLp);
            }
            row.addView(barTrack);
            tallyCard.addView(row);
        }
        body.addView(tallyCard);

        TextView actionBtn = NeonViews.primaryButton(this,
                caughtSpy ? "الفرصة الأخيرة للجاسوس! 🎲" : "شوف الكلمة والجاسوس 🔍",
                caughtSpy ? NeonViews.NEON_GOLD : NeonViews.NEON_MAGENTA,
                caughtSpy ? NeonViews.NEON_MAGENTA : NeonViews.NEON_PURPLE,
                caughtSpy ? NeonViews.BG_DEEP : NeonViews.TEXT_PRIMARY);
        actionBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sfx.click();
                if (caughtSpy) {
                    navigate(Screen.SPY_GUESS, true);
                } else {
                    navigate(Screen.FINAL_SUMMARY, true);
                }
            }
        });
        body.addView(actionBtn);

        ScrollView sv = wrapScroll(body);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return root;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 8. SPY LAST-CHANCE 4-CHOICE GUESS SCREEN
    // ─────────────────────────────────────────────────────────────────────────
    private View buildSpyGuessScreen() {
        final GameSession.Player spy = session.getAccusedPlayer();

        LinearLayout root = vStack();
        root.addView(buildTopBar("الفرصة الأخيرة للجاسوس", null, NeonViews.pillBadge(this, "1 / 4", NeonViews.NEON_GOLD)));

        LinearLayout body = vStack();
        body.setGravity(Gravity.CENTER_HORIZONTAL);
        body.setPadding(dp(20), dp(14), dp(20), dp(24));

        TextView emoji = NeonViews.label(this, "🕵️‍♂️", 56f, NeonViews.TEXT_PRIMARY, Fonts.bold());
        emoji.setGravity(Gravity.CENTER);
        body.addView(emoji);
        body.addView(spacer(10));

        TextView headline = NeonViews.label(this, "يا " + (spy != null ? spy.name : "جاسوس") + "، تقدر تخطف الفوز!",
                24f, NeonViews.NEON_GOLD, Fonts.extraBold());
        headline.setGravity(Gravity.CENTER);
        body.addView(headline);
        body.addView(spacer(6));

        TextView desc = NeonViews.label(this,
                "واش كانت الكلمة السرية من صنف \"" + session.getTrueWordCategory().title + "\"؟\nإذا جبتها صحيحة تربح +3 نقاط!",
                15f, NeonViews.TEXT_SECONDARY, Fonts.medium());
        desc.setGravity(Gravity.CENTER);
        desc.setLineSpacing(dp(4), 1f);
        body.addView(desc);
        body.addView(spacer(24));

        List<String> options = session.getGuessOptions();
        for (int i = 0; i < options.size(); i++) {
            final String opt = options.get(i);
            TextView btn = NeonViews.outlineButton(this, opt, NeonViews.NEON_CYAN);
            btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 21f);
            btn.setTypeface(Fonts.extraBold());
            btn.setMinimumHeight(dp(64));
            btn.setLayoutParams(matchWrap(0, 12));
            btn.setBackground(NeonViews.rippleCard(this, NeonViews.BG_CARD_ELEVATED,
                    NeonViews.withAlpha(NeonViews.NEON_CYAN, 170), 1.8f, 18, NeonViews.NEON_GOLD));
            btn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    sfx.click();
                    session.scoreSpyGuess(opt);
                    if (session.isSpyGuessCorrect()) {
                        sfx.spyWin();
                    } else {
                        sfx.citizensWin();
                    }
                    navigate(Screen.FINAL_SUMMARY, true);
                }
            });
            body.addView(btn);
        }

        ScrollView sv = wrapScroll(body);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return root;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 9. FINAL ROUND SUMMARY & SCOREBOARD
    // ─────────────────────────────────────────────────────────────────────────
    private View buildFinalSummaryScreen() {
        GameSession.RoundOutcome outcome = session.getOutcome();
        final boolean spyWon = outcome != GameSession.RoundOutcome.CITIZENS_WIN_SPY_WRONG_GUESS;
        int accent = spyWon ? NeonViews.NEON_MAGENTA : NeonViews.NEON_EMERALD;

        String titleText;
        String subText;
        String emoji;
        if (outcome == GameSession.RoundOutcome.SPY_WIN_GUESSED_WORD) {
            emoji = "🔥🕵️";
            titleText = "الجاسوس خطف الفوز!";
            subText = "جاب الكلمة صحيحة \"" + session.getSpyGuessedWord() + "\"!";
        } else if (outcome == GameSession.RoundOutcome.SPY_WIN_NOT_CAUGHT) {
            emoji = "😈";
            titleText = "الجاسوس فاز!";
            subText = "بلّفكم وما قدرتوش تكشفوه!";
        } else {
            emoji = "🎉🏆";
            titleText = "برافو عليكم! فزتو";
            subText = "كشفتو الجاسوس وما جابش الكلمة (" + session.getSpyGuessedWord() + ")";
        }

        LinearLayout root = vStack();
        root.addView(buildTopBar("ملخص الجولة " + session.getRoundNumber(), null,
                NeonViews.pillBadge(this, spyWon ? "فوز الجاسوس" : "فوز اللاعبين", accent)));

        LinearLayout body = vStack();
        body.setGravity(Gravity.CENTER_HORIZONTAL);
        body.setPadding(dp(18), dp(6), dp(18), dp(22));

        // Outcome + Secret Word + Spies Hero Card
        LinearLayout hero = vStack();
        hero.setGravity(Gravity.CENTER_HORIZONTAL);
        hero.setPadding(dp(20), dp(18), dp(20), dp(18));
        hero.setBackground(NeonViews.gradientCardDrawable(this,
                spyWon ? 0xFF330D1E : 0xFF0A2E23, 0xFF0C1222, accent, 2.2f, 24));
        hero.setLayoutParams(matchWrap(2, 14));

        TextView emTv = NeonViews.label(this, emoji, 44f, NeonViews.TEXT_PRIMARY, Fonts.bold());
        emTv.setGravity(Gravity.CENTER);
        hero.addView(emTv);
        hero.addView(spacer(6));

        TextView winTv = NeonViews.label(this, titleText, 26f, accent, Fonts.extraBold());
        winTv.setGravity(Gravity.CENTER);
        hero.addView(winTv);
        hero.addView(spacer(4));

        TextView subTv = NeonViews.label(this, subText, 14.5f, NeonViews.TEXT_SECONDARY, Fonts.medium());
        subTv.setGravity(Gravity.CENTER);
        hero.addView(subTv);
        hero.addView(spacer(14));

        // Secret word box
        LinearLayout wordBox = vStack();
        wordBox.setGravity(Gravity.CENTER);
        wordBox.setPadding(dp(16), dp(10), dp(16), dp(10));
        wordBox.setBackground(NeonViews.cardDrawable(this, 0xBB070913, NeonViews.withAlpha(NeonViews.NEON_CYAN, 150), 1.3f, 16));
        wordBox.setLayoutParams(matchWrap(0, 10));
        wordBox.addView(NeonViews.label(this, "الكلمة السرية (" + session.getTrueWordCategory().title + ")", 12.5f, NeonViews.NEON_CYAN, Fonts.bold()));
        wordBox.addView(spacer(2));
        TextView secretTv = NeonViews.label(this, session.getSecretWord(), 28f, NeonViews.TEXT_PRIMARY, Fonts.extraBold());
        wordBox.addView(secretTv);
        hero.addView(wordBox);

        // Spies line
        StringBuilder spyNames = new StringBuilder();
        List<GameSession.Player> spies = session.getSpies();
        for (int i = 0; i < spies.size(); i++) {
            spyNames.append(spies.get(i).name);
            if (i < spies.size() - 1) spyNames.append(" و ");
        }
        String spyPrefix = spies.size() > 1 ? "🕵️ الجواسيس: " : "🕵️ الجاسوس: ";
        hero.addView(NeonViews.pillBadge(this, spyPrefix + spyNames, NeonViews.NEON_MAGENTA));

        body.addView(hero);

        // Scoreboard Card
        LinearLayout board = vStack();
        board.setPadding(dp(16), dp(14), dp(16), dp(10));
        board.setBackground(NeonViews.cardDrawable(this, NeonViews.BG_CARD, NeonViews.BORDER_SUBTLE, 1.2f, 20));
        board.setLayoutParams(matchWrap(0, 16));

        LinearLayout bHead = hStack();
        bHead.addView(NeonViews.label(this, "🏆 النقاط والترتيب", 17f, NeonViews.TEXT_PRIMARY, Fonts.extraBold()));
        View bGap = new View(this);
        bGap.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        bHead.addView(bGap);
        bHead.addView(NeonViews.label(this, "الجولة " + session.getRoundNumber(), 13f, NeonViews.NEON_GOLD, Fonts.bold()));
        board.addView(bHead);
        board.addView(spacer(10));

        List<GameSession.Player> sorted = session.getPlayersSortedByScore();
        for (int i = 0; i < sorted.size(); i++) {
            GameSession.Player p = sorted.get(i);
            boolean wasSpy = session.isSpy(p.id);
            LinearLayout row = hStack();
            row.setPadding(dp(12), dp(10), dp(12), dp(10));
            row.setBackground(NeonViews.cardDrawable(this,
                    i == 0 ? NeonViews.withAlpha(NeonViews.NEON_GOLD, 24) : NeonViews.BG_INPUT,
                    i == 0 ? NeonViews.withAlpha(NeonViews.NEON_GOLD, 120) : NeonViews.BORDER_SUBTLE,
                    1f, 14));
            row.setLayoutParams(matchWrap(0, 7));

            String rank = i == 0 ? "🥇" : (i == 1 ? "🥈" : (i == 2 ? "🥉" : String.valueOf(i + 1)));
            TextView rTv = NeonViews.label(this, rank, 16f, NeonViews.TEXT_PRIMARY, Fonts.bold());
            rTv.setGravity(Gravity.CENTER);
            rTv.setLayoutParams(new LinearLayout.LayoutParams(dp(30), ViewGroup.LayoutParams.WRAP_CONTENT));
            row.addView(rTv);
            row.addView(hSpacer(6));

            TextView nTv = NeonViews.label(this, p.name + (wasSpy ? " 🕵️" : ""), 16f, NeonViews.TEXT_PRIMARY, Fonts.bold());
            nTv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(nTv);

            if (p.lastDelta > 0) {
                TextView deltaTv = NeonViews.label(this, "+" + p.lastDelta, 13.5f, NeonViews.NEON_EMERALD, Fonts.extraBold());
                deltaTv.setPadding(dp(8), dp(2), dp(8), dp(2));
                row.addView(deltaTv);
            }

            TextView scTv = NeonViews.label(this, p.score + " ن", 16.5f, NeonViews.NEON_GOLD, Fonts.extraBold());
            row.addView(scTv);
            board.addView(row);
        }
        body.addView(board);

        // Action Buttons
        TextView newRoundBtn = NeonViews.primaryButton(this, "🔄 جولة جديدة (بنفس اللاعبين)",
                NeonViews.NEON_CYAN, NeonViews.NEON_EMERALD, NeonViews.BG_DEEP);
        newRoundBtn.setLayoutParams(matchWrap(0, 10));
        newRoundBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sfx.click();
                launchNewRound();
            }
        });
        body.addView(newRoundBtn);

        LinearLayout bottomRow = hStack();
        TextView setupBtn = NeonViews.outlineButton(this, "⚙️ الإعدادات", NeonViews.NEON_CYAN);
        setupBtn.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        setupBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sfx.click();
                navigate(Screen.SETUP, true);
            }
        });
        bottomRow.addView(setupBtn);
        bottomRow.addView(hSpacer(10));

        TextView homeBtn = NeonViews.outlineButton(this, "🏠 الرئيسية", NeonViews.NEON_PURPLE);
        homeBtn.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        homeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sfx.click();
                navigate(Screen.HOME, true);
            }
        });
        bottomRow.addView(homeBtn);
        body.addView(bottomRow);

        ScrollView sv = wrapScroll(body);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return root;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // DIALOGS
    // ─────────────────────────────────────────────────────────────────────────
    private Dialog createDarkDialog() {
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }
        return d;
    }

    private void showGroupVoteDialog() {
        final Dialog d = createDarkDialog();
        LinearLayout card = vStack();
        card.setPadding(dp(20), dp(20), dp(20), dp(18));
        card.setBackground(NeonViews.cardDrawable(this, NeonViews.BG_CARD_ELEVATED, NeonViews.NEON_CYAN, 1.8f, 24));
        card.setMinimumWidth(dp(300));

        card.addView(NeonViews.label(this, "⚡ تصويت جماعي", 20f, NeonViews.NEON_CYAN, Fonts.extraBold()));
        card.addView(spacer(4));
        card.addView(NeonViews.label(this, "شكون تفاهمتو عليه بلي هو الجاسوس؟", 14.5f, NeonViews.TEXT_SECONDARY, Fonts.medium()));
        card.addView(spacer(12));

        LinearLayout list = vStack();
        for (final GameSession.Player p : session.getPlayers()) {
            TextView btn = NeonViews.outlineButton(this, p.name, NeonViews.NEON_MAGENTA);
            btn.setMinimumHeight(dp(48));
            btn.setLayoutParams(matchWrap(0, 8));
            btn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    sfx.click();
                    d.dismiss();
                    session.submitDirectAccusation(p.id);
                    if (!session.isAccusedSpy()) {
                        session.scoreSpyEscaped();
                    }
                    navigate(Screen.REVEAL_RESULT, true);
                }
            });
            list.addView(btn);
        }
        ScrollView sv = new ScrollView(this);
        sv.addView(list);
        card.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(280)));

        TextView cancel = NeonViews.label(this, "إلغاء", 15f, NeonViews.TEXT_SECONDARY, Fonts.bold());
        cancel.setGravity(Gravity.CENTER);
        cancel.setPadding(dp(12), dp(10), dp(12), dp(4));
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { d.dismiss(); }
        });
        card.addView(cancel);

        d.setContentView(card);
        d.show();
    }

    private void showRulesDialog() {
        final Dialog d = createDarkDialog();
        LinearLayout card = vStack();
        card.setPadding(dp(22), dp(20), dp(22), dp(18));
        card.setBackground(NeonViews.cardDrawable(this, NeonViews.BG_CARD_ELEVATED, NeonViews.NEON_GOLD, 1.8f, 24));
        card.setMinimumWidth(dp(300));

        card.addView(NeonViews.label(this, "❓ كيفاش تلعب الجاسوس DZ؟", 20f, NeonViews.NEON_GOLD, Fonts.extraBold()));
        card.addView(spacer(12));

        String[] rules = new String[]{
                "1️⃣ دخّلو أساميكم (من 3 حتى 12 لاعب) وخيرو الصنف.",
                "2️⃣ إذا كنتم 8 لاعبين ولا أكثر، يكونو كاين 2 جواسيس!",
                "3️⃣ دوّرو التيليفون: كل واحد يضغط مطوّلا يشوف كلمتو، وكي ينحي صبعو تتخبّى طول.",
                "4️⃣ الجاسوس ما يشوفش الكلمة — يخرجلو غير الصنف (مثلا: أكلة جزائرية).",
                "5️⃣ اللعبة تخير شكون يبدأ يوصف (ماشي الجاسوس). كل واحد يوصف بجملة وحدة بلا ما يقول الكلمة.",
                "6️⃣ كي يخلص النقاش صوّتو على اللي شاكّين فيه.",
                "7️⃣ إذا كشفتو الجاسوس، عندو فرصة أخيرة يخمن الكلمة من 4 اختيارات ويخطف الفوز!"
        };
        for (String r : rules) {
            TextView tv = NeonViews.label(this, r, 14.5f, NeonViews.TEXT_PRIMARY, Fonts.medium());
            tv.setLineSpacing(dp(3), 1f);
            tv.setLayoutParams(matchWrap(0, 8));
            card.addView(tv);
        }

        TextView ok = NeonViews.primaryButton(this, "فهمت، يلا نلعبو!", NeonViews.NEON_CYAN, NeonViews.NEON_EMERALD, NeonViews.BG_DEEP);
        ok.setMinimumHeight(dp(48));
        ok.setLayoutParams(matchWrap(8, 0));
        ok.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { sfx.click(); d.dismiss(); }
        });
        card.addView(ok);

        d.setContentView(card);
        d.show();
    }

    private void showLeaderboardDialog() {
        final Dialog d = createDarkDialog();
        LinearLayout card = vStack();
        card.setPadding(dp(22), dp(20), dp(22), dp(18));
        card.setBackground(NeonViews.cardDrawable(this, NeonViews.BG_CARD_ELEVATED, NeonViews.NEON_CYAN, 1.8f, 24));
        card.setMinimumWidth(dp(300));

        card.addView(NeonViews.label(this, "🏆 ترتيب النقاط", 20f, NeonViews.NEON_CYAN, Fonts.extraBold()));
        card.addView(spacer(4));
        card.addView(NeonViews.label(this, "بعد " + session.getRoundNumber() + " جولات", 13.5f, NeonViews.TEXT_SECONDARY, Fonts.medium()));
        card.addView(spacer(12));

        List<GameSession.Player> sorted = session.getPlayersSortedByScore();
        for (int i = 0; i < sorted.size(); i++) {
            GameSession.Player p = sorted.get(i);
            LinearLayout row = hStack();
            row.setPadding(dp(12), dp(9), dp(12), dp(9));
            row.setBackground(NeonViews.cardDrawable(this, NeonViews.BG_INPUT, NeonViews.BORDER_SUBTLE, 1f, 12));
            row.setLayoutParams(matchWrap(0, 7));
            String rank = i == 0 ? "🥇" : (i == 1 ? "🥈" : (i == 2 ? "🥉" : String.valueOf(i + 1)));
            row.addView(NeonViews.label(this, rank + "  ", 15f, NeonViews.TEXT_PRIMARY, Fonts.bold()));
            TextView nTv = NeonViews.label(this, p.name, 16f, NeonViews.TEXT_PRIMARY, Fonts.bold());
            nTv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(nTv);
            row.addView(NeonViews.label(this, p.score + " ن", 16f, NeonViews.NEON_GOLD, Fonts.extraBold()));
            card.addView(row);
        }

        LinearLayout btns = hStack();
        btns.setLayoutParams(matchWrap(10, 0));
        TextView resetBtn = NeonViews.outlineButton(this, "صفّر النقاط", NeonViews.NEON_MAGENTA);
        resetBtn.setMinimumHeight(dp(46));
        resetBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        resetBtn.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        resetBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sfx.click();
                session.resetScores();
                d.dismiss();
                showToast("تصفّرو كامل النقاط");
            }
        });
        btns.addView(resetBtn);
        btns.addView(hSpacer(8));

        TextView closeBtn = NeonViews.primaryButton(this, "أغلق", NeonViews.NEON_CYAN, NeonViews.NEON_EMERALD, NeonViews.BG_DEEP);
        closeBtn.setMinimumHeight(dp(46));
        closeBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        closeBtn.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        closeBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { sfx.click(); d.dismiss(); }
        });
        btns.addView(closeBtn);
        card.addView(btns);

        d.setContentView(card);
        d.show();
    }

    private void showConfirmExitRoundDialog() {
        final Dialog d = createDarkDialog();
        LinearLayout card = vStack();
        card.setPadding(dp(22), dp(20), dp(22), dp(18));
        card.setBackground(NeonViews.cardDrawable(this, NeonViews.BG_CARD_ELEVATED, NeonViews.NEON_MAGENTA, 1.8f, 24));
        card.setMinimumWidth(dp(290));

        card.addView(NeonViews.label(this, "تخرج من الجولة؟", 20f, NeonViews.TEXT_PRIMARY, Fonts.extraBold()));
        card.addView(spacer(6));
        card.addView(NeonViews.label(this, "إذا خرجت دروك، تروح هاد الجولة وتولي للإعدادات.", 14.5f, NeonViews.TEXT_SECONDARY, Fonts.medium()));
        card.addView(spacer(16));

        LinearLayout btns = hStack();
        TextView stay = NeonViews.primaryButton(this, "كمّل اللعب", NeonViews.NEON_CYAN, NeonViews.NEON_EMERALD, NeonViews.BG_DEEP);
        stay.setMinimumHeight(dp(46));
        stay.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        stay.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        stay.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { sfx.click(); d.dismiss(); }
        });
        btns.addView(stay);
        btns.addView(hSpacer(8));

        TextView exit = NeonViews.outlineButton(this, "اخرج", NeonViews.NEON_MAGENTA);
        exit.setMinimumHeight(dp(46));
        exit.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        exit.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        exit.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sfx.click();
                d.dismiss();
                stopTimer();
                navigate(Screen.SETUP, true);
            }
        });
        btns.addView(exit);
        card.addView(btns);

        d.setContentView(card);
        d.show();
    }
}
