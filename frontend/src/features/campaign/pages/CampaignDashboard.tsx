import { useEffect, useState } from "react";
import { useLocation, useNavigate } from "react-router-dom";

import ImportCampaignButton from "../backup/components/ImportCampaignButton";
import CampaignCard from "../components/CampaignCard";
import CampaignForm from "../components/CampaignForm";
import JoinCampaignForm from "../components/JoinCampaignForm";
import SampleCampaignButton from "../components/SampleCampaignButton";

import { getErrorMessage } from "../../../api/client";
import EmptyState from "../../../components/ui/EmptyState";
import { createCampaign, getCampaigns } from "../services/campaignService";

import type { CampaignResponse, CreateCampaignRequest } from "../types/campaign";
import { byStatus } from "../utils/campaignStatus";

export default function CampaignDashboard() {

    const navigate = useNavigate();
    const fromFirstSteps = useLocation().hash === "#new";

    const [campaigns, setCampaigns] = useState<CampaignResponse[]>([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState("");
    const [showCreate, setShowCreate] = useState(fromFirstSteps);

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
        if (fromFirstSteps) {
            // The next step waits there.
            void navigate("/dashboard");
            return;
        }
        setShowCreate(false);
        reload();
    }

    return (
        <div className="mx-auto w-full max-w-7xl space-y-8 p-0 sm:p-6">

            <div className="flex flex-wrap items-center justify-between gap-4">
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
                    className={`btn ${showCreate ? "btn-secondary" : "btn-primary"}`}
                >
                    {showCreate ? "Cancel" : "New Campaign"}
                </button>
                </div>
            </div>

            {showCreate && <CampaignForm onCreate={handleCreate} />}

            <section className="card">
                <h2 className="mb-1 text-lg font-semibold text-zinc-900 dark:text-zinc-100">
                    Join a campaign
                </h2>
                <p className="mb-3 text-sm text-zinc-500">
                    Open the link your Game Master sent you, or enter its code here.
                </p>
                <JoinCampaignForm onJoined={reload} />
            </section>

            <section>
                <h2 className="mb-4 text-xl font-semibold text-zinc-900 dark:text-zinc-100">
                    Campaign List
                </h2>

                {loading && <p className="text-zinc-500">Loading campaigns...</p>}

                {error && <p className="text-red-500">{error}</p>}

                {!loading && !error && !campaigns.some(campaign => campaign.sample) && (
                    <div className="mb-4 flex flex-wrap items-center justify-between gap-3 rounded-xl border border-zinc-200 px-4 py-3 dark:border-zinc-800">
                        <p className="min-w-0 flex-1 basis-60 text-sm text-zinc-500">
                            Want to look around first? The sample is a whole campaign with maps, characters and a story.
                        </p>
                        <SampleCampaignButton />
                    </div>
                )}

                {!loading && !error && campaigns.length === 0 && (
                    <EmptyState action={!showCreate && { label: "New Campaign", onClick: () => setShowCreate(true) }}>
                        No campaigns yet. Create your first one, or join with an invite.
                    </EmptyState>
                )}

                <div className="mt-4 grid grid-cols-1 gap-4 md:grid-cols-2 xl:grid-cols-3">
                    {byStatus(campaigns).active.map(campaign => (
                        <CampaignCard key={campaign.id} campaign={campaign} />
                    ))}
                </div>

                {byStatus(campaigns).putAway.length > 0 && (
                    <>
                        <h2 className="mt-8 text-lg font-semibold text-zinc-900 dark:text-zinc-100">Completed and archived</h2>
                        <div className="mt-4 grid grid-cols-1 gap-4 md:grid-cols-2 xl:grid-cols-3">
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
