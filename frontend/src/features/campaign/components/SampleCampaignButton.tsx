import { useState } from "react";
import { useNavigate } from "react-router-dom";
import { Compass } from "lucide-react";

import { getErrorMessage } from "../../../api/client";
import { openSampleCampaign } from "../services/campaignService";
import { campaignPath } from "../utils/campaignPaths";

/** Opens my sample campaign; the server makes it the first time. */
export default function SampleCampaignButton({ className = "" }: { className?: string }) {
    const navigate = useNavigate();
    const [busy, setBusy] = useState(false);
    const [error, setError] = useState("");

    async function open() {
        setBusy(true);
        setError("");
        try {
            void navigate(campaignPath(await openSampleCampaign()));
        } catch (err) {
            setError(getErrorMessage(err, "Could not open the sample campaign."));
            setBusy(false);
        }
    }

    return (
        <div className={className}>
            <button type="button" disabled={busy} onClick={() => void open()} className="btn btn-secondary">
                <Compass size={16} aria-hidden="true" /> {busy ? "Getting it ready..." : "Open the sample"}
            </button>
            {error && <p role="alert" className="mt-2 text-sm text-red-500">{error}</p>}
        </div>
    );
}
