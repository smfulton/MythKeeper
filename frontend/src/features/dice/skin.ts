import { api } from "../../api/client";
import type { UserResponse } from "../users/services/userService";

export type DiceStyle = "SOLID" | "MARBLE" | "METAL" | "GEM" | "GALAXY" | "EMBER";

/** How someone's dice look. Colours are #rrggbb. */
export interface DiceSkin {
    style: DiceStyle;
    color: string;
    numbers: string;
}

export const DEFAULT_SKIN: DiceSkin = { style: "SOLID", color: "#5446e5", numbers: "#ffffff" };

export const STYLES: { value: DiceStyle; label: string; note: string }[] = [
    { value: "SOLID", label: "Solid", note: "One plain color" },
    { value: "MARBLE", label: "Marble", note: "Stone with veins" },
    { value: "METAL", label: "Metal", note: "Brushed, with a shine" },
    { value: "GEM", label: "Gem", note: "You can see through it" },
    { value: "GALAXY", label: "Galaxy", note: "Dark, with clouds and stars" },
    { value: "EMBER", label: "Ember", note: "Dark rock with glowing cracks" }
];

/** Ready-made ones to start from. */
export const PRESETS: { name: string; skin: DiceSkin }[] = [
    { name: "Classic", skin: DEFAULT_SKIN },
    { name: "Bone", skin: { style: "SOLID", color: "#e9dfc7", numbers: "#3b2a1a" } },
    { name: "Midnight", skin: { style: "SOLID", color: "#1f2430", numbers: "#f5c542" } },
    { name: "White marble", skin: { style: "MARBLE", color: "#e4e4ea", numbers: "#1c1c28" } },
    { name: "Jade", skin: { style: "MARBLE", color: "#1f8a5b", numbers: "#fdf3c9" } },
    { name: "Gold", skin: { style: "METAL", color: "#d9a520", numbers: "#2b1a00" } },
    { name: "Steel", skin: { style: "METAL", color: "#9aa5b1", numbers: "#10151c" } },
    { name: "Ruby", skin: { style: "GEM", color: "#d3123b", numbers: "#ffffff" } },
    { name: "Sapphire", skin: { style: "GEM", color: "#1c6be0", numbers: "#ffffff" } },
    { name: "Nebula", skin: { style: "GALAXY", color: "#a03cff", numbers: "#ffffff" } },
    { name: "Deep space", skin: { style: "GALAXY", color: "#19b3c9", numbers: "#e8feff" } },
    { name: "Dragonfire", skin: { style: "EMBER", color: "#ff6a00", numbers: "#ffe9b0" } }
];

export const sameSkin = (a: DiceSkin, b: DiceSkin) => a.style === b.style && a.color === b.color && a.numbers === b.numbers;

export async function saveDice(skin: DiceSkin): Promise<UserResponse> {
    return (await api.put<UserResponse>("/v1/users/me/dice", skin)).data;
}
