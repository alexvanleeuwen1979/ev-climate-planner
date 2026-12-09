package nl.axlproductions.kiaklimaatplanner;

/** Presentation rules; never sends a vehicle request. */
final class CockpitState {
    enum Observation { UNKNOWN, FRESH_ON, FRESH_OFF, STALE_ON, STALE_OFF }
    static Observation observation(long measured, boolean on, long now) {
        if (measured <= 0 || measured > now + 5_000) return Observation.UNKNOWN;
        boolean fresh = now - measured <= 3 * Schedule.MINUTE;
        return on ? (fresh ? Observation.FRESH_ON : Observation.STALE_ON)
            : (fresh ? Observation.FRESH_OFF : Observation.STALE_OFF);
    }
    private CockpitState() {}
}
