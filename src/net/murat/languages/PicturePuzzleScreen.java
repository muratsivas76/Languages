package net.murat.languages;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import net.murat.uikit.MOptionPane;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Picture Puzzle game: a picture with a word of the target language (and its emoji) is made in
 * memory, cut into pieces and shuffled. The player swaps the pieces until the picture is whole
 * and presses Control: a complete picture scores, otherwise the error buzz plays. The grid
 * grows from 3x3 to 5x5 as pictures are solved. Rules are in PuzzleEngine.
 */
final class PicturePuzzleScreen {

  private static final int PLAYING = 0;
  private static final int SOLVED = 1;

  private final Languages host;
  private final ProgressStore store;
  private final boolean showEmoji;
  private final boolean rtl;
  private final List<Entry> pool;
  private final PuzzleEngine engine;
  private final ErrorTone tone = new ErrorTone();
  private final Handler handler = new Handler(Looper.getMainLooper());
  private final Random rnd = new Random();
  private final List<Entry> bag = new ArrayList<Entry>();

  private final LinearLayout root;
  private final TextView scoreText;
  private final TextView bestText;
  private final TextView emojiView;
  private final TextView emojiWarning;
  private final TextView meaningText;
  private final PuzzleBoard board;
  private final TextView statusText;
  private final LinearLayout controlRow;
  private final LinearLayout doneRow;
  private final TextView doneDetail;

  private final Runnable clearStatus = new Runnable() {
    @Override
    public void run() {
      statusText.setText("");
    }
  };

  private int state = PLAYING;
  private boolean recorded;
  private int best;
  private Entry current;

  PicturePuzzleScreen(Languages host, String lang, List<Entry> pool, ProgressStore store,
      boolean showEmoji) {
    this.host = host;
    this.pool = pool;
    this.store = store;
    this.showEmoji = showEmoji;
    this.rtl = TextNormalizer.isArabicScript(lang);
    this.engine = new PuzzleEngine(rnd);
    this.best = store.isOpen() ? store.getBestPuzzle() : 0;
    Context c = host;

    root = new LinearLayout(c);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setBackgroundColor(Ui.BG);
    Ui.applyInsets(root, Ui.dp(c, 14));

    // Top row: back arrow, score and best score.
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
    scoreText = Ui.text(c, "", 16, Ui.TEXT, true);
    bestText = Ui.text(c, "", 12, Ui.MUTED, false);
    col.addView(scoreText);
    col.addView(bestText);
    LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(
        0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
    cl.leftMargin = Ui.dp(c, 12);
    top.addView(col, cl);
    root.addView(top, Ui.matchWrap(c, 0));

    // Meaning card: emoji and the Turkish meaning.
    LinearLayout meaningCard = Ui.card(c);
    meaningCard.setGravity(Gravity.CENTER_HORIZONTAL);
    int pad = Ui.dp(c, 8);
    meaningCard.setPadding(pad, pad, pad, pad);
    LinearLayout meaningRow = new LinearLayout(c);
    meaningRow.setOrientation(LinearLayout.HORIZONTAL);
    meaningRow.setGravity(Gravity.CENTER);
    emojiView = new TextView(c);
    emojiView.setTextSize(34);
    emojiView.setVisibility(View.GONE);
    meaningRow.addView(emojiView, new LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    meaningText = Ui.text(c, "", 20, Ui.TEXT, true);
    meaningText.setGravity(Gravity.CENTER);
    LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    mp.leftMargin = Ui.dp(c, 10);
    meaningRow.addView(meaningText, mp);
    meaningCard.addView(meaningRow, Ui.matchWrap(c, 0));
    emojiWarning = Ui.text(c, "This emoji is not supported on your phone.", 12, Ui.RED, false);
    emojiWarning.setGravity(Gravity.CENTER);
    emojiWarning.setVisibility(View.GONE);
    meaningCard.addView(emojiWarning, Ui.matchWrap(c, 2));
    root.addView(meaningCard, Ui.matchWrap(c, 10));

    // The board takes all the space that is left; it draws a square inside it.
    board = new PuzzleBoard(c);
    LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
    bp.topMargin = Ui.dp(c, 10);
    root.addView(board, bp);

    statusText = Ui.text(c, "", 14, Ui.RED, true);
    statusText.setGravity(Gravity.CENTER);
    root.addView(statusText, Ui.matchWrap(c, 6));

    // Buttons while playing: show the picture (hold) and Control.
    controlRow = new LinearLayout(c);
    controlRow.setOrientation(LinearLayout.HORIZONTAL);
    final Button peek = Ui.button(c, "Show picture", Ui.GREY_BTN, Ui.TEXT);
    LinearLayout.LayoutParams pk = new LinearLayout.LayoutParams(
        0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
    pk.rightMargin = Ui.dp(c, 8);
    controlRow.addView(peek, pk);
    Button control = Ui.button(c, "Control", Ui.PURPLE, 0xFFFFFFFF);
    controlRow.addView(control, new LinearLayout.LayoutParams(
        0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.4f));
    root.addView(controlRow, Ui.matchWrap(c, 4));

    // After a solved picture: congratulations and the next picture.
    doneRow = new LinearLayout(c);
    doneRow.setOrientation(LinearLayout.VERTICAL);
    doneRow.setGravity(Gravity.CENTER_HORIZONTAL);
    doneRow.setVisibility(View.GONE);
    TextView cong = Ui.text(c, "Congratulations!", 24, Ui.GREEN, true);
    cong.setGravity(Gravity.CENTER);
    doneRow.addView(cong);
    doneDetail = Ui.text(c, "", 16, Ui.TEXT, true);
    doneDetail.setGravity(Gravity.CENTER);
    if (rtl) {
      doneDetail.setTextDirection(View.TEXT_DIRECTION_RTL);
    }
    doneRow.addView(doneDetail, Ui.matchWrap(c, 4));
    Button next = Ui.button(c, "Next picture", Ui.PURPLE, 0xFFFFFFFF);
    doneRow.addView(next, Ui.matchWrap(c, 8));
    root.addView(doneRow, Ui.matchWrap(c, 4));

    back.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        requestQuit();
      }
    });
    control.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        onControl();
      }
    });
    next.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        nextPicture();
      }
    });
    // The finished picture is visible while the finger is on the button.
    peek.setOnTouchListener(new View.OnTouchListener() {
      @Override
      public boolean onTouch(View v, MotionEvent e) {
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
          v.setPressed(true);
          if (state == PLAYING) {
            engine.peek();
            board.setPeek(true);
            updateHeader();
          }
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
          v.setPressed(false);
          board.setPeek(false);
        }
        return true;
      }
    });

    updateHeader();
    nextPicture();
  }

  View getView() {
    return root;
  }

  // ---------------------------------------------------------------- game flow

  private void nextPicture() {
    Entry e = pickWord();
    if (e == null) {
      return;
    }
    current = e;
    state = PLAYING;
    handler.removeCallbacks(clearStatus);
    statusText.setText("");
    engine.start(PuzzleEngine.sizeFor(engine.solved()));
    String emoji = showEmoji ? e.emoji : null;
    Bitmap picture = PuzzleImage.make(e.target.trim(), emoji, rnd);
    board.setPuzzle(picture, engine);
    meaningText.setText(e.source);
    if (emoji != null) {
      emojiView.setText(emoji);
      emojiView.setVisibility(View.VISIBLE);
      boolean ok = new android.graphics.Paint().hasGlyph(emoji);
      emojiWarning.setVisibility(ok ? View.GONE : View.VISIBLE);
    } else {
      emojiView.setVisibility(View.GONE);
      emojiWarning.setVisibility(View.GONE);
    }
    doneRow.setVisibility(View.GONE);
    controlRow.setVisibility(View.VISIBLE);
    updateHeader();
  }

  private Entry pickWord() {
    if (pool.isEmpty()) {
      return null;
    }
    if (bag.isEmpty()) {
      bag.addAll(pool);
      Collections.shuffle(bag, rnd);
      // The same word never comes twice in a row, also across two bags.
      if (bag.size() > 1 && bag.get(bag.size() - 1) == current) {
        Collections.swap(bag, bag.size() - 1, 0);
      }
    }
    return bag.remove(bag.size() - 1);
  }

  /** The Control button: a complete picture scores, anything else buzzes. */
  private void onControl() {
    if (state != PLAYING) {
      return;
    }
    int before = engine.score();
    if (engine.control()) {
      state = SOLVED;
      board.setLocked(true);
      controlRow.setVisibility(View.GONE);
      doneRow.setVisibility(View.VISIBLE);
      statusText.setText("");
      doneDetail.setText(current.source + "  =  " + current.target.trim() + "   +"
          + (engine.score() - before));
      if (host.isAutoplay()) {
        host.speak(current.target.trim());
      }
    } else {
      tone.play();
      board.flashWrong();
      statusText.setText("Not complete yet");
      handler.removeCallbacks(clearStatus);
      handler.postDelayed(clearStatus, 1500);
    }
    updateHeader();
  }

  private void saveRound() {
    if (recorded) {
      return;
    }
    recorded = true;
    if ((engine.score() > 0 || engine.solved() > 0) && store.isOpen()) {
      store.recordPuzzle(engine.score(), engine.solved());
    }
  }

  private void updateHeader() {
    scoreText.setText("Score " + engine.score() + "  \u00B7  Solved " + engine.solved());
    bestText.setText("Best " + Math.max(best, engine.score()));
  }

  // ---------------------------------------------------------------- called by the host

  /** The app leaves the screen: nothing runs in the background here, only a peek is closed. */
  void pause() {
    board.setPeek(false);
  }

  /** Back arrow and system back action. */
  void requestQuit() {
    if (state == SOLVED || engine.solved() == 0) {
      host.endPractice();
      return;
    }
    pause();
    MOptionPane pane = new MOptionPane(host);
    pane.showConfirmDialog("Quit the game? Your score is saved.",
        new MOptionPane.OnConfirmListener() {
          @Override
          public void onResult(int option) {
            if (option == MOptionPane.YES_OPTION) {
              host.endPractice();
            }
          }
        });
  }

  /** Saves the score, stops every timer and the sound; the screen is not used afterwards. */
  void release() {
    saveRound();
    handler.removeCallbacksAndMessages(null);
    board.release();
    tone.release();
  }
}
