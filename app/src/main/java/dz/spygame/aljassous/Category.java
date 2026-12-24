package dz.spygame.aljassous;

/**
 * Categories supported by الجاسوس DZ.
 * Each category carries a plural/menu label and a singular Darja label shown to the spy.
 */
public enum Category {
    FOOD("food", "أكلات جزائرية", "أكلة جزائرية", "🍲", 0xFF00FF88),
    PLACES("places", "بلايص في الجزائر", "بلاصة في الجزائر", "📍", 0xFF00F0FF),
    JOBS("jobs", "مهن", "مهنة", "👷", 0xFFFFD166),
    ANIMALS("animals", "حيوانات", "حيوان", "🦊", 0xFFFF8C42),
    HOME("home", "أشياء في الدار", "شيء في الدار", "🛋️", 0xFF60A5FA),
    SPORTS("sports", "رياضة", "رياضة", "⚽", 0xFF34D399),
    MIXED("mixed", "مخلط", "مخلط", "🎲", 0xFFFF2E63),
    CUSTOM("custom", "كلمات من عندي", "كلمة من عندكم", "✍️", 0xFFA855F7);

    public final String id;
    public final String title;
    public final String spyLabel;
    public final String emoji;
    public final int color;

    Category(String id, String title, String spyLabel, String emoji, int color) {
        this.id = id;
        this.title = title;
        this.spyLabel = spyLabel;
        this.emoji = emoji;
        this.color = color;
    }

    public static Category fromId(String id) {
        if (id == null) return FOOD;
        for (Category c : values()) {
            if (c.id.equals(id)) return c;
        }
        return FOOD;
    }

    public boolean isCore() {
        return this != MIXED && this != CUSTOM;
    }
}
