import type { ReactNode } from "react";
import { Plus } from "lucide-react";

/** Instead of a list with nothing in it: what belongs here, and the one button that starts it. */
export default function EmptyState({ children, action }: {
    children: ReactNode;
    action?: { label: string; onClick: () => void } | false;
}) {
    return (
        <div className="rounded-xl border border-dashed border-zinc-300 px-4 py-8 text-center dark:border-zinc-700">
            <p className="mx-auto max-w-md text-sm text-zinc-500">{children}</p>
            {action && (
                <button type="button" onClick={action.onClick} className="btn btn-primary mt-4">
                    <Plus size={16} aria-hidden="true" />
                    {action.label}
                </button>
            )}
        </div>
    );
}
