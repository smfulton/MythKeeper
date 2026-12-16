import { useRef, useState } from "react";
import { Upload } from "lucide-react";

import { getErrorMessage } from "../../../../api/client";
import LocationSelect from "../../locations/components/LocationSelect";
import type { LocationResponse } from "../../locations/types/location";
import { uploadMap } from "../services/mapApi";
import {
    MAP_ACCEPT,
    MAP_MAX_BYTES,
    MAP_MAX_DIMENSION,
    formatBytes,
    type CampaignMapResponse
} from "../types/map";

interface Props {
    campaignId: number;
    locations: LocationResponse[];
    onUploaded: (map: CampaignMapResponse) => void;
    onCancel: () => void;
}

const inputClass = `
    mt-1 w-full rounded-lg border border-zinc-300 bg-white px-3 py-2 text-zinc-900
    dark:border-zinc-700 dark:bg-zinc-950 dark:text-zinc-100
`;
const labelText = "text-zinc-600 dark:text-zinc-400";

/** Reads the picture's pixel size in the browser, so an oversized map is caught before uploading. */
function imageSize(file: File): Promise<{ width: number; height: number } | null> {
    return new Promise(resolve => {
        const url = URL.createObjectURL(file);
        const image = new Image();
        image.onload = () => {
            resolve({ width: image.naturalWidth, height: image.naturalHeight });
            URL.revokeObjectURL(url);
        };
        image.onerror = () => {
            resolve(null);
            URL.revokeObjectURL(url);
        };
        image.src = url;
    });
}

function defaultName(file: File): string {
    return file.name.replace(/\.[^.]*$/, "").replace(/[_-]+/g, " ").trim().slice(0, 100);
}

export default function MapUploadForm({ campaignId, locations, onUploaded, onCancel }: Props) {
    const [file, setFile] = useState<File | null>(null);
    const [preview, setPreview] = useState<string | null>(null);
    const [size, setSize] = useState<{ width: number; height: number } | null>(null);
    const [name, setName] = useState("");
    const [locationId, setLocationId] = useState<number | null>(null);
    const [progress, setProgress] = useState<number | null>(null);
    const [error, setError] = useState("");
    const [dragging, setDragging] = useState(false);
    const inputRef = useRef<HTMLInputElement>(null);

    async function choose(chosen: File | undefined) {
        setError("");
        if (!chosen) {
            return;
        }
        if (!MAP_ACCEPT.split(",").includes(chosen.type)) {
            setError("Choose a PNG, JPEG or WebP image.");
            return;
        }
        if (chosen.size > MAP_MAX_BYTES) {
            setError(`That file is ${formatBytes(chosen.size)}; maps can be at most 15 MB.`);
            return;
        }
        const dimensions = await imageSize(chosen);
        if (!dimensions) {
            setError("That image could not be read. Try saving it again as PNG or JPEG.");
            return;
        }
        if (dimensions.width > MAP_MAX_DIMENSION || dimensions.height > MAP_MAX_DIMENSION) {
            setError(`That image is ${dimensions.width} × ${dimensions.height}; maps can be at most `
                + `${MAP_MAX_DIMENSION} × ${MAP_MAX_DIMENSION} pixels.`);
            return;
        }
        if (preview) {
            URL.revokeObjectURL(preview);
        }
        setFile(chosen);
        setPreview(URL.createObjectURL(chosen));
        setSize(dimensions);
        if (!name.trim()) {
            setName(defaultName(chosen));
        }
    }

    function cancel() {
        if (preview) {
            URL.revokeObjectURL(preview);
        }
        onCancel();
    }

    async function submit(event: React.FormEvent) {
        event.preventDefault();
        if (!file || progress !== null) {
            return;
        }
        setError("");
        setProgress(0);
        try {
            const map = await uploadMap(campaignId, file, name, locationId, setProgress);
            if (preview) {
                URL.revokeObjectURL(preview);
            }
            onUploaded(map);
        } catch (err) {
            setError(getErrorMessage(err, "Could not upload the map."));
            setProgress(null);
        }
    }

    const uploading = progress !== null;

    return (
        <form
            onSubmit={submit}
            className="space-y-3 rounded-lg border border-zinc-200 bg-zinc-50 p-4 dark:border-zinc-800 dark:bg-zinc-900"
        >
            <div
                role="button"
                tabIndex={0}
                onClick={() => inputRef.current?.click()}
                onKeyDown={e => {
                    if (e.key === "Enter" || e.key === " ") {
                        e.preventDefault();
                        inputRef.current?.click();
                    }
                }}
                onDragOver={e => {
                    e.preventDefault();
                    setDragging(true);
                }}
                onDragLeave={() => setDragging(false)}
                onDrop={e => {
                    e.preventDefault();
                    setDragging(false);
                    void choose(e.dataTransfer.files[0]);
                }}
                className={`flex cursor-pointer flex-col items-center justify-center gap-2 rounded-lg border-2 border-dashed p-4 text-center text-sm transition
                    ${dragging
                        ? "border-indigo-500 bg-indigo-50 dark:bg-indigo-950/40"
                        : "border-zinc-300 hover:border-indigo-400 dark:border-zinc-700"}`}
            >
                {preview ? (
                    <>
                        <img src={preview} alt="" className="max-h-48 rounded object-contain" />
                        <span className="text-xs text-zinc-500">
                            {file?.name} · {size?.width} × {size?.height} · {file && formatBytes(file.size)} — click to change
                        </span>
                    </>
                ) : (
                    <>
                        <Upload size={22} className="text-zinc-400" />
                        <span className="text-zinc-700 dark:text-zinc-300">Drop a map image here, or click to choose</span>
                        <span className="text-xs text-zinc-500">PNG, JPEG or WebP · up to 15 MB and 8192 × 8192 pixels</span>
                    </>
                )}
                <input
                    ref={inputRef}
                    type="file"
                    accept={MAP_ACCEPT}
                    className="hidden"
                    onChange={e => {
                        void choose(e.target.files?.[0]);
                        e.target.value = "";
                    }}
                />
            </div>

            <div className="grid gap-3 sm:grid-cols-2">
                <label className="block text-sm">
                    <span className={labelText}>Name</span>
                    <input
                        value={name}
                        onChange={e => setName(e.target.value)}
                        maxLength={100}
                        placeholder="Cragmaw Hideout"
                        className={inputClass}
                    />
                </label>
                <label className="block text-sm">
                    <span className={labelText}>Location (optional)</span>
                    <LocationSelect
                        locations={locations}
                        value={locationId}
                        onChange={setLocationId}
                        emptyLabel="No location"
                        className={inputClass}
                    />
                </label>
            </div>

            {error && <p className="text-sm text-red-500">{error}</p>}

            {uploading && (
                <div className="h-2 overflow-hidden rounded-full bg-zinc-200 dark:bg-zinc-800" aria-label="Upload progress">
                    <div className="h-full bg-indigo-600 transition-all" style={{ width: `${Math.round(progress * 100)}%` }} />
                </div>
            )}

            <div className="flex justify-end gap-2">
                <button
                    type="button"
                    onClick={cancel}
                    disabled={uploading}
                    className="rounded-md px-3 py-2 text-sm text-zinc-600 hover:bg-zinc-200 disabled:opacity-50 dark:text-zinc-400 dark:hover:bg-zinc-800"
                >
                    Cancel
                </button>
                <button
                    type="submit"
                    disabled={!file || uploading}
                    className="rounded-md bg-indigo-600 px-3 py-2 text-sm text-white hover:bg-indigo-500 disabled:opacity-50"
                >
                    {uploading ? `Uploading… ${Math.round((progress ?? 0) * 100)}%` : "Upload map"}
                </button>
            </div>
        </form>
    );
}
