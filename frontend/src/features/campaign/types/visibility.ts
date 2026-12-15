/** Who can see a piece of campaign content. GM_ONLY = the campaign OWNER and DMs. */
export type Visibility = "PUBLIC" | "GM_ONLY";

export const VISIBILITY_OPTIONS: { value: Visibility; label: string }[] = [
    { value: "PUBLIC", label: "Everyone in the campaign" },
    { value: "GM_ONLY", label: "GM only (owner and DMs)" }
];
