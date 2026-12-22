import { useEffect, useMemo, useRef, useState } from "react";
import { Plus } from "lucide-react";

import { getErrorMessage } from "../../../../api/client";
import EmptyState from "../../../../components/ui/EmptyState";
import { RECOVERABLE } from "../../trash/utils/trash";
import LocationForm from "./LocationForm";
import LocationNode, { type TreeState } from "./LocationNode";
import type { SearchFocus } from "../../search/types/focus";
import {
    createLocation,
    deleteLocation,
    getLocations,
    updateLocation
} from "../services/locationApi";
import {
    childrenByParent,
    type LocationRequest,
    type LocationResponse
} from "../types/location";

interface Props {
    campaignId: string;
    /** OWNER or DM: may add, edit, move and delete locations. */
    canManage: boolean;
    /** Bumped by the workspace when NPCs change, so "NPCs here" stays current. */
    refreshKey: number;
    /** Tells the workspace locations changed (NPC location names may be stale). */
    onChanged: () => void;
    /** A location picked in search: the panel reveals it once per jump. */
    focus?: SearchFocus | null;
}

/** The location and every place above it. */
function selfAndAncestorIds(locations: LocationResponse[], id: string): Set<string> {
    const ids = new Set<string>();
    const byId = new Map(locations.map(location => [location.id, location]));
    let current = byId.get(id);
    while (current && !ids.has(current.id)) {
        ids.add(current.id);
        current = current.parentId === null ? undefined : byId.get(current.parentId);
    }
    return ids;
}

type FormState =
    | { mode: "create"; parentId: string | null }
    | { mode: "edit"; location: LocationResponse }
    | null;

function toggle(set: Set<string>, id: string): Set<string> {
    const next = new Set(set);
    if (next.has(id)) {
        next.delete(id);
    } else {
        next.add(id);
    }
    return next;
}

/** The campaign's places as a tree: regions contain towns, towns contain buildings. */
export default function CampaignLocations({ campaignId, canManage, refreshKey, onChanged, focus = null }: Props) {

    const [locations, setLocations] = useState<LocationResponse[]>([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState("");
    const [form, setForm] = useState<FormState>(null);
    const [openIds, setOpenIds] = useState<Set<string>>(new Set());
    const [collapsedIds, setCollapsedIds] = useState<Set<string>>(new Set());
    const formRef = useRef<HTMLDivElement>(null);

    // Bumping this re-runs the fetch effect after a create / update / delete.
    const [reloadKey, setReloadKey] = useState(0);

    useEffect(() => {
        let cancelled = false;

        getLocations(campaignId)
            .then(data => {
                if (!cancelled) {
                    setLocations(data);
                    setError("");
                }
            })
            .catch(err => {
                if (!cancelled) {
                    setError(getErrorMessage(err, "Could not load locations."));
                }
            })
            .finally(() => {
                if (!cancelled) {
                    setLoading(false);
                }
            });

        return () => {
            cancelled = true;
        };
    }, [campaignId, reloadKey, refreshKey]);

    useEffect(() => {
        if (form) {
            formRef.current?.scrollIntoView({ behavior: "smooth", block: "nearest" });
        }
    }, [form]);

    const children = useMemo(() => childrenByParent(locations), [locations]);

    function changed() {
        setReloadKey(key => key + 1);
        onChanged();
    }

    async function handleSubmit(request: LocationRequest) {
        if (form?.mode === "edit") {
            await updateLocation(campaignId, form.location.id, request);
        } else {
            const created = await createLocation(campaignId, request);
            // Make sure the new place is visible under its parent.
            if (created.parentId !== null) {
                setCollapsedIds(ids => {
                    const next = new Set(ids);
                    next.delete(created.parentId!);
                    return next;
                });
            }
        }
        setForm(null);
        changed();
    }

    async function handleDelete(location: LocationResponse) {
        const inside = children.get(location.id)?.length ?? 0;
        const details = [
            inside > 0 ? `${inside} place${inside === 1 ? "" : "s"} inside it will move up a level` : "",
            location.npcs.length > 0 ? "NPCs here will no longer have a location" : ""
        ].filter(Boolean).join(", and ");

        if (!window.confirm(`Delete ${location.name}?${details ? ` ${details}.` : ""} ${RECOVERABLE}`)) {
            return;
        }

        try {
            await deleteLocation(campaignId, location.id);
            if (form?.mode === "edit" && form.location.id === location.id) {
                setForm(null);
            }
            changed();
        } catch (err) {
            setError(getErrorMessage(err, "Could not delete the location."));
        }
    }

    // A location picked in search: open its details and expand every place above it (once per jump).
    const [revealedKey, setRevealedKey] = useState<string | null>(null);
    if (focus && focus.key !== revealedKey && locations.length > 0) {
        setRevealedKey(focus.key);
        const path = selfAndAncestorIds(locations, focus.id);
        if (path.size > 0) {
            setOpenIds(ids => new Set([...ids, focus.id]));
            setCollapsedIds(ids => new Set([...ids].filter(id => id === focus.id || !path.has(id))));
        }
    }

    const tree: TreeState = {
        children,
        openIds,
        collapsedIds,
        toggleOpen: id => setOpenIds(ids => toggle(ids, id)),
        toggleCollapsed: id => setCollapsedIds(ids => toggle(ids, id)),
        onAddChild: location => setForm({ mode: "create", parentId: location.id }),
        onEdit: location => setForm({ mode: "edit", location }),
        onDelete: handleDelete
    };

    const roots = children.get(null) ?? [];
    const formTitle = form?.mode === "edit"
        ? `Edit ${form.location.name}`
        : form?.parentId != null
            ? `New place inside ${locations.find(location => location.id === form.parentId)?.name ?? "…"}`
            : "New location";

    return (
        <div className="card">

            <div className="flex items-center justify-between">
                <div>
                    <h2 className="text-lg font-semibold text-zinc-900 dark:text-zinc-100">Locations</h2>
                    <p className="text-sm text-zinc-500">
                        {locations.length} place{locations.length !== 1 && "s"}
                    </p>
                </div>

                {canManage && !form && (locations.length > 0 || loading || error) && (
                    <button
                        onClick={() => setForm({ mode: "create", parentId: null })}
                        className="btn btn-primary"
                    >
                        <Plus size={16} />
                        Add Location
                    </button>
                )}
            </div>

            <div className="mt-4 space-y-3">

                {form && (
                    <div ref={formRef}>
                        <p className="mb-2 text-sm font-medium text-zinc-700 dark:text-zinc-300">{formTitle}</p>
                        <LocationForm
                            // Remount when switching between locations so the fields reset.
                            key={form.mode === "edit" ? `edit-${form.location.id}` : `new-${form.parentId}`}
                            locations={locations}
                            initial={form.mode === "edit" ? form.location : undefined}
                            initialParentId={form.mode === "create" ? form.parentId : null}
                            onSubmit={handleSubmit}
                            onCancel={() => setForm(null)}
                        />
                    </div>
                )}

                {loading && <p className="text-sm text-zinc-500">Loading locations...</p>}

                {error && <p className="text-sm text-red-500">{error}</p>}

                {!loading && !error && locations.length === 0 && !form && (
                    <EmptyState action={canManage && { label: "Add Location", onClick: () => setForm({ mode: "create", parentId: null }) }}>
                        {canManage
                            ? "No locations yet. Start with a region or town, then add the places inside it."
                            : "No locations have been shared yet."}
                    </EmptyState>
                )}

                {roots.length > 0 && (
                    <ul className="-mx-1">
                        {roots.map(location => (
                            <LocationNode key={location.id} location={location} depth={0} tree={tree} />
                        ))}
                    </ul>
                )}
            </div>
        </div>
    );
}
