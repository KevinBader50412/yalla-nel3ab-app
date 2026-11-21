package lb.lau.yallanel3ab.model;

/** Who is using the app right now. */
public final class Session {
    private static Option user;
    private Session() {}

    public static Option user() { return user; }
    public static int userId() { return user.id(); }
    public static void signIn(Option u) { user = u; }
    public static void signOut() { user = null; }
}
