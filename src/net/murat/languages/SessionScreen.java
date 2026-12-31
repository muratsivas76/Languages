package net.murat.languages;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import net.murat.uikit.MOptionPane;

/**
 * Common frame of the exercise screens: back arrow, question counter, progress bar, a scrolling
 * body, one action button at the bottom and the final result view.
 */
abstract class SessionScreen {

  protected final Languages host;
  protected final QuizEngine engine;
  protected final LinearLayout root;
  protected final LinearLayout body;
  protected final Button actionButton;
  private final TextView counter;
  private final ProgressBar bar;
  private boolean resultShown;

  SessionScreen(Languages host, QuizEngine engine) {
    this.host = host;
    this.engine = engine;
    Context c = host;

    root = new LinearLayout(c);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setBackgroundColor(Ui.BG);
    Ui.applyInsets(root, Ui.dp(c, 20));

    LinearLayout top = new LinearLayout(c);
    top.setOrientation(LinearLayout.HORIZONTAL);
    top.setGravity(Gravity.CENTER_VERTICAL);
    TextView back = Ui.text(c, "\u2190", 22, Ui.TEXT, true);
    back.setGravity(Gravity.CENTER);
    back.setBackground(Ui.pressBox(c, Ui.CARD, 0, 0, 12));
    int s = Ui.dp(c, 44);
    top.addView(back, new LinearLayout.LayoutParams(s, s));
    LinearLayout col = new LinearLayout(c);
    col.setOrientation(LinearLayout.VERTICAL);
    counter = Ui.text(c, "", 13, Ui.MUTED, true);
    col.addView(counter);
    bar = Ui.bar(c);
    col.addView(bar, new LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(c, 10)));
    LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(
        0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
    cl.leftMargin = Ui.dp(c, 12);
    top.addView(col, cl);
    root.addView(top, Ui.matchWrap(c, 0));

    ScrollView scroll = new ScrollView(c);
    scroll.setFillViewport(false);
    body = new LinearLayout(c);
    body.setOrientation(LinearLayout.VERTICAL);
    scroll.addView(body, new ScrollView.LayoutParams(
        ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
    LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
    sp.topMargin = Ui.dp(c, 16);
    root.addView(scroll, sp);

    actionButton = Ui.button(c, "Check", Ui.PURPLE, 0xFFFFFFFF);
    root.addView(actionButton, Ui.matchWrap(c, 8));

    back.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        requestQuit();
      }
    });
    actionButton.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        onActionClicked();
      }
    });
  }

  View getView() {
    return root;
  }

  /** Shows the next question; called by the subclass constructor and after each answer. */
  protected abstract void showNext();

  /** The bottom button: check the answer or go on, depending on the state. */
  protected abstract void onActionClicked();

  /** Updates the counter and the progress bar for the question that was just handed out. */
  protected void showHeader() {
    counter.setText("Question " + engine.position() + " / " + engine.total());
    bar.setProgress(engine.position() * 100 / Math.max(1, engine.total()));
  }

  /** Moves on after an answer: next question, or the result when there is none. */
  protected void goOn() {
    if (engine.hasNext()) {
      showNext();
    } else {
      showResult();
    }
  }

  /** Called for the back arrow and the system back action. */
  void requestQuit() {
    if (resultShown || engine.answeredCount() == 0) {
      host.endPractice();
      return;
    }
    MOptionPane pane = new MOptionPane(host);
    pane.showConfirmDialog("Quit this session? Your answers so far are saved.",
        new MOptionPane.OnConfirmListener() {
          @Override
          public void onResult(int option) {
            if (option == MOptionPane.YES_OPTION) {
              host.endPractice();
            }
          }
        });
  }

  protected void showResult() {
    Context c = host;
    engine.finish();
    resultShown = true;
    body.removeAllViews();
    counter.setText("Session finished");
    bar.setProgress(100);
    LinearLayout card = Ui.card(c);
    card.setGravity(Gravity.CENTER_HORIZONTAL);
    TextView title = Ui.text(c, "Result", 14, Ui.MUTED, true);
    title.setGravity(Gravity.CENTER);
    card.addView(title);
    TextView score = Ui.text(c, engine.correctCount() + " / " + engine.answeredCount(), 48,
        Ui.PURPLE, true);
    score.setGravity(Gravity.CENTER);
    card.addView(score, Ui.matchWrap(c, 8));
    TextView sub = Ui.text(c, "correct answers", 15, Ui.MUTED, false);
    sub.setGravity(Gravity.CENTER);
    card.addView(sub, Ui.matchWrap(c, 4));
    body.addView(card, Ui.matchWrap(c, 0));
    actionButton.setVisibility(View.VISIBLE);
    actionButton.setText("Back to menu");
    actionButton.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        host.endPractice();
      }
    });
  }

  /** After an answer: adds a speaker button for the target text and plays it when autoplay is on. */
  protected void addSpeakAfterAnswer(String text) {
    if (!host.canSpeak()) {
      return;
    }
    body.addView(Ui.speakButton(host, text, "Listen"), Ui.matchWrap(host, 12));
    if (host.isAutoplay()) {
      host.speak(text);
    }
  }

  /** Builds the white question card: prompt line, optional emoji and the Turkish text. */
  protected LinearLayout questionCard(String promptText, String word, String emoji,
      boolean showEmoji) {
    Context c = host;
    LinearLayout card = Ui.card(c);
    card.setGravity(Gravity.CENTER_HORIZONTAL);
    TextView prompt = Ui.text(c, promptText, 14, Ui.MUTED, true);
    prompt.setGravity(Gravity.CENTER);
    card.addView(prompt);
    if (showEmoji && emoji != null) {
      TextView em = new TextView(c);
      em.setText(emoji);
      em.setTextSize(72);
      em.setGravity(Gravity.CENTER);
      card.addView(em, Ui.matchWrap(c, 8));
      if (!new android.graphics.Paint().hasGlyph(emoji)) {
        TextView warn = Ui.text(c, "This emoji is not supported on your phone.", 13, Ui.RED, false);
        warn.setGravity(Gravity.CENTER);
        card.addView(warn, Ui.matchWrap(c, 4));
      }
    }
    TextView w = Ui.text(c, word, 24, Ui.TEXT, true);
    w.setGravity(Gravity.CENTER);
    card.addView(w, Ui.matchWrap(c, 12));
    return card;
  }
}
