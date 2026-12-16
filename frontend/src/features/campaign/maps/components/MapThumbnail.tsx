import { useEffect, useState } from "react";
import { ImageOff, Map as MapIcon } from "lucide-react";

import { getMapImage } from "../services/mapApi";

interface Props {
    campaignId: number;
    mapId: number;
    name: string;
    className?: string;
    /** Called with the picture's object URL once it has loaded (for a full-size view). */
    onClick?: (url: string) => void;
}

/** Loads a map's image with the user's token and shows it; the object URL is freed on unmount. */
export default function MapThumbnail({ campaignId, mapId, name, className = "", onClick }: Props) {
    const [url, setUrl] = useState<string | null>(null);
    const [failed, setFailed] = useState(false);

    useEffect(() => {
        let cancelled = false;
        let objectUrl: string | null = null;

        getMapImage(campaignId, mapId)
            .then(blob => {
                if (cancelled) {
                    return;
                }
                objectUrl = URL.createObjectURL(blob);
                setUrl(objectUrl);
            })
            .catch(() => {
                if (!cancelled) {
                    setFailed(true);
                }
            });

        return () => {
            cancelled = true;
            if (objectUrl) {
                URL.revokeObjectURL(objectUrl);
            }
        };
    }, [campaignId, mapId]);

    const frame = `flex items-center justify-center overflow-hidden rounded-lg bg-zinc-100 dark:bg-zinc-900 ${className}`;

    if (failed) {
        return (
            <div className={`${frame} text-zinc-400`} title="Could not load the image">
                <ImageOff size={22} />
            </div>
        );
    }

    if (!url) {
        return (
            <div className={`${frame} animate-pulse text-zinc-300 dark:text-zinc-700`}>
                <MapIcon size={22} />
            </div>
        );
    }

    return (
        <button
            type="button"
            onClick={() => onClick?.(url)}
            className={`${frame} cursor-zoom-in focus:outline-none focus-visible:ring-2 focus-visible:ring-indigo-500`}
            aria-label={`View ${name} full size`}
        >
            <img src={url} alt={name} className="h-full w-full object-cover" draggable={false} />
        </button>
    );
}
