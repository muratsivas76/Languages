package net.murat.languages;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Listening exercise: the target text is spoken and the Turkish meaning is chosen. */
final class ListeningScreen extends SessionScreen {

  private Question current;
  private boolean answeredCurrent;
  private TextView[] optionViews;

  ListeningScreen(Languages host, QuizEngine engine) {
    super(host, engine);
    showNext();
  }

  @Override
  protected void showNext() {
    Context c = host;
    current = engine.next();
    if (current == null) {
      showResult();
      return;
    }
    answeredCurrent = false;
    body.removeAllViews();
    showHeader();
    actionButton.setVisibility(View.INVISIBLE);
    actionButton.setText(engine.hasNext() ? "Continue" : "Finish");

    LinearLayout card = Ui.card(c);
    card.setGravity(Gravity.CENTER_HORIZONTAL);
    TextView prompt = Ui.text(c, "Listen and choose the meaning", 14, Ui.MUTED, true);
    prompt.setGravity(Gravity.CENTER);
    card.addView(prompt);
    card.addView(Ui.speakButton(host, current.entry.target, "Play"), Ui.matchWrap(c, 16));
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
    // The sentence is played once as soon as the question appears.
    body.post(new Runnable() {
      @Override
      public void run() {
        host.speak(current.entry.target);
      }
    });
  }

  @Override
  protected void onActionClicked() {
    if (answeredCurrent) {
      goOn();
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
    TextView heard = Ui.text(c, current.entry.target, 22, Ui.TEXT, true);
    heard.setGravity(Gravity.CENTER);
    body.addView(heard, Ui.matchWrap(c, 8));
    actionButton.setVisibility(View.VISIBLE);
  }
}
