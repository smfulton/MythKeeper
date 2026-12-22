import { type FormEvent, useState } from "react";

import { getErrorMessage } from "../../../api/client";
import type { CreateCampaignRequest } from "../types/campaign";

interface Props {
    onCreate: (request: CreateCampaignRequest) => Promise<void>;
}

const inputClass = "field w-full";

export default function CampaignForm({ onCreate }: Props) {

    const [name, setName] = useState("");
    const [system, setSystem] = useState("");
    const [description, setDescription] = useState("");
    const [submitting, setSubmitting] = useState(false);
    const [error, setError] = useState("");

    async function handleSubmit(event: FormEvent) {
        event.preventDefault();
        setError("");
        setSubmitting(true);

        try {
            await onCreate({ name: name.trim(), system, description });
            setName("");
            setSystem("");
            setDescription("");
        } catch (err) {
            setError(getErrorMessage(err, "Could not create the campaign."));
        } finally {
            setSubmitting(false);
        }
    }

    return (
        <form
            onSubmit={handleSubmit}
            className="card"
        >
            <h2 className="mb-4 text-lg font-semibold text-zinc-900 dark:text-zinc-100">
                Create Campaign
            </h2>

            <div className="space-y-4">
                <input
                    value={name}
                    required
                    maxLength={255}
                    placeholder="Campaign name"
                    onChange={e => setName(e.target.value)}
                    className={inputClass}
                />

                <input
                    value={system}
                    maxLength={100}
                    placeholder="Game system (e.g. D&D 5e)"
                    onChange={e => setSystem(e.target.value)}
                    className={inputClass}
                />

                <textarea
                    value={description}
                    placeholder="Description"
                    rows={3}
                    onChange={e => setDescription(e.target.value)}
                    className={inputClass}
                />

                {error && <p className="text-sm text-red-500">{error}</p>}

                <button
                    type="submit"
                    disabled={submitting || name.trim().length === 0}
                    className="btn btn-primary"
                >
                    {submitting ? "Creating..." : "Create Campaign"}
                </button>
            </div>
        </form>
    );
}
