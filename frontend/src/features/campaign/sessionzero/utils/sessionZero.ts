import type { MemberAnswer, SessionZero } from "../types/sessionZero";

export type AnswerState = "accepted" | "outdated" | "missing";

export function answerState(acceptedVersion: number | null, version: number): AnswerState {
    if (acceptedVersion === null) {
        return "missing";
    }
    return acceptedVersion >= version ? "accepted" : "outdated";
}

/** Something is written that I haven't accepted as it is now. */
export function needsMyAnswer(zero: SessionZero): boolean {
    return zero.version > 0 && answerState(zero.myAcceptedVersion, zero.version) !== "accepted";
}

/** Players and DMs who accepted this version, of all players and DMs; the owner wrote it. */
export function acceptedCount(members: MemberAnswer[], version: number): { accepted: number; total: number } {
    const asked = members.filter(member => member.role !== "OWNER");
    return {
        accepted: asked.filter(member => answerState(member.acceptedVersion, version) === "accepted").length,
        total: asked.length
    };
}

export const SECTIONS: { key: "tone" | "houseRules" | "expectations"; label: string; hint: string }[] = [
    { key: "tone", label: "Tone and themes", hint: "Grim or light, horror, romance, how much combat…" },
    { key: "houseRules", label: "House rules", hint: "Rules you play differently, and anything you added" },
    { key: "expectations", label: "Expectations", hint: "How often you play, being on time, phones, character deaths, PvP…" }
];
