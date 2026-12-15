import { flattenTree, type LocationResponse } from "../types/location";

interface Props {
    locations: LocationResponse[];
    value: number | null;
    onChange: (value: number | null) => void;
    /** Label of the "no location" option. */
    emptyLabel: string;
    /** Ids that can't be picked (a location's own subtree). */
    exclude?: Set<number>;
    className?: string;
}

/** A <select> of the location tree, indented by depth. */
export default function LocationSelect({ locations, value, onChange, emptyLabel, exclude, className }: Props) {
    return (
        <select
            value={value ?? ""}
            onChange={e => onChange(e.target.value === "" ? null : Number(e.target.value))}
            className={className}
        >
            <option value="">{emptyLabel}</option>
            {flattenTree(locations)
                .filter(({ location }) => !exclude?.has(location.id))
                .map(({ location, depth }) => (
                    <option key={location.id} value={location.id}>
                        {"  ".repeat(depth)}{depth > 0 ? "└ " : ""}{location.name}
                    </option>
                ))}
        </select>
    );
}
