package io.github.rameshkumark24.nagarraja.rules;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class SaveCodecTest {

    private static GameState middleOfAGame(long seed, int actions) {
        GameState state = Rules.newGame(Arrays.asList(new Rules.Seat("அப்பா", false), new Rules.Seat("Bot", true),
                new Rules.Seat("a=b,\\n\n\r\"राज\"", false)), seed);
        for (int i = 0; i < actions && !state.isOver(); i++) {
            Rules.apply(state, Bot.choose(state));
            Rules.addTime(state, 7000);
        }
        return state;
    }

    @Test
    void aGameComesBackExactlyWithAnyName() throws Exception {
        GameState state = middleOfAGame(5, 60);
        GameState back = SaveCodec.decode(SaveCodec.encode(state));
        assertArrayEquals(SaveCodec.encode(state), SaveCodec.encode(back));
        assertEquals("அப்பா", back.player(0).name());
        assertEquals("a=b,\\n\n\r\"राज\"", back.player(2).name());
        assertEquals(state.rolls(), back.rolls());
    }

    /** The promise itself: closed after any move and reopened, the game goes on exactly as it would have. */
    @Test
    void reopenedAfterEveryMove_theGameEndsExactlyAsIfItWasNeverClosed() throws Exception {
        for (long seed = 0; seed < 100; seed++) {
            GameState neverClosed = middleOfAGame(seed, Integer.MAX_VALUE);
            GameState reopened = middleOfAGame(seed, 0);
            while (!reopened.isOver()) {
                reopened = SaveCodec.decode(SaveCodec.encode(reopened));
                Rules.apply(reopened, Bot.choose(reopened));
                reopened = SaveCodec.decode(SaveCodec.encode(reopened));
                Rules.addTime(reopened, 7000);
            }
            assertArrayEquals(SaveCodec.encode(neverClosed), SaveCodec.encode(reopened), "seed " + seed);
        }
    }

    @Test
    void aFileCutShortAnywhereIsRefused() {
        byte[] whole = SaveCodec.encode(middleOfAGame(3, 40));
        for (int length = 0; length < whole.length; length++) {
            byte[] cut = Arrays.copyOf(whole, length);
            assertThrows(SaveCodec.DamagedException.class, () -> SaveCodec.decode(cut));
        }
    }

    @Test
    void anyChangedByteIsRefused() {
        byte[] whole = SaveCodec.encode(middleOfAGame(4, 40));
        for (int i = 0; i < whole.length; i++) {
            byte[] changed = whole.clone();
            changed[i] ^= 1;
            assertThrows(SaveCodec.DamagedException.class, () -> SaveCodec.decode(changed), "byte " + i);
        }
    }

    @Test
    void aSaveFromANewerVersionSaysSo() {
        String body = "nagarraja " + (SaveCodec.FORMAT + 1) + "\nsomething=new\n";
        java.util.zip.CRC32 crc = new java.util.zip.CRC32();
        crc.update(body.getBytes(StandardCharsets.UTF_8));
        byte[] file = (body + "checksum=" + Long.toHexString(crc.getValue()) + "\n").getBytes(StandardCharsets.UTF_8);
        assertThrows(SaveCodec.NewerException.class, () -> SaveCodec.decode(file));
    }

    /** A file with a good checksum but an impossible game in it must not reach the rules. */
    @Test
    void impossibleGamesAreRefused() {
        GameState cash = middleOfAGame(1, 10);
        cash.players.get(0).cash = -1;
        GameState position = middleOfAGame(1, 10);
        position.players.get(0).position = Board.SIZE;
        GameState owner = middleOfAGame(1, 10);
        owner.owners[0] = 1;
        GameState buying = middleOfAGame(1, 0);
        buying.phase = Phase.BUY;
        for (GameState bad : Arrays.asList(cash, position, owner, buying)) {
            assertThrows(SaveCodec.DamagedException.class, () -> SaveCodec.decode(SaveCodec.encode(bad)));
        }
    }
}
