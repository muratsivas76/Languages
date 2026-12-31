package net.murat.languages;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** The Games menu: one button for each game, with a back arrow to the main screen. */
final class GamesScreen {

  private final LinearLayout root;
  /** The buttons of the games; it scrolls, because the list is longer than a phone screen. */
  private final LinearLayout list;

  GamesScreen(final Languages host) {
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
    TextView title = Ui.text(c, "Games", 30, Ui.TEXT, true);
    LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    tp.leftMargin = Ui.dp(c, 12);
    top.addView(title, tp);
    root.addView(top, Ui.matchWrap(c, 0));

    TextView motto = Ui.text(c, "Learn words in a foreign language by playing!", 14, Ui.MUTED,
        false);
    root.addView(motto, Ui.matchWrap(c, 6));

    ScrollView scroll = new ScrollView(c);
    list = new LinearLayout(c);
    list.setOrientation(LinearLayout.VERTICAL);
    scroll.addView(list, new ScrollView.LayoutParams(
        ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
    LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
    root.addView(scroll, sp);

    addGame(c, "Letter Snake Game", "Steer the snake over the letters of the word, in order.",
        new View.OnClickListener() {
          @Override
          public void onClick(View v) {
            host.startSnake();
          }
        });
    addGame(c, "Falling Words", "Type each falling word before it reaches the red line.",
        new View.OnClickListener() {
          @Override
          public void onClick(View v) {
            host.startFalling();
          }
        });
    addGame(c, "Picture Puzzle", "Put the pieces of the picture back together.",
        new View.OnClickListener() {
          @Override
          public void onClick(View v) {
            host.startPuzzle();
          }
        });

    addGame(c, "Memory Match", "Turn the cards and find each word with its meaning.",
        new View.OnClickListener() {
          @Override
          public void onClick(View v) {
            host.startMatch();
          }
        });
    addGame(c, "Word Balloons", "Pop the balloon with the right word before it flies away.",
        new View.OnClickListener() {
          @Override
          public void onClick(View v) {
            host.startBalloons();
          }
        });
    addGame(c, "Hangman", "Guess the letters of the word from its meaning.",
        new View.OnClickListener() {
          @Override
          public void onClick(View v) {
            host.startHangman();
          }
        });
    addGame(c, "Word Search", "Find the hidden words in the grid of letters.",
        new View.OnClickListener() {
          @Override
          public void onClick(View v) {
            host.startWordSearch();
          }
        });
    addGame(c, "True or False Sprint", "60 seconds: does this word mean this? Be fast!",
        new View.OnClickListener() {
          @Override
          public void onClick(View v) {
            host.startSprint();
          }
        });

    back.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        host.closeGames();
      }
    });
  }

  private void addGame(Context c, String name, String description, View.OnClickListener l) {
    Button b = Ui.button(c, name, Ui.PURPLE, 0xFFFFFFFF);
    b.setOnClickListener(l);
    list.addView(b, Ui.matchWrap(c, 20));
    list.addView(Ui.text(c, description, 13, Ui.MUTED, false), Ui.matchWrap(c, 4));
  }

  View getView() {
    return root;
  }
}
