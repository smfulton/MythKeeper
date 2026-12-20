/** LINE: never part of this game. VEIL: may happen, but off-screen. */
export type SafetyKind = "LINE" | "VEIL";

/** Nobody is told who added one, so there is no author here. */
export interface SafetyTopic {
    id: string;
    kind: SafetyKind;
    text: string;
}

export const SAFETY_MAX_TEXT = 200;
