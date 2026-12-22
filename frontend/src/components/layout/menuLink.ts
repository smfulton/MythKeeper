/** How a link in the left menu looks. */
export function menuLink(active: boolean, height: string): string {
    return `flex w-full items-center rounded-lg px-3 text-sm transition ${height} ${active
        ? "bg-zinc-800 text-zinc-100"
        : "text-zinc-600 hover:bg-zinc-100 hover:text-zinc-900 dark:text-zinc-400 dark:hover:bg-zinc-800 dark:hover:text-zinc-100"}`;
}
