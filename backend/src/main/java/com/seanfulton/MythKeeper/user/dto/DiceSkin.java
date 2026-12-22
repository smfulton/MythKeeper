package com.seanfulton.MythKeeper.user.dto;

import com.seanfulton.MythKeeper.user.entity.DiceStyle;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** How someone's dice look: what they are made of, their colour and that of the numbers, both as #rrggbb. */
public record DiceSkin(
        @NotNull DiceStyle style,
        @NotNull @Pattern(regexp = COLOR, message = "A color looks like #5446e5") String color,
        @NotNull @Pattern(regexp = COLOR, message = "A color looks like #5446e5") String numbers
) {
    private static final String COLOR = "#[0-9a-fA-F]{6}";

    /** Null while they never chose any. */
    public static DiceSkin of(User user) {
        return user.getDiceStyle() == null ? null : new DiceSkin(user.getDiceStyle(), user.getDiceColor(), user.getDiceNumbers());
    }
}
