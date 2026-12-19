import { describe, expect, it } from "vitest";

import { recapStep } from "./recap";

const recap = (draft: string, currentSummary: string | null) => ({ draft, noteCount: draft ? 1 : 0, currentSummary });

describe("recapStep", () => {
    it("fills an empty summary without asking", () => {
        expect(recapStep(recap("Met Gwen.", null), " ")).toBe("fill");
    });

    it("asks before replacing text in the form, saved or not", () => {
        expect(recapStep(recap("Met Gwen.", null), "My own words")).toBe("ask");
        expect(recapStep(recap("Met Gwen.", "Saved"), "Saved")).toBe("ask");
    });

    it("asks when a summary was saved after the form opened empty", () => {
        expect(recapStep(recap("Met Gwen.", "Pip: met Gwen"), "")).toBe("ask");
    });

    it("doesn't ask when the summary already is the draft", () => {
        expect(recapStep(recap("Met Gwen.", "Met Gwen."), "Met Gwen.")).toBe("fill");
    });

    it("leaves the form alone without notes", () => {
        expect(recapStep(recap("", "Saved"), "Saved")).toBe("no-notes");
    });
});
