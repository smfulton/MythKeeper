import { useEffect, useState, type ReactNode } from "react";
import { Link, useParams } from "react-router-dom";
import { ArrowLeft, Printer } from "lucide-react";

import { getErrorMessage } from "../../../../api/client";
import { getLocations } from "../../locations/services/locationApi";
import { LOCATION_TYPE_LABELS, type LocationResponse } from "../../locations/types/location";
import { getNpcs } from "../../npcs/services/npcApi";
import { NPC_STATUS_LABELS, type NpcResponse } from "../../npcs/types/npc";
import { getQuests } from "../../quests/services/questApi";
import { QUEST_STATUS_LABELS, type QuestResponse } from "../../quests/types/quest";
import { getCampaign } from "../../services/campaignService";
import { getSessions } from "../../sessions/services/sessionApi";
import type { GameSessionResponse } from "../../sessions/types/session";
import { canManageCampaign, type CampaignResponse } from "../../types/campaign";
import { campaignPath } from "../../utils/campaignPaths";
import { inPlayOrder, placePath, playedOnText, PRINT_SECTIONS, type PrintSection } from "../utils/print";

interface Loaded {
    campaign: CampaignResponse;
    sessions: GameSessionResponse[];
    quests: QuestResponse[];
    npcs: NpcResponse[];
    places: LocationResponse[];
}

/**
 * The campaign on paper, or as a PDF through the browser's print dialog: what the reader may see, without the app
 * around it. GMs choose whether their notes and hidden things are included.
 */
export default function CampaignPrintPage() {
    const { campaignId } = useParams();
    const [data, setData] = useState<Loaded | null>(null);
    const [error, setError] = useState("");
    const [sections, setSections] = useState<Set<PrintSection>>(new Set(["sessions", "quests", "npcs", "places"]));
    const [gmNotes, setGmNotes] = useState(false);

    useEffect(() => {
        if (!campaignId) {
            return;
        }
        let cancelled = false;
        Promise.all([getCampaign(campaignId), getSessions(campaignId), getQuests(campaignId), getNpcs(campaignId), getLocations(campaignId)])
            .then(([campaign, sessions, quests, npcs, places]) => {
                if (!cancelled) {
                    setData({ campaign, sessions, quests, npcs, places });
                    document.title = `${campaign.name} · MythKeeper`;
                }
            })
            .catch(err => !cancelled && setError(getErrorMessage(err, "Could not load the campaign.")));
        return () => {
            cancelled = true;
        };
    }, [campaignId]);

    if (error) {
        return <p className="p-8 text-red-600">{error}</p>;
    }
    if (!data) {
        return <p className="p-8 text-zinc-500">Loading…</p>;
    }

    const { campaign } = data;
    const isGm = canManageCampaign(campaign.role);
    const showHidden = isGm && gmNotes;
    const visible = <T extends { visibility: string }>(items: T[]) => items.filter(item => showHidden || item.visibility === "PUBLIC");
    const toggle = (section: PrintSection) => {
        const next = new Set(sections);
        if (next.has(section)) {
            next.delete(section);
        } else {
            next.add(section);
        }
        setSections(next);
    };

    return (
        <div className="min-h-screen bg-white text-zinc-900">
            <div className="sticky top-0 z-10 flex flex-wrap items-center gap-4 border-b border-zinc-200 bg-zinc-50 px-6 py-3 text-sm print:hidden">
                <Link to={campaignPath(campaign)} className="flex items-center gap-1 text-zinc-600 hover:text-zinc-900">
                    <ArrowLeft size={16} /> Back
                </Link>
                {PRINT_SECTIONS.map(section => (
                    <label key={section.value} className="flex items-center gap-1.5">
                        <input type="checkbox" checked={sections.has(section.value)} onChange={() => toggle(section.value)} />
                        {section.label}
                    </label>
                ))}
                {isGm && (
                    <label className="flex items-center gap-1.5" title="GM notes and GM-only entries">
                        <input type="checkbox" checked={gmNotes} onChange={() => setGmNotes(!gmNotes)} />
                        GM notes and hidden entries
                    </label>
                )}
                <button type="button" onClick={() => window.print()}
                    className="ml-auto flex items-center gap-2 rounded-lg bg-zinc-900 px-4 py-2 font-medium text-white hover:bg-zinc-700">
                    <Printer size={16} /> Print or save as PDF
                </button>
            </div>

            <article className="mx-auto max-w-3xl px-8 py-10 print:max-w-none print:p-0">
                <header className="mb-8 border-b border-zinc-300 pb-4">
                    <h1 className="text-3xl font-bold">{campaign.name}</h1>
                    {campaign.system && <p className="mt-1 text-zinc-600">{campaign.system}</p>}
                    {campaign.description && <p className="mt-3 whitespace-pre-wrap">{campaign.description}</p>}
                </header>

                {sections.has("sessions") && (
                    <Section title="Session log" empty={visible(data.sessions).length === 0}>
                        {inPlayOrder(visible(data.sessions)).map(session => (
                            <Entry key={session.id}
                                title={`Session ${session.sessionNumber}: ${session.title}`}
                                meta={[playedOnText(session.playedOn), hiddenMark(session.visibility)]}
                                text={session.summary} notes={showHidden ? session.gmNotes : null} />
                        ))}
                    </Section>
                )}
                {sections.has("quests") && (
                    <Section title="Quests" empty={visible(data.quests).length === 0}>
                        {visible(data.quests).map(quest => (
                            <Entry key={quest.id} title={quest.title}
                                meta={[QUEST_STATUS_LABELS[quest.status], quest.giverName && `Given by ${quest.giverName}`,
                                    quest.locationName, quest.reward && `Reward: ${quest.reward}`, hiddenMark(quest.visibility)]}
                                text={quest.description} notes={showHidden ? quest.gmNotes : null} />
                        ))}
                    </Section>
                )}
                {sections.has("npcs") && (
                    <Section title="NPCs" empty={visible(data.npcs).length === 0}>
                        {visible(data.npcs).map(npc => (
                            <Entry key={npc.id} title={npc.name}
                                meta={[npc.title, NPC_STATUS_LABELS[npc.status], npc.locationName, hiddenMark(npc.visibility)]}
                                text={npc.description} notes={showHidden ? npc.gmNotes : null} />
                        ))}
                    </Section>
                )}
                {sections.has("places") && (
                    <Section title="Places" empty={visible(data.places).length === 0}>
                        {[...visible(data.places)]
                            .map(place => ({ place, path: placePath(place.id, data.places) }))
                            .sort((a, b) => a.path.localeCompare(b.path))
                            .map(({ place, path }) => (
                                <Entry key={place.id} title={path}
                                    meta={[LOCATION_TYPE_LABELS[place.type], hiddenMark(place.visibility)]}
                                    text={place.description} notes={showHidden ? place.gmNotes : null} />
                            ))}
                    </Section>
                )}
                <p className="mt-10 text-xs text-zinc-400">
                    Printed from MythKeeper, {new Date().toLocaleDateString(undefined, { dateStyle: "medium" })}.
                </p>
            </article>
        </div>
    );
}

function hiddenMark(visibility: string): string | null {
    return visibility === "PUBLIC" ? null : "GM only";
}

function Section({ title, empty, children }: { title: string; empty: boolean; children: ReactNode }) {
    return (
        <section className="mb-10">
            <h2 className="mb-4 border-b border-zinc-200 pb-1 text-2xl font-semibold">{title}</h2>
            {empty ? <p className="italic text-zinc-500">Nothing here yet.</p> : <div className="space-y-5">{children}</div>}
        </section>
    );
}

function Entry({ title, meta, text, notes }: { title: string; meta: (string | null | undefined | false)[]; text: string | null; notes: string | null }) {
    const shown = meta.filter(Boolean);
    return (
        <div className="break-inside-avoid">
            <h3 className="text-lg font-semibold">{title}</h3>
            {shown.length > 0 && <p className="text-sm text-zinc-600">{shown.join(" · ")}</p>}
            {text && <p className="mt-1 whitespace-pre-wrap">{text}</p>}
            {notes && (
                <p className="mt-2 whitespace-pre-wrap border-l-2 border-amber-400 pl-3 text-sm">
                    <span className="font-semibold">GM notes: </span>{notes}
                </p>
            )}
        </div>
    );
}
