/** Where a character's, NPC's or token's picture is. The same id is always the same picture, whatever the path. */
export interface Picture {
    id: string;
    path: string;
}

/** Longest side of a picture as it is sent: sharp enough for a token filling a good part of the screen. */
export const PICTURE_SIZE = 512;

const MAX_FILE_BYTES = 20 * 1024 * 1024;

/** The largest size within a square of {@code max}, never larger than the picture itself. */
export function fitWithin(width: number, height: number, max: number): { width: number; height: number } {
    const scale = Math.min(1, max / Math.max(width, height));
    return { width: Math.max(1, Math.round(width * scale)), height: Math.max(1, Math.round(height * scale)) };
}

/**
 * The chosen file as a small picture, so a photo straight from a phone works. Drawing it again also leaves
 * out what the file says about where and when it was taken. Throws an Error with a message for the user.
 */
export async function shrinkPicture(file: File, size = PICTURE_SIZE): Promise<Blob> {
    if (file.size > MAX_FILE_BYTES) {
        throw new Error("That file is too big: at most 20 MB.");
    }
    let bitmap: ImageBitmap;
    try {
        bitmap = await createImageBitmap(file);
    } catch {
        throw new Error("Choose a PNG, JPEG or WebP picture.");
    }
    try {
        const canvas = document.createElement("canvas");
        Object.assign(canvas, fitWithin(bitmap.width, bitmap.height, size));
        const context = canvas.getContext("2d");
        if (context) {
            context.imageSmoothingQuality = "high";
            context.drawImage(bitmap, 0, 0, canvas.width, canvas.height);
        }
        // Keeps transparency. A browser that can't write WebP makes a PNG of it instead.
        const blob = await new Promise<Blob | null>(resolve => canvas.toBlob(resolve, "image/webp", 0.9));
        if (!blob) {
            throw new Error("That picture could not be read.");
        }
        return blob;
    } finally {
        bitmap.close();
    }
}
