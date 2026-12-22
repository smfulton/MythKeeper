import { useState } from "react";
import { useParams } from "react-router-dom";

import { useLoadForMenu } from "../../../../../contexts/CampaignMenuContext";
import { usePageTitle } from "../../../../../contexts/PageTitleContext";
import { useCurrentSlug } from "../../../hooks/useCurrentSlug";
import CharacterSheet from "../components/CharacterSheet";

/** A character's sheet on a page of its own. */
export default function CharacterSheetPage() {
    const { campaignId = "", characterId = "" } = useParams();
    // Another character is another page: nothing of the last one stays.
    return <SheetPage key={characterId} campaignId={campaignId} characterId={characterId} />;
}

function SheetPage({ campaignId, characterId }: { campaignId: string; characterId: string }) {
    const [names, setNames] = useState<{ characterName: string; campaignName: string } | null>(null);

    useCurrentSlug(names?.campaignName);
    useLoadForMenu(campaignId);
    usePageTitle(names?.characterName);

    return <CharacterSheet campaignId={campaignId} characterId={characterId} onNames={setNames} />;
}
