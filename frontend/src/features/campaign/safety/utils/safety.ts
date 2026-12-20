import type { SafetyKind, SafetyTopic } from "../types/safety";

export const SAFETY_KINDS: { kind: SafetyKind; title: string; one: string; meaning: string }[] = [
    { kind: "LINE", title: "Lines", one: "Line", meaning: "Never part of this game." },
    { kind: "VEIL", title: "Veils", one: "Veil", meaning: "May happen, but off-screen: we don't describe it." }
];

/** Both kinds with their topics, in the order they came. */
export function groupTopics(topics: SafetyTopic[]) {
    return SAFETY_KINDS.map(info => ({ ...info, topics: topics.filter(topic => topic.kind === info.kind) }));
}
