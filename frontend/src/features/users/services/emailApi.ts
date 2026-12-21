import { api } from "../../../api/client";

const ME = "/v1/users/me";

export interface EmailStatus {
    email: string;
    confirmed: boolean;
    /** Whether this server sends email at all; without it nothing can be confirmed or changed. */
    available: boolean;
    /** The address I am changing to, while the code sent there still works. */
    newEmail: string | null;
}

export async function getEmailStatus(): Promise<EmailStatus> {
    return (await api.get<EmailStatus>(`${ME}/email`)).data;
}

/** Sends a code to the address I have. The time zone is kept for emails if my account has none yet. */
export async function sendEmailCode(timeZone: string): Promise<void> {
    await api.post(`${ME}/email-code`, { timeZone });
}

/** Confirms the address I have. */
export async function confirmEmail(code: string): Promise<EmailStatus> {
    await api.post(`${ME}/email-code/confirm`, { code });
    return getEmailStatus();
}

/** Sends a code to the new address; mine stays until that is typed in. A wrong password is a 400. */
export async function requestEmailChange(newEmail: string, password: string): Promise<EmailStatus> {
    return (await api.post<EmailStatus>(`${ME}/email`, { newEmail, password })).data;
}

export async function confirmEmailChange(code: string): Promise<EmailStatus> {
    return (await api.post<EmailStatus>(`${ME}/email/confirm`, { code })).data;
}

export async function cancelEmailChange(): Promise<EmailStatus> {
    return (await api.delete<EmailStatus>(`${ME}/email/change`)).data;
}
