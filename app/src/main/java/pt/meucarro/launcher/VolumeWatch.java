package pt.meucarro.launcher;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.ContentObserver;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;

/**
 * DIAGNÓSTICO (só escuta): quando se roda o botão do volume, o que é que o Android fica a saber?
 * Regista no musica.txt: o aviso de volume do Android (que som, que valor) e as definições do sistema
 * que mudam (alguns rádios guardam lá o volume deles). Serve para fazer a nossa barra de volume.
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
                    AudioLog.add("VOLUME Android: som " + streamName(type) + " " + prev + " → " + val + max);
                }
            }, new IntentFilter("android.media.VOLUME_CHANGED_ACTION"));
        } catch (Exception e) {
            AudioLog.add("VOLUME: não deu para escutar o aviso do Android: " + e);
        }
        try {
            app.getContentResolver().registerContentObserver(Settings.System.CONTENT_URI, true,
                    new ContentObserver(new Handler(Looper.getMainLooper())) {
                        @Override
                        public void onChange(boolean selfChange, Uri uri) {
                            if (uri == null) return;
                            String key = uri.getLastPathSegment();
                            String v = null;
                            try {
                                v = Settings.System.getString(app.getContentResolver(), key);
                            } catch (Exception ignored) {
                            }
                            String k = key == null ? "" : key.toLowerCase(java.util.Locale.ROOT);
                            // Só o que pode ter a ver com volume/som (o resto é ruído)
                            if (k.contains("vol") || k.contains("sound") || k.contains("audio") || k.contains("mute")
                                    || k.contains("mcu") || k.contains("amp")) {
                                AudioLog.add("VOLUME definição: " + key + " = " + v + " (música Android: "
                                        + am.getStreamVolume(AudioManager.STREAM_MUSIC) + "/"
                                        + am.getStreamMaxVolume(AudioManager.STREAM_MUSIC) + ")");
                            }
                        }
                    });
        } catch (Exception e) {
            AudioLog.add("VOLUME: não deu para escutar as definições: " + e);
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
