import type { LiveMessageResponse } from "../../live/types/live";
import type { LiveSessionPart } from "../types/session";

export interface ChatLogPart {
    id: string;
    /** Undefined for a live session that started after the log was loaded. */
    part?: LiveSessionPart;
    messages: LiveMessageResponse[];
}

/** Splits a log (oldest first) into its live sessions, in order; ones without loaded messages are left out. */
export function groupByLiveSession(messages: LiveMessageResponse[], parts: LiveSessionPart[]): ChatLogPart[] {
    const groups: ChatLogPart[] = [];
    for (const message of messages) {
        let group = groups.at(-1);
        if (group?.id !== message.liveSessionId) {
            group = {
                id: message.liveSessionId,
                part: parts.find(part => part.id === message.liveSessionId),
                messages: []
            };
            groups.push(group);
        }
        group.messages.push(message);
    }
    return groups;
}
