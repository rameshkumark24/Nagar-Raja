package io.github.rameshkumark24.nagarraja.rules;

/** One of the 28 spaces. Its id is also the key for its name in each language. */
public final class Space {

    public enum Kind {
        START, CITY, TRANSPORT, KISMAT, FEE, JAIL, REST, POLICE
    }

    private final int index;
    private final String id;
    private final Kind kind;
    private final int price;
    private final int rent;

    Space(int index, String id, Kind kind, int price, int rent) {
        this.index = index;
        this.id = id;
        this.kind = kind;
        this.price = price;
        this.rent = rent;
    }

    public int index() {
        return index;
    }

    public String id() {
        return id;
    }

    public Kind kind() {
        return kind;
    }

    /** What it costs to buy, or 0 if nobody can own it. */
    public int price() {
        return price;
    }

    /** A city's rent, a transport line's rent when its owner has only one, or the amount of a fee. */
    public int amount() {
        return rent;
    }

    public boolean canBeOwned() {
        return kind == Kind.CITY || kind == Kind.TRANSPORT;
    }

    @Override
    public String toString() {
        return index + ":" + id;
    }
}
