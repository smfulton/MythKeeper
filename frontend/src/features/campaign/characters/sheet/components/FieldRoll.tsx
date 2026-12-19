import type { SheetDefinition, SheetField, SheetNumbers, SheetValues } from "../types/sheet";
import { canRollField, diceIn, type RollTarget } from "../utils/rolls";
import RollButton from "./RollButton";

interface Props {
    definition: SheetDefinition;
    field: SheetField;
    values: SheetValues;
    numbers: SheetNumbers;
    live: boolean;
    busy: boolean;
    onRoll: (target: RollTarget, toGm: boolean) => void;
}

/** The die buttons of a field: one, or one for each kind of die the character can choose from. */
export default function FieldRoll({ definition, field, values, numbers, live, busy, onRoll }: Props) {
    const { roll } = field;
    if (!roll || !(live || roll.anytime) || !canRollField(definition, field, values, numbers)) {
        return null;
    }
    const label = roll.label ?? field.label;

    if (roll.die === undefined) {
        return <RollButton label={label} disabled={busy} onRoll={toGm => onRoll({ field: field.key }, toGm)} />;
    }

    const dice = diceIn(values[roll.die]);
    if (dice.length === 0) {
        const source = definition.sections.flatMap(section => section.fields).find(other => other.key === roll.die);
        return <p className="text-xs text-zinc-500">To roll, fill in “{source?.label}”, e.g. d8.</p>;
    }
    return (
        <div className="flex flex-wrap gap-1.5">
            {dice.map(die => (
                <RollButton
                    key={die}
                    label={label}
                    text={die}
                    disabled={busy}
                    onRoll={toGm => onRoll({ field: field.key, die }, toGm)}
                />
            ))}
        </div>
    );
}
