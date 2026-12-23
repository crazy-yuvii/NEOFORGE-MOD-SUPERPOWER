package com.draco.superpowers.power;

public enum AnimationType {
    NONE(0, 0),
    SPIN_CHARGE(1, 0),       // Continuous 0-3s Shaktimaan spin-up
    IRON_MAN_FLY(2, 0),      // Continuous horizontal Iron Man flight
    HOVER_IDLE(3, 0),        // Continuous floating hover
    HERO_LANDING(4, 18),     // 3-point superhero landing
    SPEED_RUN(5, 0),         // Forward speedster lean while sprinting
    TIME_BLUR_BLITZ(6, 18),  // Rapid multi-hit speedster flurry
    TITAN_PUNCH(7, 12),      // Heavy torso-twist haymaker punch
    SLAM_LEAP(8, 22),        // Overhead twin-fists leap & dive
    SLAM_IMPACT(9, 18),      // Kneeling crater ground-pound
    FIRE_BLAST(10, 12),      // Single-arm palm blast recoil
    INFERNO_NOVA(11, 20),    // Crouch charge -> 360 open-arm burst
    STORM_CALL(12, 20),      // Both arms skyward -> downward lightning slash
    STEALTH_SWIPE(13, 12),   // Vanish hand-swipe
    PHASE_GLIDE(14, 0),      // Ghostly wall-phasing glide
    PHANTOM_AMBUSH(15, 14),  // Sudden stealth lunge crit
    MIND_READ(16, 0),        // Two fingers at temple psychic sense
    MIND_CONTROL(17, 26),    // Floating open-palm psychic wave cast
    TK_GRAB(18, 0),          // Raised gripping telekinesis pose
    TK_THROW(19, 14),        // Sharp outward telekinetic shove
    AWAKENING_CHARGE(20, 0), // Levitating arms-wide meteor absorption
    AWAKENING_BURST(21, 24); // Crossed arms -> explosive shockwave release

    private final int id;
    private final int defaultDurationTicks;

    AnimationType(int id, int defaultDurationTicks) {
        this.id = id;
        this.defaultDurationTicks = defaultDurationTicks;
    }

    public int id() { return id; }
    public int defaultDurationTicks() { return defaultDurationTicks; }

    public static AnimationType byId(int id) {
        for (AnimationType t : values()) {
            if (t.id == id) return t;
        }
        return NONE;
    }
}
