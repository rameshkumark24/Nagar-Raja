package io.github.rameshkumark24.nagarraja.game;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.utils.Timer;
import io.github.rameshkumark24.nagarraja.game.Ui.Align;
import io.github.rameshkumark24.nagarraja.rules.Action;
import io.github.rameshkumark24.nagarraja.rules.Board;
import io.github.rameshkumark24.nagarraja.rules.GameState;
import io.github.rameshkumark24.nagarraja.rules.Player;
import io.github.rameshkumark24.nagarraja.rules.Rules;
import io.github.rameshkumark24.nagarraja.save.SaveFolder;
import io.github.rameshkumark24.nagarraja.save.SaveLoader;
import io.github.rameshkumark24.nagarraja.save.SaveWriter;
import java.io.IOException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/** The app: Home, the board and the result, the dialogs over them, and saving when Android closes us. */
public final class NagarRajaGame extends ApplicationAdapter implements BoardView.Taps {

    private enum Screen {
        HOME, BOARD, RESULT
    }

    /** One dialog at a time, over the screen. */
    private enum Dialog {
        NONE, PAUSED, NEW_GAME, MESSAGE
    }

    private static final String LOG = "NagarRaja";
    /** While the bot thinks, a few pictures a second are enough, and spare the battery. */
    private static final float WAITING_FRAME = 0.2f;
    /** Somebody put the phone down: stop the clock and let the screen go dark. */
    private static final float NOBODY_THERE = 180;
    private static final float SAVED_SHOWS = 1.5f;
    /** Longer than this between two pictures means the app was asleep, and sleeping isn't playing. */
    private static final float LONGEST_FRAME = 2;
    /** The tip about closing comes after the first player's second turn. */
    private static final int TIP_ROUND = 3;

    private final Platform platform;
    private final AtomicInteger savedCount = new AtomicInteger();
    private volatile boolean saveFailed;

    private Ui ui;
    private BoardView board;
    private SaveFolder folder;
    private SaveWriter writer;
    private Preferences settings;
    private Language language;

    private Screen screen = Screen.HOME;
    private Dialog dialog = Dialog.NONE;
    private Text message;
    private boolean newGameWithBot;
    /** The game on screen, or the one that Continue opens. */
    private Play play;
    /** A save this version can't open is still the player's game: it is only deleted if they say so. */
    private boolean unreadableSave;

    private long lastFrame;
    private int savedSeen;
    private float savedShownFor = SAVED_SHOWS;
    private float untouched;
    private boolean caughtBack;
    private boolean awake;
    private String lastDescription = "";

    /** Made in create(), because a libGDX timer can't exist before libGDX has started. */
    private Timer.Task nextFrame;

    public NagarRajaGame(Platform platform) {
        this.platform = platform;
    }

    @Override
    public void create() {
        ui = new Ui(platform.painter());
        board = new BoardView(ui, this);
        settings = Gdx.app.getPreferences("settings");
        language = Language.of(settings.getString("language", platform.phoneLanguage()));
        folder = new SaveFolder(platform.filesDir());
        load();
        writer = new SaveWriter(folder, new SaveWriter.Listener() {
            @Override
            public void saved() {
                saveFailed = false;
                savedCount.incrementAndGet();
                Gdx.graphics.requestRendering();
            }

            @Override
            public void saveFailed(IOException problem) {
                saveFailed = true;
                Gdx.app.error(LOG, "Couldn't save", problem);
                Gdx.graphics.requestRendering();
            }
        });
        Gdx.input.setInputProcessor(new InputAdapter() {
            @Override
            public boolean touchDown(int x, int y, int pointer, int button) {
                if (pointer == 0) {
                    tick();
                    untouched = 0;
                    ui.touchDown(x, y);
                    if (platform.isTestBuild()) {
                        Gdx.app.log(LOG, "TOUCH " + x + "," + y + " " + ui.pressed());
                    }
                }
                return true;
            }

            @Override
            public boolean touchUp(int x, int y, int pointer, int button) {
                if (pointer == 0) {
                    // Time first, so a move made now starts now.
                    tick();
                    ui.touchUp(x, y);
                }
                return true;
            }

            @Override
            public boolean touchCancelled(int x, int y, int pointer, int button) {
                ui.cancelTouch();
                return true;
            }
        });
        nextFrame = new Timer.Task() {
            @Override
            public void run() {
                Gdx.graphics.requestRendering();
            }
        };
        Gdx.graphics.setContinuousRendering(false);
        lastFrame = System.nanoTime();
    }

    private void load() {
        SaveLoader.Result result = SaveLoader.load(folder);
        if (!result.problem.isEmpty()) {
            Gdx.app.error(LOG, "Save " + result.kind + ": " + result.problem);
        }
        if (result.state != null) {
            play = new Play(result.state, this::save);
            play.showResultNow();
        }
        switch (result.kind) {
            case RESTORED:
                say(Text.MESSAGE_RESTORED);
                break;
            case DAMAGED:
                say(Text.MESSAGE_DAMAGED);
                break;
            case NEWER:
                unreadableSave = true;
                say(Text.MESSAGE_NEWER);
                break;
            default:
                break;
        }
    }

    private void save(GameState state, boolean newTurn) {
        writer.save(state, newTurn);
        if (platform.isTestBuild()) {
            Gdx.app.log(LOG, "MOVE " + describe(state));
        }
    }

    private void say(Text text) {
        message = text;
        dialog = Dialog.MESSAGE;
    }

    /** Counts the time since the last call. Playing time passes only on the board with no dialog open. */
    private void tick() {
        long now = System.nanoTime();
        float seconds = Math.min(LONGEST_FRAME, (now - lastFrame) / 1e9f);
        lastFrame = now;
        savedShownFor += seconds;
        if (savedSeen != savedCount.get()) {
            savedSeen = savedCount.get();
            savedShownFor = 0;
        }
        if (screen != Screen.BOARD || dialog != Dialog.NONE) {
            return;
        }
        untouched += seconds;
        play.update(seconds);
        if (play.isFinished()) {
            screen = Screen.RESULT;
        } else if (untouched > NOBODY_THERE) {
            pauseGame();
        } else if (play.state().round() >= TIP_ROUND && !play.choices().isEmpty()
                && !settings.getBoolean("closingTip", false)) {
            settings.putBoolean("closingTip", true).flush();
            say(Text.TIP);
        }
    }

    @Override
    public void render() {
        tick();
        tellAndroid();
        Gdx.gl.glClearColor(0x14 / 255f, 0x21 / 255f, 0x3D / 255f, 1);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        float top = platform.insetTop();
        float bottom = platform.insetBottom();
        int width = Gdx.graphics.getWidth();
        int height = Gdx.graphics.getHeight();
        ui.begin(width, height, (int) (height - top - bottom));
        switch (screen) {
            case HOME:
                home(top, bottom);
                break;
            case BOARD:
                board.draw(play, language, top, bottom, savedShownFor < SAVED_SHOWS, saveFailed);
                break;
            default:
                result(top, bottom);
                break;
        }
        dialog();
        ui.end();
        if (platform.isTestBuild()) {
            log();
        }
        askForNextFrame();
    }

    /** Draws again only when something can have changed. Touches and finished saves ask for a picture themselves. */
    private void askForNextFrame() {
        if (screen != Screen.BOARD || dialog != Dialog.NONE) {
            return;
        }
        if (play.isMoving()) {
            Gdx.graphics.requestRendering();
            return;
        }
        float wait = WAITING_FRAME;
        if (!play.choices().isEmpty() && savedShownFor >= SAVED_SHOWS) {
            // Only the clock moves now, so wait for its next second.
            wait = (play.state().leftMs() - 1) % 1000 / 1000f + 0.01f;
            if (play.state().isFinalRound()) {
                wait = 1;
            }
        }
        nextFrame.cancel();
        Timer.schedule(nextFrame, wait);
    }

    private void tellAndroid() {
        boolean catchIt = screen != Screen.HOME || dialog != Dialog.NONE;
        if (catchIt != caughtBack) {
            caughtBack = catchIt;
            platform.catchBack(catchIt);
        }
        boolean playing = screen == Screen.BOARD && dialog != Dialog.PAUSED;
        if (playing != awake) {
            awake = playing;
            platform.keepAwake(playing);
        }
    }

    private void home(float top, float bottom) {
        float u = ui.unit();
        float w = Math.min(ui.width() - 40 * u, 340 * u);
        float x = (ui.width() - w) / 2;
        float usable = ui.height() - top - bottom;
        float y = top + usable * 0.05f;
        ui.text(Text.TITLE.in(language), x, y, w, 64 * u, 44 * u, Colors.GOLD, true, Align.CENTER);
        y += 64 * u;
        ui.text(Text.PROMISE.in(language), x, y, w, 52 * u, 16 * u, Colors.WHITE, false, Align.CENTER);
        y += 52 * u + usable * 0.03f;

        float big = 84 * u;
        float gap = 14 * u;
        boolean canContinue = play != null;
        if (canContinue) {
            ui.button("CONTINUE", Text.CONTINUE.in(language), whereWeWere(), x, y, w, 100 * u, Colors.GOLD, Colors.INK,
                    () -> open(play));
            y += 100 * u + gap;
        }
        ui.button("PLAY", Text.PLAY.in(language), Text.PLAY_SUB.in(language), x, y, w, big,
                canContinue ? Colors.PANEL_LIGHT : Colors.GOLD, canContinue ? Colors.WHITE : Colors.INK,
                () -> askForNewGame(true));
        y += big + gap;
        ui.button("TWO", Text.TWO_PLAYERS.in(language), Text.TWO_PLAYERS_SUB.in(language), x, y, w, big,
                Colors.PANEL_LIGHT, Colors.WHITE, () -> askForNewGame(false));

        float versionH = 18 * u;
        float chipH = 48 * u;
        float chipY = ui.height() - bottom - versionH - chipH - 12 * u;
        Language[] all = Language.values();
        float chipW = (w - 2 * 8 * u) / 3;
        for (int i = 0; i < all.length; i++) {
            Language each = all[i];
            boolean on = each == language;
            ui.button("LANGUAGE_" + each.code, each.ownName, null, x + i * (chipW + 8 * u), chipY, chipW, chipH,
                    on ? Colors.WHITE : Colors.PANEL_LIGHT, on ? Colors.INK : Colors.WHITE, () -> speak(each));
        }
        ui.text(platform.version(), x, ui.height() - bottom - versionH - 2 * u, w, versionH, 11 * u, Colors.WHITE_SOFT,
                false, Align.CENTER);
    }

    private String whereWeWere() {
        GameState state = play.state();
        if (state.isOver()) {
            return Text.CONTINUE_RESULT.in(language);
        }
        Player player = state.player(state.current());
        String turn = player.isBot() ? Text.BOT_TURN.in(language)
                : play.withBot() ? Text.YOUR_TURN.in(language) : BoardView.name(player.name(), language);
        long minutes = (state.leftMs() + 59_999) / 60_000;
        return Text.CONTINUE_SUB.in(language, state.round(), minutes, turn);
    }

    private void speak(Language chosen) {
        language = chosen;
        settings.putString("language", chosen.code).flush();
    }

    private void open(Play game) {
        play = game;
        untouched = 0;
        screen = Screen.BOARD;
        dialog = Dialog.NONE;
    }

    private void askForNewGame(boolean withBot) {
        newGameWithBot = withBot;
        if (unreadableSave || play != null && !play.state().isOver()) {
            dialog = Dialog.NEW_GAME;
        } else {
            newGame();
        }
    }

    private void newGame() {
        List<Rules.Seat> seats = newGameWithBot
                ? Arrays.asList(new Rules.Seat("you", false), new Rules.Seat("bot", true))
                : Arrays.asList(new Rules.Seat("player1", false), new Rules.Seat("player2", false));
        // Android's own secure random numbers, so nobody can guess a game's dice from the time it started.
        GameState state = Rules.newGame(seats, new SecureRandom().nextLong());
        unreadableSave = false;
        writer.delete();
        save(state, false);
        open(new Play(state, this::save));
    }

    private void result(float top, float bottom) {
        GameState state = play.state();
        float u = ui.unit();
        float w = Math.min(ui.width() - 40 * u, 340 * u);
        float x = (ui.width() - w) / 2;
        float usable = ui.height() - top - bottom;
        float y = top + usable * 0.08f;
        List<Integer> best = state.richest();
        String title = best.size() > 1 ? Text.TIE.in(language)
                : Text.WINNER.in(language, BoardView.name(state.player(best.get(0)).name(), language));
        ui.text(title, x, y, w, 90 * u, 38 * u, Colors.GOLD, true, Align.CENTER);
        y += 90 * u + 16 * u;
        for (int i = 0; i < state.players().size(); i++) {
            Player player = state.player(i);
            float h = 64 * u;
            ui.round(x, y, w, h, 10 * u, best.contains(i) ? Colors.GOLD : Colors.PANEL_LIGHT);
            ui.round(x + 2 * u, y + 2 * u, w - 4 * u, h - 4 * u, 8 * u, Colors.PANEL);
            ui.circle(x + 30 * u, y + h / 2, 15 * u, Colors.player(i));
            ui.text(Integer.toString(i + 1), x + 15 * u, y, 30 * u, h, 17 * u, Colors.WHITE, true, Align.CENTER);
            ui.text(BoardView.name(player.name(), language), x + 56 * u, y, w / 2 - 60 * u, h, 18 * u, Colors.WHITE,
                    false, Align.LEFT);
            String worth = player.isBankrupt() ? Text.BANKRUPT.in(language) : Money.of(state.netWorth(i));
            ui.text(worth, x + w / 2, y, w / 2 - 14 * u, h, 22 * u, Colors.WHITE, true, Align.RIGHT);
            y += h + 10 * u;
        }
        y += 20 * u;
        ui.button("AGAIN", Text.PLAY_AGAIN.in(language), null, x, y, w, 68 * u, Colors.GOLD, Colors.INK, () -> {
            newGameWithBot = play.withBot();
            newGame();
        });
        y += 68 * u + 14 * u;
        ui.button("HOME", Text.HOME.in(language), null, x, y, w, 60 * u, Colors.PANEL_LIGHT, Colors.WHITE,
                this::leaveResult);
    }

    private void leaveResult() {
        // The result has been seen, so there is nothing left to continue.
        play = null;
        writer.delete();
        screen = Screen.HOME;
        dialog = Dialog.NONE;
    }

    private void dialog() {
        if (dialog == Dialog.NONE) {
            return;
        }
        ui.cover();
        float u = ui.unit();
        float w = Math.min(ui.width() - 40 * u, 320 * u);
        float x = (ui.width() - w) / 2;
        boolean single = dialog == Dialog.MESSAGE;
        float h = (single ? 220 : 270) * u;
        float y = (ui.height() - h) / 2;
        ui.round(x, y, w, h, 14 * u, Colors.PANEL_LIGHT);
        float pad = 16 * u;
        float inner = w - 2 * pad;
        float buttonH = 56 * u;
        float last = y + h - pad - buttonH;
        float first = last - buttonH - 10 * u;
        switch (dialog) {
            case PAUSED:
                heading(Text.PAUSED, Text.PAUSED_SUB, x + pad, y + pad, inner);
                ui.button("RESUME", Text.RESUME.in(language), null, x + pad, first, inner, buttonH, Colors.GOLD,
                        Colors.INK, () -> open(play));
                ui.button("HOME", Text.HOME.in(language), null, x + pad, last, inner, buttonH, Colors.PANEL,
                        Colors.WHITE, () -> {
                            screen = Screen.HOME;
                            dialog = Dialog.NONE;
                        });
                break;
            case NEW_GAME:
                heading(Text.NEW_GAME_QUESTION, Text.NEW_GAME_WARNING, x + pad, y + pad, inner);
                ui.button("GO_BACK", Text.GO_BACK.in(language), null, x + pad, first, inner, buttonH, Colors.GOLD,
                        Colors.INK, () -> dialog = Dialog.NONE);
                ui.button("START_NEW", Text.START_NEW.in(language), null, x + pad, last, inner, buttonH, Colors.RED,
                        Colors.WHITE, this::newGame);
                break;
            default:
                ui.text(message.in(language), x + pad, y + pad, inner, last - y - 2 * pad, 18 * u, Colors.WHITE, false,
                        Align.CENTER);
                ui.button("OK", Text.OK.in(language), null, x + pad, last, inner, buttonH, Colors.GOLD, Colors.INK,
                        () -> dialog = Dialog.NONE);
                break;
        }
    }

    private void heading(Text title, Text small, float x, float y, float w) {
        float u = ui.unit();
        ui.text(title.in(language), x, y, w, 40 * u, 24 * u, Colors.WHITE, true, Align.CENTER);
        ui.text(small.in(language), x, y + 44 * u, w, 44 * u, 15 * u, Colors.WHITE_SOFT, false, Align.CENTER);
    }

    @Override
    public void choose(Action action) {
        play.choose(action);
    }

    @Override
    public void pauseGame() {
        dialog = Dialog.PAUSED;
    }

    /** Android's back gesture. Runs on the drawing thread. It never throws a game away. */
    public void back() {
        tick();
        ui.cancelTouch();
        if (dialog != Dialog.NONE) {
            dialog = Dialog.NONE;
        } else if (screen == Screen.BOARD) {
            pauseGame();
        } else if (screen == Screen.RESULT) {
            leaveResult();
        }
        Gdx.graphics.requestRendering();
    }

    /** The app goes out of sight. Android may end it at any moment after this. */
    @Override
    public void pause() {
        tick();
        ui.cancelTouch();
        if (screen == Screen.BOARD && !play.state().isOver()) {
            save(play.state(), false);
            if (dialog == Dialog.NONE) {
                pauseGame();
            }
        }
        writer.awaitIdle(1500);
    }

    @Override
    public void resume() {
        lastFrame = System.nanoTime();
        Gdx.graphics.requestRendering();
    }

    @Override
    public void dispose() {
        writer.close();
        ui.dispose();
    }

    /** Everything that must survive closing the app, in one line. The clock is separate, because it keeps moving. */
    private static String describe(GameState state) {
        StringBuilder text = new StringBuilder(state.phase() + " round=" + state.round() + " turn=" + state.current()
                + " rolls=" + state.rolls().size());
        for (Player player : state.players()) {
            text.append(' ').append(player.position()).append('/').append(player.cash()).append('/')
                    .append(player.jailTries());
        }
        text.append(' ');
        for (int space = 0; space < Board.SIZE; space++) {
            int owner = state.owner(space);
            text.append(owner == GameState.NOBODY ? "-" : Integer.toString(owner));
        }
        return text.toString();
    }

    private void log() {
        String description = screen + " " + dialog + " " + language.code + " |" + ui.describeButtons()
                + (play == null ? " | none" : " | " + describe(play.state()) + " | " + play.isMoving());
        if (!description.equals(lastDescription)) {
            lastDescription = description;
            Gdx.app.log(LOG, "SCREEN " + description
                    + (play == null ? "" : " | left=" + play.state().leftMs()));
        }
    }
}
