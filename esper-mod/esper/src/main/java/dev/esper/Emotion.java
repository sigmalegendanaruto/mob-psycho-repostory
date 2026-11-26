package dev.esper;

public enum Emotion {
    ANGER("ANGER", 0xFF2A1A), SADNESS("SADNESS", 0x3A7BFF), FEAR("FEAR", 0x9A32FF),
    JOY("JOY", 0xFFE600), COURAGE("COURAGE", 0xFFD36B), DESPAIR("DESPAIR", 0x7A7AA8),
    EXCITEMENT("EXCITEMENT", 0xFF8A00), ATTACHMENT("ATTACHMENT", 0xFF6FA8), UNEASE("UNEASE", 0x2AE6C0);

    public final String label;
    public final int rgb;

    Emotion(String label, int rgb) { this.label = label; this.rgb = rgb; }

    public float r() { return ((rgb >> 16) & 255) / 255f; }
    public float g() { return ((rgb >> 8) & 255) / 255f; }
    public float b() { return (rgb & 255) / 255f; }

    public static Emotion byId(int i) {
        Emotion[] v = values();
        return v[Math.floorMod(i, v.length)];
    }
}
