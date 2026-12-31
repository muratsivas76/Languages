package net.murat.languages;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Sentence ordering exercise: put the shuffled words of the translation in the right order. */
final class OrderScreen extends SessionScreen {

  private final Vocabulary vocab;
  private final boolean showEmoji;
  private final boolean rtl;
  private final Random rnd = new Random();

  private Entry current;
  private boolean checked;
  private FlowLayout answerArea;
  private FlowLayout poolArea;
  private Button resetButton;

  OrderScreen(Languages host, QuizEngine engine, Vocabulary vocab, boolean showEmoji) {
    super(host, engine);
    this.vocab = vocab;
    this.showEmoji = showEmoji;
    this.rtl = TextNormalizer.isArabicScript(vocab.getLang());
    showNext();
  }

  @Override
  protected void showNext() {
    Context c = host;
    current = engine.nextEntry();
    if (current == null) {
      showResult();
      return;
    }
    checked = false;
    body.removeAllViews();
    showHeader();
    actionButton.setVisibility(View.VISIBLE);
    actionButton.setText("Check");

    body.addView(questionCard("Put the words in order", current.source, current.emoji, showEmoji),
        Ui.matchWrap(c, 0));

    List<String> words = new ArrayList<String>();
    String[] parts = current.target.trim().split("\\s+");
    for (int i = 0; i < parts.length; i++) {
      words.add(parts[i]);
    }
    List<String> original = new ArrayList<String>(words);
    for (int attempt = 0; attempt < 6; attempt++) {
      Collections.shuffle(words, rnd);
      if (!words.equals(original)) {
        break;
      }
    }

    int gap = Ui.dp(c, 8);
    int pad = Ui.dp(c, 12);
    answerArea = new FlowLayout(c, gap, gap);
    answerArea.setMinimumHeight(Ui.dp(c, 90));
    answerArea.setBackground(Ui.box(c, Ui.CARD, Ui.BORDER, 2, 12));
    answerArea.setPadding(pad, pad, pad, pad);
    poolArea = new FlowLayout(c, gap, gap);
    if (rtl) {
      answerArea.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
      poolArea.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
    }
    for (int i = 0; i < words.size(); i++) {
      poolArea.addView(makeChip(words.get(i)));
    }
    body.addView(answerArea, Ui.matchWrap(c, 16));
    body.addView(poolArea, Ui.matchWrap(c, 16));

    resetButton = Ui.button(c, "Reset", Ui.GREY_BTN, Ui.MUTED);
    resetButton.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        resetWords();
      }
    });
    body.addView(resetButton, Ui.matchWrap(c, 14));
    updateCheckState();
  }

  @Override
  protected void onActionClicked() {
    if (!checked) {
      check();
    } else {
      goOn();
    }
  }

  private TextView makeChip(String word) {
    Context c = host;
    final TextView t = Ui.text(c, word, 19, Ui.TEXT, true);
    t.setGravity(Gravity.CENTER);
    t.setBackground(Ui.box(c, 0xFFE0F2F1, Ui.TEAL, 2, 12));
    t.setPadding(Ui.dp(c, 12), Ui.dp(c, 10), Ui.dp(c, 12), Ui.dp(c, 10));
    t.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        onChipClicked(t);
      }
    });
    return t;
  }

  /** A chip moves between the word pool and the answer area when tapped. */
  private void onChipClicked(TextView chip) {
    if (checked) {
      return;
    }
    ViewGroup parent = (ViewGroup) chip.getParent();
    if (parent == poolArea) {
      poolArea.removeView(chip);
      answerArea.addView(chip);
    } else {
      answerArea.removeView(chip);
      poolArea.addView(chip);
    }
    updateCheckState();
  }

  private void resetWords() {
    if (checked) {
      return;
    }
    while (answerArea.getChildCount() > 0) {
      View v = answerArea.getChildAt(0);
      answerArea.removeViewAt(0);
      poolArea.addView(v);
    }
    updateCheckState();
  }

  /** The Check button looks active only when every word has been placed. */
  private void updateCheckState() {
    actionButton.setAlpha(poolArea.getChildCount() == 0 ? 1f : 0.5f);
  }

  private void check() {
    if (poolArea.getChildCount() > 0) {
      return;
    }
    Context c = host;
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < answerArea.getChildCount(); i++) {
      if (i > 0) {
        sb.append(' ');
      }
      sb.append(((TextView) answerArea.getChildAt(i)).getText());
    }
    boolean ok = vocab.isCorrect(current, sb.toString());
    checked = true;
    engine.submit(current, ok);

    for (int i = 0; i < answerArea.getChildCount(); i++) {
      TextView t = (TextView) answerArea.getChildAt(i);
      t.setBackground(Ui.box(c, ok ? Ui.GREEN_BG : Ui.RED_BG, ok ? Ui.GREEN : Ui.RED, 2, 12));
    }
    resetButton.setVisibility(View.GONE);

    TextView fb = Ui.text(c, ok ? "Correct!" : "Not quite", 17, ok ? Ui.GREEN : Ui.RED, true);
    fb.setGravity(Gravity.CENTER);
    body.addView(fb, Ui.matchWrap(c, 14));
    if (!ok) {
      TextView ans = Ui.text(c, "Correct answer: " + joinAnswers(), 20, Ui.TEXT, true);
      ans.setGravity(Gravity.CENTER);
      body.addView(ans, Ui.matchWrap(c, 8));
    }
    addSpeakAfterAnswer(current.target);
    actionButton.setAlpha(1f);
    actionButton.setText(engine.hasNext() ? "Continue" : "Finish");
  }

  private String joinAnswers() {
    List<Entry> g = vocab.validAnswers(current);
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < g.size(); i++) {
      if (i > 0) {
        sb.append(" / ");
      }
      sb.append(g.get(i).target);
    }
    return sb.toString();
  }
}
