import type { Visibility } from "../../types/visibility";
import type { NpcStatus } from "../../npcs/types/npc";

export type LocationType =
    | "REGION"
    | "SETTLEMENT"
    | "DUNGEON"
    | "BUILDING"
    | "WILDERNESS"
    | "LANDMARK"
    | "OTHER";

export const LOCATION_TYPE_LABELS: Record<LocationType, string> = {
    REGION: "Region",
    SETTLEMENT: "Settlement",
    DUNGEON: "Dungeon",
    BUILDING: "Building",
    WILDERNESS: "Wilderness",
    LANDMARK: "Landmark",
    OTHER: "Other"
};

export interface LocationNpc {
    id: string;
    name: string;
    status: NpcStatus;
}

export interface LocationResponse {
    id: string;
    campaignId: string;
    /** Nearest ancestor the caller can see; null at the top level. */
    parentId: string | null;
    name: string;
    type: LocationType;
    description: string | null;
    /** Always null for players. */
    gmNotes: string | null;
    visibility: Visibility;
    /** NPCs placed here that the caller can see. */
    npcs: LocationNpc[];
    /** Server-computed: the current user is the OWNER or a DM. */
    editable: boolean;
    createdAt: string;
    updatedAt: string;
}

export interface LocationRequest {
    name: string;
    /** Null = top level. */
    parentId: string | null;
    type: LocationType;
    description: string;
    gmNotes: string;
    visibility: Visibility;
}

/** Children of each location id (key null = top level), keeping the server's alphabetical order. */
export function childrenByParent(locations: LocationResponse[]): Map<string | null, LocationResponse[]> {
    const ids = new Set(locations.map(location => location.id));
    const map = new Map<string | null, LocationResponse[]>();

    for (const location of locations) {
        // A parent missing from the list is treated as top level.
        const key = location.parentId !== null && ids.has(location.parentId) ? location.parentId : null;
        map.set(key, [...(map.get(key) ?? []), location]);
    }

    return map;
}

export interface FlatLocation {
    location: LocationResponse;
    depth: number;
}

/** Depth-first list of the tree, for indented <select> options. */
export function flattenTree(locations: LocationResponse[]): FlatLocation[] {
    const children = childrenByParent(locations);
    const result: FlatLocation[] = [];

    const visit = (parentId: string | null, depth: number) => {
        for (const location of children.get(parentId) ?? []) {
            result.push({ location, depth });
            visit(location.id, depth + 1);
        }
    };

    visit(null, 0);
    return result;
}

/** The id itself plus every descendant: places a location can't be moved into. */
export function selfAndDescendantIds(locations: LocationResponse[], id: string): Set<string> {
    const children = childrenByParent(locations);
    const result = new Set<string>();
    const stack = [id];

    while (stack.length > 0) {
        const current = stack.pop()!;
        if (!result.has(current)) {
            result.add(current);
            stack.push(...(children.get(current) ?? []).map(child => child.id));
        }
    }

    return result;
}
