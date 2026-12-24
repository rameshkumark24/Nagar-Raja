package io.github.rameshkumark24.nagarraja.rules;

import java.util.ArrayList;
import java.util.List;

/**
 * Our own board: 28 spaces, with 16 cities, 3 transport lines, 3 Kismat spaces, 2 fees and 4 corners. It is a tall
 * ring, 6 spaces wide and 10 high, so the corners are 0, 5, 14 and 19. A tall ring fits a phone better than a square
 * one: every space is wide enough for its name.
 */
public final class Board {

    public static final int JAIL = 5;

    private static final List<Space> SPACES = new ArrayList<>();

    static {
        corner("start", Space.Kind.START);
        city("madurai", 1000);
        kismat();
        city("patna", 1200);
        transport("bus_stand");

        corner("jail", Space.Kind.JAIL);
        city("bhopal", 1400);
        city("kochi", 1600);
        city("lucknow", 1800);
        fee("toll", 1000);
        city("indore", 2000);
        city("surat", 2200);
        kismat();
        city("jaipur", 2400);

        corner("chai_stall", Space.Kind.REST);
        city("ahmedabad", 2600);
        transport("railway");
        city("pune", 2800);
        kismat();

        corner("police", Space.Kind.POLICE);
        city("kolkata", 3000);
        city("hyderabad", 3200);
        city("chennai", 3400);
        transport("airport");
        city("bengaluru", 3600);
        fee("power_bill", 1500);
        city("delhi", 4000);
        city("mumbai", 4500);
    }

    /** How many spaces there are. */
    public static final int SIZE = SPACES.size();
    public static final int COLUMNS = 6;
    public static final int ROWS = 10;

    private Board() {
    }

    public static Space at(int index) {
        return SPACES.get(index);
    }

    /** The column on screen, from the left. The ring starts at the top left and runs clockwise. */
    public static int column(int index) {
        if (index < COLUMNS) {
            return index;
        }
        if (index < COLUMNS + ROWS - 1) {
            return COLUMNS - 1;
        }
        return Math.max(0, 2 * COLUMNS + ROWS - 3 - index);
    }

    /** The row on screen, from the top. */
    public static int row(int index) {
        if (index < COLUMNS) {
            return 0;
        }
        if (index < COLUMNS + ROWS - 1) {
            return index - COLUMNS + 1;
        }
        return Math.min(ROWS - 1, SIZE - index);
    }

    private static void corner(String id, Space.Kind kind) {
        add(id, kind, 0, 0);
    }

    private static void city(String id, int price) {
        add(id, Space.Kind.CITY, price, price / Rules.CITY_RENT_DIVISOR);
    }

    private static void transport(String id) {
        add(id, Space.Kind.TRANSPORT, Rules.TRANSPORT_PRICE, Rules.TRANSPORT_RENT);
    }

    private static void kismat() {
        add("kismat", Space.Kind.KISMAT, 0, 0);
    }

    private static void fee(String id, int amount) {
        add(id, Space.Kind.FEE, 0, amount);
    }

    private static void add(String id, Space.Kind kind, int price, int rent) {
        SPACES.add(new Space(SPACES.size(), id, kind, price, rent));
    }
}
