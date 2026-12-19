/** How long a picture that left the screen stays in memory, in case it comes back. */
const KEEP_MS = 60_000;

interface Entry {
    url: Promise<string>;
    users: number;
    timer: ReturnType<typeof setTimeout> | null;
}

/**
 * Object URLs of pictures, by picture id, shared by everything on the page that shows them: eight goblins
 * with one picture load it once. A picture never changes (a new one has a new id), so it never goes stale.
 */
export function createPictureStore(
    load: (path: string) => Promise<Blob>,
    urls: Pick<typeof URL, "createObjectURL" | "revokeObjectURL"> = URL
) {
    const entries = new Map<string, Entry>();

    function drop(id: string, entry: Entry) {
        if (entries.get(id) === entry) {
            entries.delete(id);
        }
        entry.url.then(url => urls.revokeObjectURL(url), () => undefined);
    }

    /** The picture's URL; call {@code release} when it is no longer shown. */
    function acquire(id: string, path: string): { url: Promise<string>; release: () => void } {
        let entry = entries.get(id);
        if (!entry) {
            const created: Entry = { url: load(path).then(blob => urls.createObjectURL(blob)), users: 0, timer: null };
            created.url.catch(() => {
                // Not kept: the next one to ask may be allowed to see it, or the network may be back.
                if (entries.get(id) === created) {
                    entries.delete(id);
                }
            });
            entries.set(id, created);
            entry = created;
        }
        const held = entry;
        held.users++;
        if (held.timer != null) {
            clearTimeout(held.timer);
            held.timer = null;
        }

        let released = false;
        return {
            url: held.url,
            release: () => {
                if (released) {
                    return;
                }
                released = true;
                held.users--;
                if (held.users === 0) {
                    held.timer = setTimeout(() => drop(id, held), KEEP_MS);
                }
            }
        };
    }

    return { acquire };
}
