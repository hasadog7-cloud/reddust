package altmenu;

/** Sunucunun konum paketindeki goreli/mutlak bayraklari. */
final class Motion {
    private Motion() {}

    static double resolve(int flags, int bit, double current, double value) {
        return (flags & bit) != 0 ? current + value : value;
    }
}
