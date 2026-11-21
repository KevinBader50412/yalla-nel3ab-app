package lb.lau.yallanel3ab.model;

/** An id with the text shown in a drop-down list. */
public record Option(int id, String label) {
    @Override public String toString() { return label; }
}
