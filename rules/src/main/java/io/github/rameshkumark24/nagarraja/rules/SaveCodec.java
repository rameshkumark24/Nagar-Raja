package io.github.rameshkumark24.nagarraja.rules;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.zip.CRC32;

/**
 * Turns a game into the save file's bytes and back. The file is plain text, one "key=value" on each line, and ends
 * with a checksum, so a half-written or damaged file is always noticed.
 */
public final class SaveCodec {

    /** Raise this when the format changes, and keep reading every older one. */
    public static final int FORMAT = 1;

    private static final String HEADER = "nagarraja ";
    private static final String CHECKSUM = "checksum=";

    private SaveCodec() {
    }

    /** The file can't be used. */
    public static class DamagedException extends Exception {
        private static final long serialVersionUID = 1L;

        DamagedException(String message) {
            super(message);
        }
    }

    /** The file is fine, but a newer version of the app wrote it. */
    public static final class NewerException extends DamagedException {
        private static final long serialVersionUID = 1L;

        NewerException(int format) {
            super("written by a newer version, in format " + format);
        }
    }

    public static byte[] encode(GameState state) {
        StringBuilder text = new StringBuilder(HEADER).append(FORMAT).append('\n');
        line(text, "dice", state.dice);
        line(text, "current", state.current);
        line(text, "phase", state.phase);
        line(text, "doubles", state.doublesInARow);
        line(text, "round", state.round);
        line(text, "played", state.playedMs);
        line(text, "limit", state.limitMs);
        line(text, "players", state.players.size());
        for (int i = 0; i < state.players.size(); i++) {
            Player player = state.players.get(i);
            line(text, "name" + i, escape(player.name));
            line(text, "numbers" + i, (player.bot ? 1 : 0) + "," + player.position + "," + player.cash + ","
                    + player.jailTries + "," + (player.bankrupt ? 1 : 0));
        }
        StringBuilder owners = new StringBuilder();
        for (int owner : state.owners) {
            owners.append(owners.length() == 0 ? "" : ",").append(owner);
        }
        line(text, "owners", owners);
        StringBuilder rolls = new StringBuilder();
        for (int roll : state.rolls) {
            rolls.append(rolls.length() == 0 ? "" : ",").append(roll);
        }
        line(text, "rolls", rolls);
        // Worked out first: the checksum covers everything above its own line.
        String checksum = checksum(text.toString());
        text.append(CHECKSUM).append(checksum).append('\n');
        return text.toString().getBytes(StandardCharsets.UTF_8);
    }

    public static GameState decode(byte[] bytes) throws DamagedException {
        String text;
        try {
            text = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException e) {
            throw new DamagedException("not text");
        }
        int end = text.lastIndexOf(CHECKSUM);
        if (!text.startsWith(HEADER) || end < 0) {
            throw new DamagedException("not a whole save file");
        }
        String body = text.substring(0, end);
        if (!text.substring(end).equals(CHECKSUM + checksum(body) + "\n")) {
            throw new DamagedException("the checksum is wrong");
        }
        Reader reader = new Reader(body);
        int format = number(reader.next().substring(HEADER.length()));
        if (format > FORMAT) {
            throw new NewerException(format);
        }
        GameState state = read(reader);
        check(state);
        return state;
    }

    private static GameState read(Reader reader) throws DamagedException {
        GameState state = new GameState();
        state.dice = longNumber(reader.value("dice"));
        state.current = number(reader.value("current"));
        String phase = reader.value("phase");
        try {
            state.phase = Phase.valueOf(phase);
        } catch (IllegalArgumentException e) {
            throw new DamagedException("unknown phase " + phase);
        }
        state.doublesInARow = number(reader.value("doubles"));
        state.round = number(reader.value("round"));
        state.playedMs = longNumber(reader.value("played"));
        state.limitMs = longNumber(reader.value("limit"));
        int players = number(reader.value("players"));
        need(players >= Rules.MIN_PLAYERS && players <= Rules.MAX_PLAYERS, "players");
        for (int i = 0; i < players; i++) {
            String name = unescape(reader.value("name" + i));
            String[] numbers = reader.value("numbers" + i).split(",", -1);
            need(numbers.length == 5, "a player's numbers");
            Player player = new Player(name, number(numbers[0]) == 1);
            player.position = number(numbers[1]);
            player.cash = number(numbers[2]);
            player.jailTries = number(numbers[3]);
            player.bankrupt = number(numbers[4]) == 1;
            state.players.add(player);
        }
        String[] owners = reader.value("owners").split(",", -1);
        need(owners.length == Board.SIZE, "owners");
        for (int i = 0; i < owners.length; i++) {
            state.owners[i] = number(owners[i]);
        }
        String rolls = reader.value("rolls");
        if (!rolls.isEmpty()) {
            for (String roll : rolls.split(",", -1)) {
                state.rolls.add(number(roll));
            }
        }
        return state;
    }

    /** Refuses a state the rules could never reach, so a bad file can't crash the game later. */
    private static void check(GameState state) throws DamagedException {
        need(state.current >= 0 && state.current < state.players.size(), "current");
        need(state.doublesInARow >= 0 && state.doublesInARow < Rules.DOUBLES_TO_JAIL, "doubles");
        need(state.round >= 1 && state.playedMs >= 0 && state.limitMs > 0, "time");
        for (Player player : state.players) {
            need(player.position >= 0 && player.position < Board.SIZE, "position");
            need(player.cash >= 0, "cash");
            need(player.jailTries >= 0 && player.jailTries <= Rules.JAIL_TRIES, "jail");
        }
        need(state.playersLeft() >= 1, "everyone is bankrupt");
        for (int space = 0; space < Board.SIZE; space++) {
            int owner = state.owners[space];
            need(owner == GameState.NOBODY || owner >= 0 && owner < state.players.size()
                    && Board.at(space).canBeOwned() && !state.players.get(owner).bankrupt, "owner");
        }
        for (int roll : state.rolls) {
            int first = roll / 10 % 10;
            int second = roll % 10;
            need(roll >= 0 && roll / 100 < state.players.size() && first >= 1 && first <= 6 && second >= 1
                    && second <= 6, "roll");
        }
        Player player = state.players.get(state.current);
        need(state.phase != Phase.ROLL || !player.bankrupt, "a bankrupt player can't roll");
        if (state.phase == Phase.BUY) {
            Space space = Board.at(player.position);
            need(!player.bankrupt && space.canBeOwned() && state.owners[player.position] == GameState.NOBODY
                    && player.cash >= space.price(), "nothing to buy");
        }
    }

    private static void need(boolean ok, String what) throws DamagedException {
        if (!ok) {
            throw new DamagedException("impossible value: " + what);
        }
    }

    private static void line(StringBuilder text, String key, Object value) {
        text.append(key).append('=').append(value).append('\n');
    }

    private static String checksum(String body) {
        CRC32 crc = new CRC32();
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        crc.update(bytes, 0, bytes.length);
        return Long.toHexString(crc.getValue());
    }

    /** A name may hold anything a keyboard can type, but the file needs it on one line. */
    private static String escape(String name) {
        return name.replace("\\", "\\\\").replace("\n", "\\n").replace("\r", "\\r");
    }

    private static String unescape(String text) {
        StringBuilder name = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\\' && i + 1 < text.length()) {
                char next = text.charAt(++i);
                name.append(next == 'n' ? '\n' : next == 'r' ? '\r' : next);
            } else {
                name.append(c);
            }
        }
        return name.toString();
    }

    private static int number(String text) throws DamagedException {
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException e) {
            throw new DamagedException("not a number: " + text);
        }
    }

    private static long longNumber(String text) throws DamagedException {
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException e) {
            throw new DamagedException("not a number: " + text);
        }
    }

    /** Reads the lines in the order they were written. */
    private static final class Reader {
        private final String[] lines;
        private int at;

        Reader(String body) {
            this.lines = body.split("\n", -1);
        }

        String next() throws DamagedException {
            need(at < lines.length, "the file is too short");
            return lines[at++];
        }

        String value(String key) throws DamagedException {
            String line = next();
            need(line.startsWith(key + "="), key + " is missing");
            return line.substring(key.length() + 1);
        }
    }
}
