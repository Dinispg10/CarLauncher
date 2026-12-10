package pt.meucarro.launcher;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioManager;

/**
 * Escuta o volume: neste rádio o botão do volume muda o volume de música do Android (0–30),
 * e o Android avisa. Mostra a nossa barra de volume.
 */
public final class VolumeWatch {

    private VolumeWatch() {
    }

    private static boolean started;

    public static synchronized void start(Context context) {
        if (started) return;
        started = true;
        final Context app = context.getApplicationContext();
        final AudioManager am = (AudioManager) app.getSystemService(Context.AUDIO_SERVICE);
        VolumeBar.track(app);
        try {
            app.registerReceiver(new BroadcastReceiver() {
                @Override
                public void onReceive(Context c, Intent i) {
                    int type = i.getIntExtra("android.media.EXTRA_VOLUME_STREAM_TYPE", -1);
                    int val = i.getIntExtra("android.media.EXTRA_VOLUME_STREAM_VALUE", -1);
                    int prev = i.getIntExtra("android.media.EXTRA_PREV_VOLUME_STREAM_VALUE", -1);
                    String max = "";
                    try {
                        if (type >= 0) max = "/" + am.getStreamMaxVolume(type);
                    } catch (Exception ignored) {
                    }
                    if (type == AudioManager.STREAM_MUSIC && val >= 0) {
                        VolumeBar.show(c, val, am.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
                    } else {
                        AudioLog.add("VOLUME Android: som " + streamName(type) + " " + prev + " → " + val + max);
                    }
                }
            }, new IntentFilter("android.media.VOLUME_CHANGED_ACTION"));
        } catch (Exception e) {
            AudioLog.add("VOLUME: não deu para escutar o aviso do Android: " + e);
        }
        AudioLog.add("VOLUME: a escutar. Música Android agora: " + am.getStreamVolume(AudioManager.STREAM_MUSIC)
                + "/" + am.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
    }

    private static String streamName(int t) {
        switch (t) {
            case AudioManager.STREAM_MUSIC:
                return "música";
            case AudioManager.STREAM_RING:
                return "toque";
            case AudioManager.STREAM_ALARM:
                return "alarme";
            case AudioManager.STREAM_NOTIFICATION:
                return "notificação";
            case AudioManager.STREAM_SYSTEM:
                return "sistema";
            case AudioManager.STREAM_VOICE_CALL:
                return "chamada";
            default:
                return "#" + t;
        }
    }
}
