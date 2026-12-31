package net.murat.languages;

import android.content.Context;
import android.speech.tts.TextToSpeech;

import java.util.Locale;

/**
 * Thin wrapper around the phone's own text-to-speech engine (Android framework, no library,
 * no audio files). The language is available only when the engine has a voice for it.
 */
final class Speaker implements TextToSpeech.OnInitListener {

  /** Told when the engine becomes ready or the availability for the language changes. */
  interface Listener {
    void onSpeakerChanged();
  }

  private final Listener listener;
  private TextToSpeech tts;
  private boolean ready;
  private boolean available;
  private String wantedLang = "";
  private String status = "The speech engine is starting.";

  Speaker(Context context, Listener listener) {
    this.listener = listener;
    this.tts = new TextToSpeech(context, this);
  }

  @Override
  public void onInit(int initStatus) {
    ready = initStatus == TextToSpeech.SUCCESS;
    if (!ready) {
      status = "No text-to-speech engine works on this phone.";
    }
    apply();
    notifyChanged();
  }

  /** Chooses the language (folder code such as fa, de, it) the engine should speak. */
  void setLanguage(String lang) {
    wantedLang = lang == null ? "" : lang.trim();
    if (ready) {
      apply();
      notifyChanged();
    }
  }

  /** Short English explanation of why speaking is not available (or the engine name). */
  String getStatus() {
    return status;
  }

  String getLanguage() {
    return wantedLang;
  }

  /** True when the engine is ready and has a voice for the chosen language. */
  boolean isAvailable() {
    return ready && available;
  }

  void speak(String text) {
    if (!isAvailable() || text == null || text.trim().length() == 0) {
      return;
    }
    tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "languages-utterance");
  }

  void stop() {
    if (tts != null) {
      tts.stop();
    }
  }

  void shutdown() {
    if (tts != null) {
      tts.stop();
      tts.shutdown();
      tts = null;
    }
    ready = false;
    available = false;
  }

  private void apply() {
    available = false;
    if (!ready || tts == null || wantedLang.length() == 0) {
      return;
    }
    int r = setLocale(wantedLang);
    if (r < 0 && wantedLang.equalsIgnoreCase("no")) {
      r = setLocale("nb");
    }
    available = r >= 0;
    String engine = "";
    try {
      engine = tts.getDefaultEngine();
    } catch (RuntimeException e) {
      engine = "";
    }
    String where = engine == null || engine.length() == 0 ? "" : " (engine: " + engine + ")";
    if (available) {
      status = "Voice found" + where + ".";
    } else if (r == TextToSpeech.LANG_MISSING_DATA) {
      status = "Voice data for this language is missing" + where + ".";
    } else {
      status = "This language is not supported by the speech engine" + where + ".";
    }
  }

  private int setLocale(String code) {
    try {
      return tts.setLanguage(Locale.forLanguageTag(code));
    } catch (RuntimeException e) {
      return TextToSpeech.LANG_NOT_SUPPORTED;
    }
  }

  private void notifyChanged() {
    if (listener != null) {
      listener.onSpeakerChanged();
    }
  }
}
