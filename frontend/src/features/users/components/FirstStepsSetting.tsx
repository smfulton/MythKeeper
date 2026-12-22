import { useState } from "react";
import { useNavigate } from "react-router-dom";

import { getErrorMessage } from "../../../api/client";
import { hideFirstSteps } from "../services/firstStepsApi";

/** Brings the dashboard's checklist back after it was skipped or finished. */
export default function FirstStepsSetting({ panelClass }: { panelClass: string }) {
    const navigate = useNavigate();
    const [error, setError] = useState("");

    async function show() {
        setError("");
        try {
            await hideFirstSteps(false);
            void navigate("/dashboard");
        } catch (err) {
            setError(getErrorMessage(err, "Could not show the first steps."));
        }
    }

    return (
        <section className={panelClass}>
            <h2 className="text-lg font-semibold text-zinc-900 dark:text-zinc-100">First steps</h2>
            <p className="text-sm text-zinc-500">The checklist for getting started, on your dashboard.</p>
            <button type="button" onClick={() => void show()} className="btn btn-secondary mt-4">Show it again</button>
            {error && <p role="alert" className="mt-2 text-sm text-red-500">{error}</p>}
        </section>
    );
}
