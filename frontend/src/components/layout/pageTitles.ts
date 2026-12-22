export interface Breadcrumb {
    label: string;
    to: string;
}

export interface PageMeta {
    title: string;
    subtitle?: string;
    /** Links shown above the title, leading back to the parent pages. */
    breadcrumbs?: Breadcrumb[];
}

const ROUTES: { pattern: RegExp; meta: PageMeta }[] = [
    {
        pattern: /^\/dashboard\/?$/,
        meta: { title: "Dashboard", subtitle: "Welcome back to MythKeeper" }
    },
    {
        pattern: /^\/campaigns\/?$/,
        meta: { title: "Campaigns", subtitle: "Campaigns you run or play in" }
    },
    {
        pattern: /^\/c\/[^/]+\/[^/]+\/live\/?$/,
        meta: { title: "Live session", breadcrumbs: [{ label: "Campaigns", to: "/campaigns" }] }
    },
    {
        pattern: /^\/c\/[^/]+\/[^/]+\/characters\/[^/]+\/sheet\/?$/,
        meta: { title: "Character sheet", breadcrumbs: [{ label: "Campaigns", to: "/campaigns" }] }
    },
    {
        // Every other page of a campaign; it names itself.
        pattern: /^\/c\/[^/]+(\/[^/]+){0,3}\/?$/,
        meta: { title: "Campaign", breadcrumbs: [{ label: "Campaigns", to: "/campaigns" }] }
    },
    {
        pattern: /^\/characters\/?$/,
        meta: { title: "My Characters", subtitle: "Your characters across every campaign" }
    },
    {
        pattern: /^\/settings\/?$/,
        meta: { title: "Settings", subtitle: "Your profile, notifications, password and appearance" }
    },
    {
        pattern: /^\/admin\/?$/,
        meta: { title: "Server status", subtitle: "Health and errors" }
    }
];

/** Header title, subtitle and breadcrumbs for a path. Unknown paths read as "Page not found". */
export function pageMetaFor(pathname: string): PageMeta {
    return ROUTES.find(route => route.pattern.test(pathname))?.meta ?? { title: "Page not found" };
}
