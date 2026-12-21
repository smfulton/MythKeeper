import { api } from "../../../api/client";

export interface ServerStatus {
    startedAt: string;
    database: { version: string; migration: string | null; sizeBytes: number; answeredInMillis: number };
    storage: { problem: string | null; freeBytes: number | null; totalBytes: number | null };
    errorsLastDay: number;
}

export interface EmailStatus {
    on: boolean;
    problem: string | null;
}

export interface ErrorGroup {
    id: string;
    source: "SERVER" | "BROWSER";
    place: string;
    title: string;
    detail: string;
    times: number;
    timesLastDay: number;
    firstAt: string;
    lastAt: string;
}

export async function amIAdmin(): Promise<boolean> {
    return (await api.get<{ admin: boolean }>("/v1/users/me/admin")).data.admin;
}

export async function getServerStatus(): Promise<ServerStatus> {
    return (await api.get<ServerStatus>("/v1/admin/status")).data;
}

/** Up to 10 seconds when the mail server doesn't answer. */
export async function getEmailStatus(): Promise<EmailStatus> {
    return (await api.get<EmailStatus>("/v1/admin/status/email")).data;
}

export async function getErrors(): Promise<ErrorGroup[]> {
    return (await api.get<ErrorGroup[]>("/v1/admin/errors")).data;
}

export async function findError(code: string): Promise<{ happenedAt: string; error: ErrorGroup }> {
    return (await api.get(`/v1/admin/errors/by-code/${encodeURIComponent(code)}`)).data;
}

export async function deleteError(id: string): Promise<void> {
    await api.delete(`/v1/admin/errors/${id}`);
}
