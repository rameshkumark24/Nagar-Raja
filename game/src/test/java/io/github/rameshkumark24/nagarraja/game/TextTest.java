package io.github.rameshkumark24.nagarraja.game;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.rameshkumark24.nagarraja.rules.Board;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class TextTest {

    private static TreeSet<String> gaps(String text) {
        TreeSet<String> found = new TreeSet<>();
        Matcher matcher = Pattern.compile("\\{\\d\\}").matcher(text);
        while (matcher.find()) {
            found.add(matcher.group());
        }
        return found;
    }

    private static boolean hasLetters(String text, Character.UnicodeScript script) {
        return text.codePoints().anyMatch(c -> Character.UnicodeScript.of(c) == script);
    }

    @Test
    void everyTextExistsInAllThreeLanguagesWithTheSameGaps() {
        for (Text text : Text.values()) {
            String english = text.in(Language.ENGLISH);
            String tamil = text.in(Language.TAMIL);
            String hindi = text.in(Language.HINDI);
            assertFalse(english.trim().isEmpty(), text.name());
            if (text != Text.EVENT_FEE) { // Only a name, a place and an amount.
                assertTrue(hasLetters(tamil, Character.UnicodeScript.TAMIL), text.name());
                assertTrue(hasLetters(hindi, Character.UnicodeScript.DEVANAGARI), text.name());
            }
            assertEquals(gaps(english), gaps(tamil), text.name());
            assertEquals(gaps(english), gaps(hindi), text.name());
        }
    }

    @Test
    void everySpaceHasAName() {
        for (int i = 0; i < Board.SIZE; i++) {
            assertFalse(Text.place(Board.at(i)).in(Language.TAMIL).isEmpty());
        }
    }

    @Test
    void theGapsAreFilled() {
        assertEquals("Bot paid ₹250 rent to You", Text.EVENT_RENT.in(Language.ENGLISH, "Bot", "₹250", "You"));
        assertEquals("Bot → You: வாடகை ₹250", Text.EVENT_RENT.in(Language.TAMIL, "Bot", "₹250", "You"));
    }

    @Test
    void rupeesAreWrittenTheIndianWay() {
        assertEquals("₹0", Money.of(0));
        assertEquals("₹999", Money.of(999));
        assertEquals("₹15,000", Money.of(15000));
        assertEquals("₹1,25,000", Money.of(125000));
        assertEquals("₹1,23,45,678", Money.of(12345678));
        assertEquals("-₹1,500", Money.of(-1500));
    }
}
