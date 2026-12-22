import { api } from "../../../api/client";

export type StepKind = "CREATE_CAMPAIGN" | "INVITE_PLAYERS" | "ADD_MAP" | "RUN_SESSION"
    | "JOIN_CAMPAIGN" | "SESSION_ZERO" | "GET_CHARACTER" | "PICK_DICE" | "ROLL_DICE";

/** The checklist for new people. The server reads what is done from what exists. */
export interface FirstSteps {
    /** Finished or skipped. */
    hidden: boolean;
    /** Whose steps they are; null while I'm in no campaign. */
    gm: boolean | null;
    /** Where the steps lead. */
    campaign: { id: string; name: string } | null;
    steps: { kind: StepKind; done: boolean }[];
}

export async function getFirstSteps(): Promise<FirstSteps> {
    return (await api.get<FirstSteps>("/v1/users/me/first-steps")).data;
}

export async function hideFirstSteps(hidden: boolean): Promise<FirstSteps> {
    return (await api.put<FirstSteps>("/v1/users/me/first-steps", { hidden })).data;
}
