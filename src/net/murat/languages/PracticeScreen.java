package net.murat.languages;

import android.content.Context;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import net.murat.uikit.MOptionPane;

/** The multiple choice question screen and the result view that follows the last question. */
final class PracticeScreen {

  private final Languages host;
  private final QuizEngine engine;
  private final boolean showEmoji;
  private final LinearLayout root;
  private final LinearLayout body;
  private final TextView counter;
  private final ProgressBar bar;
  private final Button actionButton;

  private Question current;
  private boolean answeredCurrent;
  private boolean resultShown;
  private TextView[] optionViews;

  PracticeScreen(Languages host, QuizEngine engine, boolean showEmoji) {
    this.host = host;
    this.engine = engine;
    this.showEmoji = showEmoji;
    Context c = host;

    root = new LinearLayout(c);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setBackgroundColor(Ui.BG);
    Ui.applyInsets(root, Ui.dp(c, 20));

    // Top row: back button, counter and progress bar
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
    body = new LinearLayout(c);
    body.setOrientation(LinearLayout.VERTICAL);
    scroll.addView(body, new ScrollView.LayoutParams(
        ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
    LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
    sp.topMargin = Ui.dp(c, 16);
    root.addView(scroll, sp);

    actionButton = Ui.button(c, "Continue", Ui.PURPLE, 0xFFFFFFFF);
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

    showNext();
  }

  View getView() {
    return root;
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

  private void onActionClicked() {
    if (!answeredCurrent) {
      return;
    }
    if (engine.hasNext()) {
      showNext();
    } else {
      showResult();
    }
  }

  private void showNext() {
    Context c = host;
    current = engine.next();
    answeredCurrent = false;
    body.removeAllViews();
    if (current == null) {
      showResult();
      return;
    }
    counter.setText("Question " + engine.position() + " / " + engine.total());
    bar.setProgress(engine.position() * 100 / Math.max(1, engine.total()));
    actionButton.setVisibility(View.INVISIBLE);
    actionButton.setText(engine.hasNext() ? "Continue" : "Finish");

    LinearLayout card = Ui.card(c);
    card.setGravity(Gravity.CENTER_HORIZONTAL);
    TextView prompt = Ui.text(c, current.reverse ? "Choose the meaning"
        : "Choose the correct translation", 14, Ui.MUTED, true);
    prompt.setGravity(Gravity.CENTER);
    card.addView(prompt);
    Entry e = current.entry;
    if (showEmoji && e.hasEmoji()) {
      TextView em = new TextView(c);
      em.setText(e.emoji);
      em.setTextSize(72);
      em.setGravity(Gravity.CENTER);
      card.addView(em, Ui.matchWrap(c, 8));
      if (!new Paint().hasGlyph(e.emoji)) {
        TextView warn = Ui.text(c, "This emoji is not supported on your phone.", 13, Ui.RED, false);
        warn.setGravity(Gravity.CENTER);
        card.addView(warn, Ui.matchWrap(c, 4));
      }
    }
    TextView word = Ui.text(c, current.prompt(), 26, Ui.TEXT, true);
    word.setGravity(Gravity.CENTER);
    card.addView(word, Ui.matchWrap(c, 12));
    body.addView(card, Ui.matchWrap(c, 0));

    optionViews = new TextView[current.options.length];
    for (int i = 0; i < current.options.length; i++) {
      final int index = i;
      TextView t = Ui.text(c, current.options[i], 19, Ui.TEXT, true);
      t.setGravity(Gravity.CENTER);
      t.setBackground(Ui.pressBox(c, Ui.CARD, Ui.BORDER, 2, 12));
      int pad = Ui.dp(c, 16);
      t.setPadding(pad, pad, pad, pad);
      t.setOnClickListener(new View.OnClickListener() {
        @Override
        public void onClick(View v) {
          onOptionClicked(index);
        }
      });
      optionViews[i] = t;
      body.addView(t, Ui.matchWrap(c, 12));
    }
  }

  private void onOptionClicked(int index) {
    if (answeredCurrent) {
      return;
    }
    Context c = host;
    answeredCurrent = true;
    boolean ok = engine.answer(current, index);
    optionViews[current.correctIndex].setBackground(Ui.box(c, Ui.GREEN_BG, Ui.GREEN, 2, 12));
    optionViews[current.correctIndex].setTextColor(0xFF1B5E20);
    if (!ok) {
      optionViews[index].setBackground(Ui.box(c, Ui.RED_BG, Ui.RED, 2, 12));
      optionViews[index].setTextColor(Ui.RED);
    }
    TextView fb = Ui.text(c, ok ? "Correct!" : "Not quite", 17, ok ? Ui.GREEN : Ui.RED, true);
    fb.setGravity(Gravity.CENTER);
    body.addView(fb, Ui.matchWrap(c, 14));
    if (host.canSpeak()) {
      body.addView(Ui.speakButton(host, current.entry.target, "Listen"), Ui.matchWrap(c, 12));
      if (host.isAutoplay()) {
        host.speak(current.entry.target);
      }
    }
    actionButton.setVisibility(View.VISIBLE);
  }

  private void showResult() {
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
    answeredCurrent = true;
    actionButton.setVisibility(View.VISIBLE);
    actionButton.setText("Back to menu");
    actionButton.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        host.endPractice();
      }
    });
  }
}
