import { useEffect, useState } from "react";

import type { Picture } from "./picture";
import { loadPicture } from "./pictureApi";
import { createPictureStore } from "./pictureStore";

const store = createPictureStore(loadPicture);

/** The picture's URL for <img>; null without a picture, while it loads, and when it can't be loaded. */
export function usePicture(picture: Picture | null): string | null {
    const [loaded, setLoaded] = useState<{ id: string; url: string } | null>(null);
    const id = picture?.id;
    const path = picture?.path;

    useEffect(() => {
        if (id == null || path == null) {
            return;
        }
        let cancelled = false;
        let held = store.acquire(id, path);
        const show = (url: string) => {
            if (!cancelled) {
                setLoaded({ id, url });
            }
        };
        held.url.then(show, () => {
            if (!cancelled) {
                // It may have been loaded through another token, one that was hidden just then.
                held.release();
                held = store.acquire(id, path);
                held.url.then(show, () => undefined);
            }
        });

        return () => {
            cancelled = true;
            held.release();
        };
    }, [id, path]);

    return loaded && loaded.id === id ? loaded.url : null;
}
