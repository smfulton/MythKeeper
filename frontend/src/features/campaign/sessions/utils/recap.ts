import type { SessionRecapResponse } from "../types/session";

export type RecapStep = "no-notes" | "ask" | "fill";

/**
 * What to do with a draft: text in the form, or saved since the form opened, is only replaced after
 * asking. A draft that is already in the form needs no question.
 */
export function recapStep(recap: SessionRecapResponse, inForm: string): RecapStep {
    if (recap.draft === "") {
        return "no-notes";
    }
    const replaces = [inForm, recap.currentSummary ?? ""].some(text => text.trim() !== "" && text.trim() !== recap.draft);
    return replaces ? "ask" : "fill";
}
