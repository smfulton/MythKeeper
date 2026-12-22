import { api } from "../../../api/client";

/** What an invite is for, as anyone who has its code may know. */
export interface Invitation {
    campaignName: string;
    invitedBy: string | null;
    /** They would join as a GM. */
    asGm: boolean;
    /** Only when I am in it already. */
    campaignId: string | null;
}

/** Works signed in or not. */
export async function getInvitation(inviteCode: string): Promise<Invitation> {
    return (await api.post<Invitation>("/v1/invitations", { inviteCode })).data;
}

/** The code is after the #, which browsers don't send to servers: no log has it. */
export const joinPath = (code: string) => `/join#${code}`;
export const joinLink = (code: string) => window.location.origin + joinPath(code);

/** The code in what someone typed or pasted: the code itself, or a whole link. */
export const codeIn = (text: string) => text.slice(text.lastIndexOf("#") + 1).trim().toUpperCase();
