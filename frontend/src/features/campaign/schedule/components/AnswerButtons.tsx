import type { Attendance, MemberAnswer } from "../types/schedule";
import { ATTENDANCES, whoAnswered } from "../utils/schedule";

const chosen: Record<Attendance, string> = {
    YES: "border-green-600 bg-green-600 text-white",
    MAYBE: "border-amber-500 bg-amber-500 text-zinc-950",
    NO: "border-red-600 bg-red-600 text-white"
};

interface ButtonsProps {
    /** What is asked, for screen readers: "Are you coming on ...?" */
    question: string;
    /** "coming" for a session, "suits" for a date of a poll. */
    wording: "coming" | "suits";
    mine: Attendance | null;
    disabled: boolean;
    /** Choosing the current answer again takes it back. */
    onAnswer: (answer: Attendance | null) => void;
}

/** My own answer. */
export function AnswerButtons({ question, wording, mine, disabled, onAnswer }: ButtonsProps) {
    return (
        <div role="group" aria-label={question} className="flex flex-wrap gap-1">
            {ATTENDANCES.map(option => (
                <button
                    key={option.answer}
                    type="button"
                    aria-pressed={mine === option.answer}
                    title={mine === option.answer ? "Take this answer back" : undefined}
                    disabled={disabled}
                    onClick={() => onAnswer(mine === option.answer ? null : option.answer)}
                    className={`rounded-md border px-2.5 py-1 text-xs disabled:cursor-not-allowed disabled:opacity-50 ${mine === option.answer
                        ? chosen[option.answer]
                        : "border-zinc-300 text-zinc-700 hover:bg-zinc-100 dark:border-zinc-700 dark:text-zinc-300 dark:hover:bg-zinc-800"}`}
                >
                    {option[wording]}
                </button>
            ))}
        </div>
    );
}

/** Everyone's answers: "Yes (2): Ann, Bo · No answer (1): Cy". */
export function AnswerSummary({ answers }: { answers: MemberAnswer[] }) {
    const groups = [
        { label: "Yes", names: whoAnswered(answers, "YES") },
        { label: "Maybe", names: whoAnswered(answers, "MAYBE") },
        { label: "No", names: whoAnswered(answers, "NO") },
        { label: "No answer", names: whoAnswered(answers, null) }
    ].filter(group => group.names.length > 0);

    return (
        <ul className="flex flex-wrap gap-x-4 gap-y-0.5 text-xs text-zinc-500">
            {groups.map(group => (
                <li key={group.label} className="break-words">
                    <span className="font-medium text-zinc-700 dark:text-zinc-300">{group.label} ({group.names.length}):</span> {group.names.join(", ")}
                </li>
            ))}
        </ul>
    );
}
