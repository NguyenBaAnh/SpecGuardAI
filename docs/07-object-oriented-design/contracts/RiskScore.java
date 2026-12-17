public final class RiskScore {
    private final /*@ spec_public @*/ double value;
    //@ public invariant value >= 0.0 && value <= 100.0;

    /*@ public normal_behavior
      @ requires v >= 0.0 && v <= 100.0;
      @ assignable this.value;
      @ ensures value == v;
      @*/
    public RiskScore(double v) {
        if (!Double.isFinite(v) || v < 0 || v > 100) {
            throw new IllegalArgumentException("score");
        }
        this.value = v;
    }

    /*@ public normal_behavior
      @ assignable \nothing;
      @ ensures \result == value;
      @*/
    public /*@ pure @*/ double value() { return value; }
}
