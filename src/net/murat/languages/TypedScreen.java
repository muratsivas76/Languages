package net.murat.languages;

import android.content.Context;
import android.text.InputType;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import java.util.List;

/** Typed answer exercise: the Turkish text is shown and the translation is typed. */
final class TypedScreen extends SessionScreen {

  private final Vocabulary vocab;
  private final boolean showEmoji;

  private Entry current;
  private boolean checked;
  private EditText input;
  private Button skip;

  TypedScreen(Languages host, QuizEngine engine, Vocabulary vocab, boolean showEmoji) {
    super(host, engine);
    this.vocab = vocab;
    this.showEmoji = showEmoji;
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

    body.addView(questionCard("Type the translation", current.source, current.emoji, showEmoji),
        Ui.matchWrap(c, 0));

    input = new EditText(c);
    input.setTextSize(22);
    input.setTextColor(Ui.TEXT);
    input.setHint("Your answer");
    input.setBackground(Ui.box(c, Ui.CARD, Ui.TEAL, 2, 12));
    int pad = Ui.dp(c, 14);
    input.setPadding(pad, pad, pad, pad);
    input.setSingleLine(true);
    input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
    input.setImeOptions(EditorInfo.IME_ACTION_DONE);
    input.setOnEditorActionListener(new TextView.OnEditorActionListener() {
      @Override
      public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
        if (!checked) {
          check();
        }
        return true;
      }
    });
    body.addView(input, Ui.matchWrap(c, 16));

    skip = Ui.button(c, "I don't know", Ui.GREY_BTN, Ui.MUTED);
    skip.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        if (!checked) {
          finishQuestion(false);
        }
      }
    });
    body.addView(skip, Ui.matchWrap(c, 10));

    input.requestFocus();
    showKeyboard();
  }

  @Override
  protected void onActionClicked() {
    if (!checked) {
      check();
    } else {
      hideKeyboard();
      goOn();
    }
  }

  private void check() {
    String text = input.getText().toString();
    if (text.trim().length() == 0) {
      return;
    }
    finishQuestion(vocab.isCorrect(current, text));
  }

  private void finishQuestion(boolean ok) {
    Context c = host;
    checked = true;
    engine.submit(current, ok);
    hideKeyboard();
    input.setEnabled(false);
    input.setTextColor(ok ? 0xFF1B5E20 : Ui.RED);
    input.setBackground(Ui.box(c, ok ? Ui.GREEN_BG : Ui.RED_BG, ok ? Ui.GREEN : Ui.RED, 2, 12));
    skip.setVisibility(View.GONE);

    TextView fb = Ui.text(c, ok ? "Correct!" : "Not quite", 17, ok ? Ui.GREEN : Ui.RED, true);
    fb.setGravity(android.view.Gravity.CENTER);
    body.addView(fb, Ui.matchWrap(c, 14));
    if (!ok) {
      TextView ans = Ui.text(c, "Correct answer: " + joinAnswers(), 20, Ui.TEXT, true);
      ans.setGravity(android.view.Gravity.CENTER);
      body.addView(ans, Ui.matchWrap(c, 8));
    }
    addSpeakAfterAnswer(current.target);
    actionButton.setText(engine.hasNext() ? "Continue" : "Finish");
  }

  /** All valid answers of the question, separated by a slash. */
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

  private void showKeyboard() {
    input.post(new Runnable() {
      @Override
      public void run() {
        InputMethodManager imm =
            (InputMethodManager) host.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
          imm.showSoftInput(input, 0);
        }
      }
    });
  }

  private void hideKeyboard() {
    InputMethodManager imm =
        (InputMethodManager) host.getSystemService(Context.INPUT_METHOD_SERVICE);
    if (imm != null && input != null) {
      imm.hideSoftInputFromWindow(input.getWindowToken(), 0);
    }
  }
}
