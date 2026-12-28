package com.pixelworld.launcher;

import android.graphics.Color;

public final class WorldTheme {
    public final String code;
    public final String name;
    public final int skyTop;
    public final int skyBot;
    public final int cloud;
    public final int cloudShadow;
    public final int hill;
    public final int hillDark;
    public final int bush;
    public final int groundTop;
    public final int groundLine;
    public final int brick;
    public final int brickLight;
    public final int brickDark;
    public final int qBase;
    public final int qBright;
    public final int qLight;
    public final int qDark;
    public final int pipe;
    public final int pipeLight;
    public final int pipeDark;
    public final int hudText;
    public final int hudSub;
    public final int drawerBg;
    public final int drawerBrick;
    public final int drawerBrickLine;
    public final int accent;
    public final int heroTint;
    public final boolean isNight;
    public final boolean isUnderground;
    public final boolean isCastle;

    private WorldTheme(
            String code, String name,
            int skyTop, int skyBot,
            int cloud, int cloudShadow,
            int hill, int hillDark, int bush,
            int groundTop, int groundLine,
            int brick, int brickLight, int brickDark,
            int qBase, int qBright, int qLight, int qDark,
            int pipe, int pipeLight, int pipeDark,
            int hudText, int hudSub,
            int drawerBg, int drawerBrick, int drawerBrickLine,
            int accent, int heroTint,
            boolean isNight, boolean isUnderground, boolean isCastle) {
        this.code = code;
        this.name = name;
        this.skyTop = skyTop;
        this.skyBot = skyBot;
        this.cloud = cloud;
        this.cloudShadow = cloudShadow;
        this.hill = hill;
        this.hillDark = hillDark;
        this.bush = bush;
        this.groundTop = groundTop;
        this.groundLine = groundLine;
        this.brick = brick;
        this.brickLight = brickLight;
        this.brickDark = brickDark;
        this.qBase = qBase;
        this.qBright = qBright;
        this.qLight = qLight;
        this.qDark = qDark;
        this.pipe = pipe;
        this.pipeLight = pipeLight;
        this.pipeDark = pipeDark;
        this.hudText = hudText;
        this.hudSub = hudSub;
        this.drawerBg = drawerBg;
        this.drawerBrick = drawerBrick;
        this.drawerBrickLine = drawerBrickLine;
        this.accent = accent;
        this.heroTint = heroTint;
        this.isNight = isNight;
        this.isUnderground = isUnderground;
        this.isCastle = isCastle;
    }

    public static final WorldTheme[] WORLDS = new WorldTheme[] {
            // 1-1 Overworld
            new WorldTheme(
                    "1-1", "OVERWORLD",
                    Color.parseColor("#5C94FC"), Color.parseColor("#73A8FF"),
                    Color.parseColor("#FFFFFF"), Color.parseColor("#C8E0FF"),
                    Color.parseColor("#28A830"), Color.parseColor("#147A1F"), Color.parseColor("#34C740"),
                    Color.parseColor("#36B834"), Color.parseColor("#000000"),
                    Color.parseColor("#C85C1E"), Color.parseColor("#F08C46"), Color.parseColor("#5A1D06"),
                    Color.parseColor("#E89F10"), Color.parseColor("#FBD000"), Color.parseColor("#FFF3A1"), Color.parseColor("#7C3F00"),
                    Color.parseColor("#22B82A"), Color.parseColor("#8EF571"), Color.parseColor("#0B6114"),
                    Color.parseColor("#FFFFFF"), Color.parseColor("#FFE680"),
                    Color.parseColor("#0D1326"), Color.parseColor("#1C2848"), Color.parseColor("#090D1A"),
                    Color.parseColor("#FBD000"), Color.parseColor("#E52521"),
                    false, false, false
            ),
            // 1-2 Underground
            new WorldTheme(
                    "1-2", "UNDERGROUND",
                    Color.parseColor("#050D18"), Color.parseColor("#0C2233"),
                    Color.parseColor("#1B445E"), Color.parseColor("#0E2A3D"),
                    Color.parseColor("#165066"), Color.parseColor("#0A2A38"), Color.parseColor("#1C6B82"),
                    Color.parseColor("#35C5D8"), Color.parseColor("#020B10"),
                    Color.parseColor("#1B6A85"), Color.parseColor("#44BCD4"), Color.parseColor("#093242"),
                    Color.parseColor("#2CB3C9"), Color.parseColor("#6BF0FF"), Color.parseColor("#D4FBFF"), Color.parseColor("#0A4C5C"),
                    Color.parseColor("#2AB5A2"), Color.parseColor("#88F7E3"), Color.parseColor("#0B544C"),
                    Color.parseColor("#E6FBFF"), Color.parseColor("#6BF0FF"),
                    Color.parseColor("#030B12"), Color.parseColor("#0C2D3D"), Color.parseColor("#02060A"),
                    Color.parseColor("#6BF0FF"), Color.parseColor("#FF5C4D"),
                    false, true, false
            ),
            // 1-3 Starlight Night
            new WorldTheme(
                    "1-3", "STARLIGHT",
                    Color.parseColor("#0F102E"), Color.parseColor("#24245E"),
                    Color.parseColor("#444682"), Color.parseColor("#282A59"),
                    Color.parseColor("#1E4B52"), Color.parseColor("#102D33"), Color.parseColor("#2A696E"),
                    Color.parseColor("#499C8C"), Color.parseColor("#0B0A1A"),
                    Color.parseColor("#544C91"), Color.parseColor("#8D82D4"), Color.parseColor("#242047"),
                    Color.parseColor("#D6A422"), Color.parseColor("#FFE46B"), Color.parseColor("#FFF8C4"), Color.parseColor("#694500"),
                    Color.parseColor("#2EA88D"), Color.parseColor("#91F2D7"), Color.parseColor("#114F43"),
                    Color.parseColor("#F6F7FF"), Color.parseColor("#FFE46B"),
                    Color.parseColor("#0B0C22"), Color.parseColor("#1D1F47"), Color.parseColor("#060714"),
                    Color.parseColor("#FFE46B"), Color.parseColor("#FF3F5F"),
                    true, false, false
            ),
            // 1-4 Castle
            new WorldTheme(
                    "1-4", "CASTLE",
                    Color.parseColor("#1F090C"), Color.parseColor("#3B1012"),
                    Color.parseColor("#592222"), Color.parseColor("#331010"),
                    Color.parseColor("#472121"), Color.parseColor("#260F0F"), Color.parseColor("#5C2720"),
                    Color.parseColor("#D94F1C"), Color.parseColor("#110C0E"),
                    Color.parseColor("#6B6164"), Color.parseColor("#9E9496"), Color.parseColor("#30282B"),
                    Color.parseColor("#D96614"), Color.parseColor("#FFAA33"), Color.parseColor("#FFE4A8"), Color.parseColor("#662000"),
                    Color.parseColor("#5D616B"), Color.parseColor("#A7ADB8"), Color.parseColor("#2A2D33"),
                    Color.parseColor("#FFF2E6"), Color.parseColor("#FFAE42"),
                    Color.parseColor("#120608"), Color.parseColor("#30171B"), Color.parseColor("#080203"),
                    Color.parseColor("#FF8C24"), Color.parseColor("#FF3B2F"),
                    false, false, true
            )
    };

    public static WorldTheme get(int index) {
        int safe = ((index % WORLDS.length) + WORLDS.length) % WORLDS.length;
        return WORLDS[safe];
    }
}
