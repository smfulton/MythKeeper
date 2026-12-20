import { api } from "../../../../api/client";

import type { Attendance, PlannedSession, PlanRequest, Schedule } from "../types/schedule";

const base = (campaignId: string) => `/v1/campaigns/${campaignId}/schedule`;

export async function getSchedule(campaignId: string): Promise<Schedule> {
    return (await api.get<Schedule>(base(campaignId))).data;
}

/** GM only. Without an id it plans a new session; another start clears everyone's answers. */
export async function savePlannedSession(campaignId: string, id: string | null, plan: PlanRequest, startsAt: string): Promise<void> {
    const body = { ...plan, startsAt };
    await (id ? api.put(`${base(campaignId)}/sessions/${id}`, body) : api.post(`${base(campaignId)}/sessions`, body));
}

/** GM only. */
export async function cancelPlannedSession(campaignId: string, id: string): Promise<void> {
    await api.delete(`${base(campaignId)}/sessions/${id}`);
}

/** My own answer, for the date that is on the screen; null takes it back. */
export async function answerSession(campaignId: string, session: PlannedSession, answer: Attendance | null): Promise<void> {
    await api.put(`${base(campaignId)}/sessions/${session.id}/answer`, { answer, startsAt: session.startsAt });
}

/** The session as an .ics file. */
export async function getCalendarFile(campaignId: string, id: string): Promise<Blob> {
    return (await api.get<Blob>(`${base(campaignId)}/sessions/${id}/calendar`, { responseType: "blob" })).data;
}

/** GM only. Without an id it starts a new poll; dates that stay keep their votes. */
export async function savePoll(campaignId: string, id: string | null, plan: PlanRequest, dates: string[]): Promise<void> {
    const body = { ...plan, dates };
    await (id ? api.put(`${base(campaignId)}/polls/${id}`, body) : api.post(`${base(campaignId)}/polls`, body));
}

/** GM only. */
export async function deletePoll(campaignId: string, id: string): Promise<void> {
    await api.delete(`${base(campaignId)}/polls/${id}`);
}

/** My own vote for one date; null takes it back. */
export async function votePoll(campaignId: string, pollId: string, optionId: string, answer: Attendance | null): Promise<void> {
    await api.put(`${base(campaignId)}/polls/${pollId}/options/${optionId}/vote`, { answer });
}

/** GM only: plans the session on this date and ends the poll. */
export async function pickPollDate(campaignId: string, pollId: string, optionId: string): Promise<void> {
    await api.post(`${base(campaignId)}/polls/${pollId}/options/${optionId}/pick`);
}
