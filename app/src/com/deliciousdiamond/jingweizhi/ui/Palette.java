package com.deliciousdiamond.jingweizhi.ui;

/** Material 3-style tonal roles that shift with the continent of the detected place. */
public final class Palette {
    public final String key;
    public final String name;
    public final String continentLabel;

    public final int primary, onPrimary, primaryContainer, onPrimaryContainer;
    public final int secondary, onSecondary, secondaryContainer, onSecondaryContainer;
    public final int tertiary, onTertiary, tertiaryContainer, onTertiaryContainer;
    public final int glow1, glow2, glow3;

    private Palette(String key, String name, String continentLabel,
                    int primary, int onPrimary, int primaryContainer, int onPrimaryContainer,
                    int secondary, int onSecondary, int secondaryContainer, int onSecondaryContainer,
                    int tertiary, int onTertiary, int tertiaryContainer, int onTertiaryContainer,
                    int glow1, int glow2, int glow3) {
        this.key = key;
        this.name = name;
        this.continentLabel = continentLabel;
        this.primary = primary;
        this.onPrimary = onPrimary;
        this.primaryContainer = primaryContainer;
        this.onPrimaryContainer = onPrimaryContainer;
        this.secondary = secondary;
        this.onSecondary = onSecondary;
        this.secondaryContainer = secondaryContainer;
        this.onSecondaryContainer = onSecondaryContainer;
        this.tertiary = tertiary;
        this.onTertiary = onTertiary;
        this.tertiaryContainer = tertiaryContainer;
        this.onTertiaryContainer = onTertiaryContainer;
        this.glow1 = glow1;
        this.glow2 = glow2;
        this.glow3 = glow3;
    }

    public static final Palette DEFAULT = new Palette("DEFAULT", "星海", "默认配色",
            0xFFA8C7FA, 0xFF0A305F, 0xFF234A7A, 0xFFD6E3FF,
            0xFFBFC6DC, 0xFF293041, 0xFF3F4759, 0xFFDBE2F9,
            0xFFFFB786, 0xFF552000, 0xFF7A3A14, 0xFFFFDCC4,
            0xFF5B8CFF, 0xFFFF9D6B, 0xFF49D6C4);

    public static final Palette ASIA = new Palette("AS", "青岚", "亚洲",
            0xFF7FE3C6, 0xFF00382D, 0xFF00513F, 0xFFA1FFE5,
            0xFFB5CCC5, 0xFF20352F, 0xFF364B45, 0xFFD1E8E0,
            0xFFFFD08B, 0xFF442B00, 0xFF604000, 0xFFFFDEAA,
            0xFF2DD4BF, 0xFFFFC46B, 0xFF5B8CFF);

    public static final Palette EUROPE = new Palette("EU", "鸢尾", "欧洲",
            0xFFB1C5FF, 0xFF0F2A5C, 0xFF294174, 0xFFDAE2FF,
            0xFFBEC6DD, 0xFF283042, 0xFF3F4759, 0xFFDAE2F9,
            0xFFFFB1C8, 0xFF5E1133, 0xFF7B2949, 0xFFFFD9E3,
            0xFF6B8DFF, 0xFFFF7EA8, 0xFF56D4E8);

    public static final Palette NORTH_AMERICA = new Palette("NA", "暮霞", "北美洲",
            0xFFFFB4A2, 0xFF5D190D, 0xFF7B2E1E, 0xFFFFDAD2,
            0xFFD8C2BD, 0xFF3C2D2A, 0xFF534340, 0xFFF5DDD8,
            0xFF9BCBFF, 0xFF003258, 0xFF004A7D, 0xFFCFE5FF,
            0xFFFF8A6E, 0xFFFFB35C, 0xFF48A7FF);

    public static final Palette SOUTH_AMERICA = new Palette("SA", "雨林", "南美洲",
            0xFFA5D6A2, 0xFF0D3A12, 0xFF27502A, 0xFFC2FFBA,
            0xFFBFCBB8, 0xFF2A3325, 0xFF404A3B, 0xFFDBE5D5,
            0xFFFFCF7F, 0xFF442B00, 0xFF604000, 0xFFFFDEAA,
            0xFF5EDB75, 0xFFFFD166, 0xFF41C9E8);

    public static final Palette AFRICA = new Palette("AF", "日冕", "非洲",
            0xFFFFD08C, 0xFF442C00, 0xFF604100, 0xFFFFDEAE,
            0xFFDCC6A4, 0xFF3E2F16, 0xFF56452A, 0xFFF9E2BF,
            0xFF9EDBC4, 0xFF00382D, 0xFF00513F, 0xFFBFFFE8,
            0xFFFFB84D, 0xFFFF7A59, 0xFF3FD9B0);

    public static final Palette OCEANIA = new Palette("OC", "潮汐", "大洋洲",
            0xFF7FD7F2, 0xFF003543, 0xFF005066, 0xFFB8EBFF,
            0xFFB8C9D1, 0xFF233339, 0xFF394A51, 0xFFD4E5ED,
            0xFFFFC68C, 0xFF472A00, 0xFF633D00, 0xFFFFDDB7,
            0xFF34C8F0, 0xFFFFD27D, 0xFF6B8DFF);

    public static final Palette ANTARCTICA = new Palette("AN", "极光", "南极洲",
            0xFFCDE1FF, 0xFF1E3555, 0xFF364C6E, 0xFFE8F0FF,
            0xFFC2C7D6, 0xFF2B303E, 0xFF424755, 0xFFDEE2F1,
            0xFFE2C6FF, 0xFF472269, 0xFF5F3B82, 0xFFF3D9FF,
            0xFF9DC8FF, 0xFFC2A6FF, 0xFF6FE4F0);

    public static Palette forContinent(String code) {
        if (code == null) return DEFAULT;
        switch (code.toUpperCase(java.util.Locale.ROOT)) {
            case "AS": return ASIA;
            case "EU": return EUROPE;
            case "NA": return NORTH_AMERICA;
            case "SA": return SOUTH_AMERICA;
            case "AF": return AFRICA;
            case "OC": return OCEANIA;
            case "AN": return ANTARCTICA;
            default: return DEFAULT;
        }
    }
}
