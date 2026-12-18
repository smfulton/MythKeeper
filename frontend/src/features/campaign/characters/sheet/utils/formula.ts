/**
 * A formula of a sheet template, such as "2 + floor((@level - 1) / 4)". See Formula.java for the
 * grammar: the server has the same parser, and both run formula-cases.json. Change them together.
 */
export interface Formula {
    /** The @names it uses, without the @. */
    names: Set<string>;
    /** The result, or null when there is none: a division by zero, or a name without a value. */
    evaluate: (values: (name: string) => number | null | undefined) => number | null;
}

type Values = (name: string) => number | null | undefined;
type Node = (values: Values) => number;
type Part = { kind: "number" | "name" | "function" | "symbol"; text: string };

const MAX_LENGTH = 500;
const MAX_PARTS = 200;
const MAX_DEPTH = 40;
/** Beyond this, whole numbers are no longer exact enough to show. */
const MAX_RESULT = 1e15;

const PART = /\s*(?:(\d{1,12}(?:\.\d{1,6})?)|@([a-z][a-z0-9_]*)|([a-z]+)|(<=|>=|==|!=|[-+*/()<>,]))/y;
const KINDS = ["number", "name", "function", "symbol"] as const;

const FUNCTIONS: Record<string, { min: number; max: number }> = {
    floor: { min: 1, max: 1 },
    ceil: { min: 1, max: 1 },
    round: { min: 1, max: 1 },
    abs: { min: 1, max: 1 },
    min: { min: 2, max: Infinity },
    max: { min: 2, max: Infinity },
    if: { min: 3, max: 3 }
};

const COMPARISONS: Record<string, (a: number, b: number) => boolean> = {
    "<=": (a, b) => a <= b,
    ">=": (a, b) => a >= b,
    "==": (a, b) => a === b,
    "!=": (a, b) => a !== b,
    "<": (a, b) => a < b,
    ">": (a, b) => a > b
};

class NoResult extends Error {}

function split(text: string): Part[] {
    const input = text.trim();
    if (input === "" || text.length > MAX_LENGTH) {
        throw new Error("The formula is empty or too long");
    }
    const parts: Part[] = [];
    PART.lastIndex = 0;
    while (PART.lastIndex < input.length) {
        const match = PART.exec(input);
        if (!match) {
            throw new Error("Can't read the formula");
        }
        const kind = KINDS.findIndex((_, index) => match[index + 1] !== undefined);
        parts.push({ kind: KINDS[kind], text: match[kind + 1] });
        if (parts.length > MAX_PARTS) {
            throw new Error("The formula is too long");
        }
    }
    return parts;
}

/** Throws when the text isn't a formula. */
export function parseFormula(text: string): Formula {
    const parts = split(text);
    const names = new Set<string>();
    let position = 0;

    function take(symbol: string): boolean {
        const part = parts[position];
        if (part?.kind === "symbol" && part.text === symbol) {
            position++;
            return true;
        }
        return false;
    }

    function expect(symbol: string) {
        if (!take(symbol)) {
            throw new Error(`Expected "${symbol}"`);
        }
    }

    function comparison(depth: number): Node {
        const left = sum(depth);
        for (const [symbol, holds] of Object.entries(COMPARISONS)) {
            if (take(symbol)) {
                const right = sum(depth);
                return values => (holds(left(values), right(values)) ? 1 : 0);
            }
        }
        return left;
    }

    function sum(depth: number): Node {
        let result = product(depth);
        while (true) {
            const left = result;
            if (take("+")) {
                const right = product(depth);
                result = values => left(values) + right(values);
            } else if (take("-")) {
                const right = product(depth);
                result = values => left(values) - right(values);
            } else {
                return result;
            }
        }
    }

    function product(depth: number): Node {
        let result = factor(depth);
        while (true) {
            const left = result;
            if (take("*")) {
                const right = factor(depth);
                result = values => left(values) * right(values);
            } else if (take("/")) {
                const right = factor(depth);
                result = values => {
                    const a = left(values);
                    const b = right(values);
                    if (b === 0) {
                        throw new NoResult();
                    }
                    return a / b;
                };
            } else {
                return result;
            }
        }
    }

    function factor(depth: number): Node {
        if (depth >= MAX_DEPTH) {
            throw new Error("The formula has too many brackets inside each other");
        }
        if (take("-")) {
            const inner = factor(depth + 1);
            return values => -inner(values);
        }
        if (take("(")) {
            const inner = comparison(depth + 1);
            expect(")");
            return inner;
        }
        const part = parts[position++];
        if (part?.kind === "number") {
            const number = Number(part.text);
            return () => number;
        }
        if (part?.kind === "name") {
            names.add(part.text);
            return values => {
                const value = values(part.text);
                if (value === null || value === undefined) {
                    throw new NoResult();
                }
                return value;
            };
        }
        if (part?.kind === "function") {
            return call(part.text, depth);
        }
        throw new Error("The formula stops too early");
    }

    function call(name: string, depth: number): Node {
        if (!Object.hasOwn(FUNCTIONS, name)) {
            throw new Error(`Unknown word "${name}"`);
        }
        expect("(");
        const args: Node[] = [];
        do {
            args.push(comparison(depth + 1));
        } while (take(","));
        expect(")");
        if (args.length < FUNCTIONS[name].min || args.length > FUNCTIONS[name].max) {
            throw new Error(`Wrong number of values for ${name}`);
        }
        const [first, second, third] = args;
        switch (name) {
            case "floor": return values => Math.floor(first(values));
            case "ceil": return values => Math.ceil(first(values));
            case "round": return values => Math.floor(first(values) + 0.5);
            case "abs": return values => Math.abs(first(values));
            case "min": return values => Math.min(...args.map(arg => arg(values)));
            case "max": return values => Math.max(...args.map(arg => arg(values)));
            // Only the chosen side is worked out, so if(@x > 0, 10 / @x, 0) is safe.
            default: return values => (first(values) !== 0 ? second(values) : third(values));
        }
    }

    const root = comparison(0);
    if (position < parts.length) {
        throw new Error(`Didn't expect "${parts[position].text}"`);
    }

    return {
        names,
        evaluate(values) {
            try {
                const result = root(values);
                if (Number.isNaN(result) || Math.abs(result) > MAX_RESULT) {
                    return null;
                }
                return result === 0 ? 0 : result; // never "-0"
            } catch (error) {
                if (error instanceof NoResult) {
                    return null;
                }
                throw error;
            }
        }
    };
}
