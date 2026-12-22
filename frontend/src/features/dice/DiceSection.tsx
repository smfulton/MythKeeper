import { useEffect, useMemo, useRef, useState } from "react";
import { useLocation } from "react-router-dom";
import { Dices } from "lucide-react";

import { getErrorMessage } from "../../api/client";
import { useAuth } from "../../contexts/AuthContext";
import type { DiceRoll } from "../campaign/live/types/live";
import RollingDice from "./RollingDice";
import { THROW_MS, throwDice, type DiceThrow } from "./diceThrow";
import { drawDie } from "./drawDie";
import { DEFAULT_SKIN, PRESETS, sameSkin, saveDice, STYLES, type DiceSkin } from "./skin";

const one = (sides: number, value: number) => ({ type: "dice" as const, sign: 1, sides, dice: [{ value, kept: true }] });
const between = (from: number, to: number) => from + Math.floor(Math.random() * (to - from + 1));

/** For the preview only: nobody else sees it. Never a natural 20 or 1, which would light up and hide the colour. */
function previewThrow(startedAt: number): DiceThrow {
    const roll = { terms: [one(20, between(2, 19)), one(12, between(1, 12)), one(8, between(1, 8)), one(6, between(1, 6))] };
    return throwDice(`preview-${startedAt}`, [roll as DiceRoll], 0, startedAt, { oneRow: true })!;
}

/** A small die that lies still. */
function Sample({ skin }: { skin: DiceSkin }) {
    const canvas = useRef<HTMLCanvasElement>(null);
    useEffect(() => {
        const context = canvas.current?.getContext("2d");
        if (canvas.current && context) {
            const { width, height } = canvas.current;
            context.setTransform(1, 0, 0, 1, 0, 0);
            context.clearRect(0, 0, width, height);
            const roll = { terms: [one(20, 18)] } as DiceRoll;
            const { dice } = throwDice("sample", [roll], 0, 0, { random: () => 0.5 })!;
            drawDie(context, dice[0], skin, THROW_MS, { x: width / 2, y: height * 0.54 }, width * 0.37, 1);
        }
    }, [skin]);
    return <canvas ref={canvas} width={112} height={112} aria-hidden className="size-14" />;
}

const choice = (chosen: boolean) => `rounded-lg border p-2 text-center text-xs ${chosen
    ? "border-indigo-500 bg-indigo-500/10 ring-1 ring-indigo-500"
    : "border-zinc-300 hover:bg-zinc-100 dark:border-zinc-700 dark:hover:bg-zinc-900"}`;

/** Settings: how my dice look when they roll on a table screen. */
export default function DiceSection({ panelClass }: { panelClass: string }) {
    const { user, updateUser } = useAuth();
    const saved = user?.dice ?? DEFAULT_SKIN;
    const [chosen, setChosen] = useState<DiceSkin | null>(null);
    const [thrown, setThrown] = useState(() => previewThrow(-THROW_MS * 2));
    const [saving, setSaving] = useState(false);
    const [error, setError] = useState("");
    const [done, setDone] = useState(false);

    // From the first steps on the dashboard.
    const { hash } = useLocation();
    const section = useRef<HTMLElement>(null);
    useEffect(() => {
        if (hash === "#dice") {
            section.current?.scrollIntoView();
        }
    }, [hash]);

    const skin = chosen ?? saved;
    const throws = useMemo(() => [{ ...thrown, skin }], [thrown, skin]);

    function change(part: Partial<DiceSkin>) {
        setChosen({ ...skin, ...part });
        setDone(false);
    }

    async function save() {
        setSaving(true);
        setError("");
        try {
            updateUser(await saveDice(skin));
            setChosen(null);
            setDone(true);
        } catch (err) {
            setError(getErrorMessage(err, "Could not save your dice."));
        } finally {
            setSaving(false);
        }
    }

    return (
        <section ref={section} id="dice" className={`scroll-mt-6 ${panelClass}`}>
            <h2 className="text-lg font-semibold text-zinc-900 dark:text-zinc-100">My dice</h2>
            <p className="text-sm text-zinc-500">How your rolls look when a GM shows the game on a table screen.</p>

            <div className="relative mt-4 h-40 overflow-hidden rounded-lg bg-linear-to-b from-stone-500 to-stone-700">
                <RollingDice throws={throws} stay className="absolute inset-0" />
                <button type="button" onClick={() => setThrown(previewThrow(performance.now()))} className="btn btn-sm btn-secondary absolute bottom-2 right-2">
                    <Dices size={14} /> Roll them
                </button>
            </div>

            <fieldset className="mt-4">
                <legend className="text-sm font-medium">Ready-made</legend>
                <div className="mt-2 grid grid-cols-3 gap-2 sm:grid-cols-6">
                    {PRESETS.map(({ name, skin: preset }) => (
                        <button key={name} type="button" aria-pressed={sameSkin(preset, skin)} onClick={() => change(preset)} className={`flex flex-col items-center gap-1 ${choice(sameSkin(preset, skin))}`}>
                            <Sample skin={preset} />
                            {name}
                        </button>
                    ))}
                </div>
            </fieldset>

            <fieldset className="mt-4">
                <legend className="text-sm font-medium">Or make your own</legend>
                <div className="mt-2 grid grid-cols-2 gap-2 sm:grid-cols-3">
                    {STYLES.map(({ value, label, note }) => (
                        <button key={value} type="button" aria-pressed={skin.style === value} onClick={() => change({ style: value })} className={choice(skin.style === value)}>
                            <span className="block text-sm font-medium">{label}</span>
                            <span className="text-zinc-500">{note}</span>
                        </button>
                    ))}
                </div>
                <div className="mt-3 flex flex-wrap gap-6 text-sm">
                    <label className="flex items-center gap-2">
                        <input type="color" value={skin.color} onChange={event => change({ color: event.target.value })} className="h-9 w-14 cursor-pointer rounded border border-zinc-300 bg-transparent p-1 dark:border-zinc-700" />
                        Dice color
                    </label>
                    <label className="flex items-center gap-2">
                        <input type="color" value={skin.numbers} onChange={event => change({ numbers: event.target.value })} className="h-9 w-14 cursor-pointer rounded border border-zinc-300 bg-transparent p-1 dark:border-zinc-700" />
                        Number color
                    </label>
                </div>
            </fieldset>

            {error && <p role="alert" className="mt-3 text-sm text-red-500">{error}</p>}
            {done && <p role="status" className="mt-3 text-sm text-emerald-600 dark:text-emerald-400">Dice saved.</p>}
            <button type="button" disabled={saving || sameSkin(skin, saved)} onClick={() => void save()} className="btn btn-primary mt-4">
                {saving ? "Saving..." : "Save dice"}
            </button>
        </section>
    );
}
