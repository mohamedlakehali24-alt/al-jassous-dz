package dz.spygame.aljassous;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;

/**
 * Lightweight offline sound effects & haptic feedback controller.
 * Respects mute toggle cleanly.
 */
public final class SoundHaptics {
    private final SoundPool soundPool;
    private final Vibrator vibrator;
    private final int sfxClick;
    private final int sfxReveal;
    private final int sfxSpyReveal;
    private final int sfxCitizensWin;
    private final int sfxSpyWin;
    private final int sfxTimerEnd;
    private final int sfxTick;

    private boolean muted;

    public SoundHaptics(Context context, boolean initialMuted) {
        this.muted = initialMuted;
        AudioAttributes attrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        soundPool = new SoundPool.Builder()
                .setMaxStreams(4)
                .setAudioAttributes(attrs)
                .build();

        sfxClick = soundPool.load(context, R.raw.sfx_click, 1);
        sfxReveal = soundPool.load(context, R.raw.sfx_reveal, 1);
        sfxSpyReveal = soundPool.load(context, R.raw.sfx_spy_reveal, 1);
        sfxCitizensWin = soundPool.load(context, R.raw.sfx_citizens_win, 1);
        sfxSpyWin = soundPool.load(context, R.raw.sfx_spy_win, 1);
        sfxTimerEnd = soundPool.load(context, R.raw.sfx_timer_end, 1);
        sfxTick = soundPool.load(context, R.raw.sfx_tick, 1);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            VibratorManager vm = (VibratorManager) context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
            vibrator = vm != null ? vm.getDefaultVibrator() : null;
        } else {
            vibrator = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
        }
    }

    public boolean isMuted() {
        return muted;
    }

    public void setMuted(boolean muted) {
        this.muted = muted;
    }

    private void play(int soundId, float vol) {
        if (muted || soundId == 0) return;
        try {
            soundPool.play(soundId, vol, vol, 1, 0, 1.0f);
        } catch (Exception ignored) {}
    }

    public void click() {
        play(sfxClick, 0.55f);
        vibrateShort(18);
    }

    /** Neutral reveal feedback — identical for spy and citizen so nobody can tell by ear/feel. */
    public void neutralHoldReveal() {
        play(sfxReveal, 0.45f);
        vibrateShort(22);
    }

    public void spyRevealSting() {
        play(sfxSpyReveal, 0.85f);
        vibratePattern(new long[]{0, 90, 60, 180}, new int[]{0, 190, 0, 255});
    }

    public void citizensWin() {
        play(sfxCitizensWin, 0.78f);
        vibratePattern(new long[]{0, 60, 50, 90}, new int[]{0, 150, 0, 220});
    }

    public void spyWin() {
        play(sfxSpyWin, 0.82f);
        vibratePattern(new long[]{0, 140, 70, 140}, new int[]{0, 220, 0, 200});
    }

    public void timerEnd() {
        play(sfxTimerEnd, 0.80f);
        vibratePattern(new long[]{0, 110, 80, 110, 80, 160}, new int[]{0, 200, 0, 200, 0, 255});
    }

    public void timerTick() {
        play(sfxTick, 0.40f);
    }

    private void vibrateShort(long ms) {
        if (vibrator == null || !vibrator.hasVibrator()) return;
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
            } else {
                vibrator.vibrate(ms);
            }
        } catch (Exception ignored) {}
    }

    private void vibratePattern(long[] timings, int[] amplitudes) {
        if (vibrator == null || !vibrator.hasVibrator()) return;
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1));
            } else {
                vibrator.vibrate(timings, -1);
            }
        } catch (Exception ignored) {}
    }

    public void release() {
        try {
            soundPool.release();
        } catch (Exception ignored) {}
    }
}
