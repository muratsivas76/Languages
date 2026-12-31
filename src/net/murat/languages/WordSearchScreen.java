package net.murat.languages;

import android.content.Context;
import android.graphics.Paint;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import net.murat.uikit.MOptionPane;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Word Search game: words of the target language are hidden in a grid of letters, and their
 * meanings (with emoji) are the clues. Drag a finger over the letters of a word. A found word
 * stays marked. Every finished grid is followed by a bigger one. Rules are in WordSearchEngine.
 */
final class WordSearchScreen implements GameScreen {

  private static final String GAME = "wordsearch";

  private final Languages host;
  private final ProgressStore store;
  private final boolean showEmoji;
  private final List<Entry> pool;
  private final WordSearchEngine engine;
  private final ErrorTone tone = new ErrorTone();
  private final Handler handler = new Handler(Looper.getMainLooper());
  private final List<TextView> clueViews = new ArrayList<TextView>();

  private final LinearLayout root;
  private final GameHeader header;
  private final LinearLayout clueBox;
  private final WordSearchBoard board;
  private final Button hintButton;
  private final LinearLayout doneRow;

  private boolean recorded;
  private boolean finishedRound;
  private int best;

  WordSearchScreen(Languages host, String lang, List<Entry> pool, ProgressStore store,
      boolean showEmoji) {
    this.host = host;
    this.pool = pool;
    this.store = store;
    this.showEmoji = showEmoji;
    boolean rtl = TextNormalizer.isArabicScript(lang);
    this.engine = new WordSearchEngine(rtl, new Random());
    this.best = store.isOpen() ? store.getBestGame(GAME) : 0;
    Context c = host;

    root = new LinearLayout(c);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setBackgroundColor(Ui.BG);
    Ui.applyInsets(root, Ui.dp(c, 14));

    header = new GameHeader(c, new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        requestQuit();
      }
    }, Ui.TEAL);
    root.addView(header.getView(), Ui.matchWrap(c, 0));

    clueBox = Ui.card(c);
    int pad = Ui.dp(c, 10);
    clueBox.setPadding(pad, pad, pad, pad);
    root.addView(clueBox, Ui.matchWrap(c, 8));

    board = new WordSearchBoard(c, rtl);
    LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
    bp.topMargin = Ui.dp(c, 8);
    root.addView(board, bp);

    hintButton = Ui.button(c, "Hint (-" + WordSearchEngine.HINT_COST + ")", Ui.GREY_BTN,
        Ui.TEXT);
    root.addView(hintButton, Ui.matchWrap(c, 8));

    doneRow = new LinearLayout(c);
    doneRow.setOrientation(LinearLayout.VERTICAL);
    doneRow.setGravity(Gravity.CENTER_HORIZONTAL);
    doneRow.setVisibility(View.GONE);
    TextView cong = Ui.text(c, "Congratulations!", 24, Ui.GREEN, true);
    cong.setGravity(Gravity.CENTER);
    doneRow.addView(cong);
    Button next = Ui.button(c, "Next grid", Ui.PURPLE, 0xFFFFFFFF);
    doneRow.addView(next, Ui.matchWrap(c, 8));
    root.addView(doneRow, Ui.matchWrap(c, 8));

    hintButton.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        onHint();
      }
    });
    next.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        startRound();
      }
    });
    board.setListener(new WordSearchBoard.Listener() {
      @Override
      public void onSelected(int row, int col, int dr, int dc, int length) {
        onLine(row, col, dr, dc, length);
      }
    });

    engine.reset();
    startRound();
  }

  @Override
  public View getView() {
    return root;
  }

  // ---------------------------------------------------------------- game flow

  private void startRound() {
    boolean ok = false;
    for (int attempt = 0; attempt < 5 && !ok; attempt++) {
      ok = engine.newRound(pool, engine.rounds());
    }
    finishedRound = false;
    doneRow.setVisibility(View.GONE);
    hintButton.setVisibility(View.VISIBLE);
    board.setEngine(engine);
    buildClues();
    updateHeader();
  }

  private void buildClues() {
    Context c = host;
    clueBox.removeAllViews();
    clueViews.clear();
    List<WordSearchEngine.Placed> words = engine.words();
    for (int i = 0; i < words.size(); i++) {
      TextView t = Ui.text(c, "", 15, Ui.TEXT, true);
      t.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
      clueBox.addView(t, Ui.matchWrap(c, i == 0 ? 0 : 3));
      clueViews.add(t);
    }
    refreshClues();
  }

  private void refreshClues() {
    List<WordSearchEngine.Placed> words = engine.words();
    for (int i = 0; i < words.size() && i < clueViews.size(); i++) {
      WordSearchEngine.Placed p = words.get(i);
      TextView t = clueViews.get(i);
      String emoji = "";
      if (showEmoji && p.entry.emoji != null && new Paint().hasGlyph(p.entry.emoji)) {
        emoji = p.entry.emoji + " ";
      }
      if (p.found) {
        t.setTextColor(Ui.GREEN);
        t.setText("\u2713 " + emoji + p.entry.source.trim() + "  =  " + p.entry.target.trim());
      } else {
        t.setTextColor(Ui.TEXT);
        t.setText("\u2022 " + emoji + p.entry.source.trim());
      }
    }
  }

  private void onLine(int row, int col, int dr, int dc, int length) {
    if (finishedRound) {
      return;
    }
    int index = engine.check(row, col, dr, dc, length);
    if (index < 0) {
      tone.play();
      return;
    }
    board.invalidate();
    refreshClues();
    if (host.isAutoplay()) {
      host.speak(engine.words().get(index).entry.target.trim());
    }
    if (engine.roundComplete()) {
      finishedRound = true;
      board.setLocked(true);
      hintButton.setVisibility(View.GONE);
      doneRow.setVisibility(View.VISIBLE);
    }
    updateHeader();
  }

  private void onHint() {
    if (finishedRound) {
      return;
    }
    int[] cell = engine.hint();
    if (cell != null) {
      board.showHint(cell[0], cell[1]);
      updateHeader();
    }
  }

  private void saveRound() {
    if (recorded) {
      return;
    }
    recorded = true;
    if (engine.score() > 0 && store.isOpen()) {
      store.recordGame(GAME, engine.score(), engine.foundTotal());
    }
  }

  private void updateHeader() {
    header.setScore("Score " + engine.score() + "  \u00B7  Found " + engine.foundTotal());
    header.setBest("Best " + Math.max(best, engine.score()));
    header.setRight("Grid " + (engine.rounds() + (finishedRound ? 0 : 1)));
  }

  // ---------------------------------------------------------------- GameScreen

  @Override
  public void pause() {
    // Nothing runs in the background in this game.
  }

  @Override
  public void requestQuit() {
    if (engine.score() == 0 && engine.foundTotal() == 0) {
      host.endPractice();
      return;
    }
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

  @Override
  public void release() {
    saveRound();
    handler.removeCallbacksAndMessages(null);
    board.release();
    tone.release();
  }
}
