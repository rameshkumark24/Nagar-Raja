package io.github.rameshkumark24.nagarraja.game;

import io.github.rameshkumark24.nagarraja.game.Ui.Align;
import io.github.rameshkumark24.nagarraja.rules.Action;
import io.github.rameshkumark24.nagarraja.rules.Board;
import io.github.rameshkumark24.nagarraja.rules.Event;
import io.github.rameshkumark24.nagarraja.rules.GameState;
import io.github.rameshkumark24.nagarraja.rules.Phase;
import io.github.rameshkumark24.nagarraja.rules.Player;
import io.github.rameshkumark24.nagarraja.rules.Rules;
import io.github.rameshkumark24.nagarraja.rules.Space;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Draws one game: the players on top, the ring of spaces below, and the clock, dice and buttons inside the ring. */
final class BoardView {

    /** What a tap on the board can ask for. */
    interface Taps {
        void choose(Action action);

        void pauseGame();
    }

    private static final int[][] PIPS = {{}, {4}, {0, 8}, {0, 4, 8}, {0, 2, 6, 8}, {0, 2, 4, 6, 8}, {0, 2, 3, 5, 6, 8}};

    private final Ui ui;
    private final Taps taps;
    private Language language;
    private Play play;
    private float u;

    BoardView(Ui ui, Taps taps) {
        this.ui = ui;
        this.taps = taps;
    }

    /** Shows the save's result under the buttons: null, "saved" or a warning. */
    void draw(Play shown, Language shownLanguage, float top, float bottom, boolean saved, boolean saveFailed) {
        play = shown;
        language = shownLanguage;
        u = ui.unit();
        float margin = 4 * u;
        float header = 52 * u;
        float y = top + margin;
        header(margin, y, ui.width() - 2 * margin, header);

        float boardTop = y + header + margin;
        float room = ui.height() - bottom - margin - boardTop;
        float cellW = Math.min((ui.width() - 2 * margin) / Board.COLUMNS, room / Board.ROWS * 1.7f);
        float cellH = Math.min(room / Board.ROWS, cellW * 1.3f);
        float left = (ui.width() - cellW * Board.COLUMNS) / 2;
        float ringTop = boardTop + (room - cellH * Board.ROWS) / 2;
        for (int space = 0; space < Board.SIZE; space++) {
            cell(space, left + Board.column(space) * cellW, ringTop + Board.row(space) * cellH, cellW, cellH);
        }
        for (int i = 0; i < play.state().players().size(); i++) {
            token(i, left, ringTop, cellW, cellH);
        }
        float pad = 6 * u;
        middle(left + cellW + pad, ringTop + cellH + pad, cellW * (Board.COLUMNS - 2) - 2 * pad,
                cellH * (Board.ROWS - 2) - 2 * pad, saved, saveFailed);
    }

    private void header(float x, float y, float w, float h) {
        int count = play.state().players().size();
        float gap = 4 * u;
        float each = (w - gap * (count - 1)) / count;
        for (int i = 0; i < count; i++) {
            Player player = play.state().player(i);
            float left = x + i * (each + gap);
            boolean turn = i == play.state().current() && !play.state().isOver();
            ui.round(left, y, each, h, 8 * u, turn ? Colors.GOLD : Colors.PANEL_LIGHT);
            float edge = 2.5f * u;
            ui.round(left + edge, y + edge, each - 2 * edge, h - 2 * edge, 6 * u, Colors.PANEL);
            float dot = 11 * u;
            badge(i, left + 8 * u + dot, y + h / 2, dot);
            float textX = left + 14 * u + 2 * dot;
            float textW = left + each - 6 * u - textX;
            ui.text(name(i), textX, y + 5 * u, textW, h * 0.4f, 13 * u, Colors.WHITE_SOFT, false, Align.LEFT);
            String cash = player.isBankrupt() && !play.isMoving() ? Text.BANKRUPT.in(language)
                    : Money.of(play.cash(i));
            ui.text(cash, textX, y + h * 0.46f, textW, h * 0.46f, 18 * u, Colors.WHITE, true, Align.LEFT);
        }
    }

    private void badge(int player, float cx, float cy, float radius) {
        ui.circle(cx, cy, radius, Colors.WHITE);
        ui.circle(cx, cy, radius * 0.86f, Colors.player(player));
        ui.text(Integer.toString(player + 1), cx - radius, cy - radius, 2 * radius, 2 * radius, radius * 1.15f,
                Colors.WHITE, true, Align.CENTER);
    }

    private void cell(int space, float x, float y, float w, float h) {
        Space place = Board.at(space);
        int owner = play.owner(space);
        boolean corner = place.kind() == Space.Kind.START || place.kind() == Space.Kind.JAIL
                || place.kind() == Space.Kind.REST || place.kind() == Space.Kind.POLICE;
        float gap = u;
        boolean here = !play.isMoving() && !play.state().isOver()
                && play.state().player(play.state().current()).position() == space;
        if (here) {
            ui.round(x, y, w, h, 6 * u, Colors.GOLD);
            gap = 3 * u;
        }
        int paper = owner != GameState.NOBODY ? Colors.playerLight(owner) : corner ? Colors.CORNER : Colors.CREAM;
        ui.round(x + gap, y + gap, w - 2 * gap, h - 2 * gap, 5 * u, paper);

        float inside = w - 2 * gap - 2 * u;
        float strip = Math.min(17 * u, h * 0.34f);
        String amount = null;
        int ink = Colors.INK_SOFT;
        if (owner != GameState.NOBODY) {
            // The owner's colour and number, so it can be read without telling colours apart.
            ui.round(x + gap, y + h - gap - strip, w - 2 * gap, strip, 5 * u, Colors.player(owner));
            amount = (owner + 1) + " · " + Money.of(Rules.rent(play.state(), space));
            ink = Colors.WHITE;
        } else if (place.canBeOwned()) {
            amount = Money.of(place.price());
        } else if (place.kind() == Space.Kind.FEE) {
            amount = "-" + Money.of(place.amount());
            ink = Colors.RED;
        } else if (place.kind() == Space.Kind.START) {
            amount = "+" + Money.of(Rules.START_BONUS);
            ink = Colors.GREEN;
        }
        float nameH = h - 2 * gap - 4 * u - (amount == null ? 0 : strip);
        ui.text(Text.place(place).in(language), x + gap + u, y + gap + 2 * u, inside, nameH, 12 * u, Colors.INK,
                true, Align.CENTER);
        if (amount != null) {
            ui.text(amount, x + gap + u, y + h - gap - strip, inside, strip, 11 * u, ink, owner >= 0,
                    Align.CENTER);
        }
    }

    private void token(int player, float left, float top, float cellW, float cellH) {
        if (play.state().player(player).isBankrupt() && !play.isMoving()) {
            return;
        }
        float at = play.position(player);
        int from = (int) at % Board.SIZE;
        int to = (from + 1) % Board.SIZE;
        float part = at - (int) at;
        float column = Board.column(from) + (Board.column(to) - Board.column(from)) * part;
        float row = Board.row(from) + (Board.row(to) - Board.row(from)) * part;
        // Each player has their own spot on the edge of a space, so tokens never cover each other or the name.
        float radius = 8.5f * u;
        float cx = left + column * cellW + cellW * (player % 2 == 0 ? 0 : 1) + radius * (player % 2 == 0 ? 0.9f : -0.9f);
        float hop = play.isMoving() ? (float) Math.sin(part * Math.PI) * 5 * u : 0;
        float cy = top + row * cellH + (player < 2 ? radius * 0.7f : cellH - radius * 0.7f) - hop;
        badge(player, cx, cy, radius);
    }

    private void middle(float x, float y, float w, float h, boolean saved, boolean saveFailed) {
        ui.round(x, y, w, h, 10 * u, Colors.PANEL);
        float pad = 8 * u;
        float left = x + pad;
        float inner = w - 2 * pad;
        // The parts share the height, so a short phone still shows them all.
        float rowTop = y + 6 * u;
        float topRow = Math.min(40 * u, h * 0.11f);
        clock(left, rowTop, inner, topRow);
        float turnTop = rowTop + topRow + h * 0.012f;
        float turnH = Math.min(30 * u, h * 0.085f);
        turn(left, turnTop, inner, turnH);
        float diceTop = turnTop + turnH + h * 0.02f;
        float diceH = Math.min(58 * u, h * 0.145f);
        dice(x + w / 2, diceTop, diceH);
        float linesTop = diceTop + diceH + h * 0.02f;

        float savedH = Math.min(20 * u, h * 0.05f);
        float actionsH = Math.min(150 * u, h * 0.36f);
        float actionsTop = y + h - savedH - 4 * u - actionsH;
        lines(left, linesTop, inner, actionsTop - 4 * u - linesTop);
        actions(left, actionsTop, inner, actionsH);
        if (saveFailed) {
            ui.text(Text.NOT_SAVED.in(language), left, y + h - savedH - 2 * u, inner, savedH, 12 * u, 0xFFFF8A80, true,
                    Align.CENTER);
        } else if (saved) {
            ui.text(Text.SAVED.in(language), left, y + h - savedH - 2 * u, inner, savedH, 12 * u, 0xFF8FE3B0, true,
                    Align.CENTER);
        }
    }

    private void clock(float x, float y, float w, float h) {
        float pauseW = 48 * u;
        if (play.state().isFinalRound()) {
            ui.text(Text.FINAL_ROUND.in(language), x, y, w - pauseW - 4 * u, h, 18 * u, Colors.GOLD, true,
                    Align.LEFT);
        } else {
            // Rounded up, so a new game starts at 20:00 and never shows 0:00 while time is left.
            long seconds = (play.state().leftMs() + 999) / 1000;
            ui.number(String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60), x, y, h, 26 * u,
                    Colors.WHITE);
        }
        float bx = x + w - pauseW;
        ui.round(bx, y, pauseW, h, 8 * u, Colors.PANEL_LIGHT);
        float barH = h * 0.42f;
        ui.rect(bx + pauseW / 2 - 6 * u, y + (h - barH) / 2, 4 * u, barH, Colors.WHITE);
        ui.rect(bx + pauseW / 2 + 2 * u, y + (h - barH) / 2, 4 * u, barH, Colors.WHITE);
        // The tapping place is bigger than the picture.
        ui.area("PAUSE", bx - 6 * u, y - 6 * u, pauseW + 14 * u, h + 10 * u, taps::pauseGame);
    }

    private void turn(float x, float y, float w, float h) {
        int current = play.state().current();
        String text;
        if (play.state().player(current).isBot()) {
            text = Text.BOT_TURN.in(language);
        } else if (play.withBot()) {
            text = Text.YOUR_TURN.in(language);
        } else {
            text = Text.TURN_OF.in(language, name(current));
        }
        ui.round(x, y, w, h, h / 2, Colors.player(current));
        ui.text(text, x + 10 * u, y, w - 20 * u, h, 15 * u, Colors.WHITE, true, Align.CENTER);
    }

    private void dice(float cx, float y, float size) {
        int first = play.firstDie();
        int second = play.secondDie();
        float lift = 0;
        if (play.isTumbling()) {
            // Any faces will do while they tumble: the real ones are already saved, and show when they stop.
            int face = (int) (play.tumble() * 10);
            first = 1 + (face * 5 + 2) % 6;
            second = 1 + (face * 7 + 4) % 6;
            lift = (float) Math.abs(Math.sin(play.tumble() * Math.PI * 3)) * size * 0.16f;
        } else if (first == 0) {
            first = 6;
            second = 5;
        }
        die(first, cx - size - 6 * u, y - lift, size);
        die(second, cx + 6 * u, y - lift * 0.6f, size);
    }

    private void die(int face, float x, float y, float size) {
        ui.round(x, y + 2 * u, size, size, size * 0.2f, 0xFF0B1326);
        ui.round(x, y, size, size, size * 0.2f, Colors.WHITE);
        for (int pip : PIPS[face]) {
            float px = x + size * (0.25f + pip % 3 * 0.25f);
            float py = y + size * (0.25f + pip / 3 * 0.25f);
            ui.circle(px, py, size * 0.09f, face == 1 ? Colors.RED : Colors.INK);
        }
    }

    private void lines(float x, float y, float w, float h) {
        List<Event> events = play.lines();
        float each = h / 3;
        for (int i = 0; i < events.size(); i++) {
            boolean newest = i == events.size() - 1;
            ui.text(line(events.get(i)), x, y + i * each, w, each - u, 13 * u,
                    newest ? Colors.WHITE : Colors.WHITE_SOFT, newest, Align.CENTER);
        }
    }

    private void actions(float x, float y, float w, float h) {
        Set<Action> choices = play.choices();
        if (choices.isEmpty()) {
            return;
        }
        GameState state = play.state();
        float gap = 8 * u;
        float buttonH = Math.min(62 * u, h * 0.45f);
        float buttonY = y + h - buttonH - 4 * u;
        float half = (w - gap) / 2;
        if (choices.contains(Action.BUY)) {
            Space place = Board.at(state.player(state.current()).position());
            float card = buttonY - y - 6 * u;
            ui.round(x, y, w, card, 8 * u, Colors.CREAM);
            ui.text(Text.place(place).in(language), x + 6 * u, y + 2 * u, w - 12 * u, card * 0.5f, 20 * u, Colors.INK,
                    true, Align.CENTER);
            ui.text(Text.PRICE.in(language, Money.of(place.price())), x + 6 * u, y + card * 0.52f, w / 2 - 8 * u,
                    card * 0.42f, 13 * u, Colors.INK, false, Align.CENTER);
            ui.text(Text.RENT.in(language, Money.of(place.amount())), x + w / 2 + 2 * u, y + card * 0.52f,
                    w / 2 - 8 * u, card * 0.42f, 13 * u, Colors.INK, false, Align.CENTER);
            // The same size on purpose: skipping is as good a choice as buying.
            ui.button("BUY", Text.BUY.in(language), Money.of(place.price()), x, buttonY, half, buttonH, Colors.GREEN,
                    Colors.WHITE, () -> taps.choose(Action.BUY));
            ui.button("SKIP", Text.SKIP.in(language), Text.FREE.in(language), x + half + gap, buttonY, half, buttonH,
                    Colors.PANEL_LIGHT, Colors.WHITE, () -> taps.choose(Action.SKIP));
        } else if (choices.contains(Action.PAY_FINE)) {
            ui.button("ROLL", Text.ROLL_FOR_DOUBLE.in(language), null, x, buttonY - buttonH - gap, w, buttonH,
                    Colors.GOLD, Colors.INK, () -> taps.choose(Action.ROLL));
            ui.button("PAY_FINE", Text.PAY_FINE.in(language, Money.of(Rules.JAIL_FINE)), null, x, buttonY, w, buttonH,
                    Colors.PANEL_LIGHT, Colors.WHITE, () -> taps.choose(Action.PAY_FINE));
        } else if (choices.contains(Action.ROLL)) {
            boolean jailed = state.player(state.current()).inJail();
            ui.button("ROLL", (jailed ? Text.ROLL_FOR_DOUBLE : Text.ROLL).in(language), null, x, buttonY, w, buttonH,
                    Colors.GOLD, Colors.INK, () -> taps.choose(Action.ROLL));
        } else if (state.phase() == Phase.END) {
            int next = Rules.nextPlayer(state);
            String label = next == GameState.NOBODY ? Text.SEE_RESULT.in(language)
                    : Text.PASS.in(language, name(next));
            ui.button("END_TURN", label, null, x, buttonY, w, buttonH, Colors.GOLD, Colors.INK,
                    () -> taps.choose(Action.END_TURN));
        }
    }

    private String name(int player) {
        return name(play.state().player(player).name(), language);
    }

    /** Names are picked, never typed, so the save holds a key and each language shows its own word. */
    static String name(String key, Language language) {
        switch (key) {
            case "you":
                return Text.YOU.in(language);
            case "bot":
                return Text.BOT.in(language);
            case "player1":
                return Text.PLAYER.in(language, 1);
            case "player2":
                return Text.PLAYER.in(language, 2);
            default:
                return key;
        }
    }

    private String line(Event event) {
        String who = name(event.player());
        String place = Text.place(Board.at(event.space())).in(language);
        String amount = Money.of(event.amount());
        switch (event.type()) {
            case BOUGHT:
                return Text.EVENT_BOUGHT.in(language, who, place, amount);
            case SKIPPED:
                return Text.EVENT_SKIPPED.in(language, who, place);
            case CANNOT_AFFORD:
                return Text.EVENT_CANNOT_AFFORD.in(language, who, place);
            case PAID_RENT:
                return Text.EVENT_RENT.in(language, who, amount, name(event.other()));
            case PAID_FEE:
                return Text.EVENT_FEE.in(language, who, amount, place);
            case PASSED_START:
                return Text.EVENT_START.in(language, who, amount);
            case SENT_TO_JAIL:
                return Text.EVENT_JAIL.in(language, who);
            case STAYED_IN_JAIL:
                return Text.EVENT_STAY.in(language, who, event.amount());
            case LEFT_JAIL:
                return Text.EVENT_FREE.in(language, who);
            case PAID_FINE:
                return Text.EVENT_FINE.in(language, who, amount);
            case ROLL_AGAIN:
                return Text.EVENT_DOUBLE.in(language, who);
            case BANKRUPT:
                return Text.EVENT_BANKRUPT.in(language, who);
            case TIME_UP:
                return Text.TIME_UP.in(language);
            default:
                break;
        }
        switch (Board.at(event.space()).kind()) {
            case REST:
                return Text.EVENT_REST.in(language, who);
            case JAIL:
                return Text.EVENT_VISIT.in(language, who);
            default:
                return Text.EVENT_KISMAT.in(language);
        }
    }
}
