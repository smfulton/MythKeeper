import { createContext, useContext, useEffect, useState } from "react";
import { useLocation } from "react-router-dom";

/** A title a page set for itself, remembered with the path it belongs to. */
interface PageTitleOverride {
    path: string;
    title: string;
}

interface PageTitleContextValue {
    override: PageTitleOverride | null;
    setOverride: (override: PageTitleOverride | null) => void;
}

const PageTitleContext = createContext<PageTitleContextValue>({
    override: null,
    setOverride: () => {}
});

/** Lets a page replace the header's default title, e.g. with a campaign's name. */
export function PageTitleProvider({ children }: { children: React.ReactNode }) {
    const [override, setOverride] = useState<PageTitleOverride | null>(null);

    return (
        <PageTitleContext.Provider value={{ override, setOverride }}>
            {children}
        </PageTitleContext.Provider>
    );
}

/** The title a page set, if it was set for the current path (never a stale one from another page). */
// eslint-disable-next-line react-refresh/only-export-components
export function usePageTitleOverride(): string | null {
    const { override } = useContext(PageTitleContext);
    const { pathname } = useLocation();
    return override?.path === pathname ? override.title : null;
}

/** Call from a page to show `title` in the header while the page is open. Undefined keeps the default. */
// eslint-disable-next-line react-refresh/only-export-components
export function usePageTitle(title: string | undefined) {
    const { setOverride } = useContext(PageTitleContext);
    const { pathname } = useLocation();

    useEffect(() => {
        if (!title) {
            return;
        }
        setOverride({ path: pathname, title });
        return () => setOverride(null);
    }, [title, pathname, setOverride]);
}
