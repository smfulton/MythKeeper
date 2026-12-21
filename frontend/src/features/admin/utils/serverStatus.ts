/** "43 MB", "1.5 GB". */
export function formatBytes(bytes: number): string {
    const units = ["B", "KB", "MB", "GB", "TB"];
    let value = bytes;
    let unit = 0;
    while (value >= 1024 && unit < units.length - 1) {
        value /= 1024;
        unit++;
    }
    return `${value < 10 && unit > 0 ? value.toFixed(1) : Math.round(value)} ${units[unit]}`;
}

const GB = 1024 ** 3;

/** Under a tenth of the disk, unless that is still plenty; or under 2 GB in any case. */
export function isDiskLow(freeBytes: number, totalBytes: number): boolean {
    return freeBytes < 2 * GB || (freeBytes < totalBytes / 10 && freeBytes < 20 * GB);
}

/** "3 days", "5 hours", "12 minutes": how long since then. */
export function since(iso: string, now: number): string {
    const minutes = Math.max(0, Math.floor((now - Date.parse(iso)) / 60_000));
    const [count, unit] = minutes >= 2880 ? [Math.floor(minutes / 1440), "day"]
        : minutes >= 120 ? [Math.floor(minutes / 60), "hour"]
            : [minutes, "minute"];
    return `${count} ${unit}${count === 1 ? "" : "s"}`;
}
