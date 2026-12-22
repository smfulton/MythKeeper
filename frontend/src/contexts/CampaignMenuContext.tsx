import { createContext, useContext, useEffect, useState } from "react";

import { getCampaign } from "../features/campaign/services/campaignService";
import type { CampaignResponse } from "../features/campaign/types/campaign";

interface CampaignMenuValue {
    /** The last campaign that was opened; the menu shows its pages while the address is one of them. */
    campaign: CampaignResponse | null;
    setCampaign: (campaign: CampaignResponse) => void;
}

const CampaignMenuContext = createContext<CampaignMenuValue>({ campaign: null, setCampaign: () => {} });

/** Lets the pages of a campaign tell the menu which campaign it is, and what I am in it. */
export function CampaignMenuProvider({ children }: { children: React.ReactNode }) {
    const [campaign, setCampaign] = useState<CampaignResponse | null>(null);
    return <CampaignMenuContext.Provider value={{ campaign, setCampaign }}>{children}</CampaignMenuContext.Provider>;
}

/** The campaign with this id, if its page has loaded it. */
// eslint-disable-next-line react-refresh/only-export-components
export function useMenuCampaign(campaignId: string | undefined): CampaignResponse | null {
    const { campaign } = useContext(CampaignMenuContext);
    return campaign !== null && campaign.id === campaignId ? campaign : null;
}

/** For a page that has the campaign: call it with every change. */
// eslint-disable-next-line react-refresh/only-export-components
export function useShowInMenu(campaign: CampaignResponse | null) {
    const { setCampaign } = useContext(CampaignMenuContext);
    useEffect(() => {
        if (campaign) {
            setCampaign(campaign);
        }
    }, [campaign, setCampaign]);
}

/** For a page that only knows the campaign's id: loads it, unless the page before had it. */
// eslint-disable-next-line react-refresh/only-export-components
export function useLoadForMenu(campaignId: string) {
    const { setCampaign } = useContext(CampaignMenuContext);
    const known = useMenuCampaign(campaignId) !== null;
    useEffect(() => {
        if (known) {
            return;
        }
        let cancelled = false;
        // Without it there is no campaign menu; the page itself says what is wrong.
        getCampaign(campaignId).then(campaign => {
            if (!cancelled) {
                setCampaign(campaign);
            }
        }, () => {});
        return () => {
            cancelled = true;
        };
    }, [campaignId, known, setCampaign]);
}
