package net.murat.languages;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import java.util.List;
import java.util.Locale;

/** The opening screen: language folder, database status and the practice buttons. */
final class MainScreen {

  private final Languages host;
  private final LinearLayout root;
  private final Spinner spinner;
  private final Button generateButton;
  private final Button choiceButton;
  private final Button reverseButton;
  private final Button typedButton;
  private final Button orderButton;
  private final Button listenButton;
  private final TextView listenHint;
  private final Button gamesButton;
  private final TextView snakeHint;
  private final Button voiceButton;
  private String speechStatus = "";
  private boolean practiceOn;
  private boolean speechOn;
  private final TextView statusTitle;
  private final TextView statusLine1;
  private final TextView statusLine2;
  private final TextView statusWarning;
  private final ProgressBar bar;
  private final TextView lastSession;
  private int lastPosition;

  MainScreen(Languages host, List<String> languages, int selected) {
    this.host = host;
    Context c = host;
    root = new LinearLayout(c);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setBackgroundColor(Ui.BG);
    Ui.applyInsets(root, Ui.dp(c, 20));

    ScrollView scroll = new ScrollView(c);
    scroll.setFillViewport(false);
    root.addView(scroll, new LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

    LinearLayout content = new LinearLayout(c);
    content.setOrientation(LinearLayout.VERTICAL);
    scroll.addView(content, new ScrollView.LayoutParams(
        ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));

    content.addView(Ui.text(c, "Languages", 30, Ui.TEXT, true));
    content.addView(Ui.text(c, "Offline study tool", 15, Ui.MUTED, false));

    // Language folder card
    LinearLayout langCard = Ui.card(c);
    langCard.addView(Ui.text(c, "Language folder", 13, Ui.MUTED, true));
    spinner = new Spinner(c);
    ArrayAdapter<String> adapter = new ArrayAdapter<String>(
        c, android.R.layout.simple_spinner_item, languages);
    adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
    spinner.setAdapter(adapter);
    spinner.setBackground(Ui.box(c, Ui.CARD, Ui.BORDER, 1, 12));
    spinner.setPadding(Ui.dp(c, 8), Ui.dp(c, 8), Ui.dp(c, 8), Ui.dp(c, 8));
    langCard.addView(spinner, Ui.matchWrap(c, 8));
    generateButton = Ui.button(c, "Generate database", Ui.PURPLE, 0xFFFFFFFF);
    langCard.addView(generateButton, Ui.matchWrap(c, 12));
    content.addView(langCard, Ui.matchWrap(c, 20));

    // Status card
    LinearLayout statusCard = Ui.card(c);
    statusCard.addView(Ui.text(c, "Status", 13, Ui.MUTED, true));
    statusTitle = Ui.text(c, "", 20, Ui.GREEN, true);
    statusCard.addView(statusTitle, Ui.matchWrap(c, 6));
    statusLine1 = Ui.text(c, "", 15, Ui.TEXT, false);
    statusCard.addView(statusLine1, Ui.matchWrap(c, 6));
    statusLine2 = Ui.text(c, "", 15, Ui.TEXT, false);
    statusCard.addView(statusLine2, Ui.matchWrap(c, 4));
    bar = Ui.bar(c);
    statusCard.addView(bar, Ui.matchWrap(c, 8));
    statusWarning = Ui.text(c, "", 14, Ui.RED, false);
    statusWarning.setVisibility(View.GONE);
    statusCard.addView(statusWarning, Ui.matchWrap(c, 8));
    content.addView(statusCard, Ui.matchWrap(c, 16));

    // Practice section
    content.addView(Ui.text(c, "Practice", 13, Ui.MUTED, true), Ui.matchWrap(c, 20));
    choiceButton = Ui.button(c, "Multiple choice", Ui.TEAL, 0xFFFFFFFF);
    content.addView(choiceButton, Ui.matchWrap(c, 8));
    reverseButton = Ui.button(c, "Reverse choice", Ui.TEAL, 0xFFFFFFFF);
    content.addView(reverseButton, Ui.matchWrap(c, 10));
    typedButton = Ui.button(c, "Typed answer", Ui.TEAL, 0xFFFFFFFF);
    content.addView(typedButton, Ui.matchWrap(c, 10));
    orderButton = Ui.button(c, "Sentence ordering", Ui.TEAL, 0xFFFFFFFF);
    content.addView(orderButton, Ui.matchWrap(c, 10));

    listenButton = Ui.button(c, "Listening", Ui.TEAL, 0xFFFFFFFF);
    content.addView(listenButton, Ui.matchWrap(c, 10));
    listenHint = Ui.text(c, "Listening needs a text-to-speech voice for this language on your phone.",
        12, Ui.MUTED, false);
    listenHint.setVisibility(View.GONE);
    content.addView(listenHint, Ui.matchWrap(c, 6));
    voiceButton = Ui.button(c, "Open voice settings", Ui.GREY_BTN, Ui.MUTED);
    voiceButton.setVisibility(View.GONE);
    voiceButton.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        MainScreen.this.host.openVoiceSettings();
      }
    });
    content.addView(voiceButton, Ui.matchWrap(c, 6));

    // Games
    gamesButton = Ui.button(c, "Games", Ui.PURPLE, 0xFFFFFFFF);
    content.addView(gamesButton, Ui.matchWrap(c, 20));
    snakeHint = Ui.text(c, "The games need at least " + SnakeWords.MIN_WORDS
        + " single words of up to " + SnakeWords.MAX_LETTERS + " letters in this language.",
        12, Ui.MUTED, false);
    snakeHint.setVisibility(View.GONE);
    content.addView(snakeHint, Ui.matchWrap(c, 6));

    // Bottom area: last session and exit
    lastSession = Ui.text(c, "", 14, Ui.MUTED, false);
    lastSession.setGravity(Gravity.CENTER);
    root.addView(lastSession, Ui.matchWrap(c, 8));
    Button exit = Ui.button(c, "Exit", Ui.CARD, Ui.TEXT);
    exit.setBackground(Ui.pressBox(c, Ui.CARD, Ui.BORDER, 1, 12));
    root.addView(exit, Ui.matchWrap(c, 8));

    lastPosition = selected;
    if (selected >= 0 && selected < languages.size()) {
      spinner.setSelection(selected);
    }
    final List<String> langs = languages;
    spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
      @Override
      public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
        if (position == lastPosition) {
          return;
        }
        lastPosition = position;
        MainScreen.this.host.onLanguageChosen(langs.get(position));
      }

      @Override
      public void onNothingSelected(AdapterView<?> parent) {
      }
    });
    generateButton.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        MainScreen.this.host.onGenerateClicked();
      }
    });
    choiceButton.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        MainScreen.this.host.startPractice(false);
      }
    });
    reverseButton.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        MainScreen.this.host.startPractice(true);
      }
    });
    typedButton.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        MainScreen.this.host.startTyped();
      }
    });
    listenButton.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        MainScreen.this.host.startListening();
      }
    });
    orderButton.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        MainScreen.this.host.startOrdering();
      }
    });
    gamesButton.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        MainScreen.this.host.openGames();
      }
    });
    exit.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        MainScreen.this.host.exitApp();
      }
    });

    setPracticeEnabled(false);
    setLastSession(null);
  }

  View getView() {
    return root;
  }

  /** The language name currently selected in the combo box, or null when there is none. */
  String getSelectedLanguage() {
    Object o = spinner.getSelectedItem();
    return o == null ? null : o.toString();
  }

  void showBusy() {
    generateButton.setEnabled(false);
    spinner.setEnabled(false);
    setPracticeEnabled(false);
    statusTitle.setTextColor(Ui.TEAL);
    statusTitle.setText("Reading data...");
    statusLine1.setText("");
    statusLine2.setText("");
    statusWarning.setVisibility(View.GONE);
    bar.setProgress(0);
  }

  void showReady(Vocabulary v, DataLoader.Report r, long maxBytes) {
    generateButton.setEnabled(true);
    spinner.setEnabled(true);
    statusTitle.setTextColor(Ui.GREEN);
    statusTitle.setText("Database ready");
    statusLine1.setText(String.format(Locale.US, "%,d records \u00B7 %d files", v.size(),
        r.filesRead));
    statusLine2.setText("Data read: " + formatSize(r.bytesRead) + " / " + formatSize(maxBytes));
    int pct = maxBytes <= 0 ? 0 : (int) Math.min(100L, r.bytesRead * 100L / maxBytes);
    bar.setProgress(pct);
    StringBuilder warn = new StringBuilder();
    if (r.limitReached) {
      warn.append("Limit reached, ").append(r.filesSkipped).append(" files skipped. "
          + "Raise \"Maximum data size\" in settings.txt if your phone can take it.");
    }
    if (r.badLines > 0) {
      if (warn.length() > 0) {
        warn.append('\n');
      }
      warn.append(r.badLines).append(" lines could not be read.");
    }
    if (warn.length() > 0) {
      statusWarning.setText(warn.toString());
      statusWarning.setVisibility(View.VISIBLE);
    } else {
      statusWarning.setVisibility(View.GONE);
    }
    setPracticeEnabled(QuizEngine.canStart(v));
    setOrderingEnabled(QuizEngine.canStart(v) && v.countWithWords(3) > 0);
    setSnakeEnabled(true, SnakeWords.count(v) >= SnakeWords.MIN_WORDS);
  }

  /** The games need enough short single words; the hint explains when the menu is off. */
  private void setSnakeEnabled(boolean ready, boolean enough) {
    boolean on = ready && enough;
    gamesButton.setEnabled(on);
    gamesButton.setAlpha(on ? 1f : 0.5f);
    snakeHint.setVisibility(ready && !enough ? View.VISIBLE : View.GONE);
  }

  /** Sentence ordering needs entries with at least three words. */
  private void setOrderingEnabled(boolean on) {
    orderButton.setEnabled(on);
    orderButton.setAlpha(on ? 1f : 0.5f);
  }

  /** Shows a problem (missing folder, no languages, ...) in the status card. */
  void showProblem(String title, String detail) {
    generateButton.setEnabled(true);
    spinner.setEnabled(true);
    statusTitle.setTextColor(Ui.RED);
    statusTitle.setText(title);
    statusLine1.setText(detail);
    statusLine2.setText("");
    statusWarning.setVisibility(View.GONE);
    bar.setProgress(0);
    setPracticeEnabled(false);
  }

  void setLastSession(int[] s) {
    if (s == null) {
      lastSession.setText("No session yet");
    } else {
      lastSession.setText("Last session: " + s[1] + "/" + s[0] + " correct");
    }
  }

  /** Tells whether the phone has a voice for the current language. */
  void setSpeechAvailable(boolean on, String status) {
    speechOn = on;
    speechStatus = status == null ? "" : status;
    updateListening();
  }

  private void updateListening() {
    boolean ok = practiceOn && speechOn;
    listenButton.setEnabled(ok);
    listenButton.setAlpha(ok ? 1f : 0.5f);
    boolean problem = practiceOn && !speechOn;
    listenHint.setText("Listening is off. " + speechStatus);
    listenHint.setVisibility(problem ? View.VISIBLE : View.GONE);
    voiceButton.setVisibility(problem ? View.VISIBLE : View.GONE);
  }

  private void setPracticeEnabled(boolean on) {
    practiceOn = on;
    updateListening();
    choiceButton.setEnabled(on);
    choiceButton.setAlpha(on ? 1f : 0.5f);
    reverseButton.setEnabled(on);
    reverseButton.setAlpha(on ? 1f : 0.5f);
    typedButton.setEnabled(on);
    typedButton.setAlpha(on ? 1f : 0.5f);
    setOrderingEnabled(false);
    setSnakeEnabled(false, false);
  }

  private static String formatSize(long bytes) {
    if (bytes >= 1024L * 1024L) {
      return String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0));
    }
    return Math.max(1L, Math.round(bytes / 1024.0)) + " KB";
  }
}
