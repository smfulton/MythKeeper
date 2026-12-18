import { CREATURE_SIZES, type CreatureSize } from "../types/creatureSize";

interface Props {
    value: CreatureSize;
    onChange: (size: CreatureSize) => void;
    className?: string;
    /** Needed when no label is around it. */
    ariaLabel?: string;
}

export default function CreatureSizeSelect({ value, onChange, className, ariaLabel }: Props) {
    return (
        <select value={value} onChange={e => onChange(e.target.value as CreatureSize)} aria-label={ariaLabel} className={className}>
            {CREATURE_SIZES.map(size => <option key={size.value} value={size.value}>{size.label}</option>)}
        </select>
    );
}
