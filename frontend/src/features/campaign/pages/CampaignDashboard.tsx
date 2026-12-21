import { useEffect, useState } from "react";

import ImportCampaignButton from "../backup/components/ImportCampaignButton";
import CampaignCard from "../components/CampaignCard";
import CampaignForm from "../components/CampaignForm";
import JoinCampaignForm from "../components/JoinCampaignForm";

import { getErrorMessage } from "../../../api/client";
import { createCampaign, getCampaigns } from "../services/campaignService";

import type { CampaignResponse, CreateCampaignRequest } from "../types/campaign";
import { byStatus } from "../utils/campaignStatus";

export default function CampaignDashboard() {

    const [campaigns, setCampaigns] = useState<CampaignResponse[]>([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState("");
    const [showCreate, setShowCreate] = useState(false);

    // Bumping this re-runs the fetch effect (after create / join).
    const [reloadKey, setReloadKey] = useState(0);
    const reload = () => setReloadKey(key => key + 1);

    useEffect(() => {
        let cancelled = false;

        getCampaigns()
            .then(data => {
                if (!cancelled) {
                    setCampaigns(data);
                    setError("");
                }
            })
            .catch(err => {
                if (!cancelled) {
                    setError(getErrorMessage(err, "Could not load campaigns."));
                }
            })
            .finally(() => {
                if (!cancelled) {
                    setLoading(false);
                }
            });

        return () => {
            cancelled = true;
        };
    }, [reloadKey]);

    async function handleCreate(request: CreateCampaignRequest) {
        await createCampaign(request);
        setShowCreate(false);
        reload();
    }

    return (
        <div className="mx-auto w-full max-w-7xl space-y-8 p-6">

            <div className="flex items-center justify-between">
                <div>
                    <h1 className="text-3xl font-bold text-zinc-900 dark:text-zinc-100">
                        My Campaigns
                    </h1>
                    <p className="mt-2 text-zinc-500">
                        Create and manage your tabletop campaigns.
                    </p>
                </div>

                <div className="flex items-start gap-2">
                <ImportCampaignButton />
                <button
                    onClick={() => setShowCreate(!showCreate)}
                    className="
                        rounded-lg bg-zinc-900 px-4 py-2 text-sm font-medium text-white
                        hover:bg-zinc-700 dark:bg-zinc-100 dark:text-zinc-900 dark:hover:bg-zinc-300
                    "
                >
                    {showCreate ? "Cancel" : "New Campaign"}
                </button>
                </div>
            </div>

            {showCreate && <CampaignForm onCreate={handleCreate} />}

            <section className="rounded-xl border border-zinc-200 bg-white p-5 shadow-sm dark:border-zinc-800 dark:bg-zinc-950">
                <h2 className="mb-1 text-lg font-semibold text-zinc-900 dark:text-zinc-100">
                    Join a campaign
                </h2>
                <p className="mb-3 text-sm text-zinc-500">
                    Enter the invite code your Game Master shared with you.
                </p>
                <JoinCampaignForm onJoined={reload} />
            </section>

            <section>
                <h2 className="mb-4 text-xl font-semibold text-zinc-900 dark:text-zinc-100">
                    Campaign List
                </h2>

                {loading && <p className="text-zinc-500">Loading campaigns...</p>}

                {error && <p className="text-red-500">{error}</p>}

                {!loading && !error && campaigns.length === 0 && (
                    <div className="rounded-xl border border-dashed border-zinc-300 p-8 text-center dark:border-zinc-700">
                        <p className="text-zinc-500">
                            No campaigns yet. Create your first one, or join with an invite code.
                        </p>
                    </div>
                )}

                <div className="mt-4 grid gap-4 md:grid-cols-2 xl:grid-cols-3">
                    {byStatus(campaigns).active.map(campaign => (
                        <CampaignCard key={campaign.id} campaign={campaign} />
                    ))}
                </div>

                {byStatus(campaigns).putAway.length > 0 && (
                    <>
                        <h2 className="mt-8 text-lg font-semibold text-zinc-900 dark:text-zinc-100">Completed and archived</h2>
                        <div className="mt-4 grid gap-4 md:grid-cols-2 xl:grid-cols-3">
                            {byStatus(campaigns).putAway.map(campaign => (
                                <CampaignCard key={campaign.id} campaign={campaign} />
                            ))}
                        </div>
                    </>
                )}
            </section>

        </div>
    );
}
