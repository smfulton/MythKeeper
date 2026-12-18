import { useEffect } from "react";
import { useLocation, useNavigate, useParams } from "react-router-dom";

import { slugify, withSlug } from "../utils/campaignPaths";

/**
 * Keeps the campaign's name in the address bar right: links from before a rename (or without a
 * name) still open the campaign, and are then replaced by the current one.
 */
export function useCurrentSlug(campaignName: string | undefined): void {
    const { slug } = useParams();
    const { pathname, search, hash, state } = useLocation();
    const navigate = useNavigate();

    useEffect(() => {
        if (campaignName !== undefined && slug !== slugify(campaignName)) {
            navigate({ pathname: withSlug(pathname, campaignName), search, hash }, { replace: true, state });
        }
    }, [campaignName, slug, pathname, search, hash, state, navigate]);
}
