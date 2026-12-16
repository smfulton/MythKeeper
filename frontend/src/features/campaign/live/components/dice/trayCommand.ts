import { ROLL_MODE_COMMANDS, type RollMode } from "../../types/live";

export type Edge = "none" | "adv" | "dis";

/**
 * The command for a click on the dice tray, such as "/roll 2d20kh1+3". Advantage and
 * disadvantage only change a d20; Shift-click rolls to the GM whatever the mode.
 */
export function trayCommand(sides: number, edge: Edge, modifier: string, mode: RollMode, toGm: boolean): string {
    const dice = sides === 20 && edge === "adv" ? "2d20kh1"
        : sides === 20 && edge === "dis" ? "2d20kl1"
        : `1d${sides}`;
    const value = Number.parseInt(modifier, 10);
    const bonus = Number.isFinite(value) && value !== 0 ? (value > 0 ? `+${value}` : `${value}`) : "";
    return `${toGm ? ROLL_MODE_COMMANDS.gm : ROLL_MODE_COMMANDS[mode]} ${dice}${bonus}`;
}
